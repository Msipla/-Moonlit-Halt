"""Replay the steady supply, mixed return and old round-robin control from traces."""
from collections import Counter
from itertools import groupby
from pathlib import Path
import csv, math, re, runpy

ROOT = Path(__file__).resolve().parent
films = runpy.run_path(str(ROOT.parent / "torch/check.py"))["films"]


def read(name):
    with (ROOT/name).open(encoding="utf-8", newline="") as f:
        return list(csv.DictReader(f))


def contents(field):
    c = Counter()
    for item, n in re.findall(r"\d+\.([^=|]+)=(\d+)\|", field):
        c[item] += int(n)
    return c


def trace(name):
    actions = (ROOT/f"{name}-actions.txt").read_text(encoding="utf-8").splitlines()
    steps = (ROOT/f"{name}-inputs.txt").read_text(encoding="utf-8").splitlines()
    assert [s.split(" ",1)[1] for s in steps if re.match(r"^\d+ \d+ ",s)] == actions
    start = next(i for i,s in enumerate(actions) if " rec " in s)
    assert all(" cmd " not in s for s in actions[start:])
    rays = [s for s in steps if " RAY " in s]
    assert len(rays)==sum(s.endswith(" tap") for s in actions) and all(s.endswith("SUCCESS") for s in rays)
    rows=read(f"{name}.csv")
    ticks=[int(r["world"]) for r in rows]
    assert ticks == list(range(ticks[0], ticks[-1]+1))
    for r in rows:
        assert r["mode"]=="survival" and float(r["hp"])==20
        total = sum((contents(r[k]) for k in ("hopper","tray","wheel","box","bag")),Counter())
        for item,count in dict(coal=65,stick=5 if name=="cold" else 3,岩炭=1,iron_nugget=2,link_rule=1).items():
            assert total[item]==count, (name,item,r["world"],total)
        if name!="cold":assert contents(r["bag"])["iron_nugget"]==1
        assert len(contents(r["tray"]))<=1
        if r["mark"]=="sort":
            assert r["filtered"]=="true" and r["distribute"]=="true"
            assert r["nearest"]==("false" if name=="round" else "true")
    gaps=sorted(int(r["startGapNs"])/1e6 for r in rows[1:])
    print(name,len(rows),len(gaps),"START to START",[round(gaps[math.ceil(len(gaps)*q)-1],3)
           for q in (.5,.95,.99,1)],"over 250",sum(t>250 for t in gaps))
    n=len(read(f"{name}-frames.csv"))
    films(f"{name}-frames.csv", n, [(name,0,n-1)], ROOT)
    return rows


def restart():
    rows=trace("cold")
    assert (ROOT/"near-disk.txt").read_text(encoding="utf-8").count("Nearest: 1b")==1
    with (ROOT/"near.csv").open(encoding="utf-8",newline="") as f:
        prior=list(csv.DictReader(f))[-1]
    for key in ("wheel","box","hopper","tray","nearest","distribute","last","clips","filtered"):
        assert prior[key]==rows[0][key],key
    def series(k):
        return [x for x,_ in groupby(r[k] for r in rows)]
    assert series("nearest")==["true","false"] and series("distribute")==["true","false"]
    assert series("port")==["0","2","0","1","0","2","0"]
    assert series("tray")==["-","0.stick=1|","-","0.stick=1|","-","0.iron_nugget=1|","-"]
    assert len(series("wheel"))==2 and len(series("box"))==3
    transfers=[(r["world"],r["port"],prev["tray"]) for prev,r in zip(rows,rows[1:]) if r["tray"]=="-" and prev["tray"]!="-"]
    print(transfers)
    for prev,r in zip(rows,rows[1:]):
        for k,port in (("wheel","1"),("box","2")):
            if r[k]!=prev[k]:
                assert r["nearest"]==r["distribute"]=="true" and prev["port"]==port
                assert contents(r[k])==contents(prev[k])+contents(prev["tray"])
                if k=="box" and "stick" in prev["tray"]:
                    assert contents(r["wheel"])["stick"]==3
    assert contents(rows[-1]["wheel"])==Counter(coal=64,stick=4)
    assert contents(rows[-1]["box"])==Counter(coal=1,岩炭=1,iron_nugget=2,stick=1)
    assert rows[-1]["bag"]=="3.link_rule=1|" and rows[-1]["job"]=="IDLE" and rows[-1]["travel"]=="0"
    disk=(ROOT/"cold-disk.txt").read_text(encoding="utf-8").splitlines()
    tray=next(l for l in disk if "wayfarer:shuttle" in l)
    box=next(l for l in disk if "minecraft:barrel" in l)
    wheel=next(l for l in disk if "wayfarer:carousel" in l)
    assert "Nearest" not in tray and "Distribute" not in tray and "Cargo" not in tray
    assert "岩炭" in box and "引火棒" in box and "引火棒" not in wheel
    assert 'id: "minecraft:stick", Count: 4b' in wheel and 'id: "minecraft:iron_nugget", Count: 2b' in box


def check_route(rows, expected):
    def values(k):
        return [x for x,_ in groupby(r[k] for r in rows)]
    assert values("distribute")==["false","true"]
    assert values("nearest")==(["false","true"] if expected[1]==1 else ["false"])
    assert [int(i) for i in values("port") if i!="0"]==expected
    cargo=[contents(i) for i in values("tray") if i!="-"]
    assert cargo==[Counter({k:1}) for k in ("coal","coal","stick","stick","岩炭","coal","iron_nugget")]
    changes=[]
    prev=None
    for r in rows:
        if r["mark"]!="sort":continue
        if prev:
            for k,port in (("wheel",1),("box",2)):
                old=contents(prev[k])
                new=contents(r[k])
                if old!=new:
                    assert new==old+contents(prev["tray"]) and r["tray"]=="-"
                    assert prev["port"]==str(port)
                    changes.append((r["world"],port,prev["tray"]))
        prev=r
    print(changes)
    assert [p for _,p,_ in changes]==expected
    last=rows[-1]
    assert last["hopper"]==last["tray"]=="-" and last["job"]=="IDLE" and last["travel"]=="0"
    assert contents(last["wheel"])==Counter(coal=64,stick=3 if expected[1]==1 else 2)
    assert contents(last["box"])==Counter(coal=1,stick=0 if expected[1]==1 else 1,岩炭=1,iron_nugget=1)


if __name__=="__main__":
    assert (ROOT/"round-actions.txt").read_bytes()==(ROOT/"near-actions.txt").read_bytes()
    check_route(trace("round"), [1,2,1,2,2,1,2])
    check_route(trace("near"), [1,1,1,1,2,2,2])
    restart()
