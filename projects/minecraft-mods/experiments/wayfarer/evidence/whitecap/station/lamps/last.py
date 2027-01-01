"""Give a partially filled press seven nuggets, wait, then feed the eighth one."""
from itertools import groupby
from pathlib import Path
import gzip,json

base=Path(__file__).resolve().parent
def read(name):
    return json.loads((base/(name+'.json')).read_text(encoding='utf-8'))

def check(n,strict):
    with gzip.open(base/f't{n}.txt.gz','rt',encoding='utf-8') as stream:
        events=[line.split()[2:] for line in stream if line.strip()]
    def data(key):
        return [r[1:] for r in events if r[0]==key]
    def changes(rows,col):
        return [(v,int(next(g)[0])) for v,g in groupby(rows,key=lambda r:r[col])]
    stock,press,walk,ship,menu=map(data,('shop','work','way','cargo','access'))
    print('Trial',n,'failures',data('FAIL')[:3])
    print(len(walk),'ticks',walk[0][0],walk[-1][0])
    for label,rows,col in [('player',stock,1),('barrel',stock,2),('press',stock,3),('tray',stock,4),('open',menu,2)]:
        print(label,changes(rows,col))
    assert len(stock)==len(press)==len(walk)==len(ship)==len(menu)>540
    total=[]
    for i,(s,p,w,c,m) in enumerate(zip(stock,press,walk,ship,menu)):
        assert s[0]==p[0]==w[0]==c[0]==m[0] and int(s[0])==int(stock[0][0])+i
        assert w[2:9]==['2','2','false','false','true','20.0','true']
        assert p[1:6]==['true','true','true','12','0']
        assert s[7:]==['true']*4 and s[5:7]==['0/0/0/0/0/0/0','0/0/0/1/1/0/0']
        assert c[1:]==['1','true','2'] and m[3]=='true'
        cells=[list(map(int,col.split('/'))) for col in s[1:7]]
        torches,iron,lamps,coal,sticks,benches,trays=map(sum,zip(*cells))
        lamps+=1+int(c[1])  # first lamp overhead plus quota on board
        assert (torches+lamps,iron+8*lamps,coal,sticks,benches,trays)==(15,40,1,1,0,0)
        assert cells[0][2]==2 and cells[3][0]==5 and cells[3][2]==0
        total.append((int(s[0]),cells[0][1],cells[1][1],cells[2][1],lamps))
    hand,quay,bed,made=[changes(total,j) for j in range(1,5)]
    print('Hand',hand,'quay',quay,'press',bed,'made',made)
    if n==85:
        assert [v for v,t in hand]==[0,7,8,1] and [v for v,t in quay]==[8,1,0]
        assert [v for v,t in bed]==list(range(8)) and [v for v,t in made]==[4]
        assert int(walk[-1][0])-bed[-1][1]>=550
        assert any('请换空碟' in ''.join(e) for e in data('notice'))
        assert data('FAIL')==[['one','each']]
        assert read('route84')==read('route85')
        assert read('shore85')['cabinet'][2]['data']['Front']==1
        assert read('shore84')['cabinet'][2]['data']['Front']==3
        hand_iron=[item for item in read('t85')['player'] if item['id']=='minecraft:iron_nugget']
        assert hand_iron==[{'Slot':6,'id':'minecraft:iron_nugget','Count':1}]
        desk=read('shore85')['cabinet'][1]['data']['Items']
        assert sorted((e['id'],e['Count']) for e in desk)==[('minecraft:iron_nugget',1)]*7+[('minecraft:torch',1)]
        assert not strict, 'T85 failed delivery, the last nugget stayed in the inventory'
        print('Retained the failed placement and the occupied tray message')
        return
    assert not data('FAIL') and n in (86,87)
    assert [v for v,t in hand]==[1,0] and [v for v,t in quay]==[0]
    assert [v for v,t in made]==[4,5] and [v for v,t in bed]==[7,8,0]
    last=hand[-1][1]
    done=made[1][1]
    delivered=changes(stock,2)[-1][1]
    print('last',last,'made',done,'delivered',delivered)
    assert last<=bed[1][1]<=done<=delivered<int(walk[-1][0])-90
    assert [v for v,t in changes(stock,2)]==['0/0/0/0/0/0/0','0/0/1/0/0/0/0']
    before,after=read('route85'),read(f'route{n}')
    assert not before.pop('quay_items') and after.pop('quay_items')==[{'Slot':0,'id':'minecraft:lantern','Count':1}]
    assert before==after
    start,stop=read('shore85'),read(f'shore{n}')
    assert start['ceiling']==stop['ceiling'] and start['crossing']==stop['crossing']
    for i in (1,3):
        a,b=(obj['cabinet'][i]['data'] for obj in (start,stop))
        assert all(a[k]==b[k] for k in ('Pattern','Recipe','Minimum','Call')) and not b['Items']
    assert read('t84')['player']==read(f't{n}')['player']
    assert len((base/f'items{n}.txt').read_text().splitlines())==1
    if n==87:
        assert read('route86')==read('route87')
        ref=read('shore86')
        for station in (ref,stop):
            for cell in station['cabinet']:
                for key in ('Time','Clock'):
                    cell['data'].pop(key,None)
        assert ref==stop
    print('One new lantern, same orders and same route')

if __name__=='__main__':
    import sys
    strict='--trace' not in sys.argv[1:]
    for n in sys.argv[1:]:
        if n.isdigit():
            check(int(n),strict)
