"""Follow both clocks through a cold start at the Whitecap helm."""
import argparse
import json
import math
from check import ROOT, require, rows


def intervention(folder, previous):
    events=rows(folder,"arrival")
    require(all(a["move2"]=="0.0" and a["vx"]==a["x2"] and a["vz"]==a["z2"]
                for a in events), "position or horizontal speed changed")
    edits=[a for a in events if a["vy"]!=a["y2"]]
    finish=[a for a in events if a["retired"]=="false" and a["done"]=="true"]
    require(len(edits)==1 and edits==finish, "expected one intervention on retirement")
    hit=edits[0]
    require(hit["ticks"]==previous["ticks"] and hit["vy"]==previous["vy"]
            and float(hit["vy"])<0 and hit["y2"]=="0.0" and hit["paused"]=="false"
            and 0<=float(hit["held2"])<=1e-6, "wrong intervention")
    require(len(events)>events.index(hit)+30 and all(a["retired"]=="true"
            for a in events[events.index(hit)+1:]), "arrival did not retire")
    print(f'  once at start of client tick after {hit["ticks"]}, vy={hit["vy"]} -> 0')


def report(folder, strict, berth):
    failed=[]
    route=(folder/"route.txt").read_text().splitlines()
    world=berth.get("world","Whitecap")
    digests=[l.split()[0] for l in route if l.endswith(f"saves/{world}/level.dat")]
    require(digests==[berth["sha256"]], "different source level.dat")
    ship=str(berth["ship"])
    def distance(r):
        return math.dist(berth["position"],[float(r[k]) for k in "xyz"])
    print(folder.name)
    for side in ("client","server"):
        a=rows(folder,side)
        def y(r):
            return float(r["y"])
        require(len(a)>=10 and all(int(b["ns"])>int(x["ns"]) for x,b in zip(a,a[1:])), "clock")
        start=y(a[0])
        require(distance(a[0])<.001, "wrong saved position")
        phase=side=="client" and (folder/"phase.csv.gz").is_file()
        if phase:
            clocks=rows(folder,"phase")
            require([r["ticks"] for r in clocks]==[r["ticks"] for r in a], "phase alignment")
            require(all(r["paused"]=="true" for r in clocks if r["ticks"]=="0"),
                    "unexplained zero tick")
        require(all(int(b["ticks"])==int(x["ticks"])+1 or
                    (phase and b["ticks"]==x["ticks"]=="0")
                    for x,b in zip(a,a[1:])), "missing samples")
        solid=next((r["ticks"] for r in a if r["solid"]=="true"),None)
        release=next((i for i,r in enumerate(a) if r["unloaded"]=="false"),None)
        require(release is not None and release>0, "no observed wait and release")
        supporting=a[release]
        previous=a[release-1]
        require(previous["unloaded"]=="true", "no release from VS hold")
        require(supporting["solid"]=="true" and supporting["block"]==berth.get("block","block.wayfarer.teak_floor") and supporting["ship"]==ship,
                "different floor")
        delta=y(supporting)-y(previous)
        changes=[round(y(r)-start,8) for r in a]
        low=min(changes)
        peak=max(map(distance,a))
        print(f'  {side} n={len(a)} solid at {solid}, release at {supporting["ticks"]}, preceding vy={float(previous["vy"]):.6f}, '
              f'first dy={delta:.6f}, low={low:.6f}, high={max(changes):.6f}, end={changes[-1]:.6f}, peak 3D={peak:.6f}')
        if side=="client" and folder.name in ("release","drift"):
            action="remove " if folder.name=="release" else "held "
            events=[line.split("CHECK/ "+action)[-1].split() for line in route if "CHECK/ "+action in line]
            require(len(events)==(1 if folder.name=="release" else 25), "intervention count")
            require(events[-1][0]==previous["ticks"] and events[-1][1]==previous["vy"],
                    "wrong release step or velocity")
        if side=="client" and (folder/"arrival.csv.gz").exists() and not (folder/"depth.csv.gz").exists():
            intervention(folder,previous)
        if strict:
            good=len(a)>=150 and all(abs(v)<=.1 for v in changes)
            good=good and all(distance(r)<=.1 and float(r["hp"])==20 for r in a)
            for r in a[-30:]:
                good=good and r["ground"]==r["contains"]==r["solid"]==r["drive"]=="true"
                good=good and r["last"]==r["ship"]==ship
                if side=="server":
                    good=good and r["known"]==r["aboard"]==r["owner"]=="true"
                else:
                    good=good and int(r["status"])>0 and r["pilot"]=="true"
            if not good:
                failed.append(side)
    require(not failed, "cold start outside tolerance on "+str(failed))


if __name__=="__main__":
    cli=argparse.ArgumentParser(description=__doc__)
    cli.add_argument("runs",nargs="+")
    cli.add_argument("--strict",action="store_true")
    cli.add_argument("--parent", default="tour", help="source voyage with berth.json")
    opt=cli.parse_args()
    berth=json.loads((ROOT/"whitecap"/opt.parent/"berth.json").read_text())
    for name in opt.runs:
        report(ROOT/"whitecap"/name,opt.strict,berth)
