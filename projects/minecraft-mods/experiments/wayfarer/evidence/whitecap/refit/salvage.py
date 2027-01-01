from pathlib import Path
import nbtlib as n,io,zlib,sys
# Place beside the market/ and watch-berth/ evidence folders.
sys.path.insert(0,str(Path(__file__).resolve().parents[1]/"market"/"joint"))
from disk import block_at
for world in sys.argv[1:]:
    w=Path(world)
    d=n.load(w/'level.dat')['Data']
    print(w.name,d['Player']['Inventory'].unpack(),[round(float(f),5) for f in d['Player']['Pos']],int(d['Time']))
    for x,y,z in [(0,2,-11),(0,3,-11),(-3,9,3),(-3,9,9),(-6,9,3),(-6,9,9)]:
        print(x,y,z,block_at(w,x-28669952,y+119,z+12290048))
    for fp in sorted((w/'entities').glob('*.mca')):
        with fp.open('rb') as f:
            table=f.read(4096)
            for i in range(0,len(table),4):
                pos=int.from_bytes(table[i:i+3],'big')
                if pos==0:continue
                f.seek(pos*4096);size=int.from_bytes(f.read(4),'big')
                assert f.read(1)==b'\x02'
                chunk=n.File.parse(io.BytesIO(zlib.decompress(f.read(size-1))))
                for e in chunk['Entities']:
                    if e['id']=='minecraft:item':
                        print(e['Item'].unpack(),[round(float(f),5) for f in e['Pos']],int(e['Age']))
