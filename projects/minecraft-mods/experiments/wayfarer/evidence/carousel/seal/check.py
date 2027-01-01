"""Compare the same blocked shipment, including the tick before the obstacle is removed."""
import csv
from pathlib import Path
import re
import runpy

ROOT = Path(__file__).resolve().parent
helpers = runpy.run_path(str(ROOT.parent / "return/check.py"))
series, films = helpers["series"], helpers["films"]


def read(name):
    return (ROOT/name).read_text(encoding="utf-8")


def test(name, target):
    def data(suffix):
        with (ROOT/(name+suffix)).open(encoding="utf-8", newline="") as file:
            return list(csv.DictReader(file))
    actions = read(name+"-actions.txt").splitlines()
    log = read(name+"-inputs.txt").splitlines()
    assert [line.split(" ",1)[1] for line in log if re.match(r"^\d+ \d+ ",line)]==actions
    rec = next(i for i,s in enumerate(actions) if " rec " in s)
    assert not any(" cmd " in s for s in actions[rec:])
    rays = [s for s in log if " RAY " in s]
    assert len(rays)==2 and all("x=34, y=72, z=57" in r and r.endswith(" SUCCESS") for r in rays)
    assert sum(" Mine " in s and "x=35, y=72, z=57" in s for s in log)==1
    rows = data(".csv")
    ticks = [int(r["world"]) for r in rows]
    assert ticks==list(range(ticks[0],ticks[-1]+1))
    assert series(rows,"port")==["0",str(target),"0"]
    assert series(rows,"job")==["IDLE","OUT","SERVE","BACK","IDLE"]
    assert series(rows,"stop")==["false","true","false"]
    assert series(rows,"tray")==["-","0.船煤=1|","-"]
    assert series(rows,"block")==["Block{minecraft:torch}","Block{minecraft:air}",
                                    "Block{wayfarer:slide_stroke}","Block{minecraft:air}"]
    assert series(rows,"second")==["lock:0"]
    assert series(rows,"first")==(["loot:0","open:0","open:1|船煤=1"] if target==1 else ["loot:0"])
    assert series(rows,"third")==(["open:0"] if target==1 else ["open:0","open:1|船煤=1"])
    for r in rows:
        assert r["hp"]=="20.0" and r["mode"]=="survival"
        assert r["distribute"]==r["nearest"]=="true"
        assert sum(r[k].count("船煤=1") for k in ("bag","tray","first","second","third"))==1
        if r["block"]=="Block{minecraft:torch}":
            assert r["travel"]==r["motion"]=="0"
            assert all("船煤" not in r[k] for k in ("first","second","third"))

    start = next(r for r in rows if r["stop"]=="true")
    free = next(r for r in rows if r["block"]=="Block{minecraft:air}")
    arrived = next(r for r in rows if "船煤" in r["first"]+r["third"])
    assert start["block"]=="Block{minecraft:torch}" and start["tray"]=="0.船煤=1|"
    assert start["first"]==("open:0" if target==1 else "loot:0")
    assert int(start["world"])<int(free["world"])<int(arrived["world"])
    disk = read(name+"-disk.txt")
    assert disk.count("船煤")==1 and 'Lock: "试验封条"' in disk
    assert ('LootTable: "minecraft:empty"' in disk)==(target==3)
    assert ('LootTableSeed: 13L' in disk)==(target==3)
    dest = next(s for s in disk.splitlines() if "船煤" in s)
    assert f"x: {34+target}, y: 71" in dest and "minecraft:barrel" in dest
    ground = read(name+"-ground.txt")
    assert "minecraft:coal" not in ground
    assert ground.count('id: "minecraft:torch"')+rows[-1]["bag"].count(".torch=1|")==1
    print(name,len(rows),ticks[0],ticks[-1],"preview, clear, arrive",start["world"],free["world"],arrived["world"])
    size = len(data("-frames.csv"))
    films(name+"-frames.csv",size,[(name,0,size-1)],ROOT)


if __name__=="__main__":
    test("old",1)
    if (ROOT/"safe.mp4").exists():
        assert read("old-actions.txt")==read("safe-actions.txt")
        test("safe",3)
