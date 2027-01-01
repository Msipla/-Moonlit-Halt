"""Count placed items and whole batches for Wayfarer recipes. Uses nbtlib."""
from collections import Counter
import json, math
from pathlib import Path
import nbtlib as n

data=Path(__file__).resolve().parents[4]/'src/main/resources/data/wayfarer'
template=n.load(data/'structures/whale_window.nbt')
placed=Counter()
for block in template['blocks']:
    s=template['palette'][block['state']]
    if s['Name']!='minecraft:air':
        placed[str(s['Name'])]+=int(s.get('Properties',{}).get('pickles',1))

def craft(items):
    mats=Counter()
    batches=spare=0
    for name,count in items.items():
        r=json.loads((data/'recipes'/(name+'.json')).read_text(encoding='utf-8'))
        assert r['result']['item']=='wayfarer:'+name
        output=r['result'].get('count',1)
        runs=math.ceil(count/output)
        batches+=runs
        spare+=runs*output-count
        if 'key' in r:
            slots=[r['key'][c] for c in ''.join(r['pattern']) if c!=' ']
        else:
            slots=r['ingredients']
        for slot in slots:
            mats[slot['item'] if 'item' in slot else '#'+slot['tag']]+=runs
    print('batches',batches,'spare',spare,mats.most_common())

if __name__=='__main__':
    mod={k.split(':')[1]:v for k,v in placed.items() if k.startswith('wayfarer:')}
    print('placed',sum(placed.values()),placed.most_common())
    print('fittings',sum(mod.values()))
    craft(mod)
    print('front window only')
    craft({'valance':7,'roller_blind':5,'cabin_sconce':2})
