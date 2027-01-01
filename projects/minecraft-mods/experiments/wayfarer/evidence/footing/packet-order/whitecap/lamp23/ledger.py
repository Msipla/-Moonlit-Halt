"""Read inventory, barrel contents and saved ship pose, without starting the game."""
from pathlib import Path
import json
import sys

import nbtlib
from whitecap.door.audit import chunk, state
from whitecap.quay.span import extract


def contents(world, x, y, z):
    with (world / "region" / f"r.{x >> 9}.{z >> 9}.mca").open("rb") as f:
        f.seek((((z >> 4) & 31) * 32 + ((x >> 4) & 31)) * 4)
        region = chunk(f, int.from_bytes(f.read(3), "big"))
    unit, = [b for b in region["block_entities"] if tuple(b[k] for k in "xyz") == (x,y,z)]
    return [str(unit["id"]), [[int(i["Slot"]),str(i["id"]),int(i["Count"])] for i in unit["Items"]]]


def drops(world):
    count = 0
    for path in (world / "entities").glob("*.mca"):
        with path.open("rb") as f:
            offsets = f.read(4096)
            for i in range(0,4096,4):
                index = int.from_bytes(offsets[i:i+3],"big")
                if index:
                    for e in chunk(f,index)["Entities"]:
                        if e["id"] == "minecraft:item":
                            count += int(e["Item"]["Count"])
    return count


def read(world):
    level = nbtlib.load(world / "level.dat")["Data"]
    p = level["Player"]
    return dict(pose=extract(world), time=int(level["Time"]), survival=int(p["playerGameType"])==0,
                health=float(p["Health"]), position=list(map(float,p["Pos"])),
                inventory=sorted([int(i["Slot"]), str(i["id"]), int(i["Count"])] for i in p["Inventory"]),
                aboard=contents(world,-28669943,121,12290064),
                shore=[contents(world,x,70,-103) for x in range(12,17)],
                light=str(state(world,14,73,-103)["Name"]), dropped=drops(world))


if __name__ == "__main__":
    print(json.dumps([read(Path(p)) for p in sys.argv[1:]],indent=2))
