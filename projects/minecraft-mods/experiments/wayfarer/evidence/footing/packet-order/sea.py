"""Replay the sea trial using the workshop's packet-level checks."""
import math
from check import ROOT, bounds, gaps, pairs, require, rows, server_times

BASE = ROOT / "whitecap"


def sweep(name):
    route = (BASE/name/"route.txt").read_text().splitlines()
    samples = [line.split(",")[1:] for line in route if line.startswith("mesh,")]
    require([(int(i),int(j)) for i,j,n in samples] ==
            [(i,j) for i in range(6) for j in range(8,14)], "view coverage")
    counts = []
    for i in range(6):
        values = {int(n) for v,j,n in samples if int(v)==i}
        require(len(values)==1 and min(values)>0, "unstable count")
        counts.append(values.pop())
    require(counts[0]==counts[-1], "look back")
    print(name, counts)
    return counts


def voyage(name):
    folder = BASE/name
    route = (folder/"route.txt").read_text().splitlines()
    s,c,q = (rows(folder,source) for source in ("server","client","sea"))
    ticks = [r for r in s if r["event"]=="server_end"]
    steps = [r for r in c if r["event"]=="step"]
    frames = [r for r in c if r["event"]=="render"]
    require("enter LAND true true true" in route and "rig 22" in route and
            "blueprint 19 × 63 × 19 blocks=4757" in route, "different vessel")
    require(len(q)>400 and [r["world"] for r in q]==[r["world"] for r in ticks] and
            all(int(b["world"])==int(a["world"])+1 for a,b in zip(q,q[1:])), "missing ticks")
    require(all(r["owner"]==r["aboard"]=="true" and r["game"]=="SURVIVAL" for r in q), "lost crew")
    require(all(float(r["health"])==20 and r["same"]=="true" for r in ticks), "lost health or ship")
    require(all(r["first_person"]=="true" for r in frames), "camera")
    require(q[0]["mode"]=="LAND" and any(r["shifting"]=="true" for r in q) and
            all(r["mode"]=="SEA" and r["static"]=="true" and float(r["speed"])==0
                for r in q[-30:]), "change or stop")
    travel = math.hypot(*(float(q[-1][k])-float(q[0][k]) for k in ["x","z"]))
    angle = float(q[-1]["angle"])-float(q[0]["angle"])
    require(-16<angle<-14 and travel>10, "heading or travel")
    errors,ends,queued = pairs(s,ticks)
    print(name,len(q),"ticks",len(frames),"frames",len(errors),"pairs",queued,"queued",
          f"Z {max(errors):.9f} / {max(ends):.9f}, displacement {travel:.3f}, turn {angle:.3f}")
    print("  render",gaps(frames,"elapsed_ns"))
    print("  tick",server_times(s))
    require(max(errors+ends)<=.1, "Z residual")
    require(not any(line.startswith("FAIL") for line in route), "test action failed")
    inputs = [line.split(",") for line in route if line.startswith("input,")]
    require([int(r[2]) for r in inputs]==list(range(1,55)) and
            [[int(r[2]) for r in inputs if r[k]=="true"] for k in (3,4,5)]==
            [list(range(9,14)),list(range(25,30)),[39]], "walk sequence")
    for r in (ticks, steps):
        z, _, end = bounds(r,"local_z")
        _, height, landing = bounds(r,"local_y")
        require(z<-.8 and abs(end)<.05 and height>1 and abs(landing)<.01 and
                all(t["ground"]=="true" for t in r[-10:]), "walk and jump")


if __name__ == "__main__":
    before, after = sweep("oldview"), sweep("newview")
    require(all(a<=b for a,b in zip(after,before)) and after[1]<before[1], "view cull")
    for label in ["white","whiteview","whitefinal"]:
        voyage(label)
