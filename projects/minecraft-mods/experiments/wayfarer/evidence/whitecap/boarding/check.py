"""Replay the bread hand-off and the two telescoping steps at both berths."""
from itertools import groupby
from pathlib import Path
import sys

def states(rows):
    return [k for k,_ in groupby(rows)]

def test(n):
    log=Path(__file__).with_name(f"t{n}.txt").read_text(encoding="utf8")
    assert " FAIL " not in log
    assert "blocks=4757" in log and "OK sea gangway" in log and "OK water gap" in log
    assert "OK empty barrels" in log and "OK bridge open" in log and "OK bridge return" in log
    assert "OK structure "+("98" if n==21 else "2081") in log
    assert "screen quay 木桶" in log and "screen ship 木桶" in log
    def get(kind):
        return [line.split()[3:] for line in log.splitlines() if line.split()[2]==kind]
    stops=get("arrive")
    assert [s[0] for s in stops]==["cross","open","quay","look","cargo","return","ship","aisle","home"]
    assert len(get("RMB"))==4
    loads=get("freight")
    assert states(rows[1:4] for rows in loads)==[["1","0","0"],["0","1","0"],["0","0","1"]]
    assert all(row[4]=="海盐面包" for row in loads if row[3]=="1")
    spans=get("steps")
    assert len(spans)==len(loads)
    assert states(s[4] for s in spans)==["000","100","110","100","000"]
    assert all(int(s[2])==s[4].count("1") and s[5]=="2" for s in spans)
    assert spans[-1][-1]=="true" and spans[-1][3]=="false"
    ys=[float(s[8].strip(",")) for s in spans]
    assert min(ys)>69.8 and max(ys)<70.1
    print(n,len(spans),states(s[4] for s in spans),min(ys),max(ys))

if __name__=="__main__":
    for n in map(int,sys.argv[1:] or (21,22)):test(n)
