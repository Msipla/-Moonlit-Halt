"""Inspect the actual logged-out pose and local material without loading a world."""
from pathlib import Path
import json,sys
sys.path.insert(0,str(Path(__file__).resolve().parents[2]/'window'))
from room import disk

def sample(world):
    data=disk.n.load(world/'level.dat')['Data']
    p=data['Player']
    x,y,z=[int(v//1) for v in p['Pos']]
    return dict(time=int(data['Time']),feet=p['Pos'].unpack(),velocity=p['Motion'].unpack(),
                oxygen=int(p['Air']),health=float(p['Health']),ground=bool(p['OnGround']),
                mode=int(p['playerGameType']),ship='LastShipId' in p,
                column=[disk.block_at(world,x,h,z) for h in range(65,70)])

if __name__=='__main__':
    print(json.dumps(sample(Path(sys.argv[1])),indent=2))
