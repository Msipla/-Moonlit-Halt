"""Replay the two sessions without substituting rows in the shutdown gap."""
from pathlib import Path
import sys
import re

def read(path):
    rows = []
    with path.open(encoding="utf-8") as src:
        for line in src:
            assert 'FREIGHT FAIL' not in line, line
            if match := re.search(r'FREIGHT ledger (\d+) (\d+) (\d+) (\d+)', line):
                rows.append(tuple(map(int,match.groups())))
    assert rows and all(a[0]+1==b[0] for a,b in zip(rows,rows[1:]))
    return rows

def check(root):
    full = read(root/'load.txt')
    cold = read(root/'restart.txt')
    assert set(r[1] for r in full)==set(range(5,13))
    assert set(r[1] for r in cold)=={21,22,23}
    for t,stage,a,b in full + cold:
        if stage<=10: assert (a,b)==(4,0)
        elif stage==11: assert a+b==67 and 63<=b<=64
        elif stage in (12,21): assert (a,b)==(3,64)
        elif stage==22: assert a+b==67 and 64<=b<=67
        else: assert (a,b)==(2,67)
    assert full[-1][2:]==cold[0][2:]==(3,64)
    transfers=[]
    for table in (full,cold):
        for prev,now in zip(table,table[1:]):
            if now[1] in (11,22) and prev[1]==now[1] and prev[2:]!=now[2:]:
                assert (prev[2]-now[2],now[3]-prev[3])==(1,1)
                transfers.append(now[0])
    assert len(transfers)==4 and min(b-a for a,b in zip(transfers,transfers[1:]))>=8
    print(len(full),len(cold),'samples. Delivery ticks',transfers)
if __name__=='__main__':
    check(Path(__file__).parent)
