"""Run on a closed T52 test save. Needs nbtlib. Reads the hull and the entity regions separately."""
from pathlib import Path
import io, json, sys, zlib
sys.path.insert(0,str(Path(__file__).resolve().parents[1]/"market"/"joint"))
from disk import block_at, n
def ground(w):
    for fp in sorted((w/'entities').glob('*.mca')):
        with fp.open('rb') as f:
            table=f.read(4096)
            for i in range(0,len(table),4):
                pos=int.from_bytes(table[i:i+3],'big')
                if pos==0:continue
                f.seek(pos*4096)
                size=int.from_bytes(f.read(4),'big')
                assert f.read(1)==b'\x02'
                chunk=n.File.parse(io.BytesIO(zlib.decompress(f.read(size-1))))
                for e in chunk['Entities']:
                    if e['id']=='minecraft:item':
                        yield dict(stack=e['Item'].unpack(),pos=e['Pos'].unpack(),age=int(e['Age']))
def snapshot(w, run):
    data=n.load(w/'level.dat')['Data']
    found={}
    rows=Path(__file__).with_name(f't{run}.txt').read_text(encoding='utf-8').splitlines()
    for line in rows:
        cells=line.split()
        if cells[2]=='mini':
            name=cells[3]
            x,y,z=(int(c.strip(',')) for c in cells[8:11])
        elif cells[2]=='kept' and 'half=lower' in cells[6]:
            name='whitecap'
            x,y,z=(int(c.strip(',')) for c in cells[3:6])
        else:
            continue
        column={h:block_at(w,x,h,z) for h in range(y-2,y+2)}
        base=next(h for h,s in column.items() if s['Name']=='minecraft:warped_door' and s['Properties']['half']=='lower')
        found[name]=dict(lower=[x,base,z],column=[column[base+i] for i in (-1,0,1)])
    return dict(time=int(data['Time']),inventory=data['Player']['Inventory'].unpack(),fixtures=found,items=list(ground(w)))
if __name__=='__main__':
    print(json.dumps(snapshot(Path(sys.argv[1]),sys.argv[2] if len(sys.argv)>2 else '52'),ensure_ascii=False,indent=2))
