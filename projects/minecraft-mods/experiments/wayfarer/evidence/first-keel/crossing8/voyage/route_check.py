"""Independent check of SeaRun trace and all three closed barrel chunks. Python 3 + nbtlib."""
import csv,sys,os
from pathlib import Path
from collections import Counter
from portsaved_core import read
DIST=int(os.environ.get('TEST_DISTANCE','208'))
def validate(rows):
    assert rows and set(int(r['stage']) for r in rows)==set(range(5,13))
    prev=int(rows[0]['tick'])-1
    book=[4,6,0]
    events=[]
    unloads=[]
    id=int(rows[0]['id'])
    first=rows[0]
    vals=[]
    stop=None
    for r in rows:
        t,stage,age=int(r['tick']),int(r['stage']),int(r['age'])
        assert t==prev+1
        prev=t
        assert int(r['id'])==id and int(r['sample'])==7
        assert float(r['hp'])==20 and r['crew']=='true',(t,r)
        x,y,z=(float(r[k]) for k in 'xyz')
        vals.append((float(r['px'])-x,float(r['py'])-y,float(r['pz'])-z))
        moored=r['static']=='true' and r['moored']=='true'
        a,b,c=(int(r[k]) for k in ['awning','lantern','deck'])
        if (a<0,b<0)!=stop:
            stop=(a<0,b<0)
            unloads.append((t,*stop))
        if c!=book[2]:
            assert moored and c==book[2]+1 and stage in (6,10,12)
            if events:assert t-events[-1][0]>=8
            if stage==10:assert age>45 and abs(z+14.5+DIST)<=.75 and b>=0
            else:assert (stage==6 or age>40) and abs(z+14.5)<=.75 and a>=0
            book[int(stage==10)]-=1
            book[2]+=1
            events.append((t,stage,age,a,b,c))
        for n,v in enumerate([a,b,c]):
            assert v==book[n] or v==-1 and n<2,(t,n,book,r)
        assert sum(book)==10
        if stage==8 and age<=26:assert moored and int(r['bridge'])==2
        if stage in (9,10,11,12):assert int(r['bridge'])==0
    assert book==[0,3,7] and len(events)==7 and moored
    print('rows',len(rows),'ship',id,'stage counts',sorted(Counter(int(r['stage']) for r in rows).items()))
    print('complete chunk availability (tick, awning absent, lantern absent)',unloads)
    print('transfers (tick, stage, age, awning, lantern, deck)',events)
    for i,key in enumerate(['x','y','z']):
        positions=[v[i] for v in vals[25:]]
        print('crew minus barrel',key,'range',min(positions),max(positions),'spread',max(positions)-min(positions))
    for stage,k in [(6,'lantern'),(10,'awning'),(12,'lantern')]:
        assert any(int(r['stage'])==stage and r[k]=='-1' for r in rows),(stage,k)
    return id
def disk(world,id):
    def at(x,y,z):
        return next(be for be in read(world,x//16,z//16) if tuple(int(be[k]) for k in 'xyz')==(x,y,z))
    def quantity(items):
        n=0
        for item in items:
            assert item['id']=='minecraft:torch' and '白桅 · 夜泊' in item['tag']['display']['Name']
            n+=int(item['Count'])
        return n
    pos=[(12,70,-15),(12,70,-15-DIST),(-28669943,121,12290064)]
    ports=[at(x,y,z-3)['Freight'] for x,y,z in pos]
    stock=[quantity(at(*xyz)['Items']) for xyz in pos]
    assert stock==[0,3,7],stock
    for port in ports[:2]:
        assert int(port['Ship'])==id and list(port['Target'])==list(ports[2]['Seal'])
    assert quantity([ports[2]['Request']])==7
    import nbtlib
    player=nbtlib.load(world/'level.dat')['Data']['Player']
    assert quantity([item for item in player['Inventory'] if item['id']=='minecraft:torch'])==7
    print('disk',stock,'both targets match deck seal, request 7, player 7')
if __name__=='__main__':
    import gzip
    path=Path(sys.argv[1])
    with (gzip.open(path,'rt') if path.suffix=='.gz' else path.open()) as f:id=validate(list(csv.DictReader(f)))
    if len(sys.argv)>2:disk(Path(sys.argv[2]),id)
