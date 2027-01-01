"""Read stopped workshop copies, with nbtlib. No world writes."""
from pathlib import Path
import sys, runpy
import nbtlib
helpers=runpy.run_path(str(Path(__file__).resolve().parent.parent/"return/inspect_world.py"))
chunk=helpers["chunk"]

def inspect(world):
    data=chunk(world,"region",2,3)
    for pos in [(34,72,57),(35,74,57),(37,71,57)]:
        entry=next(e for e in data['block_entities'] if tuple(int(e[k]) for k in 'xyz')==pos)
        print(pos,entry.snbt())
    print("path",*[helpers['block'](data,x,72,57) for x in (35,36,37)])
    level=nbtlib.load(world/"level.dat")["Data"]
    print("world",int(level['Time']))
    print("body",level["Player"]["Inventory"].snbt())
    drops=[]
    for x in range(1,4):
        for z in range(2,5):
            data=chunk(world,"entities",x,z)
            if data is None:continue
            for e in data["Entities"]:
                if e["id"]=="minecraft:item":
                    drops.append(e["Item"].snbt())
    print("ground items in 3x3 chunks",len(drops),*drops)

if __name__=="__main__":
    inspect(Path(sys.argv[1]))
