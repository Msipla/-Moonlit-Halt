"""Check material conservation, assembly, motion and recorded frames."""
from pathlib import Path
import csv
import math
import re
import runpy

ROOT = Path(__file__).resolve().parent
films = runpy.run_path(str(ROOT.parent / "torch/check.py"))["films"]


def count(r, item):
    return sum(int(n) for k in ("bag", "barrel", "wheel", "press")
               for n in re.findall(r"\." + item + r"=(\d+)\|", r[k]))


def check():
    with (ROOT / "states.csv").open(encoding="utf-8", newline="") as stream:
        rows = list(csv.DictReader(stream))
    assert [int(r["world"]) for r in rows] == list(range(1997, 3454))
    for r in rows:
        t = int(r["world"])
        made = sum(t >= tick for tick in (2535, 2663, 3271, 3399))
        assert count(r, "torch") == 6 + 4 * made
        assert count(r, "coal") == count(r, "stick") == 5 - made
        assert count(r, "link_rule") == count(r, "quartz") == 1
        assert r["mode"] == "survival" and float(r["health"]) == 20
        assert ("quartz" in r["bag"]) == (t >= 2082)
        assert r["launch"] == ("iron_block" if t < 2157 else "air")
        assert int(r["hull"]) == (-1 if t < 2158 else 10)
        if t != 2157:  # Old location gone, ship lookup still empty at this sample.
            assert r["pattern"] == "minecraft:torch" and r["call"] == "true"
            assert r["wheelFace"] == ("east" if t >= 2458 else "north")
        assert int(r["minimum"]) == (6 if t >= 2294 else 0)
        if t >= 2458:
            assert r["clips"] == "6" and r["filter"] == "true"
        if t >= 2217:
            assert r["aboard"] == "true"
            assert r["locked"] == r["docked"] == ("false" if 2925 <= t < 3044 else "true")
            assert abs(float(r["localX"]) + .13) < .002
            assert abs(float(r["localZ"]) + 2.15) < .002
            assert abs(float(r["localY"]) - 1) < .03
        assert (r["parked"] == "true") == (2848 <= t < 3116)
        if 2704 <= t < 3189 or t >= 3440:
            assert r["barrel"] == "0.torch=8|" and r["press"] == "-" and r["target"] == "-1"
            assert int(r["stroke"]) == 0
        assert ("1.torch=14|" in r["bag"]) == (t >= 3189)
    assert 4.86 < float(rows[0]["z"]) - float(rows[-1]["z"]) < 4.87
    lines = (ROOT / "inputs.txt").read_text(encoding="utf-8").splitlines()
    assert [s.split(" ", 1)[1] for s in lines if re.match(r"^\d+ \d+ ", s)] == (
        ROOT / "actions.txt").read_text(encoding="utf-8").splitlines()
    assert [s.split()[2] for s in lines if " control " in s] == ["37", "33", "33", "0"]
    assert all(any("press " + button in s for s in lines)
               for button in ("检查与装配", "确认装配", "检查与整备", "确认整备"))
    assert sum("pick class_2339{x=-28665857" in s for s in lines) == 6
    disk = (ROOT / "disk.txt").read_text(encoding="utf-8")
    assert all(tag in disk for tag in ("Clips: 6b", "Filtered: 1b", 'Recipe: "minecraft:torch"',
               "Call: 1b", "Minimum: 6", "Parked: 0b", "Selection: -1"))
    for item, expected in (("coal", [1]), ("stick", [1]), ("quartz", [1]), ("torch", [8,14]), ("link_rule", [1])):
        assert [int(v) for v in re.findall(r'id: "[^:]+:' + item + r'", Count: (\d+)b', disk)] == expected
    server = sorted(int(r["tickNs"]) / 1e6 for r in rows)
    print(len(rows), "ticks, >250ms", sum(t > 250 for t in server),
          "median/p95/p99/max", [round(server[math.ceil(len(server)*q)-1], 3) for q in (.5,.95,.99,1)])
    films("frames.csv", 4178, [("prepare", 0, 1375), ("replenish", 1376, 2391), ("drive", 2392, 4177)], ROOT)


if __name__ == "__main__":
    check()
