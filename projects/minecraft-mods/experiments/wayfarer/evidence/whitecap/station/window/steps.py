"""A prefill for the vanilla keep-liquids setting. Only the twenty-seven step positions."""
from pathlib import Path
import gzip,io,sys
import nbtlib as n

def prepare(src,dest):
    tag=n.load(src)
    stairs=[b for b in tag['blocks'] if tag['palette'][b['state']]['Name'].endswith('_stairs')]
    assert len(stairs)==27 and all('nbt' not in b for b in stairs)
    tag['palette']=n.List[n.Compound]([n.Compound(Name=n.String('minecraft:glass'))])
    for b in stairs:
        b['state']=n.Int(0)
    tag['blocks']=n.List[n.Compound](stairs)
    output=io.BytesIO()
    tag.write(output)
    dest.write_bytes(gzip.compress(output.getvalue(),mtime=0))

if __name__=='__main__':
    prepare(Path(sys.argv[1]),Path(sys.argv[2]))
