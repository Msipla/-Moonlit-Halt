"""Verify only the new last position callback, storage, and localized text changed in the release jar."""
from pathlib import Path
from zipfile import ZipFile
import sys,hashlib,json,subprocess,re
a,b=map(Path,sys.argv[1:])
for path in (a,b):
    print(path.name,hashlib.sha256(path.read_bytes()).hexdigest())
assert hashlib.sha256(a.read_bytes()).hexdigest()=='a994888745b0d161300489c200a010144212e51535512dc1065c913e74d6efcd'
prefix='dev/mispla/wayfarer/'
classes={prefix+n+'.class' for n in ('LastKeel','LastKeel$Fix','Drive','Wayfarer')}
texts={'assets/wayfarer/lang/'+language+'.json' for language in ('en_us','zh_cn')}
keys={'message.wayfarer.last_keel.'+n for n in 'return near other n ne e se s sw w nw'.split()}
with ZipFile(a) as old,ZipFile(b) as new:
    assert new.testzip() is None and len(new.namelist())==len(set(new.namelist()))
    assert set(new.namelist())==set(old.namelist())|classes
    changed={n for n in new.namelist() if n not in old.namelist() or new.read(n)!=old.read(n)}
    print('changed',*sorted(changed),sep='\n')
    nested={'Drive$1','Wayfarer$Keel','Wayfarer$Control','Wayfarer$Kit'}
    assert changed==classes|texts|{'fabric.mod.json'}|{prefix+n+'.class' for n in nested}
    def inspect(file,name):
        return subprocess.check_output(['javap','-J-XX:-UsePerfData','-p','-s','-c','-constants','-l','-classpath',str(file),
                                         'dev.mispla.wayfarer.'+name],text=True)
    for name in sorted(nested):
        x,y=inspect(a,name),inspect(b,name)
        assert re.sub(r'line (\d+):',lambda m:'line '+str(int(m.group(1))+1)+':',x)==y,name
        print(name,'same instructions, descriptors, constants and locals, line numbers +1')
    for lang in texts:
        one=json.loads(old.read(lang));two=json.loads(new.read(lang))
        assert two.keys()-one.keys()==keys and all(two[k]==v for k,v in one.items())
        for k in keys:
            count={'return':3,'near':1,'other':2}.get(k.split('.')[-1],0)
            assert two[k].count('%s')==count
    meta=json.loads(old.read('fabric.mod.json'))
    meta['version']='0.9.0-crossing.22'
    assert meta==json.loads(new.read('fabric.mod.json'))
    print('checked',len(new.namelist()),'entries')
