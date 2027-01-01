"""Check the watch berth, fixed fittings, navigation, bridge and one shorter guide description."""
import sys,zipfile,hashlib
from pathlib import Path
old,new=map(Path,sys.argv[1:])
for v in (old,new):
    print(v.name,hashlib.sha256(v.read_bytes()).hexdigest())
with zipfile.ZipFile(old) as a,zipfile.ZipFile(new) as b:
    assert set(a.namelist())==set(b.namelist())
    changed=sorted(n for n in a.namelist() if a.read(n)!=b.read(n))
    print('only modified entries',changed)
    assert a.read('fabric.mod.json').replace(b'0.9.0-crossing.15',b'0.9.0-crossing.16')==b.read('fabric.mod.json')
    assert all(n in ('fabric.mod.json','assets/wayfarer/lang/zh_cn.json') or n.startswith('dev/mispla/wayfarer/') and n.split('/')[-1].split('.')[0].split('$')[0] in ('Gangway','Valance','Whitecap','Slide','Shipyard','ShipyardSection') for n in changed)
    lang="assets/wayfarer/lang/zh_cn.json"
    assert a.read(lang).replace("做出指南针，再找".encode(),"做指南针再找".encode())==b.read(lang)
    data=b.read('dev/mispla/wayfarer/Gangway$Span.class')
    for k in ('确认接岸再走','空手点桥座收回','请在甲板上等候'):
        assert k.encode() in data
    assert '听到锁定声后通行'.encode() not in data
    print('no other changes among',len(a.namelist()),'entries')
