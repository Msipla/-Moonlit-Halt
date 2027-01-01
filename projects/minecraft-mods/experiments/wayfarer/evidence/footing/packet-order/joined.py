"""Crossing.21 without query suppression. Compare at equal offsets from W."""
import math
from check import require, rows
from epoch import epochs
from footfall import trace
from newdeck import verify, position
from walk import BASE, BERTH

BUILD = "a994888745b0d161300489c200a010144212e51535512dc1065c913e74d6efcd"


def travel(name, jump):
    folder = BASE / name
    route = (folder / "route.txt").read_text().splitlines()
    require(route[1].startswith(BUILD) and route[2].startswith("6958afab") and
            route[4].startswith(BERTH["sha256"]) and "All dimensions are saved" in route[-1], "run")
    begin, = [int(s.split()[1]) for s in route if s.startswith("walk ")]
    require(f"walk {begin} screen=false" in route and f"stop {begin+11}" in route and
            [s for s in route if s.startswith("jump ")] == ([f"jump {begin+1}"] if jump else []), "keys")
    require(not any("moved wrongly" in s or "moved too quickly" in s or
                    s.startswith("correction ") and int(s.split()[2]) >= begin for s in route), "correction")
    index = rows(folder, "index")
    require(all(q["omit"] == "false" for q in index), "mask")
    _, gaps, lost, unsupported = epochs(folder)
    require(not lost and not unsupported and gaps == ([] if jump else list(range(12, 33))), "query")
    require(all(c["ship"] == "3" and c["exists"] == c["contains"] == c["supported"] == "true" and
                c["removed"] == "false" for c in rows(folder, "epoch") if c["raw"] == "false"), "keel")
    a = rows(folder, "arrival")
    require(all(r["move2"] == "0.0" and all(r["v"+k] == r[k+"2"] for k in "xyz") for r in a),
            "position or velocity changed")
    require([int(r["ticks"]) for r in a if r["retired"] == "false" and r["done"] == "true"]
            == [begin+2 if jump else 100], "exit")
    client, server = [rows(folder, side) for side in ("client", "server")]
    x,y,z = BERTH["position"]
    for side in (client, server):
        heights = [float(s["y"]) - y for s in side]
        require(len(side) >= 180 and all(float(s["hp"]) == 20 and abs(float(s["z"])-z)<.001 for s in side)
                and min(heights)>-.001 and abs(max(heights)-(1.153125 if jump else 0)) < .001 and
                abs(heights[-1])<.001 and side[-1]["ground"] == "true", "height or health")
    require(client[-1]["pilot"] == server[-1]["aboard"] == server[-1]["owner"] == "true" and
            math.dist(position(client[-1]),position(server[-1])) < .001, "lost owner or position")
    path = [position(r) for r in client if begin <= int(r["ticks"]) <= begin+37]
    require(len(path) == 38 and abs(path[0][0]-path[1][0]-.098)<1e-5, "first step")
    print(name, "west", x-path[-1][0], "rise", max(p[1] for p in path)-y)
    if not jump:
        offset = max(math.dist(u,v) for u,v in zip(path, trace("footfree",False), strict=True))
        print("peak displacement from control", offset)
        require(offset < 1e-6, "walk changed")
        return
    solves = {int(s["ticks"])-begin:s for s in rows(folder,"depth") if s["client"]=="true"}
    ceiling, landing = solves[5], solves[11]
    require(abs(path[2][1]-y-.42)<.001 and 0 < float(ceiling["out_y"]) < float(ceiling["vy"]) and
            abs(float(ceiling["local_y"])+float(ceiling["out_y"])-3.2)<.001 and
            float(landing["vy"]) < float(landing["out_y"]) < 0 and abs(path[11][1]-y)<.001,
            "headroom or landing")


if __name__ == "__main__":
    verify("helm21", True, [], parent="newhelm", probe="2ea2dd91", build=BUILD)
    travel("stride21", False)
    travel("jump21", True)
