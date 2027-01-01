"""Verify the delivered manual inventory, not just the paired lights."""
from pathlib import Path
from itertools import groupby
from math import dist
import gzip,sys,json
root=Path(__file__).resolve().parent
def replay(n):
    with gzip.open(root/f't{n}.txt.gz','rt',encoding='utf-8') as f:
        rows=[r.split()[2:] for r in f if r.strip()]
    events=lambda tag:[r[1:] for r in rows if r[0]==tag]
    print('errors',events('FAIL')[:4])
    print('template',events('shore'),'voyage',events('nav'))
    r=events('trim')
    a=events('dock')
    if not r:return False
    assert all(int(line[0])==int(r[0][0])+i for i,line in enumerate(r))
    assert len(a)==len(r) and all(u[0]==v[0] for u,v in zip(a,r))
    def runs(rows,col):return [(val,next(g)[0]) for val,g in groupby(rows,key=lambda e:e[col])]
    print('ticks',len(r),r[0][0],r[-1][0])
    for name,col in [('docked',7),('sailing',4),('signal',1),('bridge',2),('shore stock',3)]:print(name,runs(a,col)[:16])
    for name,col in [('aboard',10),('water',11),('ground',12),('life',13),('sealed',14),('hand',16)]:print(name,runs(r,col)[:10])
    xyz=lambda t:tuple(map(float,t[4:7]))
    print('first',xyz(r[0]),'last',xyz(r[-1]),'distance',dist(xyz(r[0]),xyz(r[-1])))
    print('farthest X',max(float(t[5]) for t in a),'lowest Y',min(float(t[20]) for t in r))
    read=lambda fn:json.loads((root/(fn+'.json')).read_text(encoding='utf-8'))
    before,end=read('t76'),read('t'+n)
    for tag,count in [('entry',125),('arrival',105)]:
        entry=events(tag)
        assert [int(e[0]) for e in entry]==list(range(1,count+1))
        assert max(abs(float(e[2].rstrip(','))-before['pos'][1]) for e in entry)<.001
    assert end['bridge'] is None and end['post']['Name']=='minecraft:torch'
    shore=read('shore'+n)
    assert [e['block']['Name'] for e in shore['cabinet']]==[
        'minecraft:barrel','wayfarer:pattern_press','wayfarer:carousel']
    assert all(e['data']['Items']==[] for e in shore['cabinet'])
    lamp,left,right,reading,box=shore['terrace']
    assert lamp['Name']=='wayfarer:berth_lamp' and lamp['Properties']['signal']=='2'
    assert all(t['Name']=='wayfarer:drop_table' and t['Properties']['folded']=='false' for t in (left,right))
    assert reading['Name']=='wayfarer:reading_lamp' and reading['Properties']['light']=='2'
    assert box['Name']=='wayfarer:herb_box'
    print('Off ground (tick, feet Y)',[(t[0],t[20]) for t in r if t[12]!='true'])
    for item in [before,end]:
        item.pop('time');item.pop('pos');item['wheel']['contents'].pop('Clock');item['press']['contents'].pop('Time')
    assert before==end
    ship=read('ship'+n)
    assert read('ship76')['spawn']==ship['spawn'] and ship['mode']==0
    assert len((root/f'items{n}.txt').read_text().splitlines())==1
    assert all(int(u[16])+max(0,int(v[3]))==7 for u,v in zip(r,a))
    return (not events('FAIL') and events('shore')[0][0]=='2081' and 86<dist(xyz(r[0]),xyz(r[-1]))<90
        and [v for v,t in runs(a,4)]==['false','true','false']
        and [v for v,t in runs(a,1)]==['-1','0','1','2']
        and [v for v,t in runs(a,2)]==['0','-1','2','-1','0']
        and [v for v,t in runs(r,10)]==['true','false','true']
        and [v for v,t in runs(r,14)]==['true','false','true']
        and all(u[10]=='false' for v,u in zip(a,r) if v[3]=='7')
        and all(v[1]=='2' and v[2]=='2' and v[7]=='true' for v,u in zip(a,r) if u[10]=='false')
        and [v for v,t in runs(a,3)]==['-1','0','7','0']
        and max(float(t[5]) for t in a)>16 and a[-1][1:4]==['2','0','0']
        and all(t[2]=='SEA' and t[11]=='false' and t[13]=='20.0' and t[15]=='300' and t[21]=='true' and t[17:20]==['1','true','true'] for t in r)
        and min(float(t[20]) for t in r)>69.8 and r[-1][10]=='true' and r[-1][14]=='true')
if __name__=='__main__':
    for n in sys.argv[1:]:
        assert replay(n),n
        print('Mooring and manual transfer passed')
