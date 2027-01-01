"""Compare the blocked barrel on B and on the four-window crossing.11 test build."""
import csv
from itertools import groupby
from pathlib import Path
import re
import runpy

ROOT = Path(__file__).resolve().parent
BASE = ROOT.parent / "knot"
films = runpy.run_path(str(ROOT.parent / "torch/check.py"))["films"]


def read(path):
    with path.open(encoding="utf-8",newline="") as f:
        return list(csv.DictReader(f))


def track(rows):
    keys = "wheel box bag front target remaining waiting stopping lit".split()
    return [(int(next(g)["world"]),k) for k,g in groupby(rows,key=lambda r:tuple(r[key] for key in keys))]


def check():
    control = read(BASE/"cancel.csv")
    rows = read(ROOT/"cancel.csv")
    assert (BASE/"cancel-actions.txt").read_bytes() == (ROOT/"cancel-actions.txt").read_bytes()
    log = (ROOT/"cancel-inputs.txt").read_text(encoding="utf-8").splitlines()
    assert [s.split(" ",1)[1] for s in log if re.match(r"^\d+ \d+ ",s)] == (
        ROOT/"cancel-actions.txt").read_text(encoding="utf-8").splitlines()
    assert sum("take 1 cobblestone" in s for s in log) == 2
    assert sum(" RAY " in s and " SUCCESS" in s for s in log) == 2
    ticks = [int(r["world"]) for r in rows]
    assert ticks == list(range(ticks[0],ticks[-1]+1))
    for r in rows:
        assert r["mode"] == "survival" and r["hp"] == "20.0"
        assert r["paired"] == "true" and r["watched"] == "14" and r["bell"] == r["knot"] == "1"
    original, integrated = track(control), track(rows)
    assert [k for _,k in original] == [k for _,k in integrated]
    assert original[0][1] == track(read(BASE/"take.csv"))[-1][1]
    print("state transitions, B vs D",list(zip([t for t,_ in original],[t for t,_ in integrated])))
    disk=(ROOT/"cancel-disk.txt").read_text(encoding="utf-8")
    assert disk.count('id: "minecraft:iron_pickaxe"') == 1
    assert all(s in disk for s in ("Watched: 14b", "Knot: 1b", "BellKey: 1b", "BellPowered: 1b",
                 "Damage: 8", "海盐", "Source: 274877906944L", 'Slot: 26b, id: "minecraft:bread", Count: 2b',
                 'Slot: 0b, id: "minecraft:torch"', 'Slot: 1b, id: "minecraft:iron_pickaxe"', "Selection: -1"))
    print("crossing.11", len(ticks), ticks[0], ticks[-1])
    n = len(read(ROOT/"cancel-frames.csv"))
    films("cancel-frames.csv",n,[("cancel",0,n-1)],ROOT)


if __name__=="__main__":
    check()
