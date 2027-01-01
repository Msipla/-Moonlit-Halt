"""Compare the integrated slide to both independent tests without assuming equal frame rates."""
from collections import Counter
import csv
from pathlib import Path
import re
import runpy

ROOT = Path(__file__).resolve().parent
slide = runpy.run_path(str(ROOT.parent/"priority/check.py"))
ret = runpy.run_path(str(ROOT.parent/"return/check.py"))
contents, films, series = slide["contents"], slide["films"], ret["series"]


def run(name, reference):
    path = ROOT.parent / reference

    def ref(ext):
        return path.with_name(path.name+ext)

    def local(ext):
        return ROOT / (name+ext)

    def rows(file):
        with file.open(encoding="utf-8",newline="") as f:
            return list(csv.DictReader(f))

    assert ref("-actions.txt").read_bytes()==local("-actions.txt").read_bytes()
    inputs = local("-inputs.txt").read_text(encoding="utf-8").splitlines()
    actions = local("-actions.txt").read_text(encoding="utf-8").splitlines()
    assert [v.split(" ",1)[1] for v in inputs if re.match(r"^\d+ \d+ ",v)]==actions
    hits = [v for v in inputs if " RAY " in v]
    assert len(hits)==sum(v.endswith(" tap") for v in actions) and all(v.endswith(" SUCCESS") for v in hits)
    rec = next(i for i,v in enumerate(actions) if " rec " in v)
    assert not any(" cmd " in v for v in actions[rec:])
    data = rows(local(".csv"))
    ticks = [int(r["world"]) for r in data]
    assert ticks==list(range(ticks[0], ticks[-1]+1))
    print(name,len(ticks),ticks[0],ticks[-1])
    for r in data:
        assert r["mode"]=="survival" and float(r["hp"])==20
        actual = sum((contents(r[k]) for k in ("hopper","tray","bag","wheel","box")),Counter())
        expected = Counter(coal=65,stick=3,岩炭=1,iron_nugget=2,link_rule=1)
        if name=="switch17":
            expected.update(船煤=2)
        assert all(actual[k]==v for k,v in expected.items()), (r["world"],actual)
    if name=="line17":
        slide["check_route"](data,[1,1,1,1,2,2,2])
    else:
        ret["diverted"](data)
        assert series(data,"port")==["0","1","0","2","0"]
        assert series(data,"tray")==["-","0.船煤=1|","-"]
        assert data[-1]["job"]=="IDLE" and contents(data[-1]["box"])["船煤"]==1
    original = rows(ref(".csv"))
    columns = "clips filtered distribute nearest job motion travel port last hopper tray wheel box bag".split()
    for col in columns:
        assert series(original,col)==series(data,col),col
    print(len(columns),"state sequences match")

    def disk(file):
        return re.sub(r"Clock: \d+L","Clock: *",file.read_text(encoding="utf-8"))

    assert disk(ref("-disk.txt"))==disk(local("-disk.txt"))
    print("saved hardware and inventory agree")
    n = len(rows(local("-frames.csv")))
    films(name+"-frames.csv",n,[(name,0,n-1)],ROOT)


if __name__=="__main__":
    run("line17","priority/near")
    run("switch17","return/divert")
