"""Whale Window for the south jetty. Origin X14 Y57 Z-91 for the northern station.
Rebuild with Python 3 and nbtlib. Local zero is the central floor block at the landing Z."""
import gzip, hashlib, io, sys
from pathlib import Path

import nbtlib as n

cells = {}
def put(x, y, z, name, **props):
    if ':' not in name:
        name = 'minecraft:' + name
    cells[x,y,z] = name, tuple(sorted((k, str(v).lower()) for k,v in props.items()))

def fit(x, y, z, name, **props):
    put(x,y,z,'wayfarer:' + name,**props)

frame = 'dark_prismarine'
oak = 'stripped_spruce_log'
ivory = 'smooth_quartz'
copper = 'waxed_cut_copper'
crown = 'waxed_weathered_cut_copper'

def companionway():
    # Keep clear of the ladder on the existing skiff landing.
    for x in (-1,0):
        put(x,9,0,'birch_planks')
    for z in range(1,13):
        h = min(9,13-z)
        rib = z in (2,5,8,11)
        for x in range(-2,3):
            put(x,h-1,z,frame if abs(x)==2 else 'prismarine_bricks')
            if abs(x)==2:
                for y in range(h,h+5):
                    name = oak if rib else 'glass'
                    if y==h: name = copper if rib else frame
                    if y==h+4: name = ivory
                    put(x,y,z,name)
            else:
                if z<4:
                    put(x,h,z,'birch_planks' if x==0 else 'spruce_planks')
                else:
                    put(x,h,z,'birch_stairs' if x==0 else 'spruce_stairs', facing='north',
                        half='bottom', shape='straight',waterlogged=False)
                if z>=5:
                    for y in range(h+1,h+4):
                        put(x,y,z,'air')
                put(x,h+4,z,ivory if rib else 'glass')
        if rib:
            put(0,h+4,z,'sea_lantern')
            for x in (-3,3):
                for y in range(h,h+4):
                    put(x,y,z,crown if y==h+3 else frame)
        if z<=6:
            for x in (-3,3):
                put(x,h+4,z,crown)
            for x in (-2,2):
                put(x,h+5,z,ivory)
    for x in (-1,1):
        fit(x,12,2,'pendant',light=2)
    for x in (-3,3):
        put(x,8,1,frame)
        put(x,9,1,copper)
        put(x,10,1,'lantern',hanging=False,waterlogged=False)

def radius(z):
    return min(7,4+z-12,4+23-z)

def gallery():
    # Cut corners, continuous keel and a glazed vault with raised spine.
    for z in range(12,24):
        width = radius(z)
        for x in range(-width,width+1):
            a = abs(x)
            if z==12 and a<=2: continue
            wall = a==width or z in (12,23)
            if a==0 or a==width or z in (12,15,20,23):
                put(x,-1,z,frame)
            if wall:
                put(x,0,z,crown)
                for y in range(1,5):
                    post = a==width and z in (12,15,18,20,23) or z==23 and a==3
                    if post: name = copper if y in (1,4) else oak
                    elif y==1 and z!=23: name = frame
                    elif z==23 and y==3: name = 'stripped_dark_oak_wood'
                    elif y==4: name = ivory
                    elif z==12: name = 'bookshelf' if y==2 else oak
                    else: name = 'glass'
                    put(x,y,z,name)
                put(x,5,z,crown)
                continue
            if a==width-1 or z==22:
                put(x,0,z,'stripped_dark_oak_log',axis='x' if z==22 else 'z')
            elif a==2 or z in (14,20):
                put(x,0,z,'birch_planks')
            else:
                fit(x,0,z,'teak_floor')
            for y in range(1,5):
                put(x,y,z,'air')
            rib = z in (13,15,18,20,22)
            if a<=3 and 14<=z<=21:
                put(x,5,z,'air')
                put(x,6,z,ivory if rib else 'glass')
            else:
                fit(x,5,z,'ribbed_ceiling')
            if a==3 and 14<=z<=21:
                put(x,5,z,oak,axis='z')
            if rib and a>3:
                put(x,4,z,oak,axis='x')
    for x in (-6,6):
        put(x,1,18,oak)
        put(x,2,18,oak)
        put(x,3,18,oak)
    for x in (-5,5):
        if x>0: fit(x,3,15,'pendant',light=2)
        fit(x,3,20,'pendant',light=1)
    # A quiet cabin, a reading nook and a strip of runner between them.
    for z in range(14,20):
        for x in (-1,0,1):
            fit(x,1,z,'sun_rug' if (z==17)==(x==0) else 'sea_rug')
    for side in (-1,1):
        front = 'east' if side<0 else 'west'
        fit(side*4,1,14,'fitted_locker',facing=front)
        fit(side*4,2,14,'herb_box',facing=front)
        fit(side*5,1,15,'fitted_locker',facing=front)
        if side>0: fit(side*5,2,15,'reading_lamp',light=1)
        fit(side*5,1,16,'writing_desk',facing=front)
        fit(side*5,1,17,'writing_desk' if side<0 else 'fitted_locker',facing=front)
        if side>0:
            fit(5,2,17,'herb_box',facing='west')
            fit(6,2,16,'cup_rail',facing='west')
        fit(side*5,1,18,'day_berth',facing=front)
        fit(side*4,1,16,'salon_chair',facing='west' if side<0 else 'east')
        fit(side*5,1,19,'day_berth',facing=front)
        put(side*6,1,20,'stripped_dark_oak_wood')
        put(side*6,2,20,'stripped_dark_oak_wood')
        put(side*6,3,20,'stripped_dark_oak_wood')
        fit(side*5,1,20,'log_shelf',facing=front)
        fit(side*4,1,21,'salon_chair',facing=front)
        fit(side*3,1,22,'fitted_locker',facing='north')
    fit(-5,2,20,'log_shelf',facing='east')
    fit(5,2,20,'log_shelf',facing='west')
    # A separate automatic watch desk. The clock faces inwards, south to north.
    fit(-6,2,17,'tide_clock',facing='east')
    fit(-6,2,16,'roller_blind',facing='east',folded=False)
    fit(-6,2,15,'cabin_sconce',facing='east',light=0)
    for z in range(15,18):
        fit(-6,3,z,'valance',facing='east',stage=0,latched=False,reverse=z==16)
    for x in (-4,4):
        put(x,3,18,'chain',axis='y',waterlogged=False)
        fit(x,2,18,'pendant',light=1)
    # North-facing chain: first lamp, five shades, last lamp.
    for x in range(-3,4):
        lamp = abs(x)==3
        fit(x,3,22,'valance',facing='north',stage=0,latched=False,reverse=lamp)
        if lamp:
            fit(x,2,22,'cabin_sconce',facing='north',light=2)
        else:
            fit(x,2,22,'roller_blind',facing='north',folded=False)

def reef():
    # Vary depth so the foreground moves against the garden as you pass the window.
    for x,z,h,coral in [(-6,24,3,'fire'),(-5,25,2,'tube'),(-4,26,4,'bubble'),
                        (-3,26,2,'horn'),(-2,27,1,'brain'),(-1,27,0,'tube'),
                        (0,27,0,'fire'),(1,27,1,'brain'),(2,27,2,'tube'),
                        (3,26,3,'horn'),(4,25,2,'bubble'),(5,24,4,'fire'),(6,24,2,'brain')]:
        for y in range(-2,h):
            put(x,y,z,'prismarine' if y<h-1 else coral+'_coral_block')
        put(x,h,z,coral+'_coral',waterlogged=True)
        put(x,-2,z-1,frame)
        if x%3==0:
            put(x,-1,z-1,'sea_lantern')
        else:
            put(x,-1,z-1,'prismarine_bricks')
        put(x,0,z-1,'sea_pickle',pickles=1+abs(x)%3,waterlogged=True)
        if z>24:
            put(x,-2,z-2,frame)
    for side in (-1,1):
        for z,h in [(15,0),(16,1),(17,0),(18,2),(19,1),(20,0)]:
            x=9*side
            for y in range(-2,h+1):
                put(x,y,z,'prismarine' if y<h else 'tube_coral_block')
            put(x,h+1,z,'bubble_coral_fan',waterlogged=True)
            put(8*side,-2,z,frame)
            if z in (16,19): put(8*side,-1,z,'sea_lantern')

    # Two live upwellings, an uneven reef and a low lip behind the garden.
    for x in (-1,2):
        put(x,-2,25,frame)
        put(x,-1,25,'soul_sand')
        assert all((x,y,25) not in cells for y in range(0,9))
    for x,z,h,kind in [(-3,25,1,'horn'),(3,25,2,'bubble'),(0,26,0,'brain'),(1,26,1,'tube')]:
        for y in range(-1,h): put(x,y,z,'prismarine')
        put(x,h,z,kind+'_coral_block')
        put(x,h+1,z,kind+'_coral_fan',waterlogged=True)
    for side in (-1,1):
        for z in (15,18,20):
            for y in range(-1,5):
                put(side*8,y,z,ivory if y==4 else crown if y>1 else frame)
            for a in range(4,9):
                put(side*a,5,z,ivory if a in (4,8) else frame)
                put(side*a,6,z,crown if a<7 else ivory)
            for a in range(1,5):
                put(side*a,7,z,ivory if a==4 else crown)
            put(0,7,z,crown)
        for z in range(15,21):
            put(side*7,-2,z,frame)
            put(side*6,-2,z,'prismarine_bricks')
        for a in range(1,7):
            put(side*a,-2,24,frame)
            put(side*a,-2,23,'prismarine_bricks')
            put(side*a,-2,22,frame)
    for z in range(20,26):
        for x in range(-2,3):
            put(x,-2,z,frame)

def xyz(*p):
    return n.List[n.Int](p)

def save(dest):
    palette,blocks = [],[]
    keys = {}
    for (x,y,z),state in sorted(cells.items(),key=lambda p:p[0][1]):
        name,props = state
        if state not in keys:
            value = n.Compound(Name=n.String(name))
            if props: value['Properties'] = n.Compound({k:n.String(v) for k,v in props})
            keys[state] = len(palette)
            palette.append(value)
        blocks.append(n.Compound(pos=xyz(x+9,y+2,z),state=n.Int(keys[state])))
    size = xyz(19,17,28)
    assert all(all(0<=p<b for p,b in zip(block['pos'],size)) for block in blocks)
    tag = n.File({'DataVersion':n.Int(3465),'size':size,'palette':n.List[n.Compound](palette),
                  'blocks':n.List[n.Compound](blocks),'entities':n.List[n.Compound]()})
    output = io.BytesIO()
    tag.write(output)
    data = gzip.compress(output.getvalue(),mtime=0)
    dest.write_bytes(data)
    print(dest,len(cells),len(palette),hashlib.sha256(data).hexdigest())

if __name__=='__main__':
    companionway()
    gallery()
    reef()
    save(Path(sys.argv[1]))
