"""One lit quay post, one spare on hand, one replacement only after withdrawal."""
import gzip,json
from pathlib import Path
base=Path(__file__).resolve().parent
load=lambda n: json.loads((base/f't{n}.json').read_text())
before,after=load(60),load(63)
for key in ('player','bridge','post','quay','plate','clear'):
    assert after[key]==before[key],key
assert before['rod']['Items']==after['rod']['Items']
assert before['press']['contents']['Pattern']==after['press']['contents']['Pattern']
desk=after['press']['contents']
assert desk['Recipe']=='minecraft:lantern' and desk['Call'] and desk['Minimum']==1 and desk['Step']==0
assert not desk.get('Items') and not after['wheel']['contents'].get('Items')
assert after['barrel']['contents']['Items']==[{'id':'minecraft:lantern','Slot':0,'Count':1}]
with gzip.open(base/'t63.txt.gz','rt',encoding='utf8') as f:
    data=[s.split()[2:] for s in f if s.strip()]
bad=[e for e in data if e[0]=='FAIL']
assert not bad,bad
stock=[e for e in data if e[0]=='stock']
walk=[e for e in data if e[0]=='walk']
assert all(e[10:]==['1','1','1','海盐面包'] for e in walk)
assert walk[-1][7:10]==['true','0','false']
times=[]
for e in stock:
    quay,bag,wheel,press,barrel=columns=[tuple(map(int,v.split('/'))) for v in e[3:8]]
    assert e[-1]=='true'
    iron,torches,lamps=map(sum,zip(*columns))
    assert iron==8*torches and torches+lamps==2,e
    if e[-2]!='true':continue
    if not times:
        assert wheel==(8,1,0) and barrel==(0,0,1) and bag==(0,0,0)
        times.append(int(e[2]))
    if len(times)==1:
        assert wheel==(8,1,0)
        if bag[2]==1 and barrel[2]==0:times.append(int(e[2]))
    if len(times)==2 and sum(wheel)<9:times.append(int(e[2]))
    if len(times)==3 and barrel[2]==1 and bag[2]==1:times.append(int(e[2]))
assert len(times)==4 and times[1]-times[0]>=80 and times[2]>=times[1] and times[3]>times[2],times
print('full and enabled, withdrawn, first feed, replenished',times)
print('walk samples, not grounded',len(walk),sum(e[6]!='true' for e in walk))
