"""Read the new port workshop at the first ship's local coordinates after saving."""
from pathlib import Path
from manifest17 import block
from door_disk import state
import sys
root=Path(sys.argv[1])
for dx,name,top in [(-4,'wayfarer:carousel','wayfarer:pantry_hatch'),
                    (-5,'wayfarer:pattern_press','wayfarer:cabin_sconce'),
                    (-6,'minecraft:barrel','wayfarer:tide_clock')]:
    x=-28669952+dx
    z=12290048+16
    m=block(root,x,121,z)
    print(dx,m['id'],len(m.get('Items',[])),'items',str(state(root,x,123,z)['Name']))
    assert m['id']==name and not m.get('Items')
    assert all(key not in m for key in ('Pattern','Recipe','LootTable','Lock'))
    assert state(root,x,122,z)['Name']=='minecraft:air'
    assert state(root,x,123,z)['Name']==top
