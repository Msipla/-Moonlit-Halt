"""Resume the third workshop save. The original, pre-fix recording remains unchanged."""
from pathlib import Path
import csv, itertools, math, sys, json, subprocess
from decimal import Decimal
ROOT=Path(__file__).resolve().parent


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


def test():
    q,v,d=rows("return"),rows("position"),rows("disk")
    need(len(q)==len(v)>100,"length")
    need(d[0]["sample"]=="before" and d[0]["world"]==3207 and d[1]["sample"]=="after" and d[1]["world"]>=q[-1]["world_tick"],"saved clock")
    for r in d:
        need(r["mode"]==r["ramp"]==0 and r["health"]==20 and r["bread"]==r["named_meal"]==r["book"]==r["taught"]==1 and r["wheat"]==12,"saved items")
    start=q[0]["world_tick"]
    for i,(a,b) in enumerate(zip(q,v)):
        need(a["sample_tick"]==b["sample_tick"]==i+1 and a["world_tick"]==b["world_tick"]==start+i,"missing tick")
        need(a["owner"]==a["dinner"]==a["bread"]==a["books"]==1 and a["wheat"]==12,"passenger or food")
        need(a["gangway"]==a["signal"]==0 and b["health"]==20 and a["ground"]==b["ground"] and a["feet_y"]==b["feet_y"],"hull state")
        need(all(b[k]==1 for k in ("aboard","same_core","aboard_is_current","owner_at_start_core","contains","owner_at_current")) and not b["removed"], ("ownership",b["world_tick"]))
        need(abs(math.hypot(a["keel_x"]-q[0]["keel_x"],a["keel_z"]-q[0]["keel_z"])-a["travel"])<1e-6,"travel")
    spans=[(m,list(group)) for m,group in itertools.groupby(q,key=lambda r:r["moving"])]
    need([m for m,_ in spans]==[0,1,0],"depart then stop")
    first,run,last=[span for _,span in spans]
    need(len(first)>50 and len(last)>10 and max(r["speed"] for r in run)>1 and last[-1]["travel"]>1,"motion")
    need(abs(q[0]["keel_y"]-73.493584)<.15 and abs(v[0]["feet_z"]+36.06)<.3,"starting position")
    for segment in (first,last):
        offset=max(math.dist((a["keel_x"],a["keel_y"],a["keel_z"]),(segment[0]["keel_x"],segment[0]["keel_y"],segment[0]["keel_z"])) for a in segment)
        print("idle from",segment[0]["world_tick"],"3D drift",offset,"peak speed",max(r["speed"] for r in segment))
        need(offset<1e-5,"drift after stop")

        need(max(r["travel"] for r in segment)-min(r["travel"] for r in segment)<1e-5,"drift")
    need([k for k,_ in itertools.groupby(r["phase"] for r in q)]==[11,12,13,14],"phases")
    need(all(.90<=r["local_y"]<=1.10 for r in v),"player height")
    need(any(r["world_tick"]==3523 for r in q),"old failure time not recorded")
    point=q[3523-start]
    need(point["moving"] and point["phase"]==13 and point["speed"]>1, "point 3523")
    need(len(q)==306 and (start,q[-1]["world_tick"])==(3372,3677) and (len(first),len(run),len(last))==(107,143,56),"capture bounds")
    print("world",start,q[-1]["world_tick"],len(q),"idle, under way, stopped",len(first),len(run),len(last))
    print("3523",q[3523-start]["phase"],"travel",q[-1]["travel"],"ground false",sum(not r["ground"] for r in q),"speed",last[-1]["speed"])
    need(all(r["ground"] for r in q),"lost ground")
    need(all(abs(r["speed"])<1e-6 for r in first+last),"residual speed")


if __name__=="__main__":
    test()
    frames=rows("frames")
    need(len(frames)==100 and all(r["i"]==i and (not i or frames[i-1]["elapsed_ns"]<r["elapsed_ns"]) for i,r in enumerate(frames)), "recording clock")
    print(len(frames),"frames, maximum gap ms", max(b["elapsed_ns"]-a["elapsed_ns"] for a,b in zip(frames,frames[1:]))/1e6)
    if "--decode" in sys.argv:
        film("departure",frames,0,98)
