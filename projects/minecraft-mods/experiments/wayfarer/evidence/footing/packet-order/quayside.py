"""Replay the survival voyage and the walk from the moored save."""
import gzip
import json
import math
import sys
from itertools import groupby
from pathlib import Path
from check import ROOT, require


def events(path):
    with gzip.open(path, "rt") as f:
        return [line.split()[2:] for line in f if line.strip()]


def data(rows, kind):
    return [e[1:] for e in rows if e[0] == kind]


def sequence(samples, column):
    return [key for key, _ in groupby(r[column] for r in samples)]


def stats(entries):
    for kind in ("start", "frame"):
        stamps = [int(r[1]) for r in data(entries, kind)]
        intervals = sorted((b - a) / 1e6 for a, b in zip(stamps, stamps[1:]))
        require(intervals and min(intervals) > 0, "invalid clock")
        print(kind, len(intervals), "p50/p95/p99/max ms",
              *(round(intervals[math.ceil(len(intervals) * p) - 1], 3) for p in (.5, .95, .99, 1)),
              ">250 ms", sum(v > 250 for v in intervals))


def voyage(path, reference=False):
    entries = events(path)
    s = data(entries, "sea")
    stats(entries)
    require(s and all(int(b[0]) == int(a[0]) + 1 for a, b in zip(s, s[1:])), "missing game tick")
    xz = [(float(r[2]), float(r[4])) for r in s]
    error = math.dist(xz[0], xz[-1])
    distance = sum(math.dist(a, b) for a, b in zip(xz, xz[1:]))
    print("voyage", len(s), "blocks", round(distance, 4), "home", xz[0], xz[-1],
          "error", round(error, 6), "bridge", s[-1][13], "failures", data(entries, "FAIL"))
    require(data(entries, "done") and len(data(entries, "RMB")) == 6, "different actions")
    require(sequence(s, 11) == ["false", "true", "false", "true", "false"], "autopilot")
    require(sequence(s, 12) == ["true", "false", "true", "false", "true"], "static phases")
    require(all(r[9] == "true" and float(r[10]) == 20 for r in s), "lost passenger")
    require(sequence(s, 15) == ["1"] and sequence(s, 16) == ["1", "2", "1"]
            and sequence(s, 17) == ["1", "0", "1"], "supper transfer")
    require(all(int(r[16]) + int(r[17]) == 2 for r in s), "salmon count")
    require(all(r[11] == "true" for r in s if r[16] == "2"), "tray interaction while parked")
    require(math.dist(xz[0], (.47759, -31.087219)) < .00001 and min(z for x, z in xz) < -119
            and distance > 175, "different course")
    require(s[-1][14] == "false" and float(s[-1][5]) < .001, "bridge or ship still moving")
    if reference:
        require(s[-1][13] == "1" and .68 < error < .681
                and data(entries, "FAIL") == [["bridge", "relocked"]], "different original")
    elif path.parent.name == "approach1":
        require(s[-1][13] == "1" and .0249 < error < .025
                and data(entries, "FAIL") == [["bridge", "relocked"]], "different first approach")
    else:
        require(not data(entries, "FAIL") and s[-1][13] == "2", "no second span")
        require(error < .12, "outside docking tolerance")
        if path.parent.name == "approach2":
            require(error < .01 and not any(int(r[13]) > 2 for r in s), "wrong berth")
            require(any("第 3 格未伸出" in " ".join(row) for row in data(entries, "notice")),
                    "missing limit notice")
        require(["bridge", "relocked"] in data(entries, "OK"), "lock not checked")


if __name__ == "__main__":
    for arg in sys.argv[1:]:
        if arg.endswith(".gz"):
            voyage(Path(arg), True)
        else:
            folder = ROOT / "whitecap" / arg
            voyage(folder / "journal.txt.gz")
            saved = json.loads((folder / "after.json").read_text())
            require(saved["hp"] == 20 and saved["ground"] and saved["ship"] == 3, "saved passenger")
            require(saved["food"] == {"minecraft:glow_berries": 1, "minecraft:cooked_salmon": 1},
                    "saved cargo")
