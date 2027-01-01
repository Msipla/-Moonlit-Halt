"""Compare the installed JAR against D22 and the tested short-approach build."""
import hashlib,json,sys
from pathlib import Path
from zipfile import ZipFile
base,trial,combined=map(Path,sys.argv[1:])
def digest(path):
    sha=hashlib.sha256(path.read_bytes()).hexdigest()
    print(path.name,sha)
    return sha
assert digest(base)=='a9d7d82c56c9038e48181748497ac7159ac815893214d61a27c24617c44973e5'
assert digest(trial)=='e5d4e1715350c0e01e33ac91932d1f6ad618ead240202ff5c307f3559cfb952e'
digest(combined)
prefix='dev/mispla/wayfarer/'
def classes(s):
    return {prefix+v+'.class' for v in s.split()}
reference=classes('BridgePanel Chart$Fix Chart$View Chart Cockpit$1 Cockpit$Panel Landfall Passage$1 Passage SailingPlan')
combinedDrive=classes('Drive Drive$1')
texts={'assets/wayfarer/lang/'+lang+'.json' for lang in ('zh_cn','en_us')}
keys={'message.wayfarer.carousel.'+v for v in ('sample_full','sample_variant','tool_taken','tool_name')}
keys.update('hint.wayfarer.pocket.'+v for v in ('check_tools','check_name','tool_taken','return_here'))
with ZipFile(base) as old, ZipFile(trial) as short, ZipFile(combined) as new:
    assert new.testzip() is None and len(new.namelist())==len(set(new.namelist()))
    assert set(new.namelist())==set(old.namelist())
    delta={k for k in new.namelist() if new.read(k)!=old.read(k)}
    print('changed',*sorted(delta),sep='\n')
    for n in reference:
        assert new.read(n)==short.read(n),n
    assert b'LastKeel' in new.read(prefix+'Drive.class') and b'chartTrack' in new.read(prefix+'Drive.class')
    assert b'toolGuide' in new.read(prefix+'Carousel$Wheel.class') and b'toolGuide' in new.read(prefix+'PocketHint.class')
    tools=delta-reference-combinedDrive-texts-{'fabric.mod.json'}
    assert all(n.startswith(prefix) and n.endswith('.class') and n[len(prefix):-6].split('$')[0] in {'PocketHint','Carousel'} for n in tools)
    assert delta==reference|combinedDrive|texts|tools|{'fabric.mod.json'}
    for n in texts:
        a,b=json.loads(old.read(n)),json.loads(new.read(n))
        assert b.keys()-a.keys()==keys and {k for k,v in a.items() if b[k]!=v}=={'message.wayfarer.carousel.no_room'}
        for k in keys:
            count=1 if k.startswith('hint.') and not k.endswith('check_tools') else 0
            assert b[k].count('%s')==count
    meta=json.loads(old.read('fabric.mod.json'))
    meta['version']='0.9.0-crossing.23'
    assert json.loads(new.read('fabric.mod.json'))==meta
    print('checked',len(new.namelist()),'entries,',len(reference),'equal to approach trial,',len(tools),'tool classes')
