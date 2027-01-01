"""Match measured endpoints and material flow, keeping client and server clocks separate."""
from pathlib import Path
from itertools import groupby
from math import dist
import gzip,json,sys
root=Path(__file__).resolve().parent

def test(n,folder=None):
    if folder is None:folder=root/'crossing19' if n=='69' else root
    with gzip.open(folder/f't{n}.txt.gz','rt',encoding='utf-8') as f:
        events=[r.split()[2:] for r in f if r.strip()]
    bad=[e for e in events if e[0]=='FAIL']
    assert not bad,bad[:3]
    after=json.loads((folder/f't{n}.json').read_text())
    desk=after['press']['contents']
    old=desk['Recipe']=='minecraft:lantern'
    assert after['clear'] and all(after[k]['state']['Properties']['facing']==want for k,want in
        [('press','west'),('wheel','west'),('barrel','north')])
    assert all(not after[k]['contents'].get('Items') for k in ['press','wheel','barrel'])
    assert desk['Step']==0 and not desk.get('Call') and not desk['Parked']
    first,second,count=('iron_nugget','torch',8) if old else ('coal','stick',1)
    product,batch=('lantern',1) if old else ('torch',4)
    assert desk['Recipe']=='minecraft:'+product
    pattern=['minecraft:air']*9
    for slot in ([0,1,2,3,5,6,7,8] if old else [1]):pattern[slot]='minecraft:'+first
    pattern[4]='minecraft:'+second
    assert desk['Pattern']==pattern,desk['Pattern']
    assert after['post']['Name']=='minecraft:'+product
    bag={r['id']:r['Count'] for r in after['player']}
    assert bag['minecraft:'+product]==2*batch-1 and bag['wayfarer:link_rule']==1
    if old:
        assert bag['minecraft:cooked_salmon']==bag['minecraft:glow_berries']==1
        assert after['quay']['Items'][0]['id']=='minecraft:bread' and len(after['quay']['Items'])==1
        assert after['plate']['Serving']['id']=='minecraft:cooked_salmon'
        assert after['rod']['Items'][0]['tag']['Damage']==2
    else:assert not after['quay'].get('Items')
    walk=[e for e in events if e[0]=='walk']
    assert [int(e[1]) for e in walk]==list(range(int(walk[0][1]),int(walk[-1][1])+1))
    points=[list(map(float,e[3:6])) for e in walk]
    spans=[int(k) for k,_ in groupby(e[8] for e in walk if e[9]=='false')]
    assert spans==[0,2,0,2,0],spans
    assert walk[-1][7]=='true' and walk[-1][9]=='false'
    if old:assert all(e[10:]==['1','1','1','海盐面包'] for e in walk)
    stock=[e for e in events if e[0]=='stock']
    seen=set()
    for e in stock:
        quay,bag,wheel,press,barrel=[tuple(map(int,v.split('/'))) for v in e[3:8]]
        a,b,total=map(sum,zip(quay,bag,wheel,press,barrel))
        made=total+int(e[-1]=='true')
        assert made%batch==0 and a+count*(made//batch)==count*2 and b+made//batch==2,e
        if barrel[2]==batch and made==batch and e[-2]=='false':seen.add('manual')
        if wheel[:2]==(count,1) and e[-2]=='true':seen.add('call')
        if barrel[2]==2*batch and e[-2]=='true':seen.add('repeat')
    assert seen=={'manual','call','repeat'},seen
    print('T'+n,desk['Recipe'],len(walk),'samples,',len(set(e[2] for e in walk)),'server ticks')
    print('path',round(sum(dist(a,b) for a,b in zip(points,points[1:])),2),'max step',max(dist(a,b) for a,b in zip(points,points[1:])))
    print('Y',min(y for x,y,z in points),max(y for x,y,z in points),'airborne',sum(e[6]!='true' for e in walk))
    print('stock changes',len(stock),'spans',spans,'RMB',sum(e[0]=='RMB' for e in events))

if __name__=='__main__':
    for n in sys.argv[1:]:test(n)
