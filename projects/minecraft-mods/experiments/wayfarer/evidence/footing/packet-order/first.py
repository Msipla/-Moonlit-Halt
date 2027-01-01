"""The first available ship query can already be empty."""
from check import require, rows
from newdeck import BASE, verify


def legacy():
    verify("missFirst", False, range(14), stable=False)
    path = BASE / "missFirst"
    solves = [s for s in rows(path, "depth") if s["client"] == "true"]
    require(solves[0]["ticks"] == "18" and solves[0]["faces"] == "0" and
            solves[0]["vy"] == solves[0]["out_y"] and float(solves[0]["vy"]) < -.51, "first fall")
    corrections = [s.split() for s in (path / "route.txt").read_text().splitlines()
                   if s.startswith("correction ") and " 72.04 " in s]
    require([r[2] for r in corrections] == ["19", "26"], "server pullbacks")
    cycle = [s for s in rows(path, "client") if int(s["ticks"]) >= 32]
    require(len(cycle) == 177 and all(q["y"] == r["y"] for q, r in zip(cycle, cycle[3:])),
            "oscillation")
    require([round(float(s["y"]), 6) for s in cycle[:3]] == [71, 70.921600, 70.766368],
            "height cycle")
    end = rows(path, "server")[-1]
    require(end["ground"] == end["aboard"] == end["owner"] == "true" and end["y"] == cycle[-1]["y"]
            and float(end["hp"]) == 20, "end state")
    print("repetitions", len(cycle)//3)


def live():
    verify("saveFirst", True, range(14), native=range(20,39))
    path = BASE / "saveFirst"
    hull = rows(path, "hull")
    require([int(s["ticks"]) for s in hull if s["nearby"] == "false"] == list(range(20,39)),
            "hull gap")
    require(all(float(s["x1"]) == 0 and float(s["z1"]) == -15 for s in hull[:19]) and
            float(hull[19]["x1"]) == 10 and float(hull[19]["z1"]) == 0, "bounds")
    start = next(r for r in rows(path, "depth") if r["client"] == "true")
    require(float(start["vy"]) < -1.24 and start["out_y"] == "0.0" and start["faces"] == "24",
            "no first support")
    change = rows(path, "epoch")[1]
    require(change["ticks"] == "21" and change["generation"] == "2" and change["retired"] == "true",
            "core not replaced")


if __name__ == "__main__":
    legacy()
    live()
