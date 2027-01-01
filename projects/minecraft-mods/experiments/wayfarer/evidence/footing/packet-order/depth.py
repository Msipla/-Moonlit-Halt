"""Inspect the requested and returned movement at the two cold-start berths."""
from check import ROOT, require, rows
from boarding import report
import argparse
import json
import math


def index_events(folder, solved, gap):
    queries=rows(folder,"index")
    require(len(queries)==len(solved), "unmatched spatial query")
    missing,masked,recovered=[],[],[]
    for n,(q,r) in enumerate(zip(queries,solved)):
        require(q["ticks"]==r["ticks"] and int(q["query"])==n and int(q["ns"])<int(r["ns"]),
                "unpaired query")
        if q["omit"]=="true":
            masked.append(n)
        if q["nearby"]=="false" or q["omit"]=="true":
            missing.append(n)
            if int(r["faces"])>0 and float(r["vy"])<-.01 and abs(float(r["out_y"]))<=.001:
                recovered.append(n)
    start,count=gap
    require(start>=0 and count>=0,"invalid omission schedule")
    require(masked==list(range(start,start+count)),"unexpected omission schedule")
    print("  empty or withheld",len(missing), "including withheld",len(masked),
          "with downward contact",len(recovered))
    if count:
        require(all(queries[n]["nearby"]=="true" for n in masked),"not a controlled omission")
        require(len(set(queries[n]["ticks"] for n in masked))==count, "not separate ticks")
    return set(masked).issubset(recovered)


def inspect(folder, gap, strict):
    ends=rows(folder,"client")
    by_tick={r["ticks"]:r for r in ends}
    solved=[r for r in rows(folder,"depth") if r["client"]=="true"]
    require(solved and all(int(a["ns"])<int(b["ns"]) for a,b in zip(solved,solved[1:])), "solver clock")
    for r in solved:
        end=by_tick[r["ticks"]]
        require(int(r["ns"])<=int(end["ns"]) and int(r["faces"])>=0,"missing query or tick end")
    if (folder/"index.csv.gz").exists():
        repaired=index_events(folder,solved,gap)
        require(not strict or repaired,"withheld candidates not recovered")
    else:
        require(gap==(0,0), "no index trace")
    through=[r for r in solved if r["faces"]=="0" and float(r["vy"])<-.01 and r["out_y"]==r["vy"]]
    print(folder.name, "client queries",len(solved),"empty, downward unchanged",len(through))
    for r in through[:4]:
        end=by_tick[r["ticks"]]
        print(f'  {r["ticks"]} local Y {float(r["local_y"]):.6f} request {float(r["vy"]):.6f} '
              f'out {float(r["out_y"]):.6f} floor {end["solid"]} drive {end["drive"]} waiting {end["unloaded"]}')
    if strict:
        require(not through,"empty query let the player fall")
        release=next(r for r in ends if r["unloaded"]=="false")
        for line in (folder/"route.txt").read_text().splitlines():
            if line.startswith("correction "):
                require(int(line.split()[1])<int(release["ns"]), "correction after release")
    arrival=folder/"arrival.csv.gz"
    if arrival.exists():
        calls=rows(folder,"arrival")
        require(all(r["move2"]=="0.0" and r["vx"]==r["x2"] and r["vz"]==r["z2"] for r in calls),
                "position or horizontal intervention")
        if strict:
            require(all(r["vy"]==r["y2"] for r in calls),"changed vertical velocity")
            retire=[r for r in calls if r["retired"]=="false" and r["done"]=="true"]
            require(len(retire)==1 and retire[0]["ticks"]=="100", "unexpected guard retirement")
        print("  vertical edits",[(r["ticks"],r["vy"],r["y2"]) for r in calls if r["vy"]!=r["y2"]][:10])
    if folder.name=="twice":
        fixes=[int(line.split()[2]) for line in (folder/"route.txt").read_text().splitlines()
               if line.startswith("correction ") and int(line.split()[2])>=2]
        require(fixes==[9,15], "different corrections")
        hit=next(r for r in solved if r["ticks"]=="21")
        require(hit["vx"]==hit["vz"]=="0.0" and hit["faces"]=="14", "different movement request")
        dx,dz=float(hit["out_x"]),float(hit["out_z"])
        shift=math.hypot(dx,dz)
        require(.7798<shift<.7799, "horizontal response")
        for side in ("client","server"):
            a=rows(folder,side)
            final=[float(a[-1][k])-float(a[0][k]) for k in "xz"]
            require(math.dist(final,(dx,dz))<.00001, "offset did not persist")
        print(f"  corrections at {fixes}, horizontal response {shift:.6f} at tick 21, retained on both sides")
    if folder.name=="lost":
        require([r["ticks"] for r in through[:2]]==["38","39"],"missing loss")
        require(all(by_tick[r["ticks"]]["unloaded"]=="false" and by_tick[r["ticks"]]["drive"]==
                    by_tick[r["ticks"]]["solid"]=="true" for r in through[:2]), "not the recorded conditions")
        require(all(r["vy"]==r["y2"] for r in calls),"different intervention")
        require(math.isclose(float(by_tick["37"]["y"])-float(by_tick["39"]["y"]),1.3687835056,abs_tol=1e-7),
                "different fall")
        require(any(l.startswith("correction ") and l.split()[2]=="39" for l in
                    (folder/"route.txt").read_text().splitlines()), "missing position correction")


if __name__=="__main__":
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument("runs",nargs="+")
    parser.add_argument("--strict",action="store_true")
    parser.add_argument("--gap",nargs=2,type=int,metavar=("SKIP","COUNT"),default=(0,0))
    parser.add_argument("--parent",choices=("jan","mariner"),default="jan")
    args=parser.parse_args()
    base=ROOT/"whitecap"
    berth=json.loads((base/args.parent/"berth.json").read_text())
    for name in args.runs:
        inspect(base/name,tuple(args.gap),args.strict)
        report(base/name,args.strict,berth)
