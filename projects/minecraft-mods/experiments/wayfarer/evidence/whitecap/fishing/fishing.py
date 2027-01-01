"""A small public tackle counter and a sunken fishing deck. Generate with nbtlib."""
from collections import Counter
from io import BytesIO
from pathlib import Path
import gzip
import nbtlib as n

palette, cells = [], {}
def put(x, y, z, name, **props):
    assert (x,y,z) not in cells
    assert 0<=x<9 and 0<=y<9 and 0<=z<8
    state = n.Compound(Name=n.String(name if ':' in name else 'minecraft:'+name))
    if props:
        state['Properties']=n.Compound({k:n.String(v) for k,v in props.items()})
    if state not in palette:
        palette.append(state)
    cells[x,y,z]=palette.index(state)

# A birch stripe marks the through passage from the north. Lower the jetty a step.
for z in range(8):
    for x in range(9):
        low = x >= 7
        pier = x in (0,5,8) and z in (0,7)
        deck = 1 if low else 2
        top = 'dark_oak_planks' if x in (0,8) or z in (0,7) else 'spruce_planks'
        if x==5 or z==5 and x<7:
            top='birch_planks'
        if pier:
            for y in range(deck):
                put(x,y,z,'stripped_dark_oak_wood',axis='y')
        put(x,deck,z,top)

# Work from the south. The order panel faces the customer. The supply barrel is behind.
put(1,3,3,'redstone_lamp')
put(2,3,3,'comparator',facing='east')
put(3,3,3,'wayfarer:order_panel',facing='south')
put(4,3,3,'wayfarer:carousel',facing='north')
put(4,3,2,'barrel',facing='up')
put(4,3,4,'hopper',facing='north')
put(1,3,2,'crafting_table')
put(1,3,4,'barrel',facing='south')
put(1,4,4,'potted_azalea_bush')

# Sailcloth roof, orange canvas ridge, a striped pair of navigation posts.
for z in (1,6):
    for x in (0,5):
        for y in range(3,6):
            put(x,y,z,'stripped_spruce_log',axis='y')
        put(x,6,z,'stripped_dark_oak_wood',axis='x')
    for x in range(1,5):
        put(x,6,z,'stripped_dark_oak_wood',axis='x')
    for x in (1,4):
        put(x,5,z,'lantern',hanging='true')
for z in range(8):
    for x in range(6):
        name='orange_wool' if x in (0,5) or z in (1,6) else 'white_wool'
        if x in (2,3):
            put(x,7,z,'stripped_mangrove_wood',axis='z')
            put(x,8,z,'white_wool' if z%3==0 else 'orange_wool')
        else:
            put(x,7,z,name)
for z in (0,7):
    put(8,2,z,'white_concrete')
    put(8,3,z,'red_concrete')
    put(8,4,z,'lantern')
    for x in (6,7):
        put(x,3 if x==6 else 2,z,'spruce_fence')
for z in range(2,6):
    put(0,3,z,'spruce_fence',north='true',south='true')
for z in (2,5):
    put(7,2,z,'wayfarer:salon_chair',facing='east')
for z in (1,6):
    put(7,2,z,'barrel',facing='up')
def xyz(*p):
    return n.List[n.Int]([n.Int(i) for i in p])
blocks = [n.Compound(pos=xyz(*p),state=n.Int(idx)) for p,idx in
          sorted(cells.items(),key=lambda entry:(entry[0][1],entry[0][2],entry[0][0]))]
tag = n.File(dict(DataVersion=n.Int(3465),size=xyz(9,9,8),palette=n.List[n.Compound](palette),
       blocks=n.List[n.Compound](blocks),entities=n.List[n.Compound]()))
b=BytesIO()
tag.write(b)
Path(__file__).with_name('fishing.nbt').write_bytes(gzip.compress(b.getvalue(),mtime=0))
print(len(blocks),len(palette))
