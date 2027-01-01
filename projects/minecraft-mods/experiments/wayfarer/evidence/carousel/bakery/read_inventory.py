from pathlib import Path
import zlib,io,nbtlib,sys
root=Path(sys.argv[1]+'/saves/Wayfarer-Workshop')
r=(root/'region/r.0.0.mca').read_bytes()
i=(2+32*3)*4;o=int.from_bytes(r[i:i+3],'big')*4096
assert r[o+4]==2
data=nbtlib.File.parse(io.BytesIO(zlib.decompress(r[o+5:o+4+int.from_bytes(r[o:o+4],'big')])))
for b in sorted(data['block_entities'],key=lambda b:b['x']):
 if 33<=b["x"]<=39 and 71<=b["y"]<=72 and 51<=b["z"]<=53: print(b.snbt())
print("bag",nbtlib.load(root/'level.dat')['Data']['Player']['Inventory'].snbt())
