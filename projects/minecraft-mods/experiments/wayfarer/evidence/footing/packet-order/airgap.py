"""Cold T34 jump. Keep actual misses separate from observer omissions."""
import hashlib
import json
import math
import sys
from pathlib import Path
from check import rows, require
from newdeck import position
from walk import BASE, BERTH


def saved(world):
    import nbtlib
    level = world / "level.dat"
    player = nbtlib.load(level)["Data"]["Player"]
    return dict(position=list(map(float,player["Pos"])), hp=float(player["Health"]),
                ground=bool(player["OnGround"]), ship=int(player.get("LastShipId",-1)),
                sha256=hashlib.sha256(level.read_bytes()).hexdigest())


def replay(name, build, observer):
    folder = BASE / name
    route = (folder / "route.txt").read_text().splitlines()
    start, = [int(s.split()[1]) for s in route if s.startswith("walk ")]
    require(f"walk {start} screen=false" in route and f"stop {start+11}" in route and
            f"jump {start+1}" in route and route[4].startswith(BERTH["sha256"]) and
            route[1].startswith(build) and route[2].startswith(observer) and
            "All dimensions are saved" in route[-1], "fixture")
    require(not any("moved wrongly" in s or "moved too quickly" in s or
                    s.startswith("correction ") and int(s.split()[2])>=start for s in route), "correction")
    a = rows(folder, "arrival")
    retired, = [int(q["ticks"]) for q in a if q["retired"]=="false" and q["done"]=="true"]
    require(all(r["move2"]=="0.0" and all(r["v"+k]==r[k+"2"] for k in "xyz") for r in a), "edits")
    client, server = [rows(folder, side) for side in ("client","server")]
    by = {int(r["ticks"])-start:r for r in client}
    path = [position(by[i]) for i in range(38)]
    x, y, z = BERTH["position"]
    require(abs(path[2][1]-y-.42)<.001 and all(len(side)>=180 for side in (client,server)) and
            all(float(r["hp"])==20 for r in client+server), "launch or health")
    disk = json.loads((folder / "after.json").read_text())
    late = math.dist(disk["position"], position(server[-1]))
    require(disk["hp"]==20 and (.0249<late<.0251 if name=="heldSky" else late<.001), "save")
    solves = [r for r in rows(folder,"depth") if r["client"]=="true"]
    index = rows(folder,"index")
    seen = rows(folder,"epoch")
    require(len(index)==len(solves) and len(seen)==sum(int(q["ticks"])<=100 for q in index), "samples")
    masked, erased, restored, absent = [], [], [], []
    for q,c,s in zip(index,seen,solves):
        t = int(q["ticks"])
        require(q["ticks"]==c["ticks"]==s["ticks"] and int(q["ns"])<int(c["ns"])<int(s["ns"]), "order")
        if q["omit"]=="true":
            masked.append(t-start)
            if q["nearby"]=="true":
                erased.append(t-start)
        require((c["raw"]=="true")==(q["nearby"]=="true" and q["omit"]=="false"), "mask")
        if c["raw"]=="true":
            require(c["resolved"]=="true", "native result changed")
        elif c["resolved"]=="true":
            require(c["ship"]=="3" and c["exists"]==c["contains"]=="true" and
                    c["removed"]=="false", "invalid keel")
            restored.append(t-start)
        else:
            absent.append(t-start)
    print(name, "start",start,"exit",retired,"masked",len(masked),"actual removals",len(erased),
          "peak",round(max(p[1] for p in path)-y,6),"disk delta Y",round(disk["position"][1]-y,6))
    if name.startswith("held"):
        keys = rows(folder,"touch")
        require([int(r["ticks"])-start for r in keys if r["phase"]=="solve" and r["jumping"]=="true"]
                == list(range(2,18)), "held duration")
        require(abs(path[5][1]-y-1.153125)<.001 and by[11]["ground"]=="true" and
                abs(path[12][1]-y-.42)<.001, "first jump or second launch")
        if name == "heldSky":
            require(start==23 and retired==start+11 and masked==list(range(4,37)) and
                    erased==list(range(4,31)) and restored==list(range(4,12)) and
                    absent[0]==12 and path[22][1]>y>path[23][1] and
                    not disk["ground"] and disk["ship"]==-1 and disk["position"][1]<y-10 and
                    server[-1]["aboard"]=="false", "second fall")
        else:
            require(not absent and abs(path[15][1]-y-1.153125)<.001 and
                    [t for t in range(2,22) if by[t]["ground"]=="true"]==[11,21] and
                    all(float(r["y"])>=y-.001 for r in client+server) and
                    server[-1]["aboard"]==client[-1]["pilot"]=="true" and disk["ship"]==3 and
                    disk["ground"] and abs(disk["position"][1]-y)<.001, "landing")
            if name == "heldFree":
                require(retired==start+2 and not masked and not restored, "different control")
            else:
                require(retired==100 and masked==list(range(4,37)) and set(masked)<=set(restored),
                        "missing coverage")
    elif name == "longGap21":
        require(start==23 and retired==25 and masked==list(range(-11,22)) and
                erased==list(range(-11,21)) and restored==list(range(-11,2)) and
                absent==list(range(2,101-start)), "early loss")
        require(path[12][1]>y>path[13][1] and server[-1]["aboard"]=="false" and
                disk["position"][1]<y-10 and not disk["ground"] and disk["ship"]==-1, "fall")
    elif name == "gap21":
        require(start==23 and retired==25 and masked==list(range(4,22)) and erased==list(range(10,21)) and
                restored==list(range(-12,2)) and absent==list(range(2,101-start)), "different gap")
        launch, = [r for r in rows(folder,"touch") if r["phase"]=="solve" and r["ticks"]=="25"]
        require(launch["ground"]==launch["jumping"]=="true" and launch["age"]=="15", "contact")
        require(all(int(s["faces"])==0 for s in solves if 25<=int(s["ticks"])<=44) and
                path[12][1]>y>path[13][1] and server[-1]["aboard"]=="false" and
                disk["position"][1]<y-10 and not disk["ground"] and disk["ship"]==-1, "fall")
    else:
        require(disk["ship"]==3 and disk["ground"] and server[-1]["aboard"]=="true" and
                client[-1]["pilot"]=="true" and abs(disk["position"][1]-y)<.001 and
                min(float(q["y"]) for q in client+server)>y-.001, "failed landing")
        steps = {int(s["ticks"])-start:s for s in solves}
        if name in ("skyOpen","openTest23"):
            require([s for s in route if s.startswith("opening ")] ==
                    [f"opening {start+3} true true true", f"opening {start+8} false true true"], "column")
            require(masked==erased==list(range(4,22)) and absent==list(range(4,9)) and
                    restored==list(range(9,22)) and all(int(steps[i]["faces"])==0 for i in absent) and
                    by[13]["ground"]=="true" and 1.25<path[7][1]-y<1.26, "unsupported column")
            return path
        require(not absent and all(int(steps[i]["faces"])>0 for i in range(2,12)) and
                0<float(steps[5]["out_y"])<float(steps[5]["vy"]) and
                abs(path[5][1]-y-1.153125)<.001 and by[11]["ground"]=="true" and
                all(by[i]["ground"]=="false" for i in range(2,11)), "wrong ceiling or landing")
        if name == "jump21":
            require(not masked and not restored and retired==start+2, "control")
        else:
            require(retired==100, "retired early")
            if name == "skyFree":
                launch, = [r for r in rows(folder,"touch") if r["phase"]=="solve" and
                           int(r["ticks"])==start+2]
                require(not masked and restored==list(range(12-start,33-start)) and
                        launch["age"]=="14" and launch["jumping"]=="true", "different native gap")
            elif name == "longSky":
                require(start==23 and masked==restored==list(range(-11,22)) and
                        erased==list(range(10,22)), "no natural-to-forced handoff")
            elif name == "repeatGap":
                require(masked==erased==restored==list(range(12-start,22)), "single jump")
            elif name == "skyGap":
                require(masked==erased==restored==list(range(4,22)), "air gap")
    return path


if __name__ == "__main__":
    if len(sys.argv)>1:
        print(json.dumps(saved(Path(sys.argv[1])),indent=2))
    else:
        replay("gap21","a9948887","b655f63e")
        replay("longGap21","a9948887","c79673b2")
        ref = replay("jump21","a9948887","6958afab")
        for name, probe in (("skyGap","b655f63e"), ("skyFree","6958afab"), ("longSky","c79673b2")):
            path = replay(name,"15a39300",probe)
            peak = max(math.dist(a,b) for a,b in zip(path,ref,strict=True))
            print("peak vs jump21",peak)
            require(peak<1e-6, "jump changed")
        replay("skyOpen","15a39300","1079a3d3")
        from late import walk
        from footfall import trace
        path = walk("strideSky","walk")
        ref = trace("footfree",False)
        peak = max(math.dist(a,b) for a,b in zip(path,ref,strict=True))
        folder = BASE / "strideSky"
        disk = json.loads((folder / "after.json").read_text())
        print("stride vs footfree",peak)
        require(peak<1e-6 and disk["ground"] and disk["ship"]==3 and disk["hp"]==20 and
                math.dist(path[-1],disk["position"])<.001 and
                (folder / "route.txt").read_text().splitlines()[1].startswith("15a39300"), "walk")
        replay("heldSky","15a39300","bfd48b3d")
        closed = replay("repeatGap","f835661f","c79673b2")
        require(max(math.dist(a,b) for a,b in zip(closed,replay("jump21","a9948887","6958afab"),
                                                 strict=True)) < 1e-6, "single press regression")
        baseline = replay("heldFree","a9948887","56cc283a")
        held = replay("heldAgain","f835661f","bfd48b3d")
        peak = max(math.dist(a,b) for a,b in zip(held,baseline,strict=True))
        print("held vs native peak",peak)
        require(peak < 1e-6, "double jump changed")
        current = replay("heldTest23","fea6dfd7","bfd48b3d")
        peak = max(math.dist(a,b) for a,b in zip(current,baseline,strict=True))
        print("held .23 trial vs .21 native",peak)
        require(peak < 1e-6, "new hull changed arc")
        replay("openTest23","fea6dfd7","1079a3d3")
        from newdeck import verify
        verify("helmSky",True,range(25),parent="newhelm",probe="2ea2dd91",build="15a39300")
