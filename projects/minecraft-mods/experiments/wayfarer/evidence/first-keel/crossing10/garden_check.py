"""Cross-check delivered cuttings in the voyage copy. Run in this directory after normal shutdown."""
import sys,io,zlib,gzip
from pathlib import Path
import nbtlib
def plant(root,x,y,z):
    cx,cz=x//16,z//16
    with (root/'region'/f'r.{cx//32}.{cz//32}.mca').open('rb') as f:
        f.seek(((cx%32)+(cz%32)*32)*4)
        ptr=int.from_bytes(f.read(3),'big')
        assert ptr>0
        f.seek(ptr*4096)
        size=int.from_bytes(f.read(4),'big')
        method=f.read(1)[0]
        raw={1:gzip.decompress,2:zlib.decompress,3:bytes}[method](f.read(size-1))
    data=nbtlib.File.parse(io.BytesIO(raw))
    b=next(s for s in data['sections'] if int(s['Y'])==y//16)['block_states']
    pal=b['palette']
    bits=max(4,(len(pal)-1).bit_length())
    count=64//bits
    i=(y%16)*256+(z%16)*16+(x%16)
    v=pal[0] if len(pal)==1 else pal[(int(b['data'][i//count])>>((i%count)*bits))&((1<<bits)-1)]
    return str(v['Name']),str(v.get('Properties',{}).get('crop','-')),str(v.get('Properties',{}).get('facing','-'))
def check_world(root):
    from portsaved_core import read
    p=nbtlib.load(root/'level.dat')['Data']['Player']
    assert p['Health']==20 and p['playerGameType']==0
    def tile(x,y,z):
        return next(t for t in read(root,x//16,z//16) if tuple(int(t[k]) for k in 'xyz')==(x,y,z))
    deck=tile(-28669943,121,12290064)
    assert not tile(12,70,-15)['Items']
    assert sorted((str(v['id']),int(v['Count'])) for v in deck['Items'])==[('minecraft:torch',7),('wayfarer:link_rule',1)]
    assert sorted((str(v['id']),int(v['Count'])) for v in p['Inventory'])==[('minecraft:sweet_berries',1),('minecraft:sweet_berries',2),('minecraft:torch',7)]
    assert all(any(v['id']=='minecraft:torch' and '白桅 · 夜泊' in str(v['tag']['display']['Name']) for v in items) for items in (deck['Items'],p['Inventory']))
    print('harvest 1, sample 2, rule in barrel, torches 7 + 7')
    f,c,top,light=[plant(root,-28669952+x,119+y,12290048+z) for x,y,z in [(3,7,14),(2,7,8),(2,10,8),(0,6,6)]]
    print('fixed, cabin, upper stop, old light',f,c,top,light)
    assert f==('wayfarer:herb_box','sweet','south') and c==('wayfarer:herb_box','sweet','west')
    assert top[0]!='wayfarer:herb_box' and light[0]=='minecraft:ochre_froglight'
def check_run(path):
    lines=path.read_text().splitlines()
    assert not any(l.startswith('FAIL') for l in lines)
    assert 'PASS pier to cabin and harvest' in lines
    last=None
    changes=[]
    moves=set()
    for s in lines:
        if not s.startswith('garden '):continue
        _,t,st,a,b,bag,plants,moving=s.split()
        t,st,a,b,bag,plants=map(int,(t,st,a,b,bag,plants))
        if last is not None:assert t==last+1
        last=t
        if moving=='true':moves.add(st)
        assert min(a,b,bag,plants)>=0 and a+b+bag+plants==(3 if st==26 else 2)
        key=(a,b,bag,plants)
        if not changes or key!=changes[-1][1]:changes.append((t,key))
    print('tick, (shore, deck, bag excluding sample, cuttings)',changes)
    assert [k for _,k in changes]==[(2,0,0,0),(1,1,0,0),(0,2,0,0),(0,0,2,0),(0,0,0,2),(0,0,1,2)]
    assert changes[2][0]-changes[1][0]>=8 and moves=={24,25}
if __name__=='__main__':
    check_run(Path(sys.argv[1]))
    if len(sys.argv)>2:check_world(Path(sys.argv[2]))
