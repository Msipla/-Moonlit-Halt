"""Check the custody of a labelled coal item on a live two-stop slide."""
from collections import Counter
import csv
from itertools import groupby
import math
from pathlib import Path
import re
import runpy

ROOT = Path(__file__).resolve().parent
helpers = runpy.run_path(str(ROOT.parent / "priority/check.py"))
contents, films = helpers["contents"], helpers["films"]


def series(rows, column):
    return [key for key, _ in groupby(rows, key=lambda r: r[column])]


def trace(name):
    def read(ext):
        with (ROOT / (name + ext)).open(encoding="utf-8", newline="") as file:
            return list(csv.DictReader(file))

    script = (ROOT / (name+"-actions.txt")).read_text(encoding="utf-8").splitlines()
    log = (ROOT / (name+"-inputs.txt")).read_text(encoding="utf-8").splitlines()
    assert [s.split(" ", 1)[1] for s in log if re.match(r"^\d+ \d+ ",s)] == script
    rec = next(i for i, s in enumerate(script) if " rec " in s)
    assert not any(" cmd " in s for s in script[rec:])
    hits = [s for s in log if " RAY " in s]
    outcomes = ["SUCCESS" for s in script if s.endswith(" tap")]
    if name=="bag":
        # Vanilla shift-use with a held stack does not activate the block.
        outcomes[1] = "PASS"
        assert hits[1].endswith("east 64 coal PASS")
    assert [s.split()[-1] for s in hits]==outcomes
    rows = read(".csv")
    ticks = [int(r["world"]) for r in rows]
    assert ticks==list(range(ticks[0],ticks[-1]+1))
    expected = Counter(coal=65, stick=3, 岩炭=1, 船煤=2, iron_nugget=2, link_rule=1)
    if name!="divert":
        expected["cobblestone"] = 24 * 64
    if name=="gate":
        expected["船煤"] = 1
    if name=="bag":
        expected.update(船煤=64, 船炭=63, cobblestone=30*64)
    for r in rows:
        assert r["mode"]=="survival" and r["hp"]=="20.0"
        assert r["nearest"]==r["filtered"]==r["distribute"]=="true"
        stock = sum((contents(r[k]) for k in ("bag","hopper","tray","wheel","box")),Counter())
        if name=="bag":
            # The two building materials are checked against their exact slots and placed blocks.
            for block in ("polished_andesite", "cut_copper"):
                stock.pop(block, None)
        assert stock==expected, (r["world"],stock)
        assert r["tray"] in ("-", "0.船煤=1|") and r["hopper"]=="-"
    gaps = sorted(int(r["startGapNs"])/1e6 for r in rows[1:])
    print(name, len(ticks), ticks[0], ticks[-1], "ports", series(rows,"port"), "jobs",series(rows,"job"))
    print(len(gaps), "START to START", [round(gaps[math.ceil(q*len(gaps))-1],3)
                                      for q in (.50,.95,.99,1)], "over 250",sum(g>250 for g in gaps))
    size = len(read("-frames.csv"))
    films(name+"-frames.csv",size,[(name,0,size-1)],ROOT)
    return rows


def diverted(rows):
    assert series(rows,"clips")==["6","7","6"]
    assert series(rows,"tray")[:2]==["-","0.船煤=1|"]
    first = next(i for i,r in enumerate(rows) if r["port"]=="1")
    off = next(i for i,r in enumerate(rows[first:],first) if r["clips"]=="6")
    back = next(i for i,r in enumerate(rows[off:],off) if r["motion"]=="-1")
    home = next(i for i,r in enumerate(rows[back:],back) if r["port"]=="0")
    assert rows[first]["clips"]=="7" and rows[off]["motion"]=="1" and 0<int(rows[off]["travel"])<19
    for r in rows[first:home+1]:
        assert r["tray"]=="0.船煤=1|" and contents(r["wheel"])["船煤"]==1 and "船煤" not in r["box"]
    assert rows[back]["job"]=="BACK" and rows[home]["travel"]=="0"
    print("out, clip off, reversing, home", [rows[i]["world"] for i in (first,off,back,home)])


def check():
    rows = trace("divert")
    diverted(rows)
    assert series(rows,"port")==["0","1","0","2","0"]
    assert series(rows,"tray")==["-","0.船煤=1|","-"]
    assert len(series(rows,"box"))==len(series(rows,"wheel"))==2
    landed = next(r for r in rows if "船煤" in r["box"])
    assert landed["port"]=="2" and landed["job"]=="BACK" and landed["tray"]=="-"
    assert rows[-1]["job"]=="IDLE" and rows[-1]["travel"]=="0"
    disk = (ROOT / "divert-disk.txt").read_text(encoding="utf-8").splitlines()
    assert sum(v.count("船煤") for v in disk)==2
    for key in ("wayfarer:carousel", "minecraft:barrel"):
        assert next(v for v in disk if key in v).count("船煤")==1
    print("delivered",landed["world"])


if __name__=="__main__":
    check()
