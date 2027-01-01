"""Align two render observers and report only observed overlap with integrated server START intervals."""
from view import read,sections
import sys

def compare(view,play):
    log=read(play)
    rows=[(r[0],*map(int,r[1:])) for r in read(view)]
    frames=[int(r[2]) for r in log if r[0]=='frame']
    server=[(int(r[1]),int(r[2])) for r in log if r[0]=='start']
    world=[r[2] for r in rows if r[0]=='world']
    offset=sum(t<frames[0] for t in world)-1
    assert 0<=offset<len(world)-1
    # The unconditional observer is registered before the one gated on client readiness.
    pairs=[b-a for a,b in zip(world[offset:],frames)]
    assert len(pairs)==len(world)-offset and min(pairs)>=0
    assert all(u<v for u,v in zip(frames,world[offset+1:]))
    print('first gated world start',offset+1,'paired markers',len(pairs),'max offset ms',round(max(pairs)/1e6,4))
    for n,dt,parts in sections(rows):
        if dt<250000000:continue
        lo=parts[0][1];hi=parts[-1][2]
        print('long world interval',n,round(dt/1e6,3),'ms')
        total=0
        for (t,a),(t1,b) in zip(server,server[1:]):
            assert t1==t+1
            overlap=min(b,hi)-max(a,lo)
            if overlap>0:
                total+=overlap
                print('server START',t,'interval ms',round((b-a)/1e6,3),'overlap ms',round(overlap/1e6,3))
        assert total==dt
        for i,(k,a,b,cpu) in enumerate((p for p in parts if p[0]=='tick'),1):
            print('client tick',i,'wall ms',round((b-a)/1e6,3),'cpu ms',round(cpu/1e6,3))

if __name__=='__main__':compare(*sys.argv[1:])
