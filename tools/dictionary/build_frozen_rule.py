"""Build the second corrections list and the freezer-time asset (product lead's rule of 15 Dec 2026,
company notes/product-lead-soksok-frozen-rule-2026-12-15.md).

Reads the dictionary as it is after chilled-2026-12-corrections.csv, the registry export and the server's own
Python copy of the receipt rule (SokSokServer tools/shelf-life/fix_app_dictionary.py), and writes:

  tools/dictionary/frozen-rule-2026-12-corrections.csv   name,categoryId,old_hours,new_hours
    - every name the registry also has gets the receipt rule's value (ShelfLifeMatcher.pick, not frozen),
      not only the names beyond the chilled limit: 순대 720 -> 144. Only ever shorter, never below a day.
    - Snacks (category 16) rows the chilled list had shortened go back to their old value (--snacks-from
      names the list they are read from; they are then removed from that list by hand).
  app/src/main/assets/frozen_hours.tsv                    name without spaces <TAB> freezer hours
    - the registry's frozen value of a dictionary name (the frozen branch of ShelfLifeMatcher.pick: the lower
      quartile of the products labelled frozen, else of those beyond the chilled limit), where it is longer
      than the name's corrected dictionary value; for a name that ends as frozen_name_endings.tsv lists, also
      where it equals it (the name is only registered frozen).

Names that say 냉동, names the registry lacks, food-type names the receipt lookup refuses as unusual and
lines that do not parse are left alone. Nothing here writes to initial.csv: apply_corrections.py does.

  python3 tools/dictionary/build_frozen_rule.py --registry registry.csv.gz --server ~/Projects/SokSokServer \\
      --snacks-from chilled-2026-12-corrections.csv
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


def read_endings(path):
    """[(ending, [exceptions])] from frozen_name_endings.tsv."""
    endings = []
    for line in Path(path).read_text(encoding="utf-8").splitlines():
        if line.strip() and not line.startswith("#"):
            parts = line.split("\t")
            exceptions = [x for x in (parts[1].split(",") if len(parts) > 1 else []) if x]
            endings.append((parts[0].strip(), exceptions))
    return endings


def usually_frozen(name, endings):
    """The app's FrozenFoodTimes.isUsuallyFrozen: the name ends as a kind nearly always sold frozen."""
    key = re.sub(r"\s+", "", name)
    if "냉장" in key:
        return False
    return any(key.endswith(e) and not any(key.endswith(x) for x in ex) for e, ex in endings)


def frozen_hours(rule, registered, limits):
    """The frozen branch of ShelfLifeMatcher.pick, without its fall-back to every product: None when no
    product of the name is labelled frozen or beyond the chilled limit."""
    products = rule.same_food_as(registered, registered[0].food_type or "")
    frozen = [p for p in products if rule.storage_of(p.food_type, p.text) == "냉동"]
    long_lived = [p for p in products if not rule.can_be_chilled(p, limits)]
    chosen = frozen or long_lived
    return rule.lower_quartile(chosen).hours if chosen else None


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


def build(rule, lines, wanted, limits, usual, snack_undo, endings):
    """Returns (corrections [(name, category, old, new)], freezer {key: hours}, counts)."""
    type_names = {re.sub(r"[\s.]", "", t) for t in usual}
    corrections, final, counts = [], {}, collections.Counter()
    for line in lines:
        parsed = rule.parse_line(line)
        if parsed is None:
            continue
        name, hours, category = parsed
        name = name.lstrip("﻿")
        key = name.strip().replace(" ", "")
        new = hours
        undo = snack_undo.get((name, category, str(hours)))
        products = wanted.get(key)
        if category.strip() == SNACKS:
            if undo is not None:
                new = int(undo)
                counts["snacks put back"] += 1
        elif products and "냉동" not in name:
            chosen = rule.pick(products, limits)
            unusual = re.sub(r"[\s.]", "", name) in type_names and chosen.food_type in usual \
                and chosen.hours > usual[chosen.food_type]
            if unusual:
                counts["left: food-type name the receipt lookup refuses"] += 1
            elif chosen.hours < MIN_HOURS <= hours:
                counts["left: rule value below one day"] += 1
            elif chosen.hours > hours:
                counts["left: rule value longer"] += 1
            elif chosen.hours < hours:
                new = chosen.hours
                counts["shortened to the receipt rule's value"] += 1
        if new != hours:
            corrections.append((name, category, hours, new))
        if key not in final or new < final[key]:
            final[key] = new
    freezer = {}
    for key, hours in final.items():
        products = wanted.get(key)
        if not products or "냉동" in key:
            continue
        value = frozen_hours(rule, products, limits)
        if value is None:
            continue
        if value > hours or (value == hours and usually_frozen(key, endings)):
            freezer[key] = value
    return corrections, freezer, counts


def main():
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--registry", required=True)
    ap.add_argument("--server", required=True, help="SokSokServer checkout (its tools/shelf-life is imported)")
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
    endings = read_endings(ASSETS / "frozen_name_endings.tsv")
    corrections, freezer, counts = build(rule, lines, wanted, limits, usual, snack_undo, endings)

    with open(args.out, "w", encoding="utf-8", newline="") as f:
        w = csv.writer(f, lineterminator="\n")
        w.writerow(["name", "categoryId", "old_hours", "new_hours"])
        w.writerows(corrections)
    with open(args.freezer_out, "w", encoding="utf-8", newline="") as f:
        for key in sorted(freezer):
            f.write(f"{key}\t{freezer[key]}\n")
    print(f"dictionary names: {len(keys)}, in the registry: {len(wanted)}")
    print(f"corrections: {len(corrections)}, freezer times: {len(freezer)}")
    for what, n in sorted(counts.items()):
        print(f"  {what}: {n}")
    preset = sum(1 for k in freezer if usually_frozen(k, endings))
    print(f"  names preset to the freezer (frozen ending and a freezer time): {preset}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
