"""Resume the third workshop save. The original, pre-fix recording remains unchanged."""
from pathlib import Path
import csv, itertools, math, sys, json, subprocess
from decimal import Decimal
ROOT=Path(__file__).resolve().parent
CUTS=[("ascent",380,516),("voyage",517,647)]


def need(value,where):
    if not value:
        raise ValueError(where)


def rows(name):
    with (ROOT/(name+".csv")).open(encoding="utf-8", newline="") as f:
        raw=list(csv.DictReader(f))
    need(raw and all(None not in r and None not in r.values() for r in raw), name)
    def cast(key,value):
        if key=="sample":
            return value
        if value in ("true","false"):
            return int(value=="true")
        if value.lstrip("-").isdigit():
            return int(value)
        n=float(value)
        need(math.isfinite(n),key)
        return n
    return [{k:cast(k,v) for k,v in r.items()} for r in raw]


def film(name, frames, start, end):
    frames = frames[start:end+2]
    ns = [row["elapsed_ns"] - frames[0]["elapsed_ns"] for row in frames]
    probe = json.loads(subprocess.check_output(["ffprobe","-v","error","-select_streams","v:0","-threads","1",
        "-show_entries","frame=pts_time:stream=duration","-of","json",ROOT / (name+".mp4")]))
    pts = [Decimal(f["pts_time"]) for f in probe["frames"]]
    need(len(pts) == len(ns)-1, "length")
    error = max(abs(x*10**9-y) for x,y in zip(pts,ns))
    need(error <= 500000 and abs(Decimal(probe["streams"][0]["duration"])*10**9-ns[-1]) <= 1000000, "clock")
    print(name, len(pts), "frames, max error", float(error)/1e6, "ms")


def changes(data,field):
    return [k for k,_ in itertools.groupby(r[field] for r in data)]


def test():
    q,walk=rows("flight"),rows("walk")
    save,=rows("disk")
    need((len(walk),len(q),walk[0]["world_tick"],q[-1]["world_tick"],save["world"])==(699,367,2090,3155,3160),"capture bounds")
    need(all(r["gangway"]>=0 for r in q),"gangway")
    need(walk[-1]["world_tick"]+1==q[0]["world_tick"] and q[-1]["world_tick"]<=save["world"],"walk to flight to save")
    need(save["mode"]==save["ramp"]==0 and save["health"]==20 and save["bread"]==save["named_meal"]==save["book"]==save["taught"]==1 and save["wheat"]==12,"supplies")
    for data in (walk,q):
        need(all(r["sample_tick"]==n+1 and r["world_tick"]==data[0]["world_tick"]+n for n,r in enumerate(data)), "tick gap")
    need(changes(walk,"phase")==list(range(10)) and changes(q,"phase")==list(range(10,15)), "route")
    for field in ("taught","pilot","aboard","bread_in_pack"):
        need(changes(walk,field)==[0,1],"incomplete visit "+field)
    for r in walk:
        x,y,z=r["x"],r["y"],r["z"]
        need(r["ground"]==r["linked"]==1 and 70.99<=y<=71.01,"lost deck")
        need(0<=r["span"]<=3 and 0<=r["gate"]<=2 and r["gangway"]==3,"bridge ranges")
        if -27<=x<=-24:
            need(r["span"]==3 and r["gate"]==0,"gap")
        if -24<=x<=-23:
            need(r["gate"]==0,"closed gate")
        if -8<=x<=-4.5:
            need(-16<z<-15 and r["bread_in_pack"]==1 and y==71,"not on gangway")
        if r["pilot"]:
            need(x>-4.5 and r["aboard"] and r["bread_in_pack"]==1,"pilot")
        wheat=[r[f] for f in ("wheat_in_barrel","wheat_in_pack","wheat_on_press")]
        bread=[r["bread_on_press"],r["bread_in_pack"]]
        need(min(wheat+bread)>=0 and sum(wheat)+3*sum(bread)==15,"wheat count")
        if sum(bread):
            need(r["taught"],"bread without recipe")
        if wheat[-1] or bread[0]:
            need(-31<x<-28 and abs(z+14)<.6,"out of reach")
    need(walk[-1]["wheat_in_pack"]==12 and walk[-1]["bread_in_pack"]==1,"stock")
    need(changes(q,"signal")==[2,1,0],"berth sequence")
    need(changes(q,"moving")==[0,1,0,1,0],"ascent, stop, cruise, stop")
    need(all(r["ground"]==r["owner"]==r["dinner"]==r["bread"]==1 for r in q),"feet or meal")
    prior=3
    for r in q:
        need(0<=r["gangway"]<=prior and (r["signal"]!=2 or r["gangway"]==3),"gangway")
        prior=r["gangway"]
    need(prior==0,"gangway not stowed")
    for active,group in itertools.groupby(q,lambda r:r["moving"]):
        segment=list(group)
        peak=max(r["speed"] for r in segment)
        delta=max(math.hypot(r["keel_y"]-segment[0]["keel_y"],r["travel"]-segment[0]["travel"]) for r in segment)
        print("moving" if active else "stopped",segment[0]["world_tick"],len(segment),"peak speed",peak,"max change in height and travel",delta)
        if active:
            need(peak>1 and segment[0]["speed"]<1e-6,"takeoff or restart")
        else:
            need(peak<1e-6 and delta<1e-5,"still moving")
    gain=q[-1]["keel_y"]-q[0]["keel_y"]
    offset=max(abs(r["feet_y"]-r["keel_y"]-.5) for r in q)
    need(2.8<gain<3.2 and q[-1]["travel"]>1 and offset<=.45, "altitude or travel")
    need(all(abs(r["feet_y"]-r["keel_y"]-.5)<.05 for r in q[-12:]), "feet after landing")
    print("height deviations over .1",sum(abs(r["feet_y"]-r["keel_y"]-.5)>.1 for r in q))
    print("walk",len(walk),"flight",len(q),"gain",gain,"travel",q[-1]["travel"],"height deviation",offset)
if __name__=="__main__":
    test()
    frames=rows("frames")
    need(len(frames)==649 and all(r["i"]==i and (not i or frames[i-1]["elapsed_ns"]<r["elapsed_ns"]) for i,r in enumerate(frames)), "recording clock")
    print(len(frames),"frames, maximum gap ms", max(b["elapsed_ns"]-a["elapsed_ns"] for a,b in zip(frames,frames[1:]))/1e6)
    if "--decode" in sys.argv:
        for name,first,last in CUTS:
            film(name,frames,first,last)
