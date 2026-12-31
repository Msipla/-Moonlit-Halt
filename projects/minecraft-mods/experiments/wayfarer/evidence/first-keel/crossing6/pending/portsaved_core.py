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
