"""Inspect entity storage around the trial birch in a closed copy."""
from pathlib import Path
import zlib,gzip,io,nbtlib,sys
root=Path(sys.argv[1])
p=nbtlib.load(root/'level.dat')['Data']['Player']
x,y,z=map(float,p['Pos'])
for cx in range(int(x//16)-1,int(x//16)+2):
    for cz in range(int(z//16)-1,int(z//16)+2):
        region=root/'entities'/f'r.{cx//32}.{cz//32}.mca'
        if not region.exists():continue
        with region.open('rb') as stream:
            stream.seek(((cx%32)+(cz%32)*32)*4)
            offset=int.from_bytes(stream.read(3),'big')
            if not offset:continue
            stream.seek(offset*4096)
            size=int.from_bytes(stream.read(4),'big')
            kind=stream.read(1)[0]
            raw={1:gzip.decompress,2:zlib.decompress,3:bytes}[kind](stream.read(size-1))
            for e in nbtlib.File.parse(io.BytesIO(raw))['Entities']:
                if e['id']!='minecraft:item':continue
                pos=tuple(round(float(a),3) for a in e['Pos'])
                if abs(pos[0]-x)<8 and abs(pos[2]-z)<8:
                    print(str(e['Item']['id']),int(e['Item']['Count']),pos,'age',int(e['Age']))
