"""Correlate render start gaps with server START intervals. Not a server tick duration."""
import sys,gzip,bisect
from itertools import groupby
from tide_check import clock


def read(path):
    with (gzip.open(path,'rt') if path.endswith('.gz') else open(path)) as f:
        e=[s.split() for s in f if s.strip()]
    print('world',path)
    frames=[r for r in e if r[0]=='frame']
    ticks=[r for r in e if r[0]=='start']
    times=[int(r[2]) for r in ticks]
    assert all(i<j for i,j in zip(times,times[1:]))
    for tag in ('entry','arrival'):
        rows=[r for r in e if r[0]==tag]
        print(tag,'ground, then aboard if on server',[(k,next(g)[1]) for k,g in groupby(rows,key=lambda r:r[5:-1])][:20])
    def interval(name,lo,hi):
        print('section',name,lo,hi)
        s=[t for t in ticks if lo<=int(t[1])<=hi]
        if not s:return
        f=[t for t in frames if int(s[0][2])<=int(t[2])<=int(s[-1][2])]
        clock('render',f)
        clock('server START',s)
    samples=[r for r in e if r[0] in ('sea','cross')]
    if not samples:return
    interval('from first sample',int(samples[0][1])-1,int(samples[-1][1]))
    for on,seq in groupby(samples,key=lambda r:r[12] if r[0]=='sea' else 'walk'):
        seq=list(seq)
        if on=='true':
            interval('cruise',int(seq[0][1])-1,int(seq[-1][1]))
        if on=='walk':
            print('ashore peak X',max(float(r[3]) for r in seq),'min Y',min(float(r[4]) for r in seq))
            print('off ground',[(r[1],r[3],r[4]) for r in seq if r[6]=='false'][:6])
    for a,b in zip(frames,frames[1:]):
        lo,hi=map(int,(a[2],b[2]))
        if hi-lo<=250000000:continue
        i=max(0,bisect.bisect_right(times,lo)-1)
        j=min(len(times)-1,bisect.bisect_left(times,hi))
        print('render gap ms',round((hi-lo)/1e6,3),'client',a[1],b[1],
              'server window',ticks[i][1],ticks[j][1],'longest overlapping START ms',
              round(max([times[k+1]-times[k] for k in range(i,j)]+[0])/1e6,3))


for file in sys.argv[1:]:
    read(file)
