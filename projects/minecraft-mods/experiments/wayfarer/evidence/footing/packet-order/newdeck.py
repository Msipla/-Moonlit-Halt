"""Reopen a saved deck and follow support from query through final player NBT."""
import json
import math
from boarding import report
from check import ROOT, require, rows
from epoch import epochs
from whitecap.quay.span import corner

BASE = ROOT / "whitecap"


def position(r):
    return [float(r[k]) for k in "xyz"]


def verify(name, patched, mask, stable=True, native=(), parent="newdeck", probe="ede3a463", build=None):
    berth = json.loads((BASE / parent / "berth.json").read_text())
    folder = BASE / name
    start = json.loads((BASE / parent / "pose.json").read_text())
    require(start["level"] == berth["sha256"] and
            math.dist(corner(start, berth["feet"]), berth["position"]) < 1e-5, "source")
    route = (folder / "route.txt").read_text().splitlines()
    require(route[1].startswith(build or ("e6f816ed" if patched else "6a0cede3")) and route[2].startswith(probe)
            and "All dimensions are saved" in route[-1], "build or shutdown")
    report(folder, stable, berth)
    saved = json.loads((folder / "after.json").read_text())
    require(saved["ship"] == 3 and saved["ground"] and saved["hp"] == 20 and
            math.dist(corner(saved, saved["feet"]), saved["position"]) < 1e-5, "saved state")
    for side in ("client", "server"):
        samples = rows(folder, side)
        require(math.dist(position(samples[-1]), saved["position"]) < .001, "save after last sample")
        if stable:
            require(all(math.dist(position(r), berth["position"]) < .001 for r in samples)
                    and math.dist(saved["feet"], berth["feet"]) < .001, "wrong storey")
    index = rows(folder, "index")
    solves = [r for r in rows(folder, "depth") if r["client"] == "true"]
    require(len(index) == len(solves) >= 100, "missing query")
    require([i for i, r in enumerate(index) if r["omit"] == "true"] == list(mask), "mask schedule")
    times = [int(index[i]["ticks"]) for i in mask]
    natural = [int(q["ticks"]) for q in index if q["nearby"] == "false"]
    print(name, len(index), "natural", natural, "masked", times)
    for i, (q, s) in enumerate(zip(index, solves)):
        require(i == int(q["query"]) and q["ticks"] == s["ticks"] and
                int(q["ns"]) < int(s["ns"]), "wrong query order")
        if stable and i in mask:
            require(int(s["faces"]) > 0 and abs(float(s["out_y"])) < .001, "solver missed floor")
    require(natural == list(native), "different native misses")
    if stable:
        for line in route:
            if line.startswith("correction "):
                target = list(map(float, line.split(" -> ")[1].split()[:3]))
                require(math.dist(target, berth["position"]) < .001, "server pulled back")
    if patched:
        changes, gaps, unresolved, missing = epochs(folder)
        require(gaps == sorted(set(times + natural)) and not unresolved and not missing, "gap or support")
        for e in rows(folder, "epoch"):
            if e["raw"] == "false":
                require(e["ship"] == "3" and e["exists"] == e["supported"] == e["contains"] == "true"
                        and e["removed"] == "false", "unverified deck")
        a = rows(folder, "arrival")
        require(all(q["move2"] == "0.0" and all(q["v"+k] == q[k+"2"] for k in "xyz")
                    for q in a), "position or velocity changed")
        require([r["ticks"] for r in a if r["retired"] == "false" and r["done"] == "true"] == ["100"],
                "unexpected exit")


if __name__ == "__main__":
    verify("newNative", False, [])
    verify("newWatch", True, [])
    verify("newGap", True, range(10, 30))
