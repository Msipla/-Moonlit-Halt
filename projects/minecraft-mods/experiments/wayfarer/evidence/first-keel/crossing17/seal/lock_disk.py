"""Read named torches, seals, and persistent lock/loot fields from closed paired-barrel trials."""
import sys
from pathlib import Path
from door_disk import inspect
from manifest17 import block

for world in sys.argv[1:]:
    root=Path(world)
    inspect(root,0)
    for xyz,location in [((12,70,-15),'pier'),((-28669943,121,12290064),'hold')]:
        tile=block(root,*xyz)
        assert tile['id']=='minecraft:barrel' and 'wayfarer:berth' in tile
        print(location,'lock','Lock' in tile,'loot','LootTable' in tile)
        assert 'Lock' not in tile and 'LootTable' not in tile
        for item in tile['Items']:
            print(location, int(item['Slot']),item['id'],int(item['Count']),item.get('tag',{}).get('display',{}).get('Name','(unnamed)'))
