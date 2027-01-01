"""Match service, craft stock, mooring and player position on one voyage."""
from pathlib import Path
from math import dist
from itertools import groupby
import json,sys,gzip

base=Path(__file__).resolve().parent
def verify(n,folder=None):
    if folder is None:folder=base/'resume' if n=='68' else base
    with gzip.open(folder/f't{n}.txt.gz','rt',encoding='utf-8') as stream:
        log=[line.split()[2:] for line in stream if line.strip()]
    def rows(tag):return [line[1:] for line in log if line[0]==tag]
    a=rows('sea')
    b=rows('hold')
    print('T'+n,len(a),'ticks',a[0][0],a[-1][0],rows('FAIL')[:3])
    assert all(int(row[0])==int(a[0][0])+i for i,row in enumerate(a))
    assert len(b)==len(a) and all(row[0]==cargo[0] for row,cargo in zip(a,b))
    def runs(series,i):return [(key,next(g)[0]) for key,g in groupby(series,key=lambda r:r[i])]
    for series,i in [(a,11),(a,9),(a,13),(a,16),(b,1),(b,3),(b,5)]:
        print('sea' if series is a else 'hold',i,runs(series,i)[:14])
    stops=[(float(part[0][2]),float(part[0][4])) for key,g in groupby(a,key=lambda r:r[11]) if (part:=list(g)) and key=='false']
    print('stops',stops,'horizontal error',dist(stops[0],stops[-1]))
    xz=[(float(s[2]),float(s[4])) for s in a]
    print('XZ distance',sum(dist(p,q) for p,q in zip(xz,xz[1:])))
    print('max player X',max(float(r[18]) for r in a),'min Y',min(float(r[19]) for r in a))
    for key,lo,hi in [('start',int(a[0][0]),int(a[-1][0])),('frame',164,int(a[-1][1]))]:
        times=[(int(i),int(t)) for i,t in rows(key) if lo<=int(i)<=hi]
        d=[((u-t)/1e6,i,j) for (i,t),(j,u) in zip(times,times[1:])]
        print(key,len(d),'max',max(d),'above 250ms',sum(t>250 for t,i,j in d))
    if n in ('68','79'):
        assert not rows('FAIL') and len(a)==404
        assert len((folder/f'items{n}.txt').read_text().splitlines())==1
        first='15179' if n=='68' else '15178'
        assert runs(b,5)==[('true',first),('false','15446')]
        assert len(rows('RMB'))==1 and rows('RMB')[0][-2:]==['held=0','air']
        assert all(r[1:5]==['1','1','true','true'] and r[6:]==['true','false','true'] for r in b)
        assert all(r[9:14]==['true','20.0','false','true','0'] for r in a)
        before=json.loads((base/'t67.json').read_text())
        end=json.loads((folder/f't{n}.json').read_text())
        for key,count in [('entry',125),('arrival',105)]:
            assert [int(row[0]) for row in rows(key)]==list(range(1,count+1))
            assert all(abs(float(row[2].rstrip(','))-before['pos'][1])<.001 for row in rows(key))
        for snapshot in (before,end):
            for key in ('time','pos'):snapshot.pop(key)
            snapshot['rod'].pop('Clock')
            snapshot['wheel']['contents'].pop('Clock')
            snapshot['press']['contents'].pop('Time')
        assert before['press']['contents']['Parked']==1
        assert end['press']['contents']['Minimum']==1
        before['press']['contents']['Parked']=0
        assert before==end
        print('Restored at the press on the original order')
        return
    if n=='66':
        assert rows('FAIL')==[['started','out','604','null'],['no','motion']]
        assert len(set(xz))==1
        assert len(stops)==1 and all(s[11:13]==['false','true'] and s[9:11]==['true','20.0'] for s in a)
        assert runs(b,5)==[('false','12710'),('true','13156')]
        assert all(r[1:5]==['1','1','true','true'] and r[6:8]==['true','false'] for r in b)
        assert all(s[15:18]==['1','1','1'] for s in a)
        before=json.loads((base.parent/'t63.json').read_text())
        end=json.loads((base/'t66.json').read_text())
        for k in ('plate','player','post','quay','barrel','bridge','clear'):assert before[k]==end[k]
        assert before['rod']['Items']==end['rod']['Items']
        assert before['press']['contents']['Parked']==0 and end['press']['contents']['Parked']==1
        print('First request parked the press and did not dispatch the ship')
        return
    assert not rows('FAIL')
    assert len(stops)==3 and dist(stops[0],stops[1])>88 and dist(stops[0],stops[-1])<.01
    assert all(r[3:5]==['true','true'] and r[6]=='true' for r in b)
    assert [x[0] for x in runs(b,5)]==['false','true']
    assert all(r[5]=='true' and s[9]=='true' for s,r in zip(a,b) if s[11]=='true')
    assert any(float(s[18])>14 and float(s[19])==70 and s[9]=='false' for s in a)
    assert min(float(s[19]) for s in a)>69.91
    print('Off ground',[(s[0],s[19]) for s,r in zip(a,b) if r[8]=='false'])
    assert all(r[10]=='20.0' and r[15]=='1' and int(r[16])+int(r[17])==2 for r in a)
    assert all(int(r[1])+int(r[2])==2 and r[4]=='true' and r[7]=='false' for r in b)
    assert [x[0] for x in runs(a,13)]==['0','1','2','1','0']
    assert [x[0] for x in runs(a,9)]==['true','false','true']
    for rows_,i in [(a,16),(b,1)]:
        assert [x[0] for x in runs(rows_,i)]==['1','2','1']
        section=[s for s,r in zip(a,rows_) if r[i]=='2']
        assert all(r[11:13]==['true','false'] for r in section)
        point=lambda r,i:tuple(map(float,r[i:i+3]))
        drift=max(dist(point(section[0],6),point(r,6)) for r in section)
        advance=dist(point(section[0],2),point(section[-1],2))
        print('held',len(section),'advance',advance,'relative drift',drift)
        assert drift<.1 and advance>0
    before=json.loads((base.parent/'t63.json').read_text())
    end=json.loads((base/f't{n}.json').read_text())
    for k in ('plate','player','post','quay','barrel','bridge','clear'):
        assert before[k]==end[k],k
    assert before['rod']['Items']==end['rod']['Items']
    for k in ('Pattern','Recipe','Call','Minimum'):
        assert before['press']['contents'].get(k)==end['press']['contents'].get(k),k
    assert end['press']['contents']['Parked']==1 and end['press']['contents']['Minimum']==1
    assert end['wheel']['contents']['Items']==end['press']['contents']['Items']==[]
    print('Inventory, plate, quay and reserve match')
if __name__=='__main__':
    for n in sys.argv[1:] or ['66','67','68']:verify(n)
