"""Compare real and injected gaps over the floating Whitecap71 helm."""
import json
import math
from check import require, rows
from boarding import report
from newdeck import BASE, position, verify

PROBE = "2ea2dd91"


def original():
    folder = BASE / "wheelRaw"
    berth = json.loads((BASE / "newhelm/berth.json").read_text())
    report(folder, False, berth)
    route = (folder / "route.txt").read_text().splitlines()
    require(route[1].startswith("6a0cede3") and route[2].startswith(PROBE)
            and "All dimensions are saved" in route[-1], "run")
    q = rows(folder, "index")
    solves = [r for r in rows(folder, "depth") if r["client"] == "true"]
    require(len(solves) == len(q) == 161 and all(r["ticks"] == s["ticks"]
            and int(r["ns"]) < int(s["ns"]) for r,s in zip(q, solves)), "samples")
    require([int(r["ticks"]) for r in q if r["omit"] == "true"] == list(range(35,60))
            and all(r["nearby"] == "true" for r in q[:25]), "different mask")
    require(float(solves[0]["vy"]) < -1.5 and solves[0]["faces"] == "0"
            and solves[0]["vy"] == solves[0]["out_y"], "missed floor")
    require([int(s.split()[2]) for s in route if s.startswith("correction ") and
            " 69.969208" in s] == [35,41], "not two pullbacks")
    client = rows(folder, "client")
    server = rows(folder, "server")
    saved = json.loads((folder / "after.json").read_text())
    require(math.dist(position(client[-1]), saved["position"]) < 1e-5 and
            math.dist(position(server[-1]), saved["position"]) < .026 and
            saved["ship"] is None and saved["feet"] == [None]*3 and not saved["ground"]
            and saved["hp"] == 20 and saved["position"][1] < 62 and server[-1]["aboard"] == "false",
            "not lost from the ship")


def corrected(name, start, misses, mask):
    verify(name, True, range(mask), native=range(start,start+misses), parent="newhelm", probe=PROBE)
    hull = rows(BASE / name, "hull")
    require(all(float(r["x1"]) < .01 and float(r["z0"]) > -48 for r in hull[:misses])
            and float(hull[misses]["x1"]) > 9 and float(hull[misses]["z0"]) < -62, "bounds")
    first = next(r for r in rows(BASE / name, "depth") if r["client"] == "true")
    require(first["faces"] == "30" and float(first["vy"]) < -1.55 and
            abs(float(first["out_y"])) < .000001, "first solve")


if __name__ == "__main__":
    corrected("wheelFree", 26, 14, 0)
    corrected("wheelGap", 41, 20, 25)
    original()
