"""Follow the pilot, the keel centre and the saved workshop through real control inputs."""
from pathlib import Path
from itertools import groupby
from math import dist
import gzip,sys,json
root=Path(__file__).resolve().parent
def replay(n):
    with gzip.open(root/f't{n}.txt.gz','rt',encoding='utf-8') as f:
        rows=[r.split()[2:] for r in f if r.strip()]
    find=lambda tag:[r[1:] for r in rows if r[0]==tag]
    for key in ['entry','arrival']:
        vals=[float(r[2].strip(',')) for r in find(key)]
        print(key,min(vals),vals[-1])
    print('failure',find('FAIL')[:5])
    r=find('trim')
    if not r:
        print('No start')
        return False
    assert all(int(line[0])==int(r[0][0])+i for i,line in enumerate(r))
    print('ticks',len(r),r[0][0],r[-1][0])
    print('orders',find('order'),'settled',find('settled'))
    for name,col in [('form',2),('static',3),('aboard',10),('in water',11),('on ground',12),('HP',13),('sealed',14),('air',15)]:
        print(name,[(val,next(g)[0]) for val,g in groupby(r,key=lambda e:e[col])][:15])
    print('keel Y spans by form')
    for key,g in groupby(r,key=lambda e:e[2]):
        a=[float(i[5]) for i in g]
        print(key,len(a),min(a),max(a))
    order=find('order')
    if not order:return False
    start=int(order[0][1])
    at=[line for line in r if int(line[1])>=start]
    pos=lambda row:tuple(map(float,row[7:10]))
    peak=max((dist(pos(at[0]),pos(line)),line[0]) for line in at)
    print('Standing drift',peak,'local y',min(float(i[8]) for i in at),max(float(i[8]) for i in at))
    for tag in ['frame','start']:
        t=[(int(t),int(v)) for t,v in find(tag) if int(t)>=(start if tag=='frame' else int(at[0][0]))]
        intervals=[((b-a)/1e6,i,j) for (i,a),(j,b) in zip(t,t[1:])]
        print(tag,len(intervals),max(intervals),'over 250ms',sum(d>250 for d,*_ in intervals))
    read=lambda fn:json.loads((root/(fn+'.json')).read_text(encoding='utf-8'))
    before,end=read('t70'),read('t'+n)
    for item in [before,end]:
        item.pop('time');item.pop('pos');item['wheel']['contents'].pop('Clock');item['press']['contents'].pop('Time')
    assert before==end
    old,ship=read('ship70'),read('ship'+n)
    assert old['spawn']==ship['spawn'] and ship['mode']==0
    assert len((root/f'items{n}.txt').read_text().splitlines())==1
    assert all(e[12]=='true' and e[15]=='300' for e in r)
    assert all(e[16:20]==['7','1','true','true'] and e[21]=='true' for e in r)
    print('7 plus 1 on pier, taught, inventories unchanged')
    forms=[form for form,g in groupby(line[2] for line in r)]
    assert max(float(e[5]) for e in r if e[2]=='AIR')>71.3 and 68.3<float(r[-1][5])<68.5
    return (not find('FAIL') and all(e[10:12]==['true','false'] and e[13]=='20.0' for e in r)
        and forms==['LAND','SEA','AIR','SEA','DIVE','SEA'] and [e[2] for e in find('settled')]==forms[1:]
        and all(e[14]=='true' for e in at) and peak[0]<.1 and all(ship[k]['Properties']['open']=='false' for k in ['door 2','door 3']))
if __name__=='__main__':
    for n in sys.argv[1:] or ['71']:
        assert replay(n),n
        print('Form and standing checks passed')
