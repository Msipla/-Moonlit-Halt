"""Match descent, sealed room, locker and ascent in server time."""
from pathlib import Path
from itertools import groupby
from math import dist
import gzip,sys,json
root=Path(__file__).resolve().parent
def replay(n,strict=True,folder=root):
    with gzip.open(folder/f't{n}.txt.gz','rt',encoding='utf-8') as f:
        rows=[r.split()[2:] for r in f if r.strip()]
    find=lambda tag:[r[1:] for r in rows if r[0]==tag]
    for key in ['entry','arrival']:
        vals=[float(r[2].strip(',')) for r in find(key)]
        print(key,min(vals),vals[-1])
    print('failure',find('FAIL')[:5])
    r=find('trim')
    bins=find('locker')
    if not r:return False
    assert all(int(line[0])==int(r[0][0])+i for i,line in enumerate(r))
    assert len(bins)==len(r) and all(a[0]==b[0] for a,b in zip(r,bins))
    print('ticks',len(r),r[0][0],r[-1][0])
    print('orders',find('order'),'settled',find('settled'))
    def runs(a,col):return [(val,next(g)[0]) for val,g in groupby(a,key=lambda e:e[col])]
    for name,col in [('form',2),('static',3),('aboard',10),('in water',11),('on ground',12),('HP',13),('sealed',14),('air',15),('torches',16)]:
        print(name,runs(r,col)[:10])
    print('cabinet',runs(bins,1)[:7],'submerged',runs(bins,2)[:7])
    print('Y',float(r[0][5]),min(float(e[5]) for e in r),float(r[-1][5]))
    pos=lambda row:tuple(map(float,row[7:10]))
    drift=[]
    for key,g in groupby(r,key=lambda e:e[3]):
        a=list(g)
        if key=='false':
            delta=max(dist(pos(a[0]),pos(e)) for e in a)
            print('Moving',a[0][0],a[-1][0],len(a),'relative drift',delta)
            drift.append(delta)
    deep=[e for e in r if float(e[5])<58.55 and e[3]=='true']
    print('Below 58.55',len(deep),'path',sum(dist(pos(a),pos(b)) for a,b in zip(deep,deep[1:])))
    for tag in ['frame','start']:
        t=[(int(t),int(v)) for t,v in find(tag) if int(t)>=(164 if tag=='frame' else int(r[0][0]))]
        d=[((b-a)/1e6,i,j) for (i,a),(j,b) in zip(t,t[1:])]
        if d:print(tag,len(d),max(d),'over 250ms',sum(dt>250 for dt,*_ in d))
    read=lambda fn,path=root:json.loads((path/(fn+'.json')).read_text(encoding='utf-8'))
    before,end=read('t71'),read('t'+n,folder)
    for item in [before,end]:
        item.pop('time');item.pop('pos');item['wheel']['contents'].pop('Clock');item['press']['contents'].pop('Time')
    assert before==end
    old,ship=read('ship71'),read('ship'+n,folder)
    assert old['spawn']==ship['spawn'] and ship['mode']==0
    assert len((folder/f'items{n}.txt').read_text().splitlines())==1
    assert all(e[17:20]==['1','true','true'] and e[21]=='true' for e in r)
    assert all(int(a[16])+int(b[1])==7 for a,b in zip(r,bins))
    forms=[form for form,g in groupby(line[2] for line in r)]
    misses=[(int(e[0]),float(e[7]),float(e[8]),float(e[9])) for e in r if e[12]=='false']
    print('Ungrounded (time, x, y, z)',misses)
    support=all(e[12]=='true' for e in r)
    if not support:
        print('FAIL continuous ground contact')
    if not strict and not support:
        # Reproduce the two ticks while leaving the bunk, never skip a gap on the lift.
        assert len(misses)==2 and misses[1][0]==misses[0][0]+1
        start=misses[0][0]-int(r[0][0])
        before,after=r[start-1],r[start+2]
        assert all(e[3]=='true' and e in deep for e in r[start-1:start+3])
        # T73 landed directly on the rug. T74 touched deck before the rug.
        t,landing={'73':(7344,2.046875),'74':(7343,2.0)}[n]
        assert misses[0][0]==t and abs(float(before[8])-2.4375)<.001
        assert abs(float(after[8])-landing)<.001
        assert abs(float(r[start+4][8])-2.046875)<.001
        assert all(3.25<x<3.85 and 2<y<2.44 and -13.4<z<-13 for _,x,y,z in misses)
    return (not find('FAIL') and (support or not strict) and all(e[10:12]==['true','false'] and e[13:16]==['20.0','true','300'] for e in r)
        and all(b[2]=='false' for b in bins) and [v for v,t in runs(bins,1)]==['0','7','0']
        and all(a in deep for a,b in zip(r,bins) if b[1]=='7')
        and forms==['SEA','DIVE','SEA'] and len(drift)==2 and max(drift)<.1 and len(deep)>100
        and abs(float(r[-1][5])-float(r[0][5]))<.1 and all(ship[k]['Properties']['open']=='false' for k in ['door 2','door 3']))
if __name__=='__main__':
    strict='--trace' not in sys.argv
    for n in [k for k in sys.argv[1:] if k!='--trace'] or ['73']:
        assert replay(n,strict),n
        print('Continuous contact passed' if strict else 'Replayed inventory, seal, movement, support and depth')
