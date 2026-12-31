"""Summarize a voyage without merging movements in the same world tick."""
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


def stats(values):
    values = sorted(values)
    require(values and values[0]>0, "non-positive elapsed time")
    mid, p95, p99 = (values[math.ceil(q * len(values))-1] for q in (.5, .95, .99))
    return (f"n={len(values)} p50={mid:.3f} p95={p95:.3f} p99={p99:.3f}"
            f" max={values[-1]:.3f}ms >250ms={sum(v>250 for v in values)}")


def server_times(events):
    # A recording can begin or end inside a tick. Only measure complete spans.
    start = None
    times = []
    for r in events:
        if r["event"]=="server_start":
            require(start is None, "missing tick end")
            start = int(r["elapsed_ns"])
        elif r["event"]=="server_end":
            if start is not None:
                times.append((int(r["elapsed_ns"])-start)/1e6)
            else:
                require(not times, "missing tick start")
            start = None
    return stats(times)


def gaps(data, field):
    times = [int(row[field]) for row in data]
    dt = [(b-a)/1e6 for a, b in zip(times, times[1:])]
    require(dt and min(dt) > 0, field)
    return stats(dt)


def pairs(s, ticks):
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
    return errors, at_end, queued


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
    route = (folder/"route.txt").read_text().splitlines()
    reverse = folder.name=="rejoin" or folder.name.startswith("early")
    if reverse:
        cold = [line.split(",") for line in route if line.startswith("cold,")]
        require(len(cold) >= 80 and all(int(b[1]) == int(a[1])+1 for a,b in zip(cold,cold[1:])),
                "incomplete restart")
        require(all(r[5] == r[6] == r[8] == "true" for r in cold), "unexpected resumption or cargo change")
        require(all(r[7] == r[9] == "true" for r in cold[-80:]), "did not recover deck contact")
        saved = [r for r in rows(folder.parent/"walkfix", "server") if r["event"]=="server_end"][-1]
        start = tuple(float(saved[key]) for key in ("x","y","z"))
        require(all(math.dist(start, tuple(map(float, r[2:5]))) < .01 for r in cold), "moved on restart")
        require(any(r.startswith("click ") and r.endswith(" 倒车") for r in route) and
                float(ticks[-1]["keel_z"])-float(ticks[0]["keel_z"]) > 9, "did not reverse")
        print("  restart",len(cold),"ticks, not aboard",sum(r[7]=="false" for r in cold),
              "not grounded",sum(r[9]=="false" for r in cold))
    if folder.name.startswith("early"):
        ui=[r.split(",") for r in route if r.startswith("screen,")]
        load=[r.split(",") for r in route if r.startswith("load,")]
        require([int(r[1]) for r in ui]==list(range(1,131)), "startup coverage")
        require(ui[0][3]=="0" and ui[0][-1]=="game", "status already present")
        ready=next(int(r[1]) for r in ui if int(r[3])>0)
        crew=next(r for r in load if r[-1]=="true")
        panels=[int(r[1]) for r in ui if r[-1]=="Panel"]
        require(any(90<i<=110 for i in panels), "no panel during late observation")
        require(all(ui[i-1][4:6]==["true","true"] for i in panels), "panel without helm")
        print("  on board at player tick",crew[2],"client status",ready,"panel",panels[0])
        if folder.name=="earlyfix":
            require(ready<=panels[0]<90, "first press lost")
        if folder.name=="earlycancel":
            require(panels[0]>90 and ui[5][-1]!="game", "reopened after another screen")
            require([r.split()[3] for r in route if r.startswith("dock ") and "Shipyard" in r]==["link_rule","kit"]
                    and not any(r.startswith("FAIL") for r in route), "shore shortcuts")
    if folder.name == "walkturn":
        yaw = [line.split(",") for line in route if line.startswith("heading,")]
        require([y[1] for y in yaw]==[t["world"] for t in ticks], "heading coverage")
        require(-16 < float(yaw[-1][2])-float(yaw[0][2]) < -14, "no right turn")
    require(float(q[-1]["travel"]) > (9 if reverse else 10) and q[-1]["moving"]=="false"
            and float(q[-1]["speed"])==0, "did not travel and stop")
    require(all(r["first_person"] == "true" for r in frames), "camera")
    errors, at_end, queued = pairs(s, ticks)
    print(folder.name, len(ticks), "ticks,", len(errors), "pairs,", queued, "queued")
    for name, values in [("post-move vs reported Z",errors),("end vs last contact Z",at_end)]:
        print(f"  {name} max {max(values):.9f}, >0.1 {sum(x>.1 for x in values)}")
    for name, seq, key in [("server",ticks,"local_"),("client",steps,"local_"),("camera",frames,"camera_local_")]:
        lo, hi, end = bounds(seq,key+"z")
        low, peak, land = bounds(seq,key+"y")
        print(f"  {name} Z [{lo:.8f},{hi:.8f}] end {end:.8f} Y [{low:.6f},{peak:.6f}]")
    if folder.name.startswith("walk"):
        actions = [line.split(",") for line in route if line.startswith("input,")]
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
    print("  server tick",server_times(s))
    if (folder/"frames.csv.gz").exists():
        print("  capture",gaps(rows(folder,"frames"),"ns"))
    worst = max(errors + at_end)
    if folder.name.startswith("stand") or reverse:
        worst = max(worst, *(abs(v) for v in bounds(ticks, "local_z")))
    return worst


if __name__ == "__main__":
    import argparse
    cli = argparse.ArgumentParser(description=__doc__)
    cli.add_argument("--strict", action="store_true", help="fail above 0.1 block horizontal Z error")
    cli.add_argument("runs", nargs="*")
    opts = cli.parse_args()
    worst = max(report(ROOT / label) for label in
                (opts.runs or ["stand","standpair","walk","walkpair","walkpairair","standfix","walkfix","walkfixsilent","walkturn","rejoin"]))
    if opts.strict and worst > .1:
        sys.exit("Z residual exceeds 0.1 blocks")
