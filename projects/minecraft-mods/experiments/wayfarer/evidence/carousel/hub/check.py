"""Replay the inventory assertions from three independent loads of the wired counter."""
import csv
import hashlib
from itertools import groupby
from pathlib import Path
import re
import runpy

ROOT = Path(__file__).resolve().parent
films = runpy.run_path(str(ROOT.parent / "torch/check.py"))["films"]


def read(name):
    with (ROOT / name).open(encoding="utf-8", newline="") as stream:
        return list(csv.DictReader(stream))


def count(inv, item):
    return sum(int(n) for n in re.findall(r"\." + item + r"=(\d+)\|", inv))


def check(name):
    live = name=="hub"
    missed = name=="miss"
    enabled = name!="control"
    rows = read(name + ".csv")
    ticks = [int(r["world"]) for r in rows]
    assert ticks == list(range(ticks[0], ticks[-1] + 1))
    log = (ROOT / (name + "-inputs.txt")).read_text(encoding="utf-8").splitlines()
    actions = (ROOT / (name + "-actions.txt")).read_bytes()
    expected = (ROOT/"control-actions.txt").read_bytes()
    if live:
        expected = expected.replace(b"15 aim 7 35.5",b"15 aim 8 35.5")
    assert actions == expected
    assert hashlib.sha256((ROOT/"control-actions.txt").read_bytes()).hexdigest() == "748ceaf85e5266072afbec95caabeafc30778dc3d871f2370e0426414f487f3c"
    assert [s.split(" ",1)[1] for s in log if re.match(r"^\d+ \d+ ",s)] == actions.decode().splitlines()
    assert not any("MISS" in s for s in log)
    rays = [s for s in log if " RAY " in s]
    center = [s for s in rays if "x=35, y=71, z=52" in s]
    assert len(rays) == 9 and len(center) == 7
    assert all(s.endswith(" SUCCESS") for s in rays)
    for s in center:
        x,y,z = map(float,re.search(r"\(([^)]+)\) up",s).group(1).split(","))
        assert abs(x-35.5)<.002 and y == 71.5625 and abs(z-52.5)<.002
    assert [s.split()[-2] for s in center] == ["iron_pickaxe","torch","torch","iron_pickaxe","air" if missed else "bread","torch","torch"]
    assert sum("borrow 海盐=9" in s for s in log) == sum("borrow bread=2" in s for s in log) == 1

    def trace(fn):
        events = [(int(next(group)["world"]), k) for k,group in groupby(rows,key=fn)]
        print(events)
        return [k for _,k in events]

    holders = ("wheel","box","bag","chute")
    parent = read("../shift/armed.csv")[-1]
    for k in ("wheel","box","chute","watched","bell","front","paired","knot","lit","target"):
        assert rows[0][k] == parent[k]
    for r in rows:
        inv = "".join(r[k] for k in holders)
        assert (r["mode"],r["hp"],r["chute"]) == ("survival","20.0","0.coal=1|")
        assert r["paired"] == "true" and r["watched"] == "14" and r["bell"] == r["knot"] == "1"
        assert r["waiting"] == r["stopping"] == "false" and r["lit"] == r["pulse"]
        assert inv.count(".海盐=9|") == inv.count(".岩盐=9|") == 1 and "0.岩盐=9|" in r["bag"]
        for item,n in (("bread",3),("torch",68),("comparator",1),("string",1),("redstone",1),("link_rule",1),("coal",1)):
            assert count(inv,item)==n,(r["world"],item)
    disk = (ROOT / (name + "-disk.txt")).read_text(encoding="utf-8")
    assert all(s in disk for s in ('Name: "海盐"','ToolRest3:',"Clips: 6b","Filtered: 1b","Knot: 1b",
                                    "BellKey: 1b","Watched: 14b","岩盐","BellPowered: 0b","Selection: -1"))
    assert disk.count('id: "minecraft:iron_pickaxe"') == disk.count("Damage: 9") == 2
    assert trace(lambda r:next(k for k in holders if ".海盐=" in r[k])) == (
        ["box","bag","wheel","box"] if live else ["box","bag","wheel"] if missed else ["box","bag"])
    assert trace(lambda r:count(r["bag"],"torch")) == ([64,2,1] if enabled else [64])
    assert trace(lambda r:count(r["wheel"],"torch")) == ([2,64,63,64] if enabled else [2])
    assert trace(lambda r:count(r["bag"],"bread")) == ([0,2,0] if live else [0,2])
    assert trace(lambda r:count(r["box"],"bread")) == ([2,0,1] if live else [2,0])
    assert trace(lambda r:int(r["target"])) == ([-1,1,2,3,-1] if live else [-1,2,-1] if missed else [-1])
    for k in ("litGauge","pulse"):
        assert trace(lambda r:r[k]) == (["false","true","false"] if live else ["false"])
    if missed:
        assert "8.bread=2|" in rows[-1]["bag"] and rows[-1]["box"]=="1.torch=3|"
    if live:
        busy = [r for r in rows if abs(int(r["step"])-int(center[-2].split()[0]))<=2]
        assert busy and all(r["target"]=="1" and count(r["bag"],"torch")==2 for r in busy)
        assert rows[-1]["wheel"]=="1.bread=2|2.torch=64|" and "海盐" in rows[-1]["box"]
    print(name, len(ticks), ticks[0], ticks[-1])
    n = len(read(name + "-frames.csv"))
    films(name + "-frames.csv", n, [(name, 0, n-1)], ROOT)


if __name__ == "__main__":
    check("miss")
    check("control")
    check("hub")
