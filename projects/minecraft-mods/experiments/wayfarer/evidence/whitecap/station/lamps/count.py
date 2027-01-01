"""Count only finished transformations, including the hand cursor and installed lantern."""
from pathlib import Path
import gzip, sys, json
from itertools import groupby

root=Path(__file__).resolve().parent

def check(n):
    with gzip.open(root/f't{n}.txt.gz','rt',encoding='utf-8') as stream:
        log=[s.split()[2:] for s in stream if s.strip()]
    get=lambda key:[t[1:] for t in log if t[0]==key]
    def runs(rows,col):
        return [(value,next(g)[0]) for value,g in groupby(rows,key=lambda p:p[col])]
    print(n,'failures',get('FAIL')[:4])
    inventory,counters,walk=get('shop'),get('work'),get('way')
    assert len(inventory)==len(counters)==len(walk)>700
    print(len(walk),'ticks from',walk[0][0],'through',walk[-1][0])
    for name,series,idx in [('torch recipe',counters,1),('torch request',counters,2),('lantern request',inventory,10),
                           ('hung',counters,3),('light',counters,4),('barrel',inventory,2),
                           ('iron and torches',inventory,4),('fuel',inventory,6),('ground',walk,6)]:
        print(name,runs(series,idx)[:18])
    read=lambda fn:json.loads((root/f'{fn}{n}.json').read_text(encoding='utf-8'))
    end=read('shore')
    print('mounted',end['ceiling'][7])
    print([[(e['id'],e['Count']) for e in c['data']['Items']] for c in end['cabinet']])
    totals=[]
    for i,(r,c,w) in enumerate(zip(inventory,counters,walk)):
        assert int(r[0])==int(inventory[0][0])+i and c[0]==r[0]==w[0]
        assert w[2:9]==['2','2','false','false','true','20.0','true'],w
        a=[list(map(int,s.split('/'))) for s in r[1:7]]
        torches,iron,lamps,coal,sticks,presses,wheels=map(sum,zip(*a))
        assert c[5]=='0' or c[6]=='true'
        torches+=int(c[5])
        lamps+=int(c[3]=='true')
        assert presses==wheels==0 and r[7:10]==['true']*3
        assert iron+8*lamps==32 and coal==sticks and torches+lamps==7+4*(3-coal),(r,c)
        totals.append((lamps,3-coal))
    print('made',[(k,inventory[next(g)[0]][0]) for k,g in groupby(enumerate(totals),key=lambda pair:pair[1])])
    assert [v for v,g in groupby(totals)]==[(1,0),(1,1),(1,2),(2,2)]
    assert runs(counters,4)==[('9','10651'),('12','11638')]
    assert runs(inventory,2)==[('0/0/1/0/0/0/0','10651'),('0/0/0/0/0/0/0','10759'),('0/0/1/0/0/0/0','11818')]
    assert inventory[-1][2]=='0/0/1/0/0/0/0' and inventory[-1][4]=='8/16/0/0/0/0/0'
    assert all([v for v,t in runs(a,j)]==['false','true'] for a,j in [(counters,1),(counters,2),(counters,3),(inventory,10)])
    assert end['ceiling'][7]['Name']=='minecraft:lantern' and end['ceiling'][7]['Properties']['hanging']=='true'
    assert end['crossing']==['minecraft:air']*24
    for idx,product,minimum in [(1,'lantern',1),(3,'torch',4)]:
        bed=end['cabinet'][idx]['data']
        assert bed['Recipe']=='minecraft:'+product and bed['Minimum']==minimum and bed['Call']==1
        assert not bed['Items'] and not bed['Parked']
    assert end['cabinet'][3]['data']['Dish']==1
    mid=end['cabinet'][2]['data']
    sample,=[e for e in mid['Items'] if e['id']=='minecraft:torch']
    assert sample['Count']==8 and mid['Clips']==1<<sample['Slot']
    assert [{e['id']:e['Count'] for e in stop['data']['Items']} for stop in end['cabinet']]==[
        {'minecraft:lantern':1},{},{'minecraft:iron_nugget':16,'minecraft:torch':8},{},
        {'minecraft:coal':1,'minecraft:stick':1}]
    before=json.loads((root/'t81.json').read_text(encoding='utf-8'))
    after=read('t')
    assert after['bridge']==before['bridge'] and after['bridge']['Length']==2
    assert read('ship')['mode']==0
    assert not get('FAIL') and len((root/f'items{n}.txt').read_text().splitlines())==1
    print('Manual lesson, one reserve lamp, whole batch refill and stock passed')

if __name__=='__main__':
    for n in sys.argv[1:]:
        check(n)
