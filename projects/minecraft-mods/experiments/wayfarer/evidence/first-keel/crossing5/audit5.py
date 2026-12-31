from zipfile import ZipFile
from pathlib import Path
from hashlib import sha256
import json,sys
sys.path.insert(0,str(Path(__file__).resolve().parent.parent/'trail'))
from first_route import audit
jar=Path(sys.argv[1])
def precise(pairs):
    o=dict(pairs)
    assert len(pairs)==len(o)
    return o
with ZipFile(jar) as z:
    cfg=json.loads(z.read('wayfarer.mixins.json'))
    assert 'DeckUseMixin' in cfg['client']
    assert 'BerthBarrelMixin' in cfg['mixins']
    for name in cfg['mixins']+cfg['client']:
        assert 'dev/mispla/wayfarer/mixin/'+name+'.class' in z.namelist()
    assert not any(x in s for s in z.namelist() for x in ('Trial.class','SurvivalTrail','FirstStairs','FrameClock','probe','FirstTools'))
    for loc in ('zh_cn','en_us'):
        v=json.loads(z.read('assets/wayfarer/lang/'+loc+'.json'),object_pairs_hook=precise)
        if loc=='zh_cn': cn=v
        else:
            assert v.keys()==cn.keys()
            assert all(cn[x].count('%s')==v[x].count('%s') for x in v)
        print(loc,len(v),v['hint.wayfarer.pocket.teach'],v['hint.wayfarer.pocket.mark_first'])
    print('mixins',len(cfg['mixins']),len(cfg['client']))
    audit(z)
print(jar.name,sha256(jar.read_bytes()).hexdigest())
