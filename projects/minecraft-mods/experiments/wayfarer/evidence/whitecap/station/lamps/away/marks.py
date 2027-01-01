"""Read only the named berth coordinates in a stopped single-player test world."""
import json,sys
from pathlib import Path
sys.path.insert(0,str(Path(__file__).resolve().parents[3]/'market'/'joint'))
from disk import read

def marks(path):
    drive = read(path,-28669952,119,12290048)
    def signed(v,bits):
        sign=1<<(bits-1)
        return (v & (sign*2-1)) - (sign*2 if v & sign else 0)
    def unpack(pos):
        return [signed(pos>>38,26),signed(pos,12),signed(pos>>12,26)]
    return {key:unpack(value) for key,value in sorted(drive.items()) if key.startswith('Mooring')}

if __name__=='__main__':
    print(json.dumps(marks(Path(sys.argv[1]))))
