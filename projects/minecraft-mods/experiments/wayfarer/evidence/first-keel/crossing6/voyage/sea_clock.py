"""Separate preparatory work, loading and sailing. Use adjacent frame starts wholly inside each interval."""
import csv,gzip,math,sys
def data(s):
    with (gzip.open(s,'rt') if s.endswith('.gz') else open(s)) as f:
        return list(csv.DictReader(f))
cargo=data(sys.argv[1])
rows=data(sys.argv[2])
ticks={}
frames=[]
start=None
n=0
for r in rows:
    p=(int(r['wall_ns']),int(r['cpu_ns']))
    if r['event']=='render':
        frames.append(p)
    elif r['event']=='start':
        assert start is None
        start=p
    elif r['event']=='end':
        n+=1
        if start:ticks[n]=(start,p)
        start=None
# SeaRun marks completion before FrameClock.END on the last tick.
assert n==int(cargo[-1]['tick'])-1,(n,cargo[-1])
def stat(name,spans):
    ns=sorted((b-a)/1e6 for (a,_),(b,_) in spans)
    assert ns and ns[0]>0
    print(name,len(ns),'P50 P95 P99 max',*[round(ns[math.ceil(q*len(ns))-1],2) for q in (.5,.95,.99,1)],'over250',sum(v>250 for v in ns))
def phase(label,lo,hi):
    a,b=ticks[lo][0][0],ticks[hi][1][0]
    spans=[(p,q) for p,q in zip(frames,frames[1:]) if a<=p[0] and q[0]<=b]
    stat(label+' frames',spans)
    stat(label+' ticks',[ticks[t] for t in range(lo,hi+1)])
    for (x,c),(y,d) in spans:
        if y-x<=250000000:continue
        ov=[t for t,((u,_),(v,_)) in ticks.items() if u<y and v>x]
        print(label,'hitch ms',round((y-x)/1e6,2),'render CPU',round((d-c)/1e6,2),'overlap',ov)
phase('setup',min(ticks),int(cargo[0]['tick'])-1)
phase('after boarding',int(cargo[0]['tick']),n)
for stage in [9,11]:
    group=[int(r['tick']) for r in cargo if int(r['stage'])==stage and int(r['tick'])<=n]
    if group:phase({9:'outbound',11:'return'}[stage],min(group),max(group))
