"""Build the second corrections list and the freezer-time asset (product lead's rule of 15 Dec 2026,
company notes/product-lead-soksok-frozen-rule-2026-12-15.md).

Reads the dictionary as it is after chilled-2026-12-corrections.csv, the registry export and the server's own
Python copy of the receipt rule (SokSokServer tools/shelf-life/fix_app_dictionary.py), and writes:

  tools/dictionary/frozen-rule-2026-12-corrections.csv   name,categoryId,old_hours,new_hours
    - every name the registry also has gets the receipt rule's value (ShelfLifeMatcher.pick, not frozen),
      not only the names beyond the chilled limit: 순대 720 -> 144. Only ever shorter, never below a day.
    - Snacks (category 16) rows the chilled list had shortened (--snacks-from names the list they are read
      from: chilled-2026-12-snacks.csv, the rows taken out of the chilled list) get the receipt rule's
      value where that is longer, and never more than they had before the chilled list: 홍삼양갱 60 days
      -> 360. Which names that is, is the server's call alone (fix_app_dictionary.pick, pick_snack): since
      review round 2 of SokSokServer #149 only names mostly registered as 캔디류 or 추잉껌. Nothing here
      goes by the app's category or by a food type: category 16 also holds 떡, bakery and dried fish, and
      과자 holds macarons, and going by either gave fresh food a frozen product's date (콩떡 1 day -> 180,
      모찌 1 -> 362, 황치즈마카롱 30 -> 150: food-safety findings of that review). Every other row of the
      chilled list's Snacks rows stays in that list at its value. No other Snacks row is touched.
    - held back: a row of a shelf-stable category (HOLD_CATEGORIES) that the rule would make ten times
      shorter or more (HOLD_RATIO) keeps the value the live app has, because there the rule's answer is
      often a mistake (스파게티 면 180 days -> 10, 돈까스양념 360 -> 7; reviewer's finding on PR #20) and a
      date that short gets a good food deleted for users with auto-delete on. HELD_NAMES adds names of
      other categories the product lead's date check called wrong (구운 노가리); hand-checked names in
      CONFIRMED are let through. The worst of these the server's rule now answers itself: its lone-value
      guard (product lead, 15 Dec 2026; fix_app_dictionary.lone_values, fed here with
      rule.long_keeping_types) sets one odd product aside in food types that keep for months, so
      고추가루 (2 days by the rule before) gets 360, 피자소스 180, 구운 노가리 360 and 보성녹차 keeps 720;
      they are corrections or untouched rows now, no longer held. What is still held is where the guard
      does not apply (two products only, a deli or catch-all food type, a short value that says 냉장). Prepared foods of other categories are
      not held: 김치전 360 days -> 5 is the chilled food's date, and the date check expects it. The held
      rows are listed in frozen-rule-2026-12-held.csv for the product lead; each waits for a hand check
      or for the server rule to be fixed.
  app/src/main/assets/frozen_hours.tsv         name without spaces <TAB> freezer hours <TAB> 1 when preset
    - the registry's frozen value of a dictionary name (the server's ShelfLifeMatcher.frozenValue: the lower
      quartile of the products labelled frozen, else of those beyond the chilled limit whose text names no
      storage), where it is longer than the name's corrected dictionary value. The third column marks the
      names the server would preset to 냉동: the name ends as usually_frozen.tsv lists, does not say 냉장,
      and the value is from products labelled frozen or is three months or more (arrives_frozen). For those
      the value is also kept where it equals the dictionary's (the name is only registered frozen).

Names that say 냉동, names the registry lacks, food-type names the receipt lookup refuses as unusual and
lines that do not parse are left alone. Nothing here writes to initial.csv: apply_corrections.py does.

  python3 tools/dictionary/build_frozen_rule.py --registry registry.csv.gz --server ~/Projects/SokSokServer \\
      --snacks-from chilled-2026-12-snacks.csv
"""
import argparse
import collections
import csv
import gzip
import re
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
ASSETS = HERE.parent.parent / "app" / "src" / "main" / "assets"
SNACKS = "16"
MIN_HOURS = 24
# Beverages, Canned, Sauces, Health, Instant, Noodle, Ingredients: mostly kept at room temperature
HOLD_CATEGORIES = {"2", "4", "5", "8", "9", "12", "13"}
HOLD_RATIO = 10
HELD_NAMES = {"구운노가리"}
# Hand check of 15 Dec 2026: fresh noodles, sold chilled, a few days
CONFIRMED = {"생우동", "생메밀면", "본고장생우동", "해밀생칼국수"}


def usual_limits(rule, products):
    """FoodTypeRanges.isAboveUsual: the 90th percentile of each food type."""
    by_type = collections.defaultdict(list)
    for p in products:
        if p.food_type and p.hours > 0:
            by_type[p.food_type].append(p.hours)
    return {t: rule.percentile_cont(h, 0.9) for t, h in by_type.items()}


def read_registry(rule, path, keys):
    """Accepts the 5-column export or a full export with a header row (as date-check.py does)."""
    everything, wanted = [], collections.defaultdict(list)
    opener = gzip.open if str(path).endswith(".gz") else open
    with opener(path, "rt", encoding="utf-8", newline="") as f:
        rows = csv.reader(f)
        first = next(rows)
        cols = None
        if first and first[0] == "id":
            cols = [first.index(c) for c in ("id", "item_name", "food_type", "shelf_life_hours", "expiration_description")]
            source = rows
        else:
            source = [first] + list(rows)
        for r in source:
            if cols:
                if len(r) <= max(cols):
                    continue
                r = [r[c] for c in cols]
            if len(r) != 5 or not r[3]:
                continue
            p = rule.Product(int(r[0]), re.sub(r"\s+", "", r[1]), r[2] or None, int(r[3]), r[4] or None)
            everything.append(p)
            if p.key in keys:
                wanted[p.key].append(p)
    for products in wanted.values():
        products.sort(key=lambda p: p.id)
    return everything, wanted


def build(rule, lines, wanted, limits, usual, snack_undo, endings, long_keeping=frozenset()):
    """Returns (corrections [(name, category, old, new)], freezer {key: (hours, preset)}, held rows, counts).
    long_keeping: the food types that keep for months (rule.long_keeping_types), for the receipt rule's
    lone-value guard: one odd product does not decide such a name (고추가루 "2일" among 83 of 180 days and more)."""
    type_names = {re.sub(r"[\s.]", "", t) for t in usual}
    corrections, held, final, names, counts = [], [], {}, {}, collections.Counter()
    for line in lines:
        parsed = rule.parse_line(line)
        if parsed is None:
            continue
        name, hours, category = parsed
        name = name.lstrip("\ufeff")
        key = name.strip().replace(" ", "")
        products = wanted.get(key)
        undo = snack_undo.get((name, category, str(hours))) if category.strip() == SNACKS else None
        new = hours
        if not products or "냉동" in name:
            pass
        elif category.strip() == SNACKS:
            if undo is not None:
                # never above the receipt answer, never above the value before the chilled list
                target = min(int(undo), rule.pick(products, limits, long_keeping).hours)
                if target > hours:
                    new = target
                    counts["snacks put back to the receipt rule's value"] += 1
                else:
                    counts["Snacks rows kept at the chilled list's value"] += 1
        else:
            chosen = rule.pick(products, limits, long_keeping)
            unusual = re.sub(r"[\s.]", "", name) in type_names and chosen.food_type in usual \
                and chosen.hours > usual[chosen.food_type]
            if unusual:
                counts["left: food-type name the receipt lookup refuses"] += 1
            elif chosen.hours < MIN_HOURS <= hours:
                counts["left: rule value below one day"] += 1
            elif chosen.hours > hours:
                counts["left: rule value longer"] += 1
            elif chosen.hours < hours:
                if (category.strip() in HOLD_CATEGORIES or key in HELD_NAMES) and chosen.hours * HOLD_RATIO <= hours \
                        and key not in CONFIRMED:
                    held.append((name, category, hours, chosen.hours))
                    counts["held: shelf-stable, ten times shorter or more"] += 1
                else:
                    new = chosen.hours
                    counts["shortened to the receipt rule's value"] += 1
        if new != hours:
            corrections.append((name, category, hours, new))
        if key not in final or new < final[key]:
            final[key] = new
            names[key] = name
    freezer = {}
    for key, hours in final.items():
        products = wanted.get(key)
        if not products or "냉동" in key:
            continue
        kind = rule.usually_frozen(names[key], endings) and "냉장" not in key
        frozen = rule.frozen_value(products, limits, any_food_type=kind)
        if frozen is None:
            continue
        preset = kind and rule.arrives_frozen(frozen)
        if frozen.hours > hours or (frozen.hours == hours and preset):
            freezer[key] = (frozen.hours, preset)
    return corrections, freezer, held, counts


def main():
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--registry", required=True)
    ap.add_argument("--server", required=True,
                    help="SokSokServer checkout with the frozen rule (its tools/shelf-life is imported)")
    ap.add_argument("--dictionary", default=str(ASSETS / "initial.csv"))
    ap.add_argument("--snacks-from", help="corrections list whose Snacks rows are put back")
    ap.add_argument("--out", default=str(HERE / "frozen-rule-2026-12-corrections.csv"))
    ap.add_argument("--freezer-out", default=str(ASSETS / "frozen_hours.tsv"))
    args = ap.parse_args()
    sys.path.insert(0, str(Path(args.server).expanduser() / "tools" / "shelf-life"))
    import fix_app_dictionary as rule

    text = Path(args.dictionary).read_bytes().decode("utf-8-sig")
    lines = text.replace("\r\n", "\n").split("\n")
    keys = {p[0].strip().replace(" ", "") for p in map(rule.parse_line, lines) if p}
    everything, wanted = read_registry(rule, args.registry, keys)
    limits, usual = rule.chilled_limits(everything), usual_limits(rule, everything)

    snack_undo = {}
    if args.snacks_from:
        with open(HERE / args.snacks_from, encoding="utf-8", newline="") as f:
            rows = csv.reader(f)
            next(rows)
            for name, category, old, new in rows:
                if category.strip() == SNACKS:
                    snack_undo[(name, category, new)] = old
    endings = rule.load_usually_frozen(str(ASSETS / "usually_frozen.tsv"))
    corrections, freezer, held, counts = build(rule, lines, wanted, limits, usual, snack_undo, endings,
                                               rule.long_keeping_types(everything))

    with open(args.out, "w", encoding="utf-8", newline="") as f:
        w = csv.writer(f, lineterminator="\n")
        w.writerow(["name", "categoryId", "old_hours", "new_hours"])
        w.writerows(corrections)
    with open(args.freezer_out, "w", encoding="utf-8", newline="") as f:
        for key in sorted(freezer):
            hours, preset = freezer[key]
            f.write(f"{key}\t{hours}\t1\n" if preset else f"{key}\t{hours}\n")
    with open(Path(args.out).with_name(Path(args.out).name.replace("-corrections.csv", "-held.csv")),
              "w", encoding="utf-8", newline="") as f:
        w = csv.writer(f, lineterminator="\n")
        w.writerow(["name", "categoryId", "hours_kept", "rule_hours"])
        w.writerows(held)
    print(f"dictionary names: {len(keys)}, in the registry: {len(wanted)}")
    print(f"corrections: {len(corrections)}, freezer times: {len(freezer)}")
    for what, n in sorted(counts.items()):
        print(f"  {what}: {n}")
    preset = sum(1 for _, p in freezer.values() if p)
    print(f"  names preset to the freezer (frozen ending and a freezer time): {preset}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
