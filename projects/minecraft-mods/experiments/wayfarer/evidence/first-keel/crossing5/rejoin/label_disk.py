"""After .5 loads .4 stock, the new target of twelve must consume exactly one old torch."""
from pathlib import Path
import sys
import io,gzip,zlib
import nbtlib

def get(folder,x,y,z):
    cx=x//16;cz=z//16
    with (folder/'region'/f'r.{cx//32}.{cz//32}.mca').open('rb') as region:
        region.seek(4*(cx%32+32*(cz%32)))
        index=int.from_bytes(region.read(3),'big')
        assert index>0
        region.seek(4096*index)
        length=int.from_bytes(region.read(4),'big')
        code=region.read(1)[0]
        decode={1:gzip.decompress,2:zlib.decompress,3:bytes}[code]
        content=nbtlib.File.parse(io.BytesIO(decode(region.read(length-1))))
    return next(be for be in content['block_entities'] if tuple(int(be[k]) for k in 'xyz')==(x,y,z))

def snapshot(path,count):
    world=Path(path)
    a=get(world,12,70,-15);b=get(world,-28669943,121,12290064)
    left=get(world,12,70,-18)['Freight'];right=get(world,-28669943,121,12290061)['Freight']
    assert int(right['Request']['Count'])==count and right['Request']['id']=='minecraft:torch'
    assert list(left['Target'])==list(right['Seal'])
    for box,link,qty,named in ((a,left,16-count,3),(b,right,count,64)):
        assert list(box['wayfarer:berth'])==list(link['Seal'])
        torches=[s for s in box['Items'] if s['id']=='minecraft:torch']
        assert sum(int(s['Count']) for s in torches if 'tag' not in s)==qty
        assert sum(int(s['Count']) for s in torches if 'tag' in s and '白桅 · 夜泊' in s['tag']['display']['Name'])==named
    print('quota',count,'plain',16-count,count,'named 3 64')
    return tuple(tuple(t[k]) for t in (left,right) for k in ('Owner','Seal'))
assert snapshot(sys.argv[1],11)==snapshot(sys.argv[2],12)
print('same owners, same barrel seals, matching destination')
