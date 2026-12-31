"""Inspect item use and a split move on Whitecap. No packet joins by timestamp."""
import argparse
from itertools import groupby
import math
from check import ROOT, rows, require, gaps, server_times, pairs

BASE=ROOT/"whitecap"


def analyze(folder, strict, paired, three):
    route=(folder/"route.txt").read_text().splitlines()
    s,c,q=(rows(folder,key) for key in ("server","client","sea"))
    frames=[r for r in c if r["event"]=="render"]
    ticks=[r for r in s if r["event"]=="server_end"]
    require([t["world"] for t in ticks]==[r["world"] for r in q] and
            all(int(b["world"])-int(a["world"])==1 for a,b in zip(q,q[1:])), "tick coverage")
    require(all(r["aboard"]==r["owner"]=="true" and r["game"]=="SURVIVAL" for r in q), "crew")
    require(all(r["same"]=="true" and float(r["health"])==20 for r in ticks), "deck or health")
    require(all(r["mode"]=="SEA" and r["static"]=="true" and float(r["speed"])==0
                for r in q[-20:]), "did not stop")
    axes="xyz" if "contact_x" in s[0] else "z"
    def distance(a,key,b,other):
        return math.hypot(*(float(a[key+axis])-float(b[other+axis]) for axis in axes))

    packet=[]
    matched=[]
    extra=[]
    pending=[]
    waiting=[]
    last_move=None
    settled=[]
    age=[]
    n=0
    for r in s:
        e=r["event"]
        if e=="server_end":
            n+=1
            diff=distance(r,"local_",r,"contact_")
            require(math.isfinite(diff),"no contact")
            (pending if packet else settled).append(diff)
            if packet:
                require(last_move is not None and packet[0]["event"]=="ship_in", "no previous move")
                previous=distance(r,"local_",last_move,"local_")
                incoming=distance(r,"contact_",packet[0],"packet_ship_local_")
                require(math.isfinite(previous+incoming), "invalid pending coordinates")
                waiting.append(max(previous,incoming))
        if e not in ("ship_in","ship_out","walk_in","walk_out"):
            continue
        if not packet:
            start=n
        packet.append(r)
        if e=="walk_out":
            last_move=r
            if [p["event"] for p in packet]==["walk_in","walk_out"]:
                extra.append(r["step"])
            else:
                require([p["event"] for p in packet]==["ship_in","ship_out","walk_in","walk_out"], "order")
                matched.extend(packet)
                age.append(n-start)
            packet=[]
    require(not packet, "truncated dispatch")
    errors,ends,queued=pairs(matched,ticks)
    if axes=="xyz":
        errors=[distance(move,"local_",ship,"packet_ship_local_")
                for ship,move in zip(matched[::4],matched[3::4])]
        ends=pending+settled
        require(all(map(math.isfinite,errors)), "invalid 3D coordinates")
        if (folder/"frames.csv.gz").is_file():
            times=rows(folder,"frames")
            require([t["step"] for t in times]==[r["step"] for r in frames[1:]] and
                    int(times[0]["ns"])==0 and
                    all(int(a["ns"])<int(b["ns"]) for a,b in zip(times,times[1:])), "frame coverage")
    print(folder.name,axes,len(ticks),"ticks",len(errors),"pairs",queued,"queued",len(extra),"vanilla only",
          sum(x>0 for x in age),"split, max age",max(age))
    for title,samples in (("post",errors),("end (all)",ends),("pending",pending),("waiting vs preceding and incoming",waiting),("settled",settled)):
        print(f"  {title} max={max(samples,default=0):.9f} >0.1={sum(x>.1 for x in samples)}")
    print("  render",gaps(frames,"elapsed_ns"))
    print("  tick",server_times(s))
    if (folder/"meal.csv.gz").exists():
        m=rows(folder,"meal")
        require([r["world"] for r in m]==[r["world"] for r in q], "food coverage")
        counts=[(int(r["barrel"]),int(r["bag"])) for r in m]
        require(all(int(r["carried"])==0 for r in m), "food on cursor")
        require(any(r["menu"]=="class_1707" for r in m) and
                any(line.startswith("remove ") and line.endswith(" 白桅号的午饭") for line in route),"barrel")
        require(any(r["menu"]=="class_4862" for r in m),"smithing table")
        require(all(d["static"]=="false" and float(d["speed"])>1
                    for r,d in zip(m,q) if r["menu"] in ("class_4862","class_1707") or r["eating"]=="true"),
                "not underway")
        stops=[r.split()[1] for r in route if r.startswith("reach ")]
        eaten=any(r["eating"]=="true" for r in m)
        if eaten:
            require([k for k,g in groupby(counts)]==[(1,0),(0,1),(0,0)],"extra or missing bread")
            require([k for k,g in groupby(r["hunger"] for r in m)]==["11","16"],"hunger")
            require(stops=="passage crossing store meal shop cross galley port salon mid central bunk back door helm".split()
                    and any(r.endswith(" 制动驻停") for r in route),"route")
            require(not any(r.startswith("FAIL") for r in route), "interrupted")
        else:
            require([k for k,g in groupby(counts)]==[(1,0),(0,1)] and m[-1]["hunger"]=="20","full hunger")
        travel=math.hypot(*(float(q[-1][axis])-float(q[0][axis]) for axis in ("x","z")))
        print("  meal",eaten,"stops",len(stops),"travel",round(travel,3),"last",stops[-1])
    else:
        require(len(pending)>0 and any(x.startswith("pause ") for x in route),"no split")
    # Keep the original all-tick metric. During a deliberate pause, contact_z can already
    # be the next voluntary step while the vanilla move has not yet reached the server.
    if strict or paired or three:
        require(not extra and queued==len(errors) and max(errors+settled+waiting)<=.1, "unresolved move")
    if strict or paired:
        require(max(age)<=2, "outside tested split window")
    if three:
        require(age.count(3)>=3 and max(age)==3 and any(r=="waited 3 3" for r in route),
                "not a repeated three-tick split")
    if strict:
        require(max(ends)<=.1, "tick-end residual including pending calls")
        if (folder/"meal.csv.gz").exists():
            require(eaten, "not a complete voyage")


if __name__=="__main__":
    cli=argparse.ArgumentParser(description=__doc__)
    cli.add_argument("runs",nargs="+")
    cli.add_argument("--strict",action="store_true")
    cli.add_argument("--paired",action="store_true", help="test completed moves only")
    cli.add_argument("--three",action="store_true", help="require repeated three-tick split trials")
    opt=cli.parse_args()
    for name in opt.runs:
        analyze(BASE/name,opt.strict,opt.paired,opt.three)
