"""Inspect the requested and returned movement at the JanSea1 delivery berth."""
from check import ROOT, require, rows
from boarding import report
import argparse
import json
import math


def inspect(folder):
    ends=rows(folder,"client")
    by_tick={r["ticks"]:r for r in ends}
    solved=[r for r in rows(folder,"depth") if r["client"]=="true"]
    require(solved and all(int(a["ns"])<int(b["ns"]) for a,b in zip(solved,solved[1:])), "solver clock")
    for r in solved:
        end=by_tick[r["ticks"]]
        require(int(r["ns"])<=int(end["ns"]) and int(r["faces"])>=0,"missing query or tick end")
    through=[r for r in solved if r["faces"]=="0" and float(r["vy"])<-.01 and r["out_y"]==r["vy"]]
    print(folder.name, "client queries",len(solved),"empty, downward unchanged",len(through))
    for r in through[:4]:
        end=by_tick[r["ticks"]]
        print(f'  {r["ticks"]} local Y {float(r["local_y"]):.6f} request {float(r["vy"]):.6f} '
              f'out {float(r["out_y"]):.6f} floor {end["solid"]} drive {end["drive"]} waiting {end["unloaded"]}')
    arrival=folder/"arrival.csv.gz"
    if arrival.exists():
        calls=rows(folder,"arrival")
        require(all(r["move2"]=="0.0" and r["vx"]==r["x2"] and r["vz"]==r["z2"] for r in calls),
                "position or horizontal intervention")
        print("  vertical edits",[(r["ticks"],r["vy"],r["y2"]) for r in calls if r["vy"]!=r["y2"]][:10])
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
    args=parser.parse_args()
    base=ROOT/"whitecap"
    berth=json.loads((base/"jan/berth.json").read_text())
    for name in args.runs:
        inspect(base/name)
        report(base/name,args.strict,berth)
