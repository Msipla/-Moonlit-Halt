"""Compare two closed saves and check the first ruler against the lifetime crafting counters."""
import hashlib,json,sys
from collections import Counter
from pathlib import Path
import nbtlib


def read(name):
    file=Path(name)/'level.dat'
    d=nbtlib.load(file)['Data']
    p=d['Player']
    assert not d['allowCommands'] and d['Difficulty']==2 and p['playerGameType']==0
    assert not d['WorldGenSettings']['bonus_chest'] and d['WorldGenSettings']['seed']==20261231
    inv=Counter()
    hand=None
    for s in p['Inventory']:
        inv[str(s['id'])]+=int(s['Count'])
        if s['Slot']==p['SelectedItemSlot']:
            hand=str(s['id'])
    stats,=list((file.parent/'stats').glob('*.json'))
    craft=Counter(json.loads(stats.read_text())['stats']['minecraft:crafted'])
    print(name,hashlib.sha256(file.read_bytes()).hexdigest(),int(d['Time']),'hp',float(p['Health']),
          'food',int(p['foodLevel']),'hand',hand)
    return inv,craft,hand,tuple(p['UUID'])


a,c,_,owner=read(sys.argv[1])
b,d,hand,current=read(sys.argv[2])
assert current==owner and hand=='wayfarer:link_rule'
used={'minecraft:raw_copper':5,'minecraft:coal':1,'minecraft:iron_ingot':1}
kept={'minecraft:copper_ingot':4,'wayfarer:link_rule':1}
assert a-b==used and b-a==kept
assert d-c=={'minecraft:copper_ingot':5,'wayfarer:link_rule':1} and not c-d
assert a['wayfarer:link_rule']==c['wayfarer:link_rule']==0
print('used',dict(a-b),'crafted',dict(d-c),'net additions',dict(b-a))
