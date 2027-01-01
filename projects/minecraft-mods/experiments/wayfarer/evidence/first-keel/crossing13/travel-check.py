"""Check the four visible nodes against the shipped language, trigger and recipe data, and optionally a fresh save."""
import json,sys
from pathlib import Path
from zipfile import ZipFile
from hashlib import sha256
def unique(pairs):
    d=dict(pairs)
    assert len(d)==len(pairs)
    return d
def contents(z,n):
    return json.loads(z.read(n),object_pairs_hook=unique)
where='data/wayfarer/advancements/journey/'
with ZipFile(sys.argv[1]) as jar, ZipFile(sys.argv[2]) as previous:
    changed={s for s in set(jar.namelist())|set(previous.namelist()) if not s.endswith('/') and
        (s not in jar.namelist() or s not in previous.namelist() or jar.read(s)!=previous.read(s))}
    assert all(s.startswith(where) or s.startswith('assets/wayfarer/lang/') or s in ('fabric.mod.json','META-INF/MANIFEST.MF') for s in changed),changed
    print('changed files',sorted(changed))
    names=set()
    for kind,parent,item in [('root',None,'teak_floor'),('measure','root','link_rule'),('helm','root','helm'),('motor','helm','motor')]:
        entry=contents(jar,where+kind+'.json')
        display=entry['display']
        assert entry.get('parent')==('wayfarer:journey/'+parent if parent else None)
        assert not display['announce_to_chat'] and display['show_toast']==(not parent)
        assert 'rewards' not in entry and not display.get('hidden',False)
        rule=entry['criteria']['found']
        assert rule['trigger']=='minecraft:inventory_changed'
        assert rule['conditions']['items']==([{'items':['wayfarer:'+item]}] if parent else [{'tag':'minecraft:planks'}])
        assert display['icon']['item']=='wayfarer:'+item and 'assets/wayfarer/models/item/'+item+'.json' in jar.namelist()
        for field in ('title','description'):
            key='advancement.wayfarer.journey.'+kind+'.'+field
            assert display[field]['translate']==key
            names.add(key)
    for lang in ('zh_cn','en_us'):
        path='assets/wayfarer/lang/'+lang+'.json'
        now,old=contents(jar,path),contents(previous,path)
        assert now.keys()-old.keys()==names and all(now.get(k)==v for k,v in old.items())
        print(lang,len(now),'unchanged',len(old))
    print('SHA256',sha256(Path(sys.argv[1]).read_bytes()).hexdigest())
for name in sys.argv[3:]:
    adv,=list((Path(name)/'advancements').glob('*.json'))
    data=json.loads(adv.read_text())
    done=[k for k,v in data.items() if k.startswith('wayfarer:journey/') and v['done']]
    assert done==['wayfarer:journey/root'],done
    print(Path(name).name,done)
