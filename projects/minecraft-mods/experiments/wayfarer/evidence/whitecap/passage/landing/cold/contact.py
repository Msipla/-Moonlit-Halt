from pathlib import Path
from itertools import groupby
from math import dist
import gzip,sys
base=Path(__file__).resolve().parent
def inspect(n):
    with gzip.open(base/f't{n}.txt.gz','rt',encoding='utf8') as f:
        data=[s.split()[2:] for s in f if s.strip()]
    print('T'+n, [s for s in data if s[0]=='notice'])
    start=tuple(map(float,next(s[3:6] for s in data if s[0]=='server')))
    for side in ('server','client'):
        a=[s for s in data if s[0]==side]
        assert [int(s[1]) for s in a]==list(range(1,len(a)+1))
        def dim(s):
            if s[10]=='none': return None
            return tuple(round(float(s[14+i])-float(s[11+i]),3) for i in range(3))
        def spans(fn):
            return [(v,b[0][1],b[-1][1]) for v,g in groupby(a,fn) if (b:=list(g))]
        drift=[dist(start,tuple(map(float,s[3:6]))) for s in a]
        print(side,len(a),'max drift',max(drift),'at',drift.index(max(drift))+1,'Y min',min(float(s[4]) for s in a))
        print('bounds',spans(dim)[:12],'ground',spans(lambda s:s[7])[:12])
        print('hidden',spans(lambda s:s[9])[:12])
if __name__=='__main__':
    for n in sys.argv[1:] or ('41','42','50'):inspect(n)
