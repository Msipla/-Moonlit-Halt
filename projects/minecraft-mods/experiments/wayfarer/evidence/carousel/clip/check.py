"""Watch a bare floor turn into a dispenser, use it, untie it and restock."""
import csv
import math
import re
import runpy
from itertools import groupby
from pathlib import Path

ROOT = Path(__file__).resolve().parent
films = runpy.run_path(str(ROOT.parent / "torch/check.py"))["films"]


def read(name):
    with (ROOT/name).open(encoding="utf-8",newline="") as f:
        return list(csv.DictReader(f))


def count(inv, item):
    return sum(int(n) for n in re.findall(r"\." + item + r"=(\d+)\|", inv))


def check():
    actions=(ROOT/"clip-actions.txt").read_text(encoding="utf-8").splitlines()
    log=(ROOT/"clip-inputs.txt").read_text(encoding="utf-8").splitlines()
    assert [s.split(" ",1)[1] for s in log if re.match(r"^\d+ \d+ ",s)] == actions
    assert not any(" cmd " in s for s in actions[actions.index("10 rec bare"):])
    assert not any("comparator" in s or "template" in s or "setblock" in s for s in actions)
    rays=[s for s in log if " RAY " in s]
    assert len(rays)==sum(s.endswith(" tap") for s in actions) and all(s.endswith("SUCCESS") for s in rays)
    assert all("y=70," in s and ") up " in s for s in rays[:3])
    assert [s.split()[-2] for s in rays] == [
        "barrel","carousel","order_panel","iron_nugget","air","link_rule","link_rule",
        "bread","torch","link_rule","string","iron_nugget","iron_nugget","string",
        "air","iron_nugget","air","air","bread"]
    assert "x=35, y=71, z=51" in rays[-2] and "x=35, y=71, z=52" in rays[-1]
    assert sum("borrow bread=2" in s for s in log)==1
    rows=read("clip.csv")
    ticks=[int(r["world"]) for r in rows]
    assert ticks == list(range(ticks[0], ticks[-1]+1))
    for r in rows:
        assert r["mode"]=="survival" and float(r["hp"])==20
        inv=r["bag"]+r["wheel"]+r["box"]
        for item,n in (("bread",3),("torch",4),("iron_nugget",1),("string",1),("link_rule",1)):
            assert count(inv,item)==n,(item,r["world"])
        assert "comparator" not in inv and r["bell"]=="-1"
        assert all(r[k]=="false" for k in ("pulse","lit","waiting","stopping","sneak"))
    def seq(fn):
        changes=[(int(next(group)["world"]),v) for v,group in groupby(rows,key=fn)]
        print(changes)
        return [v for _,v in changes]
    assert seq(lambda r:r["present"])==["false","true"]
    assert seq(lambda r:r["paired"])==["false","true"]
    assert seq(lambda r:r["watched"])==["0","4","6","4"]
    assert seq(lambda r:r["knot"])==["-1","1","-1"]
    assert seq(lambda r:r["target"])==["-1","1","2","-1","1","-1"]
    assert seq(lambda r:count(r["box"],"bread"))==[0,1,2,0]
    assert seq(lambda r:count(r["box"],"torch"))==[0,1]
    assert seq(lambda r:count(r["wheel"],"bread"))==[0,3,2,1,3]
    assert seq(lambda r:count(r["wheel"],"torch"))==[0,4,3]
    assert seq(lambda r:int(r["analog"])) == [0,4,2,4,3]
    assert any(r["remaining"]=="4" and r["knot"]=="-1" and r["watched"]=="4" for r in rows)
    assert all(r["watched"]=="0" and r["analog"]=="0" for r in rows if r["paired"]=="false")
    for r in rows:
        torch=count(r["wheel"],"torch")
        bread=max(count(r["wheel"],"bread")-1,0)
        assert int(r["analog"])=={"0":0,"4":torch,"6":min(torch,bread)}[r["watched"]]
    assert any(r["remaining"]=="4" and r["target"]=="1" for r in rows)
    assert rows[-1]["wheel"]=="1.bread=3|2.torch=3|"
    disk=(ROOT/"clip-disk.txt").read_text(encoding="utf-8")
    for key in ("Source: 274877906944L","Watched: 4b","Selection: -1","Clips: 2b","minecraft:iron_nugget"):
        assert key in disk,key
    assert all(s not in disk for s in ("Knot:", "BellKey:", "Remaining:", "comparator"))
    print(len(rows),ticks[0],ticks[-1])
    gaps = sorted(int(r["startGapNs"])/1e6 for r in rows[1:])
    assert min(gaps)>0
    print("START to START, ms",len(gaps),[round(gaps[math.ceil(q*len(gaps))-1],3)
        for q in (.5,.95,.99,1)],"over 250",sum(g>250 for g in gaps))
    n = len(read("clip-frames.csv"))
    films("clip-frames.csv",n,[("clip",0,n-1)],ROOT)


if __name__=="__main__":
    check()
