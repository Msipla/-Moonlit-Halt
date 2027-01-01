"""Only read a stopped Java 1.20.1 workshop copy. Uses nbtlib. No writes to the world."""
from pathlib import Path
import io
import sys
import zlib
import nbtlib


def chunk(world, folder, x, z):
    path = world / folder / f"r.{x//32}.{z//32}.mca"
    if folder=="entities" and not path.exists():
        return None
    with path.open("rb") as f:
        f.seek(4*(x%32+32*(z%32)))
        sector = int.from_bytes(f.read(3),"big")
        if not sector:
            return None
        f.seek(sector*4096)
        length = int.from_bytes(f.read(4),"big")
        assert f.read(1)==b"\x02"
        return nbtlib.File.parse(io.BytesIO(zlib.decompress(f.read(length-1))))


def block(data, x, y, z):
    states=next(s for s in data["sections"] if s["Y"]==y//16)["block_states"]
    palette=states["palette"]
    if len(palette)==1:
        return str(palette[0]["Name"])
    width=max(4,(len(palette)-1).bit_length())
    ptr=(y%16)*256+(z%16)*16+x%16
    number,offset=divmod(ptr,64//width)
    i=(int(states["data"][number])>>(offset*width))&((1<<width)-1)
    return str(palette[i]["Name"])


def inspect(world):
    blocks=chunk(world,"region",2,3)
    print("floor",block(blocks,37,71,53),block(blocks,37,72,53))
    print("ports",block(blocks,35,71,52),block(blocks,36,71,52))
    print("gate",block(blocks,34,72,51),block(blocks,33,72,51))
    drops=[]
    for x in range(1,4):
        for z in range(2,5):
            data=chunk(world,"entities",x,z)
            if data is None:
                continue
            for e in data["Entities"]:
                if e["id"]=="minecraft:item":
                    drops.append((tuple(float(k) for k in e["Pos"]),e["Item"].snbt()))
    print("ground items in 3x3 chunks", len(drops))
    for pos,item in drops:
        print(pos,item)
    inv=nbtlib.load(world/"level.dat")["Data"]["Player"]["Inventory"]
    print("bag slots",len([s for s in inv if 0<=s["Slot"]<36]))
    for r in inv:
        if r["id"]=="minecraft:coal":
            print("held",r.snbt())


if __name__=="__main__":
    inspect(Path(sys.argv[1]))
