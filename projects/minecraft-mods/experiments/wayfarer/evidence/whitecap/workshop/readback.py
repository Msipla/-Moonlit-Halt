"""Print the last saved states after the test client has completely exited."""
import sys,json
from pathlib import Path
sys.path.insert(0,str(Path(__file__).resolve().parents[1]/'market'/'joint'))
from disk import block_at,read,n

def report(world,old):
    data=n.load(world/'level.dat')['Data']
    player=data['Player']
    x,y,z=-28669952,119,12290048
    out={'time':int(data['Time']),'pos':player['Pos'].unpack(),'player':player['Inventory'].unpack(),
         'bridge':read(world,x,y,z).get('WayfarerGangway'),
         'post':block_at(world,12,71,-15) if old else block_at(world,14,73,-13),
         'quay':read(world,12,70,-15) if old else read(world,13,72,-15)}
    if old:
        out['plate']=read(world,x+1,y+2,z+6)
        out['rod']=read(world,16,70,-1)
    for key,dx in [('wheel',-4),('press',-5),('barrel',-6)]:
        loc=(x+dx,y+2,z+16)
        out[key]={'state':block_at(world,*loc),'contents':read(world,*loc)}
    out['clear']=all(block_at(world,x+dx,y+dy,z+dz)['Name']=='minecraft:air'
                     for dx in range(-6,9) for dy in [2,3] for dz in [13,14])
    return out

if __name__=='__main__':
    print(json.dumps(report(Path(sys.argv[1]),'--old' in sys.argv),indent=2,ensure_ascii=False))
