"""Byte-for-byte downgrade boundary around two order-only launch paths."""
import sys,zipfile,hashlib
from pathlib import Path
old,new=map(Path,sys.argv[1:])
for v in (old,new):
    print(v.name,hashlib.sha256(v.read_bytes()).hexdigest())
with zipfile.ZipFile(old) as a,zipfile.ZipFile(new) as b:
    assert set(a.namelist())==set(b.namelist())
    changed=sorted(n for n in a.namelist() if a.read(n)!=b.read(n))
    print('only modified entries',changed)
    assert set(changed)=={'fabric.mod.json','dev/mispla/wayfarer/Hull.class','dev/mispla/wayfarer/Assembly.class'}
    assert a.read('fabric.mod.json').replace(b'0.9.0-crossing.14',b'0.9.0-crossing.15')==b.read('fabric.mod.json')
    for n in ['dev/mispla/wayfarer/Hull.class','dev/mispla/wayfarer/Assembly.class']:
        assert b'java/util/LinkedHashSet' in b.read(n)
    print('no other changes among',len(a.namelist()),'entries')
