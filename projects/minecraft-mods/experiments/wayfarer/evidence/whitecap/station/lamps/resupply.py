"""A starboard barrel, a lamp overhead, one sample in the offhand and a new reserve."""
from pathlib import Path
from itertools import groupby
import sys,json,gzip

base=Path(__file__).resolve().parent
def replay(n):
    with gzip.open(base/f't{n}.txt.gz','rt',encoding='utf-8') as f:
        events=[r.split()[2:] for r in f if r.strip()]
    data=lambda tag:[r[1:] for r in events if r[0]==tag]
    samples,station,walk,ship=map(data,['shop','work','way','cargo'])
    runs=lambda rows,i:[(v,next(g)[0]) for v,g in groupby(rows,key=lambda e:e[i])]
    print(n,'failures',data('FAIL')[:4])
    print('ticks',len(samples),samples[0][0],samples[-1][0])
    for name,series,i in [('deck',ship,1),('sample',ship,2),('hand',ship,3),('supply',samples,2),
                           ('signal',walk,2),('bridge',walk,3),('aboard',walk,4),('feet',walk,6)]:
        print(name,runs(series,i)[:10])
    assert len(samples)==len(station)==len(walk)==len(ship)>800
    print('off ground',[(w[0],w[9],w[10]) for w in walk if w[6]!='true'][:8])
    total=[]
    for i,(row,lights,way,cargo) in enumerate(zip(samples,station,walk,ship)):
        assert int(row[0])==int(samples[0][0])+i and row[0]==lights[0]==way[0]==cargo[0]
        assert way[2]=='2' and way[5]=='false' and way[7:9]==['20.0','true']
        if way[4]=='false':assert way[3]=='2'
        assert lights[1:6]==['true','true','true','12','0']
        assert row[7:]==['true']*4 and row[5:7]==['0/0/0/0/0/0/0','0/0/0/1/1/0/0']
        cells=[tuple(map(int,t.split('/'))) for t in row[1:7]]
        torches,iron,lamps,coal,sticks,press,wheel=map(sum,zip(*cells))
        assert int(cargo[3])==int(cargo[2]=='true')==cells[0][2]
        lamps+=1+int(cargo[1])
        assert (iron+8*lamps,torches+lamps,coal,sticks,press,wheel)==(32,15,1,1,0,0),row
        total.append(lamps)
    print('Lamps',[(v,samples[next(g)[0]][0]) for v,g in groupby(enumerate(total),key=lambda e:e[1])])
    assert [v for v,g in groupby(total)]==[2,3,4]
    assert [v for v,t in runs(ship,1)]==['0','1']
    assert [v for v,t in runs(ship,2)]==['false','true']
    assert [v for v,t in runs(walk,3)]==['2','-1','0']
    assert [v for v,t in runs(walk,4)]==['false','true']
    empty,one='0/0/0/0/0/0/0','0/0/1/0/0/0/0'
    changes=runs(samples,2)
    assert [v for v,t in changes]==[one,empty,one,empty,one]
    assert changes[1][1]==runs(ship,2)[1][1] and changes[3][1]==runs(ship,1)[1][1]
    read=lambda name:json.loads((base/(name+'.json')).read_text(encoding='utf-8'))
    prior,after=read('route82'),read('route'+n)
    lamp={'id':'minecraft:lantern','Count':1}
    assert prior['ship_items']==prior['offhand']==[] and prior['offsets']==[None,None]
    assert not any(prior['barrels_match']) and all(after['barrels_match'])
    assert after['owner'] and after['routed'] and after['quota']==lamp
    assert after['offsets']==[{'X':0,'Y':0,'Z':3}]*2
    assert prior['quay_items']==after['quay_items']==after['ship_items']==[dict(lamp,Slot=0)]
    assert after['offhand']==[dict(lamp,Slot=-106)]
    island=read('shore'+n)
    assert island['ceiling'][7]['Name']=='minecraft:lantern'
    assert island['crossing']==['minecraft:air']*24
    assert island['cabinet'][2]['data']['Items'][0]['Count']==6
    assert read('t'+n)['bridge'] is None and read('ship'+n)['mode']==0
    assert not data('FAIL') and len((base/f'items{n}.txt').read_text().splitlines())==1
    print('One transfer, shelf refilled, receipt and stow matched')

if __name__=='__main__':
    for n in sys.argv[1:]:
        replay(n)
