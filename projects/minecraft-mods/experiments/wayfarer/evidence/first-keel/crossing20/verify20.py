"""Only the two-stage workshop delta, no added helpers in the public jar."""
from pathlib import Path
from zipfile import ZipFile
import sys,hashlib,json
older,newer=map(Path,sys.argv[1:])
for f in older,newer:
    print(f.name,hashlib.sha256(f.read_bytes()).hexdigest())
families=set('Carousel Linkage PatternPress WorkshopHint'.split())
prefix='dev/mispla/wayfarer/'
with ZipFile(older) as a,ZipFile(newer) as b:
    assert b.testzip() is None
    seen=set()
    for k in sorted(set(a.namelist())|set(b.namelist())):
        if k in a.namelist() and k in b.namelist() and a.read(k)==b.read(k):continue
        print('changed',k)
        if k=='fabric.mod.json':continue
        if k in ['assets/wayfarer/lang/zh_cn.json','assets/wayfarer/lang/en_us.json']:
            old,new=map(lambda z:json.loads(z.read(k)),[a,b])
            assert old.keys()<=new.keys()
            assert {k for k,v in old.items() if new[k]!=v}=={'tooltip.wayfarer.pattern_stock','hint.wayfarer.workshop.standby'}
            assert len(new)==391 and all(k.startswith('hint.wayfarer.workshop.') for k in new.keys()-old.keys())
            continue
        name=k[len(prefix):].split('.')[0].split('$')[0]
        assert k.startswith(prefix) and name in families,k
        seen.add(name)
    assert seen==families
    print('checked',len(b.namelist()),'entries')
