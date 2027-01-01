"""Follow one crafted lantern all the way from the returning ship into the water."""
import gzip, json, sys
from itertools import groupby
from pathlib import Path

root=Path(__file__).resolve().parent

def replay(n):
    with gzip.open(root/f't{n}.txt.gz','rt',encoding='utf8') as f:
        events=[r.split()[2:] for r in f if r.strip()]
    get=lambda name:[r[1:] for r in events if r[0]==name]
    read=lambda name:json.loads((root/f'{name}{n}.json').read_text(encoding='utf8'))
    pier=get('pier')
    water=get('tide')
    result=read('ladder')
    print('errors',get('FAIL'))
    assert not get('FAIL') and len(water)>500
    assert [r[0] for r in pier]==[r[0] for r in water]
    assert [int(r[0]) for r in pier]==list(range(int(pier[0][0]),result['time']))
    assert all(p[3]=='2' and p[5:8]==['0','2','5'] for p in pier)
    assert all(w[5]=='20.0' and w[14:16]==['true','true'] for w in water)
    assert [r[1:3] for r in get('split')]==[['0','1'],['54','0']]
    assert [r[1:5] for r in get('RMB')]==[['-28669943,','121,','12290064','north'],['16,','68,','-92','down']]
    assert [r[0] for r in get('OK')]==['aboard','ashore','carried','mooring','ashore']
    assert [k for k,_ in groupby(r[1] for r in pier)]==['false','true','false']
    # Each end-of-tick sample covers the barrel, cursor, first hotbar slot and the hanging lantern.
    stock=[(int(p[4]),int(p[8]),int(w[13]),int(w[10]=='true')) for p,w in zip(pier,water)]
    assert [k for k,_ in groupby(stock)]==[(2,0,0,0),(1,1,0,0),(1,0,1,0),(1,0,0,1)]
    assert all(sum(s)==2 for s in stock)
    wet=next(i for i,w in enumerate(water) if w[7]=='true')
    mount=next(i for i,w in enumerate(water) if w[10]=='true')
    climb=next(i for i,w in enumerate(water) if w[9]=='true' and i>mount)
    assert wet<mount<climb and water[mount][8]=='true'
    assert min(int(w[6]) for w in water)>0 and water[-1][6:9]==['300','false','false']
    assert result['feet'][1]==70 and result['mode']==0
    assert result['lamp']=={'Name':'minecraft:lantern','Properties':{'waterlogged':'true','hanging':'true'}}
    assert result['beam']['Name']=='minecraft:spruce_planks'
    assert [s['Name'] for s in result['ladder']]==['minecraft:ladder']*2
    assert [s['Properties']['waterlogged'] for s in result['ladder']]==['true','false']
    assert all(int(water[wet][i])<int(water[-1][i]) for i in (11,12,16))
    before=json.loads((root.parent/'lamps'/'route89.json').read_text())
    before['ship_items'][0]['Count']=1
    assert before==read('route')
    assert len((root/f'items{n}.txt').read_text().splitlines())==1
    print('wet, mount, climb',water[wet][0],water[mount][0],water[climb][0])
    print('min air',min(int(w[6]) for w in water),'ladder',water[wet][11:13],water[-1][11:13])

if __name__=='__main__':
    replay(sys.argv[1])
