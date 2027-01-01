"""Cold load at the helm, walk down to the bunk, sleep, take the wheel and brake."""
from check import ROOT, rows, require
import json
import sys
import math


def walk(folder):
    route=(folder/"route.txt").read_text()
    parent=json.loads((ROOT/"whitecap/seven/berth.json").read_text())
    require(parent['sha256']+'  saves/Whitecap/level.dat' in route, "wrong starting save")
    positions=rows(folder,"night")
    client=rows(folder,"dawn")
    state=rows(folder,"arrival")
    def distance(row):
        return math.dist(parent["position"],[float(row[k]) for k in "xyz"])
    require(all(int(a["world"])+1==int(b["world"]) and int(a["start"])<int(a["ns"])<int(b["start"])
                for a,b in zip(positions,positions[1:])), "incomplete server clock")
    require(all(int(a["event"])+1==int(b["event"]) and int(a["ns"])<int(b["ns"])
                for a,b in zip(client,client[1:])), "incomplete client clock")
    intervals=[int(b["start"])-int(a["start"]) for a,b in zip(positions,positions[1:])]
    print(folder.name,len(positions),len(client),"peak start interval",max(intervals)/1e6,"ms")
    later=intervals[65:]
    print("after setup, start intervals p95 / peak",sorted(later)[int(.95*len(later))],max(later))
    require(all(r["aboard"]=="true" for r in positions[50:]), "lost deck after loading")
    for side in (positions,client):
        require(all(float(r["hp"])==20 and 65<float(r["y"])<80 for r in side), "fall or injury")
        require(max(distance(r) for r in side[:50])<.1, "displaced before departure")
        require(all(abs(float(r[k]))<1000 for r in side for k in "xz"), "shipyard position")
    end=[r for r in state if r['retired']=="false" and r['done']=="true"]
    print("retired at",[r['ticks'] for r in end])
    require(len(end)==1 and 70<=int(end[0]['ticks'])<100, "no early retirement")
    require(all(r["move2"]=="0.0" and r["vx"]==r["x2"] and r["vy"]==r["y2"] and r["vz"]==r["z2"] for r in state),
            "position or velocity edited")
    asleep=[i for i,r in enumerate(positions) if r["sleeping"]=="true"]
    print("asleep",len(asleep),"client",sum(r["sleeping"]=="true" for r in client))
    require(len(asleep)>=100 and len(asleep)==asleep[-1]-asleep[0]+1,"not a full continuous sleep")
    require(any(r["sleeping"]=="true" for r in client),"client did not sleep")
    require(len({r["spawn"] for r in positions})==1 and positions[0]["spawn"]=="-", "changed spawn")
    require(all(r["mode"]=="SURVIVAL" and r["ship"]==str(parent["ship"]) for r in positions), "different mode or ship")
    require(all(positions[i]["static"]=="true" for i in asleep), "moving bunk")
    require(int(positions[asleep[0]]["day"])%24000>=13000 and
            int(positions[asleep[-1]+10]["day"])%24000<1000, "sunrise missing")
    back=positions[asleep[-1]+10]
    def deck(r):
        return [float(r["local_"+k]) for k in "xyz"]
    require(math.dist(deck(back),deck(positions[asleep[0]-3]))<.01,"wake displacement")
    require(back["aboard"]=="true" and math.hypot(float(back["local_x"])+4.1,float(back["local_z"])+5.5)<.6,"wrong wake point")
    transit=[r for r in positions[asleep[-1]+10:] if r["static"]=="false"]
    require(len(transit)>45 and all(r["aboard"]=="true" for r in transit),"not sailing")
    require(all(r["static"]==r["aboard"]==r["ground"]=="true" for r in positions[-20:]), "not braked")
    require(all(r["pilot"]=="true" and int(r["status"])>0 for r in client[-20:]),"no helm")
    slip=max(math.dist(deck(r),deck(positions[-1])) for r in transit)
    print("maximum 3D displacement from final place on deck",slip)
    require(slip<.01,"drifted from helm")
    delta=distance(positions[-1])
    print("underway",len(transit),"ticks, helm distance",round(delta,3))
    require(delta>4 and 'FAIL' not in route and 'All dimensions are saved' in route, "incomplete")


for name in sys.argv[1:]:
    walk(ROOT/"whitecap"/name)
