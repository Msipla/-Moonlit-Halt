from pathlib import Path
from itertools import groupby
from math import dist
import gzip,sys
base=Path(__file__).resolve().parent

def replay(n):
    with gzip.open(base/f't{n}.txt.gz','rt',encoding='utf8') as f:
        events=[line.split()[2:] for line in f if line.strip()]
    data=lambda key:[row[1:] for row in events if row[0]==key]
    for tag in ('entry','arrival'):
        a=data(tag)
        assert [int(r[0]) for r in a]==list(range(1,len(a)+1))
        y=[float(r[2].strip(',')) for r in a]
        print(n,tag,len(a),'y min/max',min(y),max(y),'up > 0.05',[(i+2,b) for i,(x,b) in enumerate(zip(y,y[1:])) if b>x+.05])
    print('failures',data('FAIL'),'notices',data('notice'))
    a=data('cross')
    if not a:
        assert data('FAIL') and not data('RMB') and not data('arrive')
        return
    assert all(int(b[0])==int(x[0])+1 for x,b in zip(a,a[1:]))
    for i in range(5,14):
        changes=[(v,next(g)[0]) for v,g in groupby(a,key=lambda row:row[i])]
        print(i,changes[:18])
    for i in range(2,5):
        values=[float(r[i]) for r in a]
        print('xyz'[i-2],min(values),max(values))
    print(len(a),a[0],a[-1])
    print('arrivals',data('arrive'))

if __name__=='__main__':
    for n in sys.argv[1:] or ('43','45'):replay(n)
