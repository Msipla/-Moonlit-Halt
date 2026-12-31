"""Validate the two structures in source or a remapped JAR. Requires nbtlib."""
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

def structure(name, size, expected, landing):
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
    y, z = landing
    for x, dz, block in [(0, -3, "wayfarer:berth_lamp"), (0, 0, "minecraft:barrel"),
                         (1, 0, "wayfarer:pattern_press"), (2, 0, "wayfarer:carousel")]:
        actual = blocks[x, y, z+dz]
        assert actual["Name"] == block and actual["Properties"]["facing"] == "west"
    for x in range(4):
        assert (x, y-1, z+1) in blocks
        for dy in (0, 1):
            assert (x, y+dy, z+1) not in blocks
    print(name, len(blocks), hashlib.sha256(raw).hexdigest())
    return Counter(str(s["Name"]) for s in blocks.values())

if __name__ == "__main__":
    structure("lantern", [27, 26, 22], 2081, (7, 9))
    for block, count in structure("awning", [5, 7, 7], 98, (3, 3)).most_common():
        print(count, block)
