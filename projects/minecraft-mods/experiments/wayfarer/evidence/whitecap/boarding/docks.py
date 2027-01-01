"""Validate the dock structures in source or a remapped JAR. Requires nbtlib."""
from collections import Counter
from pathlib import Path
import gzip
import hashlib
import io
import sys
from zipfile import ZipFile
import nbtlib as n

project = Path(__file__).resolve().parents[3]
prefix = "data/wayfarer/structures/"

def blocks_in(name, size, expected):
    filename = prefix + name + ".nbt"
    raw = (project / "src/main/resources" / filename).read_bytes()
    if len(sys.argv) > 1:
        with ZipFile(sys.argv[1]) as jar:
            assert jar.read(filename) == raw
    root = n.File.parse(io.BytesIO(gzip.decompress(raw)))
    assert not root["entities"] and list(root["size"]) == size
    blocks = {}
    for block in root["blocks"]:
        assert "nbt" not in block
        pos = tuple(map(int, block["pos"]))
        assert pos not in blocks and all(0 <= v < limit for v, limit in zip(pos, size))
        state = root["palette"][block["state"]]
        assert state["Name"] not in {"minecraft:air", "minecraft:structure_void"}
        blocks[pos] = state
    assert len(blocks) == expected
    print(name, len(blocks), hashlib.sha256(raw).hexdigest())
    return blocks

def structure(name, size, expected, landing):
    blocks = blocks_in(name, size, expected)
    y, z = landing
    for x, dz, block in [(0, -3, "wayfarer:berth_lamp"), (0, 0, "minecraft:barrel"),
                         (1, 0, "wayfarer:pattern_press"), (2, 0, "wayfarer:carousel")]:
        actual = blocks[x, y, z+dz]
        assert actual["Name"] == block and actual["Properties"]["facing"] == "west"
    for x in range(4):
        assert (x, y-1, z+1) in blocks
        for dy in (0, 1):
            assert (x, y+dy, z+1) not in blocks
    return Counter(str(s["Name"]) for s in blocks.values())

def berry_pier():
    blocks = blocks_in("berry_pier", [6, 8, 7], 136)
    for x, y, z, name, facing in [
        (2,3,3,"wayfarer:herb_box","east"), (1,3,3,"minecraft:dispenser","east"),
        (2,3,2,"wayfarer:signal_gauge","north"), (2,3,4,"wayfarer:signal_gauge","south"),
        (1,3,2,"minecraft:repeater","north"), (1,3,4,"minecraft:hopper","north"),
        (1,4,4,"minecraft:barrel","east")]:
        assert blocks[x,y,z]["Name"] == name and blocks[x,y,z]["Properties"]["facing"] == facing
    for z, mark in [(2,"1"),(4,"15")]:
        props = blocks[2,3,z]["Properties"]
        assert props["mark"] == mark and props["minimum"] == props["lit"] == "false"
    for x in [1,2]:
        assert blocks[x,3,1]["Name"] == "minecraft:redstone_wire"
    assert blocks[2,3,5]["Name"] == "minecraft:redstone_lamp"
    assert all(s["Properties"]["crop"]=="herbs" for s in blocks.values() if s["Name"]=="wayfarer:herb_box")
    for x,z in [(2,0)] + [(3,z) for z in range(7)]:
        assert (x,2,z) in blocks and (x,3,z) not in blocks and (x,4,z) not in blocks

if __name__ == "__main__":
    berry_pier()
    structure("lantern", [27, 26, 22], 2081, (7, 9))
    for block, count in structure("awning", [5, 7, 7], 98, (3, 3)).most_common():
        print(count, block)
