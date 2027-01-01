"""Replay sampled states for a specific old-world round trip. No mod required."""
from itertools import groupby
from math import dist
from pathlib import Path

def rows(number):
    lines=Path(__file__).with_name(f't{number}.txt').read_text(encoding='utf8').splitlines()
    events=[line.split()[2:] for line in lines]
    assert not [event for event in events if event[0]=='FAIL']
    return events

def changes(values):
    return [value for value,_ in groupby(values)]

events=rows(34)
data=[event[1:] for event in events if event[0]=='row']
def seq(i):
    return changes(r[i] for r in data)

assert [int(r[0]) for r in data] == list(range(135,1780))
assert [e[2] for e in events if e[0]=='arrive']==(
    'bay open ashore awning first porch berries borrow turn steps fish rise corner give walk '
    'market in pier lamp fold cargo north lane cook dinner').split()
assert [e[0] for e in events if e[0] in ('cast','pull','catch')]==['cast','pull','catch']
assert any(e[0]=='catch' and e[2:]==['1','salmon','damage','1'] for e in events)
assert seq(7)==['true','false','true'] and seq(8)==['0','1','2','1','0']
assert seq(9)==['false','true','false','true','false']
assert seq(10)==['1','0','1'] and seq(11)==['0','1','0'] and seq(12)==['0','1']
assert all(int(r[10])+int(r[11])==1 and r[24]=='金梭' for r in data)
assert seq(13)==['false','true','false']
assert changes(tuple(map(int,r[14:18])) for r in data)==[
    (0,0,0,0),(1,0,0,0),(0,1,0,0),(0,0,1,0),(0,0,0,1)]
assert changes(tuple(map(int,r[18:21])) for r in data)==[(1,0,0),(0,1,0),(0,0,0)]
assert seq(21)==seq(22)==['false','true']
assert all(r[21]==r[22] and (r[16]=='1')==(r[23]=='true') for r in data)
assert all(r[8:10]==['2','false'] for r in data if 9.9<float(r[3])<12.1)
positions=[tuple(map(float,r[3:6])) for r in data]
gap=max(dist(a,b) for a,b in zip(positions,positions[1:]))
assert gap<.6 and min(p[1] for p in positions)>=68.99
print(len(data),'samples, 25 stops. Rod returned, salmon smoked. Longest sample gap in blocks',round(gap,4))
print('Travel in blocks',round(sum(dist(a,b) for a,b in zip(positions,positions[1:])),2),
      'World ticks represented',len({r[1] for r in data}))

events=rows(35)
plates=[e[1:] for e in events if e[0]=='plate']
assert [int(r[0]) for r in plates]==list(range(100,351))+list(range(355,1441,5))
assert all(r[5:9]==['1','1','金梭','true'] and float(r[9])>69 for r in plates)
assert changes(tuple(r[2:5]) for r in plates)==[
    ('1','0','false'),('0','1','false'),('0','1','true'),('1','0','false'),
    ('0','1','false'),('0','1','true')]
assert changes(tuple(r[10:12]) for r in plates)==[('true','true'),('false','false')]
tt=Path(__file__).with_name('meal').joinpath('times.txt').read_text().splitlines()
ns=[int(line.split()[1]) for line in tt]
assert len(ns)==1199 and all(a<b for a,b in zip(ns,ns[1:]))
print('Plate reloaded from player inventory and served twice, final cargo on counter. Recorded',
      len(ns),'frames over',round((ns[-1]-ns[0])*1e-9,3),'s')
