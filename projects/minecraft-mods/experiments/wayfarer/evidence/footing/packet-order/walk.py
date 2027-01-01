"""Walk across the dining room with and without a missing collision candidate."""
import json
from check import ROOT, require, rows
from depth import index_events

BASE = ROOT / "whitecap"
BERTH = json.loads((BASE / "mariner/berth.json").read_text())


def trial(name, omitted, expected_exit):
    folder = BASE / name
    log = (folder / "route.txt").read_text().splitlines()
    require("walk 23 screen=false" in log and "stop 34" in log, "different input")
    require(BERTH["sha256"] in log[4] and any("All dimensions are saved" in s for s in log), "wrong save")
    require(not any("moved wrongly" in s or "moved too quickly" in s for s in log), "movement rejection")
    require(not any(s.startswith("correction ") and int(s.split()[2]) >= 23 for s in log), "corrected walk")
    client, server = (rows(folder, k) for k in ("client", "server"))
    solves = [r for r in rows(folder, "depth") if r["client"] == "true"]
    recovery = index_events(folder, solves, (10, 18) if omitted else (0, 0))
    handoff = rows(folder, "arrival")
    require(all(r["move2"] == "0.0" and all(r[f"v{k}"] == r[f"{k}2"] for k in "xyz")
                for r in handoff), "arrival hook moved the player")
    end = next(int(r["ticks"]) for r in handoff if r["done"] == "true")
    require(end == expected_exit, "retired on a different tick")
    band = [r for r in solves if 12 <= int(r["ticks"]) <= 30]
    require([int(r["ticks"]) for r in band] == list(range(12, 31)), "missing step")
    require(abs(float(band[12]["vx"]) + .098) < .00001, "first forward displacement")
    x, y, z = BERTH["position"]
    print(name, "exit", end, "t24 polygons", band[12]["faces"], "samples", len(client), len(server),
          "final Y", *(round(float(a[-1]["y"]), 6) for a in (client, server)))
    if name == "outset":
        require(not recovery and all(r["faces"] == "0" and r["out_y"] == r["vy"]
                                      for r in band[12:-1]), "missing loss of support")
        require(float(band[-1]["local_y"]) < .5 and int(band[-1]["faces"]) > 0, "different re-entry")
        require(float(client[-1]["y"]) < y - 9 and server[-1]["aboard"] == "false", "no fall")
        return
    require(recovery and all(int(r["faces"]) and abs(float(r["out_y"])) < .001
                             for r in band), "lost contact")
    for trace in (client, server):
        dy = max(abs(float(r["y"]) - y) for r in trace)
        dz = max(abs(float(r["z"]) - z) for r in trace)
        progress = x - float(trace[-1]["x"])
        print("  west", round(progress, 6), "peak |dy|", round(dy, 7), "|dz|", round(dz, 7))
        require(dy < .001 and dz < .001 and progress > 1.5, "bad path")
        require(all(float(r["hp"]) == 20 for r in trace), "damage")
    require(server[-1]["aboard"] == server[-1]["owner"] == client[-1]["pilot"] == "true", "lost ship")
    require(abs(float(client[-1]["x"]) - float(server[-1]["x"])) < .001, "different endpoint")
    return {int(r["ticks"]): tuple(float(r[k]) for k in "xyz") for r in client if 23 <= int(r["ticks"]) <= 60}


if __name__ == "__main__":
    trial("outset", True, 24)
    trial("stride", True, 30)
