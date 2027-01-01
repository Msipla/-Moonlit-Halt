"""Read-only timing check. Three attempts per process. Output in milliseconds."""
from pathlib import Path
import csv,gzip,math,re,sys
def read(name):
    with (gzip.open(name,'rt') if name.endswith('.gz') else open(name)) as f:
        return list(csv.DictReader(f))
def stat(name,pairs):
    data=sorted((y-x)/1e6 for x,y in pairs)
    assert data and data[0]>0
    print(name,len(data),'P50 P95 P99 max',*[round(data[math.ceil(q*len(data))-1],3) for q in (.5,.95,.99,1)],'over250',sum(n>250 for n in data))
def parse(stamps,clock,log):
    marks=read(stamps)
    outcomes=Path(log).read_text()
    clicks={int(i):int(ns) for i,ns in re.findall(r'click (\d+) (\d+) SUCCESS',outcomes)}
    assert 'FAIL' not in outcomes and 'complete 3' in outcomes and len(clicks)==3
    assert outcomes.count('PASS unique hull')==outcomes.count('PASS consumed')==3
    frames=[];ticks=[];starts=[];started=None
    for r in read(clock):
        now=int(r['wall_ns'])
        if r['event']=='render':frames.append(now)
        elif r['event']=='start':
            assert started is None
            started=now;starts.append(now)
        elif r['event']=='end':
            if started is not None:ticks.append((started,now))
            started=None
    stat('all adjacent renders',zip(frames,frames[1:]))
    stat('all paired ticks',ticks)
    assert len(ticks)<=len(starts)<=len(ticks)+1 and [s for s,e in ticks]==starts[:len(ticks)]
    periods=list(zip(starts,starts[1:]))
    gaps=[(e,n) for (s,e),n in zip(ticks,starts[1:])]
    stat('server start to start',periods)
    stat('server end to start, includes idle',gaps)
    for k in (1,2,3):
        sequence=[m for m in marks if m['run']==str(k)]
        phases=[r['phase'] for r in sequence]
        assert phases=='kit survey place equip assemble move chunks clear paste moved done'.split(),phases
        wall=[int(r['wall_ns']) for r in sequence]
        cpu=[int(r['cpu_ns']) for r in sequence]
        assert clicks[k]<=wall[0]
        assert cpu[0]>=0 and all(a<b for a,b in zip(cpu,cpu[1:]))
        assert all(a<b for a,b in zip(wall,wall[1:]))
        for name,windows in [('between ticks',gaps),('inside tick',ticks)]:
            spans=[(x,y) for x,y in windows if x<=wall[0] and y>=wall[-1]]
            if spans:
                x,y=spans[0]
                print(name,'ms lead / tail',round((wall[0]-x)/1e6,3),round((y-wall[-1])/1e6,3))
                break
        else: raise AssertionError('no enclosing server interval')
        print('run',k,'client use to entry',round((wall[0]-clicks[k])/1e6,3),'total wall / server cpu',round((wall[-1]-wall[0])/1e6,3),round((cpu[-1]-cpu[0])/1e6,3))
        for i,name in enumerate(phases[:-1]):
            dt=wall[i+1]-wall[i]
            print(' ',name,round(dt/1e6,3),round((cpu[i+1]-cpu[i])/1e6,3))
        print(' VS total',round((wall[-1]-wall[4])/1e6,3))
        print(' same clock: tick and frame start deltas from use to 3s after assembly')
        for label,spans in [('ticks',ticks),('periods',periods),('frames',zip(frames,frames[1:]))]:
            intervals=[(x,y) for x,y in spans if clicks[k]<y and x<wall[-1]+3000000000]
            stat(label,intervals)
            print('  slow intervals offset to click',[(round((x-clicks[k])/1e6,1),round((y-x)/1e6,1)) for x,y in intervals if y-x>250000000])
if __name__=='__main__':parse(*sys.argv[1:])
