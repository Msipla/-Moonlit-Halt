"""Cross-check logged world bounds, the actual broad phase, and the resolved movement."""
import json
import math
import sys
from check import ROOT, require, rows
from depth import inspect
from boarding import report


def diagnose(folder,berth):
    inspect(folder,(0,0),False)
    report(folder,False,berth)
    index=rows(folder,"index")
    hulls=rows(folder,"hull")
    solves=[r for r in rows(folder,"depth") if r["client"]=="true"]
    ends={r["ticks"]:r for r in rows(folder,"client")}
    relevant=[(q,r) for q,r in zip(index,solves) if int(q["ticks"])<=100]
    require(len(hulls)==len(relevant)>0,"hull samples")
    missing=[]
    recovered=[]
    sizes={}
    for h,(q,r) in zip(hulls,relevant):
        tick=q["ticks"]
        end=ends[tick]
        require(tick==h["ticks"] and int(q["ns"])<int(h["ns"])<int(r["ns"]), "unpaired bounds")
        require(q["omit"]=="false", "artificial omission")
        bounds=[(float(h[k+"0"]),float(h[k+"1"])) for k in "xyz"]
        sizes[int(tick)]=tuple(round(hi-lo) for lo,hi in bounds)
        if q["nearby"]=="false":
            missing.append(int(tick))
            require(h["nearby"]=="false" and h["v2"]==h["omega2"]=="0.0","ship moved or visible")
            require(end["solid"]==end["drive"]=="true" and end["unloaded"]=="false", "floor not ready")
            require(any(f<lo or f>hi for f,(lo,hi) in zip(berth["position"],bounds)), "bounds still contain saved feet")
            if int(r["faces"])>0 and float(r["vy"])<-.01 and abs(float(r["out_y"]))<.001:
                recovered.append(int(tick))
    fixes=[]
    for line in (folder/"route.txt").read_text().splitlines():
        if not line.startswith("correction "):
            continue
        tick=int(line.split()[2])
        if not tick:
            continue
        xyz=list(map(float,line.split(" -> ")[1].split()[:3]))
        fixes.append((tick,round(math.dist(xyz,berth["position"]),6)))
    print("  changes",[(t,size) for t,size in sizes.items() if size!=sizes.get(t-1)])
    print("  missing",missing,"supported",len(recovered),"position packets (tick, distance to save)",fixes)
    if folder.name=="shoal":
        require(missing==list(range(12,30)) and not recovered,"different gap")
        require(all(sizes[i]==(10,1,7) for i in missing) and sizes[11]==sizes[30]==(19,19,63),"different bounds")
        require(all(r["faces"]=="0" for r in solves if int(r["ticks"]) in missing), "unexpected contact")
        require(fixes==[(10,0.0),(18,.04),(26,.04)],"different corrections")
    if folder.name=="replacement":
        require(missing==list(range(12,32)) and recovered==list(range(12,17)), "different loss")
        require(all(sizes[i]==(10,1,11) for i in missing) and sizes[11]==sizes[32]==(19,19,63),
                "different bounds")
        require(fixes==[(10,0.0),(21,.04),(27,.04)], "different corrections")
        require(all(ends[str(i)]["ground"]=="true" for i in recovered)
                and ends["17"]["ground"]=="false", "different first fall")
        require("walk 23 screen=false" in (folder/"route.txt").read_text().splitlines(),
                "different first input")
    if folder.name=="tideglass":
        require(missing==recovered==list(range(20,36)), "natural gap not recovered")
        require(all(sizes[i]==(10,5,16) for i in missing) and sizes[19]==sizes[36]==(19,19,63),
                "different bounds")
        require(fixes==[(10,0.0)],"different corrections")
        require("walk 23 screen=true" in (folder/"route.txt").read_text().splitlines(),
                "input attempted on an open screen")


if __name__=="__main__":
    base=ROOT/"whitecap"
    berth=json.loads((base/"mariner/berth.json").read_text())
    for name in sys.argv[1:]:
        diagnose(base/name,berth)
