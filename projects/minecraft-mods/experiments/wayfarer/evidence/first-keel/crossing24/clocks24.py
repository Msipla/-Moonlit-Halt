"""Fabric reports world time n at START and n+1 at END. Match by sample order first."""
import math

def cost(events):
    slices=[r for r in events if r[0] in ('start','end')]
    assert slices and len(slices)%2==0
    pairs=list(zip(slices[::2],slices[1::2]))
    assert all(s[0]=='start' and e[0]=='end' and int(s[1])+1==int(e[1]) for s,e in pairs)
    assert all(a[1]==b[1] and int(a[2])<int(b[2]) for a,b in zip(slices[1::2],slices[2::2]))
    times=[((int(e[2])-int(s[2]))/1e6,int(s[1])) for s,e in pairs]
    assert min(times)[0]>0
    ranked=sorted(times)
    print('server START to END',len(times),'median/p95/p99/max ms',
          *[round(ranked[math.ceil(q*len(ranked))-1][0],3) for q in (.5,.95,.99,1)],
          'over250',sum(ms>250 for ms,t in times),'at tick',ranked[-1][1])
    frames=[int(r[2]) for r in events if r[0]=='frame']
    for (s,e),(following,_) in zip(pairs,pairs[1:]):
        a,b,c=map(lambda v:int(v[2]),(s,e,following))
        if c-a<=250e6:continue
        print('long start gap',s[1],round((c-a)/1e6,3),'tick',round((b-a)/1e6,3),
              'to next',round((c-b)/1e6,3),'preceding frames',sum(n<a for n in frames),
              'during tick',sum(a<=n<b for n in frames))
