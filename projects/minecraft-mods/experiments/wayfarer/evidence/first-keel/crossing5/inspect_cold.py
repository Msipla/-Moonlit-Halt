"""Check unmodified 1.20.1 save, including deck and room over the player's original foot position."""
import nbtlib
import math,io,gzip,zlib,sys
from pathlib import Path
def at(world,x,y,z):
    cx,cz=x//16,z//16
    with (world/'region'/f'r.{cx//32}.{cz//32}.mca').open('rb') as f:
        f.seek(((cx%32)+(cz%32)*32)*4)
        ptr=int.from_bytes(f.read(3),'big')
        assert ptr>0
        f.seek(ptr*4096)
        size=int.from_bytes(f.read(4),'big')
        method=f.read(1)[0]
        raw={1:gzip.decompress,2:zlib.decompress,3:bytes}[method](f.read(size-1))
        chunk=nbtlib.File.parse(io.BytesIO(raw))
        sec=next(i for i in chunk['sections'] if int(i['Y'])==y//16)
        b=sec['block_states']
        palette=b['palette']
        if len(palette)==1:return str(palette[0]['Name'])
        bits=max(4,(len(palette)-1).bit_length())
        per=64//bits
        i=(y%16)*256+(z%16)*16+(x%16)
        j=(int(b['data'][i//per])>>((i%per)*bits))&((1<<bits)-1)
        return str(palette[j]['Name'])
for name in sys.argv[1:]:
    w=Path(name)
    d=nbtlib.load(w/'level.dat')['Data']
    p=d['Player']
    print(w.name,int(d['Time']),tuple(map(float,p['Pos'])),'hp',float(p['Health']),
          'air',int(p['Air']),'ground',bool(p['OnGround']),'ship',int(p.get('LastShipId',-1)))
    if 'LastShipId' in p:
        rel=[float(p['RelativeShip'+k]) for k in 'XYZ']
        print('relative',rel)
        x,y,z=map(math.floor,rel)
        print('footing',[(i,at(w,x,i,z)) for i in range(y-1,y+3)])
