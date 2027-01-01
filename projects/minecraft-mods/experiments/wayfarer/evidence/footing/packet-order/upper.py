"""Match the upper floor to the release, collision solve and saved level."""
import json
import math
from whitecap.quay.span import corner
import sys
from boarding import report
from check import ROOT, require, rows
from epoch import epochs

BASE = ROOT / "whitecap"
BERTH = json.loads((BASE / "upper/berth.json").read_text())


def floor_test(name):
    folder = BASE / name
    route = (folder / "route.txt").read_text().splitlines()
    require(any("All dimensions are saved" in r for r in route), "save interrupted")
    baseline = name == "roofRaw"
    disk = json.loads((folder / "after.json").read_text())
    require(disk["hp"] == 20 and disk["ground"] and disk["ship"] == BERTH["ship"], "saved state")
    require(math.dist(corner(disk, disk["feet"]), disk["position"]) < .00001, "relative pose")
    require(disk["position"][1] == (74 if baseline else 77), "wrong saved storey")
    report(folder, not baseline, BERTH)
    for side in ("client", "server"):
        a = rows(folder, side)
        require(math.dist([float(a[-1][k]) for k in "xyz"], disk["position"]) < .001, "saved position")
        require(all(float(r["hp"]) == 20 for r in a), "health")
        if baseline:
            require(a[-1]["ground"] == a[-1]["contains"] == "true" and a[-1]["last"] == "3",
                    "lost the lower floor")
        else:
            require(all(math.dist([float(r[k]) for k in "xyz"], BERTH["position"]) < .001 for r in a),
                    "moved on the upper floor")
    index = rows(folder, "index")
    ends = {q["ticks"]: q for q in rows(folder, "client")}
    faces = [r for r in rows(folder, "depth") if r["client"] == "true"]
    require(len(index) == len(faces) > 32, "no paired queries")
    omitted, natural, lost = [], [], []
    for i, (q, r) in enumerate(zip(index, faces)):
        t = int(q["ticks"])
        end = ends[q["ticks"]]
        require(q["ticks"] == r["ticks"] and int(q["query"]) == i and
                int(q["ns"]) < int(r["ns"]) <= int(end["ns"]), "pair order")
        if q["omit"] == "true":
            omitted.append(i)
        if q["nearby"] == "false":
            natural.append(t)
        if float(r["vy"]) < -.01 and int(r["faces"]) == 0 and r["out_y"] == r["vy"]:
            lost.append(t)
    require(omitted == ([] if name == "roofFree" else list(range(10, 30))), "omission range")
    print("  forced", len(omitted), "native misses", natural, "through", lost)
    print("  post-login position packets", [int(s.split()[2]) for s in route if s.startswith("correction ")
                                              and int(s.split()[2]) != 0])
    if baseline:
        require(not natural and len(lost) == 18, "unexpected original query")
        first = index[10]["ticks"]
        require(int(first) in lost and ends[first]["block"] == BERTH["block"]
                and ends[first]["solid"] == "true", "wrong missing support")
        return
    changes, gaps, unresolved, unsupported = epochs(folder)
    if name == "roofFix":
        require(not natural and gaps == list(range(12, 32)), "not the same controlled gap")
        require((16, 2, "true") in changes, "no replacement")
    require(not unresolved and not unsupported and not lost, "incomplete support")
    a = rows(folder, "arrival")
    require(all(q["move2"] == "0.0" and all(q["v"+k] == q[k+"2"] for k in "xyz")
                for q in a), "injected position or velocity")
    for e in rows(folder, "epoch"):
        if int(e["ticks"]) in gaps:
            require(e["ship"] == "3" and e["exists"] == e["contains"] == e["supported"] == "true"
                    and e["removed"] == "false", "unverified support")


if __name__ == "__main__":
    for name in sys.argv[1:]:
        floor_test(name)
