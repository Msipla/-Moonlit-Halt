"""Confirm all seven entry-related files match the specific trial, everything else stays at 20."""
import hashlib,json,sys
from pathlib import Path
from zipfile import ZipFile
base,trial,combined=map(Path,sys.argv[1:])
for path in (base,trial,combined):
    print(path.name,hashlib.sha256(path.read_bytes()).hexdigest())
assert hashlib.sha256(trial.read_bytes()).hexdigest()=='e6f816ed07aca4af607f01355d5722f4d0416b3edb663c11e4160bf158ee3d30'
arrival={'dev/mispla/wayfarer/'+name+'.class' for name in (
    'Cockpit','Cockpit$1','Cockpit$Panel','DeckArrival','DeckArrival$Keel','mixin/DeckContactMixin')}
arrival.add('wayfarer.mixins.json')
with ZipFile(base) as old,ZipFile(trial) as test,ZipFile(combined) as new:
    assert new.testzip() is None
    assert len(new.namelist())==len(set(new.namelist()))
    assert set(old.namelist())|arrival==set(new.namelist())
    for name in sorted(new.namelist()):
        if name=='fabric.mod.json':
            met=json.loads(old.read(name))
            assert met['version']=='0.9.0-crossing.20' and met['depends']['valkyrienskies']=='=2.4.11'
            met['version']='0.9.0-crossing.21'
            assert json.loads(new.read(name))==met
        elif name in arrival:
            assert new.read(name)==test.read(name),name
            print('matches trial',name)
        else:
            assert new.read(name)==old.read(name),name
    print('checked',len(new.namelist()),'entries')
