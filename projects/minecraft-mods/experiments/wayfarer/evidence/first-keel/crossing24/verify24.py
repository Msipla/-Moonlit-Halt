"""Compare every installed entry with 23, and both DeckArrival classes with the independent test build."""
import hashlib,json,sys
from pathlib import Path
from zipfile import ZipFile
base,jump,candidate=map(Path,sys.argv[1:])
def digest(path):
    sha=hashlib.sha256(path.read_bytes()).hexdigest()
    print(path.name,sha)
    return sha
assert digest(base)=='7eb21966ebf2ab7e53c648ba81cf87314e0cc6a55f7852ad718da00916172fe7'
assert digest(jump)=='fea6dfd7fec4ab6f9809d1ed9bfee1ca58669d3d80d26d86a59c739e3fde307d'
digest(candidate)
prefix='dev/mispla/wayfarer/'
flight={prefix+n+'.class' for n in ('DeckArrival','DeckArrival$Keel')}
langs={'assets/wayfarer/lang/'+k+'.json' for k in ('zh_cn','en_us')}
with ZipFile(base) as a, ZipFile(jump) as trial, ZipFile(candidate) as b:
    assert all(z.testzip() is None and len(z.namelist())==len(set(z.namelist())) for z in [a,trial,b])
    assert set(a.namelist())==set(trial.namelist())==set(b.namelist())
    assert {k for k in a.namelist() if a.read(k)!=trial.read(k)}==flight
    assert all(b.read(k)==trial.read(k) for k in flight)
    delta={k for k in a.namelist() if b.read(k)!=a.read(k)}
    print('changed',*sorted(delta),sep='\n')
    assert flight|langs|{'fabric.mod.json'}<=delta
    changed=delta-flight-langs-{'fabric.mod.json'}
    assert all(k.startswith(prefix) and k.endswith('.class') for k in changed)
    assert {k[len(prefix):-6].split('$')[0] for k in changed}=={'PatternPress','PressRenderer','WorkshopHint','BerthCargo'}
    assert b'blockedSlot' in b.read(prefix+'PatternPress$Bed.class')
    assert b'underway' in b.read(prefix+'BerthCargo.class')
    assert b'canSet' in b.read(prefix+'BerthCargo.class')
    for lang in sorted(langs):
        before=json.loads(a.read(lang))
        after=json.loads(b.read(lang))
        assert len(after)==413 and set(after)-set(before)=={'message.wayfarer.berth.underway',
            'hint.wayfarer.workshop.remainder','hint.wayfarer.workshop.dish_return'}
        assert {k for k,v in before.items() if after[k]!=v}=={'hint.wayfarer.berth.set'}
        assert after['hint.wayfarer.berth.set'].count('%s')==2
        for k in ('remainder','dish_return'):assert after['hint.wayfarer.workshop.'+k].count('%s')==1
        print(lang,after['hint.wayfarer.berth.set'],after['message.wayfarer.berth.underway'])
    meta=json.loads(a.read('fabric.mod.json'))
    meta['version']='0.9.0-crossing.24'
    assert meta==json.loads(b.read('fabric.mod.json'))
    print('checked',len(b.namelist()),'entries. Both DeckArrival classes equal the separate trial.')
