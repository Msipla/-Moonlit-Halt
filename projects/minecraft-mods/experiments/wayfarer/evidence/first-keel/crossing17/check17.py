"""Compare the integrated JAR with the last trial and the isolated precision-steering trial."""
from pathlib import Path
from zipfile import ZipFile
import sys,json,hashlib
old,new,steer=map(Path,sys.argv[1:])
for f in old,new,steer:
    print(f.name,hashlib.sha256(f.read_bytes()).hexdigest())
prefix='dev/mispla/wayfarer/'
def family(filename):
    return filename[len(prefix):].split('.')[0].split('$')[0]
with ZipFile(old) as a,ZipFile(new) as b,ZipFile(steer) as c:
    changed=sorted(k for k in set(a.namelist())|set(b.namelist()) if k not in a.namelist() or k not in b.namelist() or a.read(k)!=b.read(k))
    for k in changed:
        if k=='fabric.mod.json':continue
        if k in ['assets/wayfarer/lang/zh_cn.json','assets/wayfarer/lang/en_us.json']:
            bef=json.loads(a.read(k));aft=json.loads(b.read(k))
            assert not bef.keys()-aft.keys()
            assert [x for x in bef if bef[x]!=aft[x]]==['tooltip.wayfarer.distribute']
            assert len(aft)==379
            print(k,len(aft),'add',sorted(aft.keys()-bef.keys()))
            continue
        assert k.startswith(prefix) and family(k) in {'Drive','Pilotage','Passage','Shuttle','ShuttleRenderer','WorkshopHint'},k
        print('change',k)
    for k in b.namelist():
        if k.startswith(prefix) and family(k) in {'Pilotage','Passage'}:
            assert b.read(k)==c.read(k),k
    print('Passage and Pilotage identical to the isolated A trial')
    for f in ('Drive','Pilotage','Passage','Shuttle','ShuttleRenderer','WorkshopHint'):
        assert prefix+f+'.class' in changed
    print('checked boundary',len(b.namelist()),'entries')
