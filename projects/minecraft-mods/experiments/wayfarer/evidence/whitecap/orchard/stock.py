"""Two independent restocks, starting on a saved, unfed vine in an empty pier."""
from pathlib import Path
from itertools import groupby

def changes(values):
    return [k for k, _ in groupby(values)]

rows = [r.split()[2:] for r in Path(__file__).with_name('t30.txt').read_text(encoding='utf8').splitlines()]
assert not any(r[0] == 'FAIL' for r in rows)
assert sum(r[0] == 'OK' for r in rows) == 7
assert [(int(r[1]), r[-1]) for r in rows if r[0]=='RMB'] == [
    (165, 'air'), (286, 'air'), (385, 'air'), (487, 'air')]
states = [r[1:] for r in rows if r[0]=='line']
assert [int(r[0]) for r in states] == list(range(140, 532))
assert changes(sum(map(int,r[2:6])) for r in states) == [2,1,0]
assert changes(int(r[2]) for r in states) == [2,1,0]
assert changes(int(r[6]) for r in states) == [2,3,4]
assert changes(r[7] for r in states) == ['VINE','GOLD','VINE','GOLD','VINE']
for i in (9,10,11):
    assert changes(r[i] for r in states) == ['false','true','false','true','false']
for i in (12,13,14):
    assert changes(r[i] for r in states) == ['true','false','true','false','true']
for phase in (140, 325, 515):
    assert all(r[3:6] == ['0']*3 and r[7:] ==
        ['VINE','true','false','false','false','true','true','true']
        for r in states if phase <= int(r[0]) <= phase+12)
print('Two refills without uprooting or hand feeding. Four fruit, vine retained, hopper enabled.')
