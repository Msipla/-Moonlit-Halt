"""Match START/END by order. Relate client frames by the shared monotonic clock."""
from bisect import bisect_right
from pathlib import Path
import sys

HERE = Path(__file__).resolve().parent
sys.path.insert(0,str(HERE.parents[1]))
from check import stats
from quayside import data,events,require


def profile(name):
    stream=events(HERE/name)
    trim={int(r[0]):r for r in data(stream,"trim")}
    ticks=[]
    for (t,start),(u,end) in zip(data(stream,"start"),data(stream,"end"),strict=True):
        require(int(t)+1==int(u) and int(start)<int(end),"pairing")
        ticks.append((int(u),int(start),int(end)))
    require(all(a[0]+1==b[0] and a[2]<b[1] for a,b in zip(ticks,ticks[1:])),"missing tick")
    starts=[t[1] for t in ticks]
    frames=[(int(step),int(ns)) for step,ns in data(stream,"frame")]
    intervals=[]
    for (step,a),(_,b) in zip(frames,frames[1:]):
        index=bisect_right(starts,a)-1
        if index>=0 and ticks[index][0] in trim:
            intervals.append(((b-a)/1e6,ticks[index][0],step,a,b))
    print(name)
    for state in ("false","true"):
        print("static",state,"server",stats([(b-a)/1e6 for t,a,b in ticks if t in trim and trim[t][3]==state]))
        print("static",state,"render",stats([dt for dt,t,*_ in intervals if trim[t][3]==state]))
    worst=max((b-a,i) for i,(t,a,b) in enumerate(ticks) if t in trim)[1]
    t,a,b=ticks[worst]
    overlapping=sum(a<=ns<b for _,ns in frames)
    require(worst+1==6000 and t==26228 and trim[t][3]=="true" and overlapping>0,"different peak")
    print("tick",worst+1,"END",t,"ms",(b-a)/1e6,"frames inside",overlapping)
    dt,t,step,f0,f1=max(intervals)
    print("slow frame",dt,"ms, step",step,"nearest preceding START",t-1,"static",trim[t][3])
    print("overlap, START and ms",[(u-1,round((min(f1,y)-max(f0,x))/1e6,3))
          for u,x,y in ticks if min(f1,y)>max(f0,x)])
    print("first long ticks",[(t-1,round((b-a)/1e6,3)) for t,a,b in ticks if b-a>250_000_000])


if __name__=="__main__":
    for name in ("t90.txt.gz","journal.txt.gz"):
        profile(name)
