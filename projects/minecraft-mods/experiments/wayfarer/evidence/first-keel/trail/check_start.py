"""Inspect a closed 1.20.1 world. Uses nbtlib. Never opens a world for writing."""
import nbtlib
from pathlib import Path
import json,sys
root=Path(sys.argv[1])
level=nbtlib.load(root/'level.dat')['Data']
gen=level['WorldGenSettings']
over=gen['dimensions']['minecraft:overworld']['generator']
assert not level['allowCommands'] and not level['GameType'] and not gen['bonus_chest']
assert int(level['Difficulty'])==2 and str(over['type'])=='minecraft:noise'
print('seed',int(gen['seed']),'difficulty',int(level['Difficulty']),'time',int(level['Time']))
p=level['Player']
print('pos',tuple(round(float(a),2) for a in p['Pos']),'health',float(p['Health']),'food',int(p['foodLevel']))
print('inventory',[(str(item['id']),int(item['Count'])) for item in p['Inventory']])
for file in (root/'stats').glob('*.json'):
    data=json.loads(file.read_text())['stats']
    for k in ('mined','picked_up','crafted'):
        print(k,data.get('minecraft:'+k,{}))
