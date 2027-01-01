"""Check the same fresh build at closing time and after the night watch."""
from pathlib import Path
from itertools import groupby
import gzip,json,sys
base=Path(__file__).resolve().parent

def read(name,folder=base):return json.loads((folder/(name+'.json')).read_text(encoding='utf-8'))
def log(n,folder=base):
    with gzip.open(folder/f't{n}.txt.gz','rt',encoding='utf-8') as f:
        rows=[r.split()[2:] for r in f if r.strip()]
    assert not [e for e in rows if e[0]=='FAIL']
    return rows

def fresh(n='69',folder=base):
    rows=log(n,folder)
    assert ['blueprint','19','×','63','×','19','blocks=4777'] in rows
    assert ['rig','22'] in rows and ['choice','29'] in rows
    assert all(['OK','valid',kind] in rows for kind in ('滑舱','开顶升舱'))
    s=read('ship'+n,folder)
    assert not s['pantry']['Items'] and s['mode']==0 and s['cycle']=='false'
    for y,h in ((2,'lower'),(3,'upper')):
        door=s[f'door {y}']
        assert door['Name']=='minecraft:warped_door'
        assert door['Properties']['half']==h and door['Properties']['open']=='false'
    for x,part in [(-4,'pantry_hatch'),(-5,'cabin_sconce'),(-6,'tide_clock')]:
        block=s[f'wall {x}']
        assert block['Name']=='wayfarer:'+part and block['Properties']['facing']=='north'
    assert s['wall -5']['Properties']['light']=='2'
    assert len((folder/f'items{n}.txt').read_text().splitlines())==1
    print('Both halves still installed, no loose items')

def overnight():
    rows=log('70')
    night=[e[1:] for e in rows if e[0]=='night']
    assert len(night)==int(night[-1][0])-int(night[0][0])+1
    assert all(int(e[0])==int(night[0][0])+i for i,e in enumerate(night))
    for i in (3,4,5,9,15,16,17,18,20,21):
        print(i,[(k,next(g)[0]) for k,g in groupby(night,key=lambda r:r[i])][:15])
    print('ticks',len(night),'day',night[0][2],night[-1][2])
    assert int(night[0][2])>=13600 and int(night[0][2])<24000<=int(night[-1][2])
    assert all(r[11]=='true' and r[16]=='true' and r[18]=='20.0' and r[21]=='false' for r in night)
    assert all(int(r[19])+int(r[20])==7 for r in night)
    assert [k for k,g in groupby(night,key=lambda r:r[20])]==['0','7','0']
    assert [k for k,g in groupby(night,key=lambda r:r[9])]==['false','true','false']
    assert all(r[10]==r[9] for r in night)
    sleep=[r for r in night if r[9]=='true']
    assert all(r[20]=='7' for r in sleep)
    assert night[0][3:9]==['1111','00','2']*2 and night[-1][3:9]==['0000','11','0']*2
    assert any(r[0]=='OK' and r[1:]==['at','helm'] for r in rows)
    assert all(r[15]=='true' for r in night)
    assert len(sleep)==100
    assert [(k,next(g)[0]) for k,g in groupby(night,key=lambda r:r[17])]==[('true','3633'),('false','4045')]
    assert any(r[:6]==['RMB','1103','-28669952,','120,','12290036','up'] for r in rows)
    print('sleep',len(sleep),'ticks')
    a,b=read('t69'),read('t70')
    for data in (a,b):
        data.pop('time')
        data.pop('pos')
        data['wheel']['contents'].pop('Clock')
        data['press']['contents'].pop('Time')
    assert a==b
    u,v=read('ship69'),read('ship70')
    for k in ('spawn','mode','pantry'):assert u[k]==v[k],k
    for k in ('door 2','door 3'):
        assert u[k]['Properties']['open']=='false'
        u[k]['Properties']['open']='true'
        assert u[k]==v[k]
    assert not v['pantry']['Items'] and v['cycle']=='true'
    assert len((base/'items70.txt').read_text().splitlines())==1
    print('All seven returned through the hatch, no drops, original spawn')
    # Keep both failures explicit even if the inventory matches.
    minima=[]
    for tag in ('entry','arrival'):
        heights=[float(r[3].strip(',')) for r in rows if r[0]==tag]
        print(tag,'min',min(heights),'last',heights[-1])
        minima.append(min(heights))
        assert min(heights)<65 and heights[-1]==72
    print('FAIL first load dropped below deck, recovered twice. FAIL door still open.')
    if '--accept' in sys.argv:
        assert min(minima)>=71.9 and night[-1][17]=='true','Cold entry and reseal required'
if __name__=='__main__':
    for n in [arg for arg in sys.argv[1:] if arg!='--accept'] or ['69','70']:
        {'69':fresh,'70':overnight}[n]()
