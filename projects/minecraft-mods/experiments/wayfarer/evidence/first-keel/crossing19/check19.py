"""Compare only the changes announced for the helm, aft workbench, tray, and final approach."""
from pathlib import Path
from zipfile import ZipFile
import sys,hashlib,json
older,newer=map(Path,sys.argv[1:])
for f in older,newer:
    print(f.name,hashlib.sha256(f.read_bytes()).hexdigest())
families=set('HelmRenderer Whitecap Passage Shuttle ShuttleRenderer WorkshopHint PocketHint Shipyard ShipyardSection'.split())
prefix='dev/mispla/wayfarer/'
with ZipFile(older) as a,ZipFile(newer) as b:
    assert b.testzip() is None
    assert set(a.namelist())==set(b.namelist())
    seen=set()
    for k in sorted(b.namelist()):
        if a.read(k)==b.read(k):continue
        print('changed',k)
        if k=='fabric.mod.json': continue
        if k in ['assets/wayfarer/lang/zh_cn.json','assets/wayfarer/lang/en_us.json']:
            old,new=map(lambda z:json.loads(z.read(k)),[a,b])
            assert len(new)==381 and all(new[key]==v for key,v in old.items())
            assert set(new)-set(old)=={'message.wayfarer.shuttle.collected','hint.wayfarer.workshop.collect'}
            continue
        name=k[len(prefix):].split('.')[0].split('$')[0]
        assert k.startswith(prefix) and name in families,k
        seen.add(name)
    assert seen==families
    print('checked',len(b.namelist()),'entries')
