"""Compare the same walk from a cold start, relative to the first key press."""
import math
from check import rows, require
from epoch import epochs
from walk import BASE, BERTH, trial


def trace(name, forced):
    folder = BASE / name
    events = (folder / 'route.txt').read_text().splitlines()
    begin, = [int(s.split()[1]) for s in events if s.startswith("walk ")]
    require(f"walk {begin} screen=false" in events and f"stop {begin+11}" in events, "input")
    require(("reload 16 true true" in events) == forced, "different replacement")
    require(any(s.startswith(BERTH['sha256']) and s.endswith("Whitecap34/level.dat") for s in events),
            "not the same berth")
    require(any("All dimensions are saved" in s for s in events), "no clean save")
    require(not any("moved wrongly" in s or "moved too quickly" in s or
                    s.startswith("correction ") and int(s.split()[2]) >= begin for s in events),
            "movement correction")
    changes, gaps, losses, unsupported = epochs(folder)
    require(not losses and not unsupported, "lost contact")
    index = rows(folder, "index")
    masked = [int(r["ticks"]) for r in index if r["omit"] == "true"]
    require(masked == (list(range(12, 38)) if forced else []), "mask")
    if forced:
        require(begin + 1 in masked and any(t == 17 and removed == "true"
                for t, _, removed in changes), "walk did not overlap forced gap or core not replaced")
    active = rows(folder, "arrival")
    require(all(r["move2"] == "0.0" and [r[k] for k in ("vx","vy","vz")] ==
                [r[k] for k in ("x2","y2","z2")] for r in active), "velocity or position edit")
    retired, = [int(r["ticks"]) for r in active if r["retired"] == "false" and r["done"] == "true"]
    if forced:
        require(retired == 38 and gaps == masked and all(r["nearby"] == "true" for r in index),
                "not a clean controlled gap")
        require(all(r["ship"] == "3" and r["exists"] == r["contains"] == r["supported"] == "true"
                and r["removed"] == "false" for r in rows(folder, "epoch") if int(r["ticks"]) in gaps),
                "invalid deck or keel")
    else:
        require(not gaps and retired == begin + 1, "different control")
    print("walk", begin, "native misses", sum(r["nearby"] == "false" for r in index), "exit", retired)
    client, server = (rows(folder, k) for k in ("client", "server"))
    x, y, z = BERTH["position"]
    for a in (client, server):
        require(len(a) >= 180 and all(float(r["hp"]) == 20 and abs(float(r["y"]) - y) < .001
                and abs(float(r["z"]) - z) < .001 for r in a), "drift or damage")
        require(abs(x - float(a[-1]["x"]) - 2.370697) < .001, "walk distance")
    require(client[-1]['pilot'] == server[-1]['owner'] == server[-1]['aboard'] == 'true', "not aboard")
    path = [tuple(float(r[k]) for k in "xyz") for r in client if begin <= int(r["ticks"]) <= begin + 37]
    require(len(path) == 38 and abs(path[0][0] - path[1][0] - .098) < 1e-5, "first step")
    return path


if __name__ == "__main__":
    forced = trace('footfall', True)
    for name, path in (("stride", list(trial('stride', True, 30).values())),
                       ("unforced", trace('footfree', False))):
        require(len(path) == len(forced), "walk length")
        error = max(math.dist(a, b) for a, b in zip(forced, path))
        print(name, "peak 3D distance between local walks", error)
        require(error < .001, "different trajectory")
