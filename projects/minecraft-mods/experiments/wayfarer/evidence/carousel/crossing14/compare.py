"""Repeat the third shift's inventory constraints, then compare event order."""
import csv
import math
import re
import runpy
from itertools import groupby
from pathlib import Path

root=Path(__file__).resolve().parent
baseline=root.parent / "hub"
films=runpy.run_path(str(root.parent / "torch/check.py"))["films"]


def compact(path):
    with path.open(encoding="utf-8",newline="") as f:
        rows=list(csv.DictReader(f))
    cols=("mode","hp","paired","watched","knot","bell","lit","target","remaining",
          "waiting","stopping","wheel","box","bag","litGauge","pulse","chute","front","present")
    states=[(next(group)["world"],key) for key,group in groupby(rows,key=lambda r:tuple(r[i] for i in cols))]
    return rows,states


if __name__=="__main__":
    assert (root/"hub-actions.txt").read_bytes()==(baseline/"hub-actions.txt").read_bytes()
    actions=(root/"hub-actions.txt").read_text(encoding="utf-8").splitlines()
    steps=(root/"hub-inputs.txt").read_text(encoding="utf-8").splitlines()
    assert [s.split(" ",1)[1] for s in steps if re.match(r"^\d+ \d+ ",s)] == actions
    assert not any(" cmd " in s for s in actions[actions.index("10 rec cold"):])
    rays=[s for s in steps if " RAY " in s]
    assert len(rays)==9 and all(s.endswith(" SUCCESS") for s in rays)
    assert sum("borrow 海盐=9" in s for s in steps)==sum("borrow bread=2" in s for s in steps)==1
    source,a=compact(baseline/"hub.csv")
    rows,b=compact(root/"hub.csv")
    ticks=[int(r["world"]) for r in rows]
    assert ticks == list(range(ticks[0], ticks[-1]+1))
    print(len(rows),ticks[0],ticks[-1])
    for r in rows:
        assert (r["mode"],r["hp"])==("survival","20.0")
        inventory="".join(r[k] for k in ("wheel","box","bag","chute"))
        assert inventory.count(".海盐=9|")==inventory.count(".岩盐=9|")==1
        for item,n in (("bread",3),("torch",68),("coal",1)):
            assert sum(map(int,re.findall(r"\."+item+r"=(\d+)\|",inventory)))==n
    print("prior",len(a),"events",len(b),[t for t,_ in b])
    assert [v for t,v in a]==[v for t,v in b]
    def disk(p):
        return re.sub(r"Clock: \d+L","Clock",(p/"hub-disk.txt").read_text(encoding="utf-8"))
    assert disk(root)==disk(baseline)
    gaps=sorted(int(r["startGapNs"])/1e6 for r in rows[1:])
    print(len(gaps),"START to START",[round(gaps[math.ceil(len(gaps)*p)-1],3)
           for p in (.50,.95,.99,1)],"over 250",sum(t>250 for t in gaps))
    with (root/"hub-frames.csv").open(encoding="utf-8",newline="") as f:
        size=sum(1 for _ in csv.DictReader(f))
    films("hub-frames.csv",size,[("hub",0,size-1)],root)
