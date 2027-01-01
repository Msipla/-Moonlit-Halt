"""Read fitted lockers, their hatch and wall fixtures on the stopped probe world."""
from pathlib import Path
import sys,json
sys.path.insert(0,str(Path(__file__).resolve().parents[2]/'market'/'joint'))
from disk import n,block_at,read
def proof(path):
    player=n.load(path/'level.dat')['Data']['Player']
    x,y,z=-28669952,119,12290048
    s={'player':player['Inventory'].unpack(),'position':player['Pos'].unpack()}
    for i in (-3,3):
        for j in (15,16):
            contents=read(path,x+i,y+2,z+j)
            assert not contents.get('Items')
            s[f'locker {i} {j}']=contents
    for i in (-4,-5,-6):
        s[f'wall {i}']=block_at(path,x+i,y+4,z+16)
    assert len(s['player'])==1 and s['player'][0]['Count']==16 and '左舷灯罩' in str(s['player'][0])
    return s
if __name__=='__main__':print(json.dumps(proof(Path(sys.argv[1])),ensure_ascii=False,indent=2))
