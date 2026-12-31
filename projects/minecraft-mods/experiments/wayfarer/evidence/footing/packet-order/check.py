"""Summarize a straight run without merging movements in the same world tick."""
import csv
import gzip
import math
from pathlib import Path
import sys

ROOT = Path(__file__).resolve().parent


def require(condition, reason):
    if not condition:
        raise ValueError(reason)


def rows(folder, source):
    with gzip.open(folder / (source + ".csv.gz"), "rt") as f:
        return list(csv.DictReader(f))


def bounds(data, field):
    values = [float(row[field]) for row in data]
    require(values and all(map(math.isfinite, values)), field)
    return min(values) - values[0], max(values) - values[0], values[-1] - values[0]


def gaps(data, field):
    times = [int(row[field]) for row in data]
    dt = [(b-a)/1e6 for a, b in zip(times, times[1:])]
    require(dt and min(dt) > 0, field)
    return f"{len(times)} frames, max {max(dt):.3f} ms, >250 ms {sum(x>250 for x in dt)}"


def report(folder):
    s, c, q = (rows(folder, name) for name in ("server", "client", "voyage"))
    ticks = [r for r in s if r["event"] == "server_end"]
    steps = [r for r in c if r["event"] == "step"]
    frames = [r for r in c if r["event"] == "render"]
    for seq, field in [(ticks,"world"), (q,"world"), (steps,"step")]:
        require(len(seq)>300 and all(int(b[field]) == int(a[field])+1
                for a,b in zip(seq,seq[1:])), "incomplete " + field)
    require(all(float(r["health"]) == 20 and r["same"] == "true" for r in ticks), "rider lost")
    require(all(r["owner"] == r["dinner"] == "true" and r["bread"] == "1" for r in q), "cargo")
    require(float(q[-1]["travel"])>10 and q[-1]["moving"]=="false"
            and float(q[-1]["speed"])==0, "did not travel and stop")
    require(all(r["first_person"] == "true" for r in frames), "camera")
    # A walk_out follows the ship-local packet, including during deliberate movement.
    # Never substitute a different packet just because it has the same step or world.
    order = ["ship_in", "ship_out", "walk_in", "walk_out"]
    events = [r for r in s if r["event"] in order]
    require(len(events)>=400 and [r["event"] for r in events]==order*(len(events)//4), "packet order")
    errors = []
    queued = 0
    for ship, dispatched, walk, result in zip(*(events[i::4] for i in range(4))):
        z = float(ship["packet_ship_local_z"])
        require(z==float(dispatched["packet_ship_local_z"]) and
                int(ship["elapsed_ns"])<=int(dispatched["elapsed_ns"])<=int(walk["elapsed_ns"])<=int(result["elapsed_ns"]),
                "packet or time mismatch")
        queued += math.isfinite(float(dispatched["queued_z"]))
        errors.append(abs(float(result["local_z"])-z))
    at_end = [abs(float(r["local_z"])-float(r["contact_z"])) for r in ticks]
    require(all(map(math.isfinite, errors+at_end)), "missing local position")
    print(folder.name, len(ticks), "ticks,", len(errors), "pairs,", queued, "queued")
    for name, values in [("post-move vs reported Z",errors),("end vs last contact Z",at_end)]:
        print(f"  {name} max {max(values):.9f}, >0.1 {sum(x>.1 for x in values)}")
    for name, seq, key in [("server",ticks,"local_"),("client",steps,"local_"),("camera",frames,"camera_local_")]:
        lo, hi, end = bounds(seq,key+"z")
        low, peak, land = bounds(seq,key+"y")
        print(f"  {name} Z [{lo:.8f},{hi:.8f}] end {end:.8f} Y [{low:.6f},{peak:.6f}]")
    if folder.name.startswith("walk"):
        actions = [line.split(",") for line in (folder/"route.txt").read_text().splitlines() if line.startswith("input,")]
        require([int(a[2]) for a in actions]==list(range(1,55)) and
                [[int(a[2]) for a in actions if a[i]=="true"] for i in (3,4,5)]==
                [list(range(9,14)),list(range(25,30)),[39]], "input sequence")
        for seq in [steps,ticks]:
            z0=float(seq[0]["local_z"])
            y0=float(seq[0]["local_y"])
            forward=next(i for i,r in enumerate(seq) if float(r["local_z"])<z0-.6)
            back=next(i for i,r in enumerate(seq) if i>forward and abs(float(r["local_z"])-z0)<.12)
            jump=next(i for i,r in enumerate(seq) if i>back and float(r["local_y"])>y0+.9 and r["ground"]=="false")
            require(jump<len(seq)-5 and all(r["ground"]=="true" and abs(float(r["local_y"])-y0)<.02 and
                    abs(float(r["local_z"])-z0)<.05 for r in seq[-5:]), "did not land at rest")
    print("  render",gaps(frames,"elapsed_ns"))
    if (folder/"frames.csv.gz").exists():
        print("  capture",gaps(rows(folder,"frames"),"ns"))
    return max(errors + at_end)


if __name__ == "__main__":
    for label in sys.argv[1:] or ("stand","standpair","walk","walkpair"):
        report(ROOT / label)
