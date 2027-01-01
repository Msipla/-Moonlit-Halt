"""Check reloading and replanting after exhausting a berry pier's supply."""
from pathlib import Path
from itertools import groupby

rows = [r.split()[2:] for r in Path(__file__).with_name('t29.txt').read_text(encoding='utf8').splitlines()]
assert all(r[0] != 'FAIL' for r in rows)
assert sum(r[0] == 'OK' for r in rows) == 7
assert [int(r[1]) for r in rows if r[0]=='RMB'] == [165, 345, 397, 475]
states = [r[1:] for r in rows if r[0]=='line']
assert [int(r[0]) for r in states] == list(range(140, 532))

def changes(values):
    return [k for k, _ in groupby(values)]

assert changes(tuple(map(int,r[2:6])) for r in states) == [
    (1,0,0,0), (0,1,0,0), (0,0,1,0), (0,0,0,1), (0,0,0,0)]
assert changes(sum(map(int,r[2:6])) for r in states) == [1,0]
assert changes(int(r[6]) for r in states) == [2,3,2,3]
assert changes(r[7] for r in states) == ['VINE','HERBS','VINE','GOLD','VINE']
assert changes(r[10] for r in states) == ['false','true','false']
restocked = [r for r in states if 220 <= int(r[0]) <= 320]
assert all(r[3:] == ['1','0','0','2','VINE','true','true','false'] for r in restocked)
assert states[-1][5:] == ['0','3','VINE','true','true','false']
print('Refill remained in barrel for at least', int(restocked[-1][1])-int(restocked[0][1]),
      'world ticks. Replanting triggered one feed. Three berries and a cutting retained.')
