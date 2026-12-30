"""Verify observed window and reading sequences in the rain study."""
import csv
import re
import sys
from pathlib import Path

from check_tidehouse import decode, require

root = Path(__file__).resolve().parents[1] / "evidence/rainstudy"
lines = (root / "study.txt").read_text(encoding="utf8").splitlines()
windows = [line for line in lines if " day=" in line]
expected = {"bright": 0, "dusk": 1, "morning": 0, "rain": 1, "clear": 0, "after clearance": 1}
require([line.split(" day=")[0] for line in windows] == list(expected), "window sequence")
for line in windows:
    label, day, wet = re.match(r"(.+) day=(\d+) raining=(true|false)", line).groups()
    active = int(day) % 24000 >= 12000 or wet == "true"
    require(active == expected[label], label)
    require(re.findall(r"reverse=(\w+)", line) == ["false", "true", "true"] + ["false"] * 3, label)
    require(re.findall(r"stage=(\d+)", line) == [str(int(active))] * 6, label)
    require(f"OK {label} blinds, tables, light, output" in lines, label)
require("OK held after sunset" in lines, "occupied space")
for label, opened in (("before", False), ("reading", True), ("returned", False)):
    values = (f"lectern={str(opened).lower()} folded={str(not opened).lower()} "
              f"lamp={2 * opened} output={15 * opened} inventory={int(not opened)}")
    require(any(s.startswith(label + " game=") and s.endswith(values) for s in lines), label)
print("Window and lectern sequences verified")
for line in lines:
    if line.startswith("FAIL"):
        print("Probe reported:", line)
        saved = (root / "reopen.txt").read_text(encoding="utf8")
        require(line == "FAIL empty locker" and
                "post-save -4 68 6 wayfarer:parlor Items= []" in saved, line)
        print("Post-save record shows empty locker. Desk-hand sync not assessed here.")
if "--decode" in sys.argv:
    with (root / "frames.csv").open(encoding="utf8") as f:
        rows = list(csv.DictReader(f))
    for clip in ("tide", "lectern"):
        decode(root, clip, [float(r["elapsed_ms"]) for r in rows if r["clip"] == clip])
