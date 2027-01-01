"""Verify the full pier (not the wiring experiment from the tour)."""
from pathlib import Path
from itertools import groupby

rows = [r.split()[2:] for r in Path(__file__).with_name('t28.txt').read_text(encoding='utf8').splitlines()]
assert all(r[0]!='FAIL' for r in rows)
states = [r[1:] for r in rows if r[0]=='line']
assert len([r for r in rows if r[0]=='RMB']) == 4
assert [int(r[0]) for r in states]==list(range(140,532))
def changes(values):
    return [k for k,_ in groupby(values)]
assert changes(sum(map(int,r[2:6])) for r in states) == [2,1,0]
assert changes(int(r[6]) for r in states) == [1,0,1,2]
assert changes(r[7].lower() for r in states) == ['herbs','vine','gold','vine','gold','vine']
assert changes(r[10] for r in states) == ['false','true','false','true','false']
assert states[-1][8:]==['true','true','false']
assert changes(tuple(map(int,r[2:6])) for r in states) == [
    (2,0,0,0), (0,1,1,0), (0,0,1,1), (0,0,0,2), (0,0,0,1), (0,0,0,0)]
assert len([r for r in rows if r[0]=='OK']) == 6
print("392 readings. Two feeds, two picks, one cutting retained, ready lamp off when out of stock")
