"""Apply (or undo) the tracked corrections to the app's offline food dictionary.

app/src/main/assets/initial.csv (name,hours,categoryId; UTF-8 with BOM, CRLF) is git-ignored, so a change
to it cannot travel in a commit. The corrections do: each line of a corrections file is
name,categoryId,old_hours,new_hours, and a dictionary row changes only when its name, category and hours
are exactly the old ones. Running it twice changes nothing more; every other byte of the file stays as it was.
The lists are applied one after another in file-name order, so a later list starts from the values the earlier
ones leave (chilled-2026-12: 순대 stays 720; frozen-rule-2026-12: 순대 720 -> 144).
The old values stay in the corrections file, so any row can be put back by hand.

  python3 tools/dictionary/apply_corrections.py            # apply every corrections file here
  python3 tools/dictionary/apply_corrections.py --check    # exit 1 if a correction is not applied yet
  python3 tools/dictionary/apply_corrections.py --self-test
"""
import argparse
import csv
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
DICTIONARY = HERE.parent.parent / "app" / "src" / "main" / "assets" / "initial.csv"


def read_corrections(paths):
    """{(name, category, old_hours): new_hours}; name and category exactly as the dictionary writes them."""
    wanted = {}
    for path in paths:
        with open(path, encoding="utf-8", newline="") as f:
            rows = csv.reader(f)
            next(rows)  # header
            for name, category, old, new in rows:
                wanted[(name, category, old)] = new
    return wanted


def apply_all(text, paths):
    """Applies each list in turn. Returns (new text, corrections, rows changed, rows already at the target)."""
    total = changed = done = 0
    for path in paths:
        wanted = read_corrections([path])
        text, c, d = apply(text, wanted)
        total, changed, done = total + len(wanted), changed + c, done + d
    return text, total, changed, done


def apply(text, wanted):
    """Returns (new text, rows changed, rows already at the target value). Line endings are kept."""
    eol = "\r\n" if "\r\n" in text else "\n"
    lines = text.split(eol)
    changed = done = 0
    targets = {(name, category, new) for (name, category, _), new in wanted.items()}
    for i, line in enumerate(lines):
        parts = line.split(",")
        if len(parts) != 3:
            continue
        name = parts[0].lstrip("\ufeff")  # the first line carries the BOM
        new = wanted.get((name, parts[2], parts[1]))
        if new is not None:
            lines[i] = f"{parts[0]},{new},{parts[2]}"
            changed += 1
        elif (name, parts[2], parts[1]) in targets:
            done += 1
    return eol.join(lines), changed, done


def self_test():
    wanted = {("고기순대", "14", "4320"): "960", ("족발", "11", "10080"): "192", ("족발", "11", "8640"): "192"}
    before = "\ufeff고기순대,4320,14\r\n족발,10080,11\r\n족발,10080,12\r\n고기순대,100,14\r\n족발,8640,11\r\n만두,6480,13\r\n"
    after, changed, done = apply(before, wanted)
    assert after == "\ufeff고기순대,960,14\r\n족발,192,11\r\n족발,10080,12\r\n고기순대,100,14\r\n족발,192,11\r\n만두,6480,13\r\n", after
    assert (changed, done) == (3, 0)
    assert apply(after, wanted) == (after, 0, 3), "a second run changes nothing"
    shipped = sorted(HERE.glob("*-corrections.csv"))
    assert shipped, "no corrections file"
    olds = set()
    for path in shipped:
        for (name, category, old), new in read_corrections([path]).items():
            # Snacks (category 16) are not chilled foods: the rows the chilled list shortened were put back
            # by the frozen-rule list (product lead, 15 Dec 2026). Every other correction only shortens.
            if category.strip() == "16":
                assert path.name != "chilled-2026-12-corrections.csv", f"{name}: Snacks are not in the chilled list"
                assert int(new) > int(old), f"{name}: a Snacks row only goes back to its longer value"
            else:
                assert 24 <= int(new) < int(old), f"{name}: a correction only shortens, and never below a day"
            assert "냉동" not in name, f"{name}: names that say 냉동 stay as they are"
            assert (name, category, new) not in olds, f"{name}: a list must not undo an earlier one"
            olds.add((name, category, old))
    chained = "\ufeff순대,720,14\r\n초코파이,360,16\r\n"
    once = apply_all(chained, shipped)
    assert once[0] == "\ufeff순대,144,14\r\n초코파이,4320,16\r\n", once[0]
    assert apply_all(once[0], shipped)[2] == 0, "a second run changes nothing"
    print("all checks passed")


def main():
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--dictionary", default=str(DICTIONARY))
    ap.add_argument("--check", action="store_true")
    ap.add_argument("--self-test", action="store_true")
    args = ap.parse_args()
    if args.self_test:
        self_test()
        return 0

    raw = Path(args.dictionary).read_bytes()
    text, total, changed, done = apply_all(raw.decode("utf-8"), sorted(HERE.glob("*-corrections.csv")))
    if args.check:
        print(f"corrections: {total}, applied: {done}, not applied yet: {changed}")
        return 1 if changed else 0
    if changed:
        Path(args.dictionary).write_bytes(text.encode("utf-8"))
    print(f"corrections: {total}, rows changed now: {changed}, already done: {done}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
