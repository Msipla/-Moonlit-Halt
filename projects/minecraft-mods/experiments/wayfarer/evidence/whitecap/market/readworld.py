from pathlib import Path
import sys, nbtlib as n, io,zlib
def chunk(w,x,z):
    fp=w/'region'/('r.%d.%d.mca'%(x//512,z//512))
    with fp.open('rb') as f:
        f.seek((x//16%32+z//16%32*32)*4)
        off=int.from_bytes(f.read(3),'big')*4096
        assert off>0,(fp,x,z)
        f.seek(off)
        length=int.from_bytes(f.read(4),'big')
        assert f.read(1)==b'\x02'
        return n.File.parse(io.BytesIO(zlib.decompress(f.read(length-1))))
def read(w,x,y,z):
    item=next(t for t in chunk(w,x,z)['block_entities'] if [int(t[k]) for k in 'xyz']==[x,y,z])
    return item.unpack()
if __name__ == "__main__":
    for world in sys.argv[1:]:
        w=Path(world);d=n.load(w/'level.dat')['Data']
        print(w.name,d['Player']['Inventory'].unpack(),d['Player']['Pos'].unpack(),int(d['Time']))
        for x,y,z in [(16,70,-2),(16,70,-1),(12,70,-15),(-28669946,121,12290055),(-28669951,121,12290054)]:
            print(x,y,z,read(w,x,y,z))
