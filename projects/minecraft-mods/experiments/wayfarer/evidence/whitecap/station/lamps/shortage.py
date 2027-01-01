"""Repeat the pickup after reload. Test the open barrel and an exhausted input separately."""
from pathlib import Path
from itertools import groupby
import gzip,json,sys

root=Path(__file__).resolve().parent

def replay(n):
    with gzip.open(root/f't{n}.txt.gz','rt',encoding='utf-8') as f:
        events=[r.split()[2:] for r in f if r.strip()]
    get=lambda key:[e[1:] for e in events if e[0]==key]
    def runs(rows,i):
        return [(k,int(next(g)[0])) for k,g in groupby(rows,key=lambda r:r[i])]
    print(n,'failures',get('FAIL')[:5])
    stock,order,way,ship,access=[get(tag) for tag in ('shop','work','way','cargo','access')]
    assert len(stock)==len(order)==len(way)==len(ship)==len(access)>1000
    print(len(stock),stock[0][0],stock[-1][0],'day',access[0][1],access[-1][1])
    for name,series,i in [('barrel screen',access,2),('in hand',access,3),('ship',ship,1),
            ('quay',stock,2),('press',stock,3),('dish',stock,4),('bridge',way,3),
            ('aboard',way,4),('signal',way,2),('ground',way,6)]:
        print(name,runs(series,i)[:15])
    for i,(s,t,w,c,a) in enumerate(zip(stock,order,way,ship,access)):
        assert s[0]==t[0]==w[0]==c[0]==a[0] and int(s[0])==int(stock[0][0])+i
        assert int(a[1])==int(access[0][1])+i
        assert w[2]=='2' and w[5]=='false' and w[7:9]==['20.0','true']
        if w[4]=='false':assert w[3]=='2'
        assert t[1:6]==['true','true','true','12','0'] and c[2]=='true'
        assert s[7:]==['true']*4 and s[5:7]==['0/0/0/0/0/0/0','0/0/0/1/1/0/0']
        all_items=[list(map(int,k.split('/'))) for k in s[1:7]]
        torches,iron,lamps,coal,sticks,presses,wheels=map(sum,zip(*all_items))
        assert int(c[3])==1+int(a[3]=='true')==all_items[0][2]
        assert (torches,iron,lamps+1+int(c[1]),coal,sticks,presses,wheels)==(11,0,4,1,1,0,0)
    open_runs=runs(access,2)
    assert [v for v,t in open_runs]==['false','true','false','true','false']
    ship_runs=runs(ship,1)
    assert [v for v,t in ship_runs]==['1','0','1']
    take,receive=ship_runs[1][1],ship_runs[2][1]
    assert runs(access,3)==[('false',int(stock[0][0])),('true',take)]
    assert open_runs[1][1]<take<=open_runs[2][1]-90
    assert open_runs[2][1]<=receive<open_runs[3][1]
    assert runs(stock,2)==[('0/0/1/0/0/0/0',int(stock[0][0])),('0/0/0/0/0/0/0',receive)]
    print('Open wait',open_runs[2][1]-take,'closed wait',receive-open_runs[2][1],'dry stock',int(stock[-1][0])-receive+1)
    assert [v for v,t in runs(way,3)]==['0','-1','2']
    assert [v for v,t in runs(way,4)]==['true','false']
    read=lambda k:json.loads((root/(k+'.json')).read_text(encoding='utf-8'))
    old,now=read('route83'),read('route'+n)
    assert old.pop('quay_items')==[{'id':'minecraft:lantern','Count':1,'Slot':0}]
    assert now.pop('quay_items')==[] and old==now
    assert read('t'+n)['bridge']['Length']==2 and read('ship'+n)['mode']==0
    pier=read('shore'+n)
    assert pier['ceiling'][7]['Name']=='minecraft:lantern' and pier['crossing']==['minecraft:air']*24
    assert runs(stock,3)==[('0/0/0/0/0/0/0',14387),('1/0/0/0/0/0/0',14660)]
    assert runs(stock,4)==[('6/0/0/0/0/0/0',14387),('5/0/0/0/0/0/0',14660)]
    assert [v for v,t in runs(way,6)]==['true']
    tray=pier['cabinet'][1]['data']
    assert tray['Items']==[{'Slot':4,'id':'minecraft:torch','Count':1}]
    assert tray['Call']==1 and tray['Minimum']==1
    assert read('ship'+n)['day']>=37680 and sum(item['Count'] for item in read('t'+n)['player']
                                                  if item['id']=='minecraft:lantern')==2
    assert not get('FAIL') and len((root/f'items{n}.txt').read_text().splitlines())==1
    print('Partial load accounted for and delivery waited for close')

if __name__=='__main__':
    for number in sys.argv[1:]:
        replay(number)
