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
world=Path(sys.argv[1])
def at(x,y,z):
    return next(be for be in read(world,x//16,z//16) if tuple(int(be[k]) for k in 'xyz')==(x,y,z))
def stock(x,y,z):
    out={}
    for stack in at(x,y,z)['Items']:
        key=str(stack['id'])
        if 'tag' in stack:
            assert '白桅 · 夜泊' in stack['tag']['display']['Name']
            key+=' (named)'
        out[key]=out.get(key,0)+int(stack['Count'])
    return out
pier=stock(12,70,-15);deck=stock(-28669943,121,12290064)
target=at(-28669943,121,12290061)['Freight']['Request']
print(pier,deck)
print('request',target,'minimum',int(at(13,70,-15)['Minimum']))
assert pier=={'minecraft:torch (named)':3,'minecraft:torch':5}
assert deck=={'minecraft:torch (named)':64,'minecraft:torch':11,'minecraft:cobblestone':1600}
assert int(target['Count'])==11 and int(at(13,70,-15)['Minimum'])==4
