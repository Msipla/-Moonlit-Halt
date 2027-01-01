"""Verify why a zero-age test fails despite fresh contact at the end of every step."""
import math
from check import require, rows
from footfall import trace
from late import BASE, walk


def timepoints(name, new):
    folder = BASE / name
    route = (folder / "route.txt").read_text().splitlines()
    require("walk 23 screen=false" in route and "stop 34" in route and
            not any(r.startswith("correction ") and int(r.split()[2]) >= 23 for r in route),
            "input or correction")
    touch = rows(folder, "touch")
    for t in range(20, 27):
        solve, start = [r for r in touch if int(r["ticks"]) == t]
        require(int(solve["ns"]) < int(start["ns"]) and solve["phase"] == "solve"
                and start["phase"] == "start", "different hook order")
        require(solve["age"] == "0" and start["age"] == "1" and all(r["ground"] == "true"
                and r["last"] == "3" and r["original"] == ("3" if new else "null") for r in (solve, start)),
                "unexpected contact or original deck")
    index = rows(folder, "index")
    require(all(r["nearby"] == "true" for r in index if int(r["ticks"]) <= 44), "natural miss")
    if new:
        require(all(r["resolved"] == "true" and r["raw"] == "true" for r in rows(folder, "epoch")
                    if 45 <= int(r["ticks"]) <= 100), "did not hand back to native queries")


if __name__ == "__main__":
    timepoints("ageFour", False)
    timepoints("ageFive", True)
    walk("ageFour", "fall")
    test = walk("ageFive", "walk")
    free = trace("footfree", False)
    require(len(test) == len(free) == 38, "different walk")
    peak = max(math.dist(a, b) for a, b in zip(test, free))
    print("peak 3D discrepancy", peak)
    require(peak < .000001, "changed walk")
    walk("ageJump", "jump")
    midair = [q for q in rows(BASE/"ageJump", "touch") if q["phase"] == "solve"
              and 32 <= int(q["ticks"]) <= 34]
    require(len(midair) == 3 and all(q["done"] == "true" and q["ground"] == "false" for q in midair),
            "jump still armed")
