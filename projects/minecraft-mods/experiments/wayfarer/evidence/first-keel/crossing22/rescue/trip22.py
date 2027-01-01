"""Check the shipowner walked ashore and picked up real item drops after dying."""
from itertools import groupby
from pathlib import Path
import gzip,sys
sys.path.insert(0,str(Path(__file__).resolve().parent/'../../crossing17/voyage'))
from tide_check import clock


def run(file):
    print(file)
    with (gzip.open if file.endswith('.gz') else open)(file,'rt') as f:
        lines=[s.split() for s in f if s.strip()]
    errors=[r for r in lines if r[0]=='FAIL']
    print('failures',errors)
    assert not errors
    frames=[r for r in lines if r[0]=='frame']
    starts=[r for r in lines if r[0]=='start']
    clock('render',frames)
    clock('server START',starts)
    events=[r for r in lines if r[0]=='trip']
    assert events and all(int(a[1])+1==int(b[1]) for a,b in zip(events,events[1:]))
    print('ticks',len(events),events[0][1],events[-1][1])
    def transitions(label,field):
        seq=[(k,next(rows)[1]) for k,rows in groupby(events,key=field)]
        print(label,seq[:15])
        return [k for k,_ in seq]
    items=lambda r:tuple(map(int,r[12:16]))
    full=(1,1,1,0)
    stock=transitions('fish, berry, rule, loose',items)
    aboard=transitions('aboard',lambda r:r[8])
    bridge=transitions('bridge',lambda r:r[10])
    transitions('life',lambda r:r[9])
    transitions('ground',lambda r:r[6])
    assert all(r[7]=='false' and r[16]=='true' for r in events)
    assert float(events[-1][9])==20 and events[-1][11]=='false'
    marks=[r[2] for r in lines if r[0]=='arrive']
    print('steps',marks)
    messages=[' '.join(r[2:]) for r in lines if r[0]=='notice']
    print('notifications',messages)
    if any(r[0]=='fixture' for r in lines):
        assert stock==[full] and aboard==['true','false'] and bridge==['2']
        assert marks==['lip','ashore','awning','landing']
    elif any(r[0]=='death-test' for r in lines):
        assert any(r[0]=='OK' and r[1]=='spawn' for r in lines)
        assert marks==['recover','awning','turn','tread','deck','return']
        assert bridge==['2','1','0'] and aboard==['false','true']
        assert any(float(r[9])==0 for r in events)
        # The five-block item probe did not cover the whole pier. Count only what it saw.
        assert stock==[(0,0,0,3),(0,0,0,2),(0,1,0,2)]
        assert any(float(r[3])>41 and items(r)==(0,0,0,2) and float(r[9])==20 for r in events)
        assert any(29<float(r[3])<31 and items(r)==(0,1,0,2) for r in events)
        assert sum("上次在船时" in m for m in messages)==1
        assert any("0, 68, -31，往西约 45 格" in m for m in messages)
    else:
        assert marks==['lip','awning','edge','turn','tread','return']
        assert aboard==['true','false','true'] and bridge==['0','1','2','1','0']
        assert stock[0]==(0,1,0,2) and stock[-1]==full
        assert all(sum(items(r))==3 for r in events)
        assert any(19<float(r[3])<21 and items(r)==full for r in events)
        assert not any('上次在船时' in m for m in messages)

for file in sys.argv[1:]:run(file)
