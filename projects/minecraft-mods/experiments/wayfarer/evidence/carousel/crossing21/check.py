"""Use the original two inventory tests and compare the unmodified .21 runs with B."""
from pathlib import Path
import csv
import re
import runpy

ROOT=Path(__file__).resolve().parent
lamps=runpy.run_path(str(ROOT.parent/"cascade/check.py"))
cabinet=runpy.run_path(str(ROOT.parent/"change/check.py"))
series=cabinet["series"]


def compare(name,reference,cols,root=ROOT):
    def path(stem,ext):
        return stem.parent/(stem.name+ext)
    def rows(stem):
        with path(stem,".csv").open(encoding="utf-8",newline="") as f:
            return list(csv.DictReader(f))
    def disk(stem):
        return re.sub(r'(Clock|Time): \d+L',r'\1: *',path(stem,"-disk.txt").read_text(encoding="utf-8"))
    a,b=ROOT.parent/reference,root/name
    assert path(a,"-actions.txt").read_bytes()==path(b,"-actions.txt").read_bytes()
    before,after=rows(a),rows(b)
    for key in cols.split():
        assert series(before,key)==series(after,key),key
    assert disk(a)==disk(b)
    assert path(a,"-world.txt").read_bytes()==path(b,"-world.txt").read_bytes()
    print(name,len(cols.split()),"matched state sequences and stopped inventory")


def shop():
    lamps["shop"](ROOT)
    compare("shop","cascade/shop","raw rawTurn press minimum reading progress call dish jam wheel clips turn next lantern quota stock stamp calls paused box bag")


def swap():
    cabinet["trace"]("swap",ROOT)
    compare("swap","change/before","front target stroke remaining waiting stopping wheel box bag chute litGauge lit pulse rest type")


if __name__=="__main__":
    shop()
    swap()
