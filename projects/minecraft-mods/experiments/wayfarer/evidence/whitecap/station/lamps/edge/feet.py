"""Read a stopped copy without including player or world IDs."""
import sys, json
from pathlib import Path
sys.path.insert(0, str(Path(__file__).resolve().parents[3]/'market'/'joint'))
from disk import n,block_at

def feet(world):
    p=n.load(world/'level.dat')['Data']['Player']
    return {
        'feet':p['Pos'].unpack(),
        'ground':bool(p['OnGround']),
        'velocity':p['Motion'].unpack(),
        'air':int(p['Air']),
        'health':float(p['Health']),
        'ship': 'LastShipId' in p,
        'local':[p[k].unpack()-offset for k,offset in zip(
            ('RelativeShipX','RelativeShipY','RelativeShipZ'),(-28669952,119,12290048)) if k in p],
        'gate':[block_at(world,-28669952+x,120,12290065) for x in (9,10,11,12)],
        'quay':[block_at(world,12,70,z) for z in (-103,-102,-101)]
    }

if __name__=='__main__':
    print(json.dumps(feet(Path(sys.argv[1])),indent=2))
