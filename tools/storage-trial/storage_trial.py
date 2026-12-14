"""Trial run: fill a storage method (냉장 / 냉동 / 실온) for every registered product.

Report only. It reads a CSV export of shelf_life_data and writes files; it never
connects to a database and changes nothing anywhere.

Sources, in order (the first that answers wins):
  1. stated     the maker's use-by text names the storage (or a -18℃ / 0~10℃ range),
                or the product name says 냉동 / 냉장 / 실온 / 상온 / 멸균.
  2. type       the hand-checked food-type table (food_type_storage.csv): types whose
                products are nearly always kept one way, and types sold chilled or
                frozen only, split by the registered time (the past_limit column).
  3. foodkeeper the product name is a fresh food in the server's FoodKeeper table
                (fresh_foods.csv), within the food types where such a match makes sense.
  4. unfilled   none of the above.

A stated 냉장 that has no time of its own (picked only because the text names it) goes
through the same time check: past the chilled limit it takes another named storage the
registered time fits (냉동, else 실온), or is held back.

The registered time is checked against a type, FoodKeeper or name answer. The chilled
limit is the 90th percentile over products of that type whose text says 냉장 only, for
types with 30 or more of them; the same limit SokSokServer uses for receipts
(tools/shelf-life/README.md, "Chilled or frozen").
  - A 냉장 table row answers 냉장 up to the limit. Past 1.5 times the limit it answers
    the row's past_limit storage (냉동 for the split meat types, 냉장 for 김치), or is held
    back (left unfilled, counted as a conflict) when the row has none. In between it is
    냉장, except in the split types, where that band is mixed and held back. See type_answer().
  - A split row's 냉동 is held back for dried-meat names (육포), which keep at room temperature.
  - 냉동 within the limit and 실온 under 30 days are held back, as is a FoodKeeper 냉장
    past the limit and a name's 냉장 or 냉동 the time rules out. A name's 실온 or 상온 is
    the maker's word and is not checked.

Usage:
  python3 -I tools/storage-trial/storage_trial.py derive --registry registry.csv.gz \
      --server-repo ../SokSokServer --out type_candidates.csv
  python3 -I tools/storage-trial/storage_trial.py run --registry registry.csv.gz \
      --server-repo ../SokSokServer --type-table tools/storage-trial/food_type_storage.csv \
      --out-dir build/storage-trial

registry.csv.gz columns (no header): id, item_name, food_type, shelf_life_hours,
expiration_description, shelf_life_source; the read-only export is in the report.
"""
import argparse
import collections
import csv
import gzip
import json
import random
import re
import sys
import types
from pathlib import Path

FRIDGE, FREEZER, ROOM = "냉장", "냉동", "실온"
NORMALIZE_WORD = {"상온": ROOM}

# Temperatures stand in for storage words: -18℃ is the freezer, 0~10℃ the fridge.
DEGREE = r"(?:도|℃|°C|ºC|˚C|°|C)"
# "？18℃" is a minus sign lost in the registry's encoding.
FROZEN_TEMP = re.compile(r"(?:[-－−？]\s*18\s*" + DEGREE + r"|영하\s*18)")
# 0~10℃, -2~10℃, -2℃~5℃, 0~4℃ and "5℃ 이하" / "10℃ 이하" are the fridge.
CHILLED_TEMP = re.compile(
    r"(?<![\d.])(?:[-－−]\s*)?[0-5]\s*" + DEGREE + r"?\s*[~∼～\-]\s*(?:4|5|10)\s*" + DEGREE
    + r"|(?<![-－−\d.])(?:5|10)\s*" + DEGREE + r"\s*이하"
)
# 1~35℃ and 15~25℃ are the food code's room temperature (실온, 상온).
ROOM_TEMP = re.compile(r"(?<![-－−\d.])(?:1|15)\s*" + DEGREE + r"?\s*[~∼～\-]\s*(?:25|30|35)\s*" + DEGREE)
# A cool, dry or dark place is room temperature. Counted only when the text has no
# storage word, so "서늘한 곳에 냉장보관" stays 냉장 alone.
ROOM_HINT = re.compile(r"서늘|건냉|냉암소")
# A registered time up to this many times the chilled limit is still taken as chilled
# for a food type sold chilled only: the limit is a 90th percentile, so one chilled
# product in ten is past it (149 of 149 stating products in that band are 냉장).
CHILLED_MARGIN = 1.5
FRIDGE_APPLIANCE = re.compile(r"냉장고(?!등어|추|구마|기)")
NAME_ROOM = re.compile(r"실온|상온")
# Dried meat keeps at room temperature (270 of 329 such names that state a storage say
# 실온), so a split type's 냉동 for a long registered time does not hold for it.
DRIED_MEAT = re.compile(r"육포|어포|치즈포|화적포|져키|저키")
CLAUSE_SPLIT = re.compile(r"[,/;·\n]")
AFTER_OPENING = re.compile(r"(?<!미)개봉")
STORAGE_WORD = re.compile(r"냉장|냉동|실온|상온")

# Food types whose name says how they are kept (식품공전: 아이스크림류 and 빙과 at -18℃ or below).
FROZEN_TYPE_WORDS = ("냉동", "아이스크림", "아이스밀크", "샤베트", "빙과")
CATCH_ALL_PREFIX = "기타"

# FoodKeeper is about fresh food, so a name match counts only in the registry's food
# types that sell it fresh: packaged raw meat, tofu and fresh-cut produce. Elsewhere the
# same names are flavours or ingredients (복숭아 juice, 깐쇼새우, 옛날통닭), so they are left alone.
FOODKEEPER_TYPES = {
    "meat": {"포장육"},
    "poultry": {"포장육"},
    "tofu": {"두부"},
    "vegetable": {"신선편의식품"},
    "fruit": {"신선편의식품"},
}
FOODKEEPER_STORAGE = {"fridge": FRIDGE, "pantry": ROOM, "freezer": FREEZER}
# Room temperature for something registered for less than this is doubtful (chilled cup
# coffee, fresh soy milk), so a type or FoodKeeper answer of 실온 is held back below it.
ROOM_MIN_HOURS = 30 * 24
PROCESSED = re.compile(
    r"양념|훈제|구이|볶음|튀김|칩|스낵|즙|주스|쥬스|잼|소스|절임|장아찌|건조|말린|분말|가루|조림|무침|"
    r"찜|떡|까스|커틀릿|스테이크|햄|소시지|베이컨|육포|통조림|피클|김치|만두|볼|패티|가공|숙성육|자숙|삶은|데친"
)
BRACKETS = re.compile(r"[\(\[\{（【<].*?[\)\]\}）】>]")
QUANTITY = re.compile(r"\d+(?:\.\d+)?\s*(?:kg|g|ml|l|개|입|팩|봉|구|마리|EA|ea|KG|G|ML|L)?")
NOT_HANGUL = re.compile(r"[^가-힣]")


def load_tagged_durations(server_repo):
    """Import tagged_durations from SokSokServer's tools/shelf-life/fix_shelf_life.py.

    The same parser fills shelf_life_hours today, so the trial reads the texts exactly as
    the server does. psycopg is only needed by that script's database code, so a stub
    stands in for it.
    """
    sys.modules.setdefault("psycopg", types.ModuleType("psycopg"))
    sys.path.insert(0, str(Path(server_repo) / "tools" / "shelf-life"))
    from fix_shelf_life import choose, tagged_durations  # noqa: E402
    global SERVER_CHOOSE
    SERVER_CHOOSE = choose
    return tagged_durations


# fix_shelf_life.choose(), the rule behind shelf_life_hours; set by load_tagged_durations.
SERVER_CHOOSE = None


def normalize_temperatures(text):
    text = FROZEN_TEMP.sub(" 냉동 ", text or "")
    return ROOM_TEMP.sub(" 실온 ", CHILLED_TEMP.sub(" 냉장 ", text))


def words_outside_opening(text):
    """Storage words in the text, leaving out what to do after opening."""
    found = set()
    hinted = False
    for clause in CLAUSE_SPLIT.split(text):
        opened = AFTER_OPENING.search(clause)
        if opened:
            clause = clause[:opened.start()]
        for m in STORAGE_WORD.finditer(clause):
            found.add(NORMALIZE_WORD.get(m.group(), m.group()))
        if ROOM_HINT.search(clause):
            hinted = True
    return found or ({ROOM} if hinted else set())


def stated_in_text(desc, tagged_durations):
    """Read the maker's use-by text.

    Returns (times, named, flags):
      times  {storage: [hours, ...]} for the durations the server's parser ties to a
             storage, or {} when those ties are unreliable (see below);
      named  every storage the text names outside what to do after opening;
      flags  "times_unclear" when the ties are dropped, "after_opening_word" when the
             parser tied a time to a word that appears only after 개봉.

    The parser gives each duration the nearest storage word before it, so in
    "2년(냉동보관)1년(냉장보관)" both times go to 냉동 and 냉장 gets none, and in
    "7일\n(냉장보관) 9개월 (냉동보관)" the freezer's 9 months go to 냉장. So when the text
    names a storage that got no time, the ties are not trusted: the storages still
    count, their separate times do not (shelf_life_hours is still there).
    """
    text = normalize_temperatures(desc)
    tagged = collections.defaultdict(list)
    for hours, word in tagged_durations(text):
        if word:
            tagged[NORMALIZE_WORD.get(word, word)].append(hours)
    named = words_outside_opening(text)
    flags = []
    if set(tagged) - named:
        # "12개월(개봉 후 냉장보관)": the word belongs to the after-opening part.
        flags.append("after_opening_word")
    times = {k: v for k, v in tagged.items() if k in named}
    if times and named - set(times):
        flags.append("times_unclear")
        times = {}
    if FREEZER in times and FRIDGE in times and min(times[FREEZER]) < min(times[FRIDGE]):
        # Freezing never shortens a time. In "비닐포장시 10일 냉동 24개월" the parser ties
        # 10일 to the 냉동 that follows it, so the freezer looks shorter than the fridge.
        flags.append("frozen_shorter_than_chilled")
        times = {}
    if FREEZER in times and min(times[FREEZER]) < ROOM_MIN_HOURS < max(times[FREEZER]):
        # Several times tied to 냉동, the shortest under 30 days: "24개월(냉동), 15일(일반),
        # 45일(진공)" names only 냉동, so the parser ties the unlabelled chilled times to it.
        flags.append("frozen_time_too_short")
        times = {}
    return times, named, flags


def stated_in_name(name):
    """냉동 / 냉장 / 실온 / 상온 in the product name (141 of 142 names saying 실온 or 상온
    whose text states a storage agree), and 멸균 (sterilised, kept at room temperature:
    88 of 88). 냉장고 is a fridge, part of a brand name ("냉장고 속 작은텃밭", "시골냉장고"),
    not a storage; 냉장 고등어, 냉장 고추장불고기 and 냉장 고구마 are not fridges."""
    n = FRIDGE_APPLIANCE.sub("", (name or "").replace(" ", ""))
    named = set()
    if FREEZER in n:
        named.add(FREEZER)
    if FRIDGE in n:
        named.add(FRIDGE)
    if NAME_ROOM.search(n) or (not named and "멸균" in n):
        named.add(ROOM)
    return named


def is_dried_meat(name):
    """Jerky and the like. 포장육 contains 육포 by accident, so it is taken out first."""
    return bool(DRIED_MEAT.search((name or "").replace(" ", "").replace("포장육", "")))


def primary_of(named, times=None):
    """One storage for a product: the one whose time fix_shelf_life.choose() keeps in
    shelf_life_hours, i.e. 냉장 when it has a time, otherwise the storage of the shortest
    time. Without usable times: 냉장 when named, else None (held back), since nothing
    says which of the others the registered time belongs to."""
    if len(named) == 1:
        return next(iter(named))
    if times:
        if FRIDGE in times:
            return FRIDGE
        shortest = min(min(v) for v in times.values())
        # Equal times ("실온 9개월 / 냉동 9개월"): room temperature, the way it is sold.
        return next(st for st in (ROOM, FREEZER) if st in times and min(times[st]) == shortest)
    return FRIDGE if FRIDGE in named else None


def is_frozen_type(food_type):
    """Ice cream and the like; their mixes (아이스크림믹스, 샤베트믹스) are liquids or
    powders kept chilled or at room temperature, so they are left out."""
    t = (food_type or "").replace(" ", "")
    return "믹스" not in t and any(w in t for w in FROZEN_TYPE_WORDS)


def name_core(name):
    return NOT_HANGUL.sub("", QUANTITY.sub("", BRACKETS.sub("", name or "")))


class FoodKeeper:
    """Name lookup over SokSokServer's fresh_foods.csv (names and aliases)."""

    def __init__(self, rows):
        self.aliases = []  # (alias, row), longest first
        for r in rows:
            if r.get("match") == "none" or r.get("storage") not in FOODKEEPER_STORAGE:
                continue
            names = [r["item_name"]] + [a for a in (r.get("aliases") or "").split("|") if a]
            for a in names:
                self.aliases.append((NOT_HANGUL.sub("", a), r))
        self.aliases.sort(key=lambda x: -len(x[0]))

    @classmethod
    def from_csv(cls, path):
        with open(path, encoding="utf-8-sig") as f:
            return cls(list(csv.DictReader(f)))

    def match(self, item_name, food_type):
        """Return (storage, fresh food name) or None. One-letter names (배, 무, 닭) must be
        the whole name; longer ones may end it (한돈삼겹살 -> 삼겹살)."""
        if PROCESSED.search(item_name or ""):
            return None
        core = name_core(item_name)
        if not core:
            return None
        ft = (food_type or "").replace(" ", "")
        for alias, row in self.aliases:
            if not alias or ft not in FOODKEEPER_TYPES.get(row["group"], ()):
                continue
            if core == alias or (len(alias) >= 2 and core.endswith(alias)):
                return FOODKEEPER_STORAGE[row["storage"]], row["item_name"]
        return None


def read_registry(path):
    opener = gzip.open if str(path).endswith(".gz") else open
    with opener(path, "rt", encoding="utf-8", newline="") as f:
        for row in csv.reader(f):
            if len(row) < 5:
                continue
            pid, name, ft, hours, desc = row[:5]
            yield int(pid), name, ft or "", int(hours), desc


def percentile(values, q):
    v = sorted(values)
    k = (len(v) - 1) * q
    lo, hi = int(k), min(int(k) + 1, len(v) - 1)
    return v[lo] + (v[hi] - v[lo]) * (k - lo)


def type_statistics(rows, tagged_durations):
    """Per food type: counts of single stated storages, and the chilled limit."""
    single = collections.defaultdict(collections.Counter)
    silent = collections.Counter()
    chilled_hours = collections.defaultdict(list)
    for _pid, _name, ft, hours, desc in rows:
        _times, named, _flags = stated_in_text(desc, tagged_durations)
        if len(named) == 1:
            s = next(iter(named))
            single[ft][s] += 1
            if s == FRIDGE:
                chilled_hours[ft].append(hours)
        elif not named:
            silent[ft] += 1
    limits = {ft: percentile(h, 0.9) for ft, h in chilled_hours.items() if len(h) >= 30}
    return single, silent, limits


def derive(args):
    tagged = load_tagged_durations(args.server_repo)
    rows = list(read_registry(args.registry))
    single, silent, limits = type_statistics(rows, tagged)
    out = []
    for ft in set(single) | set(silent):
        c = single[ft]
        n = sum(c.values())
        top, top_n = c.most_common(1)[0] if c else ("", 0)
        out.append({
            "food_type": ft, "stating_one": n, "top_storage": top,
            "top_share": round(top_n / n, 3) if n else "",
            "fridge": c[FRIDGE], "freezer": c[FREEZER], "room": c[ROOM],
            "silent": silent[ft], "chilled_limit_days": round(limits[ft] / 24, 1) if ft in limits else "",
            "candidate": int(n >= 30 and top_n / n >= 0.9 and not ft.startswith(CATCH_ALL_PREFIX)) if n else 0,
        })
    out.sort(key=lambda r: -r["silent"])
    with open(args.out, "w", encoding="utf-8", newline="") as f:
        w = csv.DictWriter(f, fieldnames=list(out[0]))
        w.writeheader()
        w.writerows(out)
    print(f"{len(out)} food types, {sum(r['candidate'] for r in out)} candidates -> {args.out}")


def load_type_table(path):
    """{food type: (storage, storage past the chilled limit or "")}."""
    table = {}
    with open(path, encoding="utf-8-sig") as f:
        for r in csv.DictReader(f):
            if r["decision"] == "use":
                table[r["food_type"]] = (r["storage"], r.get("past_limit") or "")
    return table


def type_row(type_table, ft):
    row = type_table[ft]
    return (row, "") if isinstance(row, str) else row


def type_answer(storage, past, hours, limit):
    """The table's answer for a registered time, or None when the time rules it out.

    A 냉장 row covers three bands: up to the type's chilled limit 냉장; past
    CHILLED_MARGIN times the limit the row's past_limit storage (냉동 for meat and
    other types sold chilled or frozen and never at room temperature, 냉장 for 김치,
    empty = held back); in between 냉장, unless the type is also sold frozen, where
    that band is mixed and held back.
    """
    if storage != FRIDGE:
        return None if contradicts(storage, hours, limit) else storage
    if limit is None or hours <= limit:
        return FRIDGE
    if hours > limit * CHILLED_MARGIN:
        return past or None
    return None if past == FREEZER else FRIDGE


def other_durations(desc, tagged_durations):
    return sorted({round(h) for h, _word in tagged_durations(normalize_temperatures(desc))})


def assign(pid, name, ft, hours, desc, tagged, type_table, foodkeeper, limits):
    """Return a dict describing the storage given to one product."""
    times, text_named, flags = stated_in_text(desc, tagged)
    name_named = stated_in_name(name)
    if text_named:
        if name_named and not (name_named & text_named):
            flags.append("name_vs_text")
        if len(text_named) >= 2 and ROOM in text_named:
            flags.append("room_with_cold")
        options = "+".join(sorted(text_named))
        storage = primary_of(text_named, times)
        reason = "times unclear"
        if storage == FRIDGE and not times and len(text_named) >= 2 \
                and contradicts(FRIDGE, hours, limits.get(ft)):
            found = other_durations(desc, tagged)
            if FREEZER in text_named and len(found) >= 2 and found[-1] - hours > 1:
                # The text lists a longer time, and the freezer's is the longest (freezing
                # never shortens a time), so the registered one is not the freezer's: it stays
                # 냉장 although it is past the limit ("14일(냉장보관). 9개월(냉동보관)").
                flags.append("chilled_time_past_limit")
            else:
                # 냉장 was picked only because it is named, and the registered time is past
                # the type's chilled limit and is the text's only or longest time: it is
                # another storage's ("2년(냉동보관)1년(냉장보관)" registered for 2년). Take the
                # other named storage that the registered time fits, or hold it back.
                flags.append("fridge_past_limit")
                reason = "registered time past the chilled limit"
                storage = next((st for st in (FREEZER, ROOM)
                                if st in text_named and not contradicts(st, hours, limits.get(ft))), None)
        if storage is None and text_named == {FREEZER, ROOM}:
            # "180일(냉동) 30일(실온)": freezing never shortens a time, so when the text
            # gives different times and the registered one is the shortest, it is 실온's.
            found = other_durations(desc, tagged)
            if len(found) >= 2 and abs(found[0] - hours) <= 1:
                flags.append("room_is_shorter_time")
                storage = ROOM
        if storage is None:
            flags.append("held_back")
            return dict(storage="", options=options, source="unfilled",
                        detail=f"held back: stated {options}, {reason}", flags=flags, times=times)
        kept = SERVER_CHOOSE(desc) if SERVER_CHOOSE and storage in times else None
        if kept is not None and abs(round(min(times[storage])) - kept) > 1:
            # shelf_life_hours holds another time than this storage's own: a variant that
            # names no storage ("살균제품 15일, 냉동제품 3개월"), or a temperature range the
            # server's parser does not read as a storage word.
            flags.append("shelf_life_is_other_time")
            split = ft in type_table and type_row(type_table, ft) == (FRIDGE, FREEZER)
            if split and text_named == {FREEZER} and limits.get(ft) and hours <= limits[ft]:
                # "비닐포장 10일, 진공포장 45일, 냉동 24개월" in a type sold chilled or frozen
                # only: the registered 10 days are the chilled product's, with no word.
                flags.append("unlabelled_chilled_time")
                storage, options = FRIDGE, "+".join(sorted({FREEZER, FRIDGE}))
        if storage == FREEZER and "frozen_time_too_short" in flags and ft in type_table \
                and type_row(type_table, ft) == (FRIDGE, FREEZER) and limits.get(ft) and hours <= limits[ft]:
            # As for unlabelled_chilled_time below: in a type sold chilled or frozen only, a
            # registered time within the chilled limit is the chilled product's.
            flags.append("unlabelled_chilled_time")
            storage, options = FRIDGE, "+".join(sorted({FREEZER, FRIDGE} | text_named))
        return dict(storage=storage, options=options, source="stated", detail="text", flags=flags, times=times)
    if name_named:
        if len(name_named) >= 2:
            flags.append("name_both")
        storage = primary_of(name_named)
        options = "+".join(sorted(name_named))
        if storage is None:
            # "냉동/실온" in a name with no 냉장: nothing says which one the product is.
            flags.append("held_back")
            return dict(storage="", options=options, source="unfilled",
                        detail=f"held back: name {options}", flags=flags, times=times)
        margin = CHILLED_MARGIN if storage == FRIDGE else 1
        # A frozen name is doubted only under 30 days: some types' chilled limit is a year.
        doubted = contradicts(storage, hours, limits.get(ft), margin) \
            and not (storage == FREEZER and hours >= ROOM_MIN_HOURS) \
            and not (storage == ROOM and NAME_ROOM.search(name.replace(" ", "")))
        if len(name_named) == 1 and doubted:
            # "한우우족(냉장)" registered for 24 months, "우육등심(냉동)" for 15 days.
            flags += ["name_vs_time", "held_back"]
            return dict(storage="", options=options, source="unfilled",
                        detail=f"held back: name {storage}", flags=flags, times=times)
        return dict(storage=storage, options=options, source="stated", detail="name", flags=flags, times=times)

    limit = limits.get(ft)
    held = None
    candidates = []
    if ft in type_table:
        storage, past = type_row(type_table, ft)
        answer = type_answer(storage, past, hours, limit)
        dried = answer == FREEZER and storage == FRIDGE and is_dried_meat(name)
        if dried:
            flags.append("dried_meat_name")
            held = "type 냉동, dried meat name"
        elif answer:
            detail = "table" if answer == storage and (limit is None or hours <= limit * CHILLED_MARGIN) \
                else "table, past the chilled limit"
            return dict(storage=answer, options=answer, source="type", detail=detail, flags=flags, times=times)
        else:
            held = f"type {storage}"
    elif is_frozen_type(ft):
        candidates.append((FREEZER, "type", "type name"))
    fk = foodkeeper.match(name, ft) if foodkeeper else None
    if fk:
        candidates.append((fk[0], "foodkeeper", fk[1]))
    for storage, source, detail in candidates:
        if contradicts(storage, hours, limit):
            held = held or f"{source} {storage}"
            continue
        return dict(storage=storage, options=storage, source=source, detail=detail, flags=flags, times=times)
    if held:
        flags.append("held_back")
        return dict(storage="", options="", source="unfilled", detail=f"held back: {held}",
                    flags=flags, times=times)
    return dict(storage="", options="", source="unfilled", detail="", flags=flags, times=times)


def contradicts(storage, hours, chilled_limit, margin=1):
    """True when the registered time rules the storage out (see the module docstring)."""
    if storage == FRIDGE:
        return chilled_limit is not None and hours > chilled_limit * margin
    if storage == FREEZER:
        return chilled_limit is not None and hours <= chilled_limit
    return hours < ROOM_MIN_HOURS


def run(args):
    tagged = load_tagged_durations(args.server_repo)
    rows = list(read_registry(args.registry))
    single, _silent, limits = type_statistics(rows, tagged)
    type_table = load_type_table(args.type_table)
    foodkeeper = FoodKeeper.from_csv(Path(args.server_repo) / "tools" / "shelf-life" / "fresh_foods.csv")
    out_dir = Path(args.out_dir)
    out_dir.mkdir(parents=True, exist_ok=True)

    by_source = collections.Counter()
    by_detail = collections.Counter()
    by_storage = collections.defaultdict(collections.Counter)
    options = collections.Counter()
    flags = collections.Counter()
    unfilled_by_type = collections.Counter()
    filled_by_type = collections.defaultdict(collections.Counter)
    stated_vs_type = collections.defaultdict(collections.Counter)
    fk_by_fresh = collections.Counter()
    alt_times = collections.Counter()
    pools = collections.defaultdict(list)

    with gzip.open(out_dir / "assignments.csv.gz", "wt", encoding="utf-8", newline="") as f:
        w = csv.writer(f)
        w.writerow(["id", "item_name", "food_type", "shelf_life_hours", "storage", "options", "source",
                    "detail", "chilled_hours", "frozen_hours", "room_hours", "flags", "expiration_description"])
        for pid, name, ft, hours, desc in rows:
            a = assign(pid, name, ft, hours, desc, tagged, type_table, foodkeeper, limits)
            src = a["source"]
            by_source[src] += 1
            by_detail[(src, a["detail"] if src != "foodkeeper" else "name match")] += 1
            if a["storage"]:
                by_storage[src][a["storage"]] += 1
                filled_by_type[ft][src] += 1
            else:
                unfilled_by_type[ft] += 1
            if src == "stated":
                options[a["options"]] += 1
                if ft in type_table and a["detail"] == "text" \
                        and a["storage"] not in type_row(type_table, ft):
                    stated_vs_type[ft][a["storage"]] += 1
                    a["flags"].append("stated_vs_type")
            if src == "foodkeeper":
                fk_by_fresh[a["detail"]] += 1
            for fl in a["flags"]:
                flags[fl] += 1
            t = a["times"]
            ch = round(min(t[FRIDGE])) if FRIDGE in t else ""
            fr = round(min(t[FREEZER])) if FREEZER in t else ""
            rm = round(min(t[ROOM])) if ROOM in t else ""
            alt_times[tuple(k for k, v in ((FRIDGE, ch), (FREEZER, fr), (ROOM, rm)) if v != "")] += 1
            line = [pid, name, ft, hours, a["storage"], a["options"], src, a["detail"], ch, fr, rm,
                    "|".join(a["flags"]), (desc or "").replace("\n", " ")[:300]]
            w.writerow(line)
            key = src + ":" + (a["detail"] if src in ("stated", "type") else "")
            if src == "unfilled":
                key = "unfilled:held" if a["detail"] else "unfilled"
            pools[key].append(line)
            for fl in a["flags"]:
                pools["flag:" + fl].append(line)

    rnd = random.Random(20261214)
    with open(out_dir / "sample.csv", "w", encoding="utf-8", newline="") as f:
        w = csv.writer(f)
        w.writerow(["group", "id", "item_name", "food_type", "shelf_life_days", "storage", "options", "source",
                    "detail", "flags", "expiration_description"])
        for key in sorted(pools):
            pool = pools[key]
            for line in rnd.sample(pool, min(args.sample, len(pool))):
                w.writerow([key, line[0], line[1], line[2], round(line[3] / 24, 1), line[4], line[5], line[6],
                            line[7], line[11], line[12][:160]])

    total = sum(by_source.values())
    summary = {
        "products": total,
        "by_source": dict(by_source),
        "by_detail": {f"{k[0]}:{k[1]}": v for k, v in by_detail.most_common()},
        "storage_by_source": {k: dict(v) for k, v in by_storage.items()},
        "stated_options": dict(options.most_common()),
        "flags": dict(flags.most_common()),
        "times_named": {"+".join(k) or "(none)": v for k, v in alt_times.most_common()},
        "foodkeeper_by_fresh_food": dict(fk_by_fresh.most_common()),
        "unfilled_top_types": unfilled_by_type.most_common(25),
        "stated_vs_type": {ft: dict(c) for ft, c in sorted(stated_vs_type.items(), key=lambda x: -sum(x[1].values()))},
        "type_table_types": len(type_table),
        "types_with_chilled_limit": len(limits),
    }
    with open(out_dir / "summary.json", "w", encoding="utf-8") as f:
        json.dump(summary, f, ensure_ascii=False, indent=1)
    print(json.dumps({k: summary[k] for k in ("products", "by_source", "storage_by_source", "flags")},
                     ensure_ascii=False, indent=1))


def main():
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    sub = ap.add_subparsers(dest="cmd", required=True)
    d = sub.add_parser("derive", help="list food types with their stated storages (input to the hand check)")
    d.add_argument("--registry", required=True)
    d.add_argument("--server-repo", required=True)
    d.add_argument("--out", required=True)
    r = sub.add_parser("run", help="assign a storage to every product and write the report files")
    r.add_argument("--registry", required=True)
    r.add_argument("--server-repo", required=True)
    r.add_argument("--type-table", required=True)
    r.add_argument("--out-dir", required=True)
    r.add_argument("--sample", type=int, default=6, help="sample rows per group")
    args = ap.parse_args()
    derive(args) if args.cmd == "derive" else run(args)


if __name__ == "__main__":
    main()
