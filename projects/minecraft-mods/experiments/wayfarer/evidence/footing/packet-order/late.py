"""Late loss of ship query results, measured relative to the first real input."""
from check import require, rows
from walk import BASE, BERTH


def walk(name, outcome):
    folder = BASE / name
    route = (folder / "route.txt").read_text().splitlines()
    require(BERTH["sha256"] in route[4] and any("All dimensions are saved" in s for s in route), "save")
    jump = outcome == "jump"
    start, = [int(s.split()[1]) for s in route if s.startswith("walk ")]
    require(f"walk {start} screen=false" in route and f"stop {start+11}" in route, "keys")
    require((f"jump {start+1}" in route) == jump, "jump key")
    steps = rows(folder, "arrival")
    require(all(r["move2"] == "0.0" and all(r["v"+k] == r[k+"2"] for k in "xyz")
                for r in steps), "arrival changed movement")
    retired, = [int(a["ticks"]) for a in steps if a["done"] == "true" and a["retired"] == "false"]
    queries = rows(folder, "index")
    candidate = rows(folder, "epoch")
    solves = [s for s in rows(folder, "depth") if s["client"] == "true"]
    require(len(solves) == len(queries) and len(candidate) == sum(int(q["ticks"]) <= 100 for q in queries),
            "missing sample")
    mask = [int(q["ticks"]) for q in queries if q["omit"] == "true"]
    require(mask == list(range(start+4, start+(7 if jump else 22))), "different mask")
    restored, absent = [], []
    for q, c, s in zip(queries, candidate, solves):
        t = int(q["ticks"])
        require(q["ticks"] == c["ticks"] == s["ticks"] and int(q["ns"]) < int(c["ns"]) < int(s["ns"]),
                "out of order")
        native = q["nearby"] == "true" and q["omit"] == "false"
        require(native == (c["raw"] == "true"), "unexpected input")
        if not native and c["resolved"] == "true":
            restored.append(t)
            require(c["supported"] == c["contains"] == c["exists"] == "true" and c["removed"] == "false"
                    and c["ship"] == "3" and int(s["faces"]) > 0 and abs(float(s["out_y"])) < .001,
                    "not a supported deck")
        if t in mask and c["resolved"] == "false":
            absent.append(t)
    client, server = [rows(folder, k) for k in ("client", "server")]
    by = {int(r["ticks"]): r for r in client}
    x, y, z = BERTH["position"]
    dy = [float(r["y"]) - y for r in client]
    print(name, "press", start, "exit", retired, "mask", (mask[0], mask[-1]),
          "restored", restored, "dy", round(min(dy), 6), round(max(dy), 6))
    require(len(client) >= 180 and len(server) >= 180 and
            all(float(r["hp"]) == 20 for r in client+server), "health or sample count")
    if jump:
        require(abs(float(by[start+2]["y"]) - y - .42) < .001 and retired <= start+2 and
                min(dy) > -.001 and 1.24 < max(dy) < 1.26, "jump changed")
        require(not any(t >= start+2 for t in restored) and absent == mask, "caught midair")
        require(client[-1]["ground"] == server[-1]["aboard"] == "true", "did not land")
        return
    require(all(by[t]["ground"] == "true" and by[t]["last"] == "3" and by[t]["age"] == "0"
                for t in range(start+1, start+4)), "not three fresh steps")
    require(.42 < x - float(by[start+3]["x"]) < .44, "wrong displacement")
    if outcome == "fall":
        require(retired == start+1 and not restored and absent == mask, "different failure")
        first = next(s for s in solves if int(s["ticks"]) == mask[0])
        require(first["faces"] == "0" and first["out_y"] == first["vy"] and
                float(first["vy"]) < -.078 and by[start+4]["ground"] == "false", "no fall at first miss")
        require(min(dy) < -9 and float(server[-1]["y"]) < y-9 and server[-1]["aboard"] == "false",
                "not lost")
        return
    require(not absent and restored == mask, "missed a step")
    require(all(abs(float(r["y"]) - y) < .001 for r in client+server)
            and server[-1]["aboard"] == client[-1]["pilot"] == "true", "left deck")
    return [[float(by[t][k]) for k in "xyz"] for t in range(start, start+38)]


if __name__ == "__main__":
    walk("lateOld", "fall")
    walk("lateNew", "fall")
    walk("lateJump", "jump")
