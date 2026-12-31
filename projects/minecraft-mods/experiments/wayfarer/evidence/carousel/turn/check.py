"""Recount both outlets, physical dishes and panel readings over the original game ticks."""
import csv
import math
import re
import runpy
from pathlib import Path

ROOT = Path(__file__).resolve().parent
films = runpy.run_path(str(ROOT.parent / "torch/check.py"))["films"]


def read(name):
    with (ROOT / name).open(encoding="utf-8",newline="") as stream:
        return list(csv.DictReader(stream))


def total(row, item):
    return sum(int(n) for where in ("bag","wheel","press","north","east")
               for n in re.findall(r"\."+item+r"=(\d+)\|",row[where]))


def check(name):
    rows=read(name+".csv")
    frames=read(name+"-frames.csv")
    times=[int(row["world"]) for row in rows]
    assert times==list(range(times[0],times[-1]+1))
    assert (times[0],times[-1])=={
        "control":(2017,2466),"turn":(2018,2466),"unprimed":(1997,2446),"prime":(1994,2443)}[name]
    for r in rows:
        assert r["mode"]=="survival" and float(r["health"])==20 and r["call"]=="true"
        torches=total(r,"torch")
        assert torches in (0,4)
        assert total(r,"coal")+torches//4==3
        assert total(r,"stick")+torches//4==2
        assert total(r,"link_rule")==1
    original = name=="control"
    changes=[int(r["signal"]) for i,r in enumerate(rows) if not i or rows[i-1]["signal"]!=r["signal"]]
    print(name,"signal history",changes)
    assert changes==([0] if name=="unprimed" else [0,2,1] if original else [0,2,1,0])
    taps=(ROOT/(name+"-inputs.txt")).read_text(encoding="utf-8").splitlines()
    manual=name in ("control","turn")
    script=(ROOT/("actions.txt" if manual else "preset.txt")).read_text(encoding="utf-8").splitlines()
    actual=[line.split(" ",1)[1] for line in taps if re.match(r"^\d+ \d+ ",line)]
    assert actual==script
    assert any("comparator SUCCESS" in line for line in taps)==manual
    hits=[int(line.split()[0]) for line in taps if "RAY" in line and "link_rule" in line]
    assert len(hits)==5
    mid=next(r for r in rows if int(r["step"])>=hits[-2])
    assert mid["target"]=="1" and mid["sneak"]=="true" and mid["facing"]=="north"
    assert rows[-1]["north"]=="0.coal=1|" and rows[-1]["east"]==("-" if original else "0.torch=4|")
    assert rows[-1]["press"]=="-" and rows[-1]["wheel"]==("1.coal=2|2.stick=2|" if original else "1.coal=1|2.stick=1|")
    assert rows[-1]["target"]=="-1"
    if original:
        assert all(r["facing"]=="north" and r["press"]=="-" for r in rows)
    else:
        assert rows[-1]["facing"]=="east"
    disk=(ROOT/(name+"-disk.txt")).read_text(encoding="utf-8")
    assert all(tag in disk for tag in ("Filtered: 1b","Clips: 6b","Watched: 6b","BellKey: 1b","Source: 274877906944L"))
    assert "OutputSignal: "+rows[-1]["signal"] in disk
    assert disk.count('id: "minecraft:coal"')==2 and disk.count('id: "minecraft:stick"')==1
    assert disk.count('id: "minecraft:torch", Count: 4b')==int(not original)
    ticks=sorted(int(r["tickNs"])/1e6 for r in rows)
    print(name,times[0],times[-1],len(rows),"ticks",sum(x>250 for x in ticks),">250ms, median/p95/p99/max",
          [round(ticks[math.ceil(len(ticks)*p)-1],3) for p in (.5,.95,.99,1)])
    films(name+"-frames.csv",len(frames),[(name,0,len(frames)-1)],ROOT)
    return rows


def switched(data,expect_signal):
    moves=[(a,b) for a,b in zip(data,data[1:]) if a["facing"]!=b["facing"]]
    assert len(moves)==1
    before,after=moves[0]
    assert before["facing"]=="north" and after["facing"]=="east" and after["sneak"]=="true"
    assert before["target"]=="-1" and before["wheel"]==after["wheel"] and after["signal"]==expect_signal
    assert (int(after["front"])-int(before["front"]))%4==1
    assert before["north"]=="0.coal=1|" and before["press"]=="-" and before["east"]=="-"
    if expect_signal=="1":
        first_part=next(i for i,r in enumerate(data) if r["press"]!="-")
        zero=next(i for i,r in enumerate(data) if r["facing"]=="east" and r["signal"]=="0")
        assert first_part<=zero<=first_part+10
    assert all(r["filter"]=="true" and r["clips"]=="6" for r in data if r["facing"]=="east")

switched(check("unprimed"),"0")
check("control")
switched(check("turn"),"1")
switched(check("prime"),"1")
