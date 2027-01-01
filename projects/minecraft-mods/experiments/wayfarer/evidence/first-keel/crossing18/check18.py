"""Verify the lock and unopened loot trial against the precision-berthing build."""
import hashlib,json,sys
from zipfile import ZipFile
from pathlib import Path
before,after=map(Path,sys.argv[1:])
for path in (before,after):
    print(path.name,hashlib.sha256(path.read_bytes()).hexdigest())
with ZipFile(before) as a,ZipFile(after) as b:
    assert b.testzip() is None
    prefix='dev/mispla/wayfarer/'
    access=['ContainerLockAccess','ContainerLootAccess']
    keys=[prefix+'mixin/'+cls for cls in access]
    assert set(b.namelist())-set(a.namelist())=={k+'.class' for k in keys}
    assert not set(a.namelist())-set(b.namelist())
    allowed={'BerthCargo','Linkage','PatternPress'}
    changes=set()
    for k in sorted(a.namelist()):
        if a.read(k)==b.read(k):continue
        print('changed',k)
        if k in ['fabric.mod.json','wayfarer-refmap.json','wayfarer.mixins.json']:continue
        family=k[len(prefix):].split('.')[0].split('$')[0]
        assert k.startswith(prefix) and family in allowed,k
        changes.add(family)
    assert changes==allowed
    for entry in ('wayfarer.mixins.json','wayfarer-refmap.json'):
        x,y=[json.loads(j.read(entry)) for j in (a,b)]
        if entry=='wayfarer.mixins.json':
            assert y['mixins']==x['mixins']+access
            y['mixins']=x['mixins']
        else:
            for part in [y['mappings'],*y.get('data',{}).values()]:
                mapped=[part.pop(name) for name in keys]
                print('mappings',mapped)
                for mapping,field in zip(mapped,['field_12045','field_12037']):
                    assert field in str(mapping)
        assert x==y,'existing client and common mappings changed'
    print('all other entries match, no probe in',len(b.namelist()),'entries')
