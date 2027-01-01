"""Replay the empty key and the saved rod. No running game or mod needed."""
from pathlib import Path
from itertools import groupby

def read(number,first):
    lines=Path(__file__).with_name(f't{number}.txt').read_text(encoding='utf8').splitlines()
    events=[line.split()[2:] for line in lines]
    rows=[r[1:] for r in events if r[0]=='row']
    assert [int(r[0]) for r in rows] == list(range(first,750))
    assert all(sum(map(int,r[2:6]))==1 for r in rows)
    return events, rows

def sequence(rows,col):
    return [k for k,_ in groupby(r[col] for r in rows)]

events,rows=read(32,90)
assert [e for e in events if e[0]=='FAIL']==[['FAIL','rod','returned','and','borrowed','again']]
assert len([e for e in events if e[0]=='notice' and '这格已空' in e[2]])==2
assert sequence(rows,2)==sequence(rows,4)==['0']
assert sequence(rows,3)==['0','1'] and sequence(rows,5)==['1','0']
assert sequence(rows,-2)==['false']
print('T32 negative control: two empty keys, rod stayed in the carousel, no cast')
