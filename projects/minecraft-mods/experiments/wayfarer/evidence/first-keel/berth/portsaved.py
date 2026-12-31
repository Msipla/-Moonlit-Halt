"""Read both active barrel chunks in the closed expendable Whitecap save."""
import io,sys,zlib,gzip
from pathlib import Path
import nbtlib
def read(world,cx,cz):
    with (world/'region'/f'r.{cx//32}.{cz//32}.mca').open('rb') as f:
        f.seek(((cx%32)+(cz%32)*32)*4)
        loc=int.from_bytes(f.read(3),'big')
        assert loc>0
        f.seek(loc*4096)
        size=int.from_bytes(f.read(4),'big')
        method=f.read(1)[0]
        tag=nbtlib.File.parse(io.BytesIO({1:gzip.decompress,2:zlib.decompress,3:bytes}[method](f.read(size-1))))
        return tag['block_entities']
def record(world,x,y,z):
    def at(z0):
        return next(be for be in read(world,x//16,z0//16) if tuple(int(be[k]) for k in 'xyz')==(x,y,z0))
    b,l=at(z),at(z-3)
    assert b['id']=='minecraft:barrel' and l['id']=='wayfarer:berth_lamp'
    items=b['Items']
    assert all('白桅 · 夜泊' in i['tag']['display']['Name'] for i in items if i['id']=='minecraft:torch')
    print(x,y,z,'same-seal',list(b.get('wayfarer:berth',[]))==list(l['Freight']['Seal']),
        'torches',sum(int(i['Count']) for i in items if i['id']=='minecraft:torch'),
        'cobble',sum(int(i['Count']) for i in items if i['id']=='minecraft:cobblestone'))
    return l['Freight']
world=Path(sys.argv[1])
pier=record(world,12,70,-15)
deck=record(world,-28669943,121,12290064)
print('same-owner',list(pier['Owner'])==list(deck['Owner']),'matching-destination',list(pier['Target'])==list(deck['Seal']),'ship',int(pier['Ship']))
