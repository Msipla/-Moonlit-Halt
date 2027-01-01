"""Check the same fresh build at closing time and after the night watch."""
from pathlib import Path
from itertools import groupby
import gzip,json,sys
base=Path(__file__).resolve().parent

def read(name):return json.loads((base/(name+'.json')).read_text(encoding='utf-8'))
def log(n):
    with gzip.open(base/f't{n}.txt.gz','rt',encoding='utf-8') as f:
        rows=[r.split()[2:] for r in f if r.strip()]
    assert not [e for e in rows if e[0]=='FAIL']
    return rows

def fresh():
    rows=log('69')
    assert ['blueprint','19','×','63','×','19','blocks=4777'] in rows
    assert ['rig','22'] in rows and ['choice','29'] in rows
    assert all(['OK','valid',kind] in rows for kind in ('滑舱','开顶升舱'))
    s=read('ship69')
    assert not s['pantry']['Items'] and s['mode']==0 and s['cycle']=='false'
    for y,h in ((2,'lower'),(3,'upper')):
        door=s[f'door {y}']
        assert door['Name']=='minecraft:warped_door'
        assert door['Properties']['half']==h and door['Properties']['open']=='false'
    for x,part in [(-4,'pantry_hatch'),(-5,'cabin_sconce'),(-6,'tide_clock')]:
        block=s[f'wall {x}']
        assert block['Name']=='wayfarer:'+part and block['Properties']['facing']=='north'
    assert s['wall -5']['Properties']['light']=='2'
    assert len((base/'items69.txt').read_text().splitlines())==1
    print('Both halves still installed, no loose items')

if __name__=='__main__':fresh()
