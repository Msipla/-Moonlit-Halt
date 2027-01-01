"""Verify client block-entity lifetimes against the actual candidate and solve."""
import sys
from check import ROOT, rows, require


def epochs(folder):
    raw = rows(folder, "index")
    solves = [r for r in rows(folder, "depth") if r["client"] == "true"]
    seen = rows(folder, "epoch")
    require(len(raw) == len(solves), "different query counts")
    triples = [(q, s) for q, s in zip(raw, solves) if int(q["ticks"]) <= 100]
    require(len(seen) == len(triples) > 0, "missing candidate sample")
    changes, gaps, losses, airborne = [], [], [], []
    for (q, s), e in zip(triples, seen):
        t = int(q["ticks"])
        require(q["ticks"] == e["ticks"] == s["ticks"], "different steps")
        require(int(q["ns"]) < int(e["ns"]) < int(s["ns"]), "different order")
        native = q["nearby"] == "true" and q["omit"] == "false"
        require(native == (e["raw"] == "true"), "unexpected candidate before patch")
        if e["changed"] == "true":
            changes.append((t, int(e["generation"]), e["retired"]))
        if not native:
            gaps.append(t)
            if e["resolved"] == "false":
                losses.append(t)
            if int(s["faces"]) == 0 or abs(float(s["out_y"])) > .001:
                airborne.append(t)
        else:
            require(e["resolved"] == "true", "removed original candidate")
    print(folder.name, "generation changes", changes, "misses", gaps, "unrecovered", losses,
          "unsupported", airborne)
    for k in ("client", "server"):
        a = rows(folder, k)
        print(k, len(a), "drop", round(float(a[0]["y"]) - min(float(r["y"]) for r in a), 8),
              "final", tuple(round(float(a[-1][j]), 5) for j in "xyz"))
    if folder.name == "oldcore":
        require([int(q["ticks"]) for q in raw if q["nearby"] == "false"] == list(range(12, 30)),
                "different native misses")
        require([int(q["ticks"]) for q in raw if q["omit"] == "true"] == gaps == list(range(12, 32)),
                "different schedule")
        require(changes == [(2, 1, "false"), (16, 2, "true"), (17, 3, "true")], "different replacements")
        require(losses == airborne == list(range(16, 32)), "no loss at change")
        step = next(e for e in seen if e["ticks"] == "16")
        require(step["ship"] == "3" and step["exists"] == step["contains"] == step["supported"] == "true"
                and step["removed"] == "false", "new core or footing invalid")
        result = next(r for r in solves if r["ticks"] == "16")
        end = next(r for r in rows(folder, "client") if r["ticks"] == "16")
        require(int(result["ns"]) < int(end["ns"]) and result["faces"] == "0"
                and result["out_y"] == result["vy"] and float(result["vy"]) < -.078,
                "different first step")
        log = (folder / "route.txt").read_text().splitlines()
        require("reload 16 true true" in log and "walk 23 screen=false" in log, "different input")
    if folder.name == "newcore":
        require(all(q["nearby"] == "true" for q in raw), "unexpected empty native query")
        require([int(q["ticks"]) for q in raw if q["omit"] == "true"] == gaps == list(range(12, 32)),
                "different schedule")
        require(changes == [(2, 1, "false"), (11, 2, "true"), (17, 3, "true")], "different replacements")
        require(not losses and not airborne, "lost restored support")
        require(all(e["ship"] == "3" and e["exists"] == e["contains"] == e["supported"] == "true"
                    and e["removed"] == "false" for e in seen if int(e["ticks"]) in gaps), "unsafe support")
        log = (folder / "route.txt").read_text().splitlines()
        require("reload 16 true true" in log and "walk 23 screen=true" in log, "different input")
    return changes, gaps, losses, airborne


if __name__ == "__main__":
    for name in sys.argv[1:]:
        epochs(ROOT / "whitecap" / name)
