"""Offline checks. Run with --decode to compare decoded PTS with capture timestamps."""
from pathlib import Path
from itertools import groupby
from decimal import Decimal
import csv
import sys
import subprocess
import json

CUTS = [('teach', 0, 338, 476), ('flight', 0, 514, 690), ('coast', 0, 691, 828), ('refill', 1, 70, 710)]
ROOT = Path(__file__).resolve().parent


def need(test, message):
    if not test:
        raise ValueError(message)


def rows(name, root=ROOT):
    with (root / (name + ".csv")).open(encoding="utf-8", newline="") as handle:
        data = list(csv.DictReader(handle))
    need(data and all(None not in row and None not in row.values() for row in data), name)
    return [{k: (v if k in ("case","offset") else int(v) if v.lstrip("-").isnumeric() else float(v)) for k, v in row.items()} for row in data]


def phase(seq, number):
    group = [r for r in seq if r["stage"] == number]
    need(group, "phase "+str(number))
    return group


def trace(data, *fields):
    return [key for key, rows in groupby(tuple(r[k] for k in fields) for r in data)]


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



def voyage(folder):
    from math import dist, isfinite
    run = rows("deck",folder)
    brake = rows("brake",folder)
    need(len(brake)==len(run)>350, "sample length")
    need(all(b["t"]-a["t"]==b["world"]-a["world"]==1 for a,b in zip(run,run[1:])), "world ticks")
    need(all(r["link"]==r["owner"]==r["picks"]==1 for r in run), "pilot, panel and pickaxe")
    need(all(sum(r[k] for k in ("pick_wheel","pick_shuttle","pick_counter","pick_bag")) == 1 for r in run), "tool count")
    need(all(r["aboard"] or r["stage"]==10 for r in run), "off deck during test")
    for r,b in zip(run,brake):
        need((r["t"],r["world"])==(b["t"],b["world"]) and not b["sealed"] and b["health"]==20, "launch state")
        need(all(isfinite(r[k]) for k in ("x","y","z","speed")) and isfinite(b["omega"]), "pose")
        if not r["fixed"]:
            need(b["reach"]==0 and not r["counter"] and not r["presented"], "exposed movement")
    print(folder.name,len(run), "world",run[0]["world"],run[-1]["world"],"ground false",sum(not r["ground"] for r in run),"aboard false",sum(not r["aboard"] for r in run))
    for fixed, block in groupby(zip(run,brake), key=lambda x:x[0]["fixed"]):
        if fixed:
            data=list(block)
            speed=max(r["speed"] for r,_ in data)
            omega=max(b["omega"] for _,b in data)
            positions=[(r["x"],r["y"],r["z"]) for r,_ in data]
            drift=max(dist(p,positions[0]) for p in positions)
            print("static",len(data),"speed",speed,"omega",omega,"drift",drift)
            need(speed<1e-6 and omega<1e-6 and drift<1e-5, "motion while stopped")
    rays = rows("aim",folder)
    frames = rows("frames",folder)
    need(all(r["i"]==i and (not i or frames[i-1]["elapsed_ns"]<r["elapsed_ns"]) for i,r in enumerate(frames)), "capture time")
    gaps=[(b["elapsed_ns"]-a["elapsed_ns"])/1e6 for a,b in zip(frames,frames[1:])]
    print(len(frames), "frames, max gap ms",max(gaps), "over 250 ms", sum(g>250 for g in gaps))
    seen = False
    valid = 0
    for r in frames:
        if min(r[k] for k in ("pick_wheel","pick_shuttle","pick_counter","pick_bag","wheel","shuttle","counter","bag"))<0:
            need(not valid, "lost client view")
            continue
        valid+=1
        boxes=("wheel","shuttle","counter","bag")
        need(sum(r["pick_"+k] for k in boxes)==1,"client pick")
        books=sum(r[k] for k in boxes)
        seen=seen or books>0
        need(books==int(seen),"client book")
    need(valid and seen and len(frames)-valid<=21, "visible samples")
    print("client samples with four known counts",valid)
    return run,brake,rays,frames


def verify():
    from math import hypot
    run,brake,rays,frames=voyage(ROOT/"out")
    need(trace(run,"pick_counter","pick_bag","pick_wheel")==[(1,0,0),(0,1,0),(0,0,1)], "tool route")
    need(trace(run,"stage")==[(x,) for x in (10,11,12,13,14,15,16,17,18,19,24,25,26,20,27,21,22)], "stage order")
    need(trace(run,"key")==[(-1,),(0,)], "pin the first key")
    need(trace(run,"lever","pin")==[(0,0),(1,1)], "one pulse")
    need(trace(run,"available","gauge")==[(0,0),(1,0),(1,1),(0,1),(0,0)], "count and gauge")
    need(trace(run,"target")==[(-1,),(0,),(-1,)], "single request")
    need(trace(run,"fixed")==[(1,),(0,),(1,)], "one flight")
    need(trace(run,"wheel","shuttle","counter","bag")==[(0,0,0,0),(0,0,0,1),(1,0,0,0),(0,1,0,0),(0,0,1,0),(0,0,0,1)], "journal")
    order = next(r for r in run if r["target"]==0)
    hold = [r for r,b in zip(run,brake) if b["locked"] and not r["fixed"]]
    empty = next(r for r in run if r["t"]>=order["t"] and not r["available"])
    dark = next(r for r in run if r["t"]>=empty["t"] and not r["gauge"])
    need(0<=dark["t"]-empty["t"]<=8, "late count")
    distance = hypot(order["x"]-hold[-1]["x"],order["z"]-hold[-1]["z"])
    need(len(hold)>=60 and distance>1 and all(r["aboard"] and r["shuttle"]==1 and r["pin"] for r in hold), "flight hold")
    stopped = next(r for r in run if r["t"]>=order["t"] and r["fixed"])
    extended = next(r for r in brake if r["reach"]>0)
    offered = next(r for r in run if r["t"]>order["t"] and r["presented"])
    need(stopped["t"]<=extended["t"]<offered["t"], "brake before service")
    need([r["world"] for r in hold]==list(range(1520,1626)),"duration of lock")
    need(all(r["pin"] and r["key"]==0 and r["bag"]==1 and r["pick_wheel"]==1 for r in phase(run,22)), "hand and plate")
    print(len(run), "ticks",run[0]["world"],run[-1]["world"],"order",order["world"],"lock",hold[0]["world"],hold[-1]["world"],"distance",round(distance,4),"gauge lag",dark["t"]-empty["t"])
    print("stop, reach, offered",stopped["world"],extended["world"],offered["world"])
    for stage,at,key in [(14,"2/1/-3",2),(16,"2/1/-3",0),(19,"1/2/1",0),(24,"0/2/1",-1),(26,"1/1/2",-1),(21,"2/1/1",-1)]:
        need(any(r["ready"] and r["offset"]==at and r["local"]==key for r in phase(rays,stage)), ("aim",stage))
    cold,rest,hits,again=voyage(ROOT/"back")
    need(trace(cold,"stage")==[(x,) for x in (10,30,31,32,33,20,21,22)],"cold steps")
    need(all(r["pick_wheel"]==r["fixed"]==1 and r["key"]==0 for r in cold), "parked and armed")
    need(trace(cold,"lever","pin")==[(1,1),(0,0),(1,1)],"deliberate pulse only")
    need(trace(cold,"target")==[(-1,),(0,),(-1,)],"single new order")
    need(trace(cold,"wheel","shuttle","counter","bag")==[(0,0,0,1),(1,0,0,0),(0,1,0,0),(0,0,1,0),(0,0,0,1)],"journal custody")
    need(trace(cold,"available","gauge")==[(0,0),(1,0),(1,1),(0,1),(0,0)],"refill")
    kept=phase(cold,31)
    need(all(0<=r["reach"] and not r["locked"] for r in rest), "no motion interlock while moored")
    need(len(kept)>=120 and all(r["pin"]==r["lever"]==r["wheel"]==r["wheel_idle"]==r["shuttle_idle"]==1 and r["target"]==-1 for r in kept),"no duplicate")
    need(all(r["gauge"] for r in kept[8:]),"restored stock")
    need([r for r in cold if r["target"]==0][0]["stage"]==33,"second deliberate edge")
    for stage,at,key in [(30,"2/1/-3",0),(32,"1/1/2",-1),(33,"1/1/2",-1),(21,"2/1/1",-1)]:
        need(any(r["ready"] and r["offset"]==at and r["local"]==key for r in phase(hits,stage)),("return aim",stage))
    need(all(r["aboard"] for r in cold[5:]) and not any(r["aboard"] for r in cold[:5]+run[:14]),"rejoin times")
    need(all(r["ground"] for r in run+cold),"ground")
    need(all(not r["fixed"] for r in phase(run,20)), "travel while waiting")
    need(all(r["wheel"]==r["available"]==r["gauge"]==1 and r["target"]==-1 for r in phase(cold,32)), "only arm on release")
    need(trace(cold,"presented")==[(0,),(1,),(0,)], "one service after reboot")
    need(trace(run,"aboard")==[(0,),(1,)] and all(r["aboard"] for r in run[14:]), "join time")
    first,stopped,reloaded=rows("disk")
    need(first["world"]==943 and first["pick_counter"]==1 and first["key"]==-1 and first["front"]==2,"old save")
    need(first["world"]<run[0]["world"]<run[-1]["world"]<=stopped["world"]<cold[0]["world"]<cold[-1]["world"]<=reloaded["world"],"saved times")
    for r in (stopped,reloaded):
        need(r["source"]==first["source"] and r["health"]==20 and r["mode"]==r["key"]==r["front"]==r["reach"]==0 and r["pick_slot"]==2 and r["powered"]==r["bag"]==r["pick_wheel"]==1 and r["target"]==-1,"saved cargo")
        need(not any(r[k] for k in ("pick_shuttle","pick_counter","pick_bag","wheel","shuttle","counter")),"duplicates")
    print("hold after refill",len(kept),"disk",first["world"],stopped["world"],reloaded["world"])
    if "--decode" in sys.argv:
        for name,trip,begin,end in CUTS:
            film(name,(frames,again)[trip],begin,end)


if __name__ == "__main__":
    verify()
