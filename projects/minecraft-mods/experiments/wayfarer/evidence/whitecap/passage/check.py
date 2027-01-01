"""Reproduce the measured voyage, retaining the one-step gangway as a failed target."""
from itertools import groupby
from math import dist
import json
from ledger import clock, events, base as folder, series

items = events(39)
data = [e[1:] for e in items if e[0]=='sea']
assert len(data) == 1943 and [int(r[0]) for r in data] == list(range(8637,10580))
assert [e for e in items if e[0]=='FAIL'] == [['FAIL','bridge','relocked']]
assert [e[2] for e in items if e[0]=='arrive'] == (
    'dining galley aisle door depart away walk cross oven meal back mid port return '
    'in through turn counter pass aft cargo landing').split()
assert [e[-1] for e in items if e[0]=='press'] == ['true']*6
assert all(r[9:11]==['true','20.0'] and r[15]=='1' and int(r[16])+int(r[17])==2 for r in data)
assert series(data,16)==[('1',109),('2',726),('1',763)]
assert series(data,11)==[('false',109),('true',481),('false',1047),('true',1156),('false',1866)]
assert series(data,13)==[('0',109),('1',1906)]
assert any('第 2 格未伸出' in ' '.join(e) for e in items)
stops = []
for moving,group in groupby(data, key=lambda r:r[11]=='true'):
    part = list(group)
    if not moving:
        stops.append(tuple(float(part[-1][i]) for i in (2,4)))
assert all(dist(a,b)<.001 for a,b in zip(stops,[(.478,-31.087),(.496,-119.228),(.497,-31.768)]))
print('Stops',stops,'XZ offset',dist(stops[0],stops[-1]))
for low,high in ((725,762),(1480,1740)):
    frames = [r for r in data if low <= int(r[1]) <= high]
    assert all(r[11]=='true' and r[12]=='false' for r in frames)
    def deviation(i):
        points = [tuple(map(float,r[i:i+3])) for r in frames]
        return max(dist(points[0],v) for v in points)
    print(low, high, len(frames), 'local drift', deviation(6), 'ship displacement', deviation(2))
    assert deviation(6)<.1 and deviation(2)>7
for name in ['start','frame']:
    clock(name,[e for e in items if e[0]==name])
clock('start after site check',[e for e in items if e[0]=='start' and int(e[1])>=8637])
before = json.loads((folder.parent/'market/joint/t38-after.json').read_text())
after = json.loads((folder/'t39-after.json').read_text())
assert before['player']==after['player']
assert before['plate']['Serving']==after['plate']['Serving']
assert before['wheel']['Items']==after['wheel']['Items']
assert after['rider']['LastShipId']==3 and after['bridge']['Length']==1
print('Returned with the same cargo, only one step deployed')
