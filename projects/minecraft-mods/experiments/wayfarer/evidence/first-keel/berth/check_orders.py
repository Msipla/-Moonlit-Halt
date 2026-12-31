"""Cross-check material in both barrels, press and carousel after every recorded tick."""
from pathlib import Path
import re
root=Path(__file__).parent
raw=(root/"orders.txt").read_text()
assert 'FREIGHT FAIL' not in raw
rows=[tuple(map(int,line.split())) for line in re.findall(r'FREIGHT run (.*)',raw)]
assert {23,24,25,26}==set(r[1] for r in rows)
assert all(y[0]-x[0]==1 for x,y in zip(rows,rows[1:]))
for tick,stage,quay,ship,press,coal,stick,named_quay,named_ship,reading in rows:
    assert (named_quay,named_ship)==(3,64)
    assert coal==stick and coal*4+quay+ship+press==24
    if stage==23: assert ship==0
    if stage in (24,25): assert ship<=6
    if stage==25: assert (quay,ship,press,coal)==(6,6,0,3)
    if stage==26: assert ship<=11
assert rows[-1][2:9]==(5,11,0,2,2,3,64)
events=[y[0] for x,y in zip(rows,rows[1:]) if y[3]!=x[3]]
assert len(events)==11 and all(b-a>=8 for a,b in zip(events,events[1:]))
assert all(y[3]-x[3] in (0,1) for x,y in zip(rows,rows[1:]))
assert len(rows)==650 and 'All dimensions are saved' in raw
assert [sum(row[1]==x for row in rows) for x in (23,24,25,26)]==[110,274,55,211]
assert all(row[2:6]==(5,11,0,2) and row[9]>=4 for row in rows[-50:])
assert all(row[9]>=4 for row in rows if row[1]==25)
assert all(x[5]-y[5] in (0,1) and min(y[2:7])>=0 for x,y in zip(rows,rows[1:]))
assert rows[0][2:6]==(0,0,0,6) and rows[109][2:6]==(4,0,0,5)
assert all(x[3]==y[3] or (y[2]<x[2] or y[4]<x[4]) for x,y in zip(rows,rows[1:]))
print('First settled quota for 55 ticks, final settled quota for at least 50 ticks.')
print(len(rows),'ticks, four batches, eleven transfers',events)
