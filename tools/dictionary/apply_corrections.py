"""Apply (or undo) the tracked corrections to the app's offline food dictionary.

app/src/main/assets/initial.csv (name,hours,categoryId; UTF-8 with BOM, CRLF) is git-ignored, so a change
to it cannot travel in a commit. The corrections do: each line of a corrections file is
name,categoryId,old_hours,new_hours, and a dictionary row changes only when its name, category and hours
are exactly the old ones. Running it twice changes nothing more; every other byte of the file stays as it was.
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
    for (name, category, old), new in read_corrections(shipped).items():
        assert 24 <= int(new) < int(old), f"{name}: a correction only shortens, and never below a day"
        assert "냉동" not in name, f"{name}: names that say 냉동 stay as they are"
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

    wanted = read_corrections(sorted(HERE.glob("*-corrections.csv")))
    raw = Path(args.dictionary).read_bytes()
    text, changed, done = apply(raw.decode("utf-8"), wanted)
    if args.check:
        print(f"corrections: {len(wanted)}, applied: {done}, not applied yet: {changed}")
        return 1 if changed else 0
    if changed:
        Path(args.dictionary).write_bytes(text.encode("utf-8"))
    print(f"corrections: {len(wanted)}, rows changed now: {changed}, already done: {done}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
