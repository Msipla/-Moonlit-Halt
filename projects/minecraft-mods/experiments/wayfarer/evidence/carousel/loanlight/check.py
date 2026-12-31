"""Offline checks. Run with --decode to compare decoded PTS with capture timestamps."""
from pathlib import Path
from itertools import groupby
from decimal import Decimal
import csv
import hashlib
import sys
import subprocess
import json

ROOT = Path(__file__).resolve().parent


def need(test, message):
    if not test:
        raise ValueError(message)


def rows(name):
    with (ROOT / (name + ".csv")).open(encoding="utf-8", newline="") as handle:
        data = list(csv.DictReader(handle))
    need(data and all(None not in row and None not in row.values() for row in data), name)
    return [{k: (v if k in ("case",) else float(v) if "." in v else int(v)) for k, v in row.items()} for row in data]


def phase(seq, number):
    group = [r for r in seq if r["stage"] == number]
    need(group, "phase "+str(number))
    return group


def trace(data, *fields):
    return [key for key, rows in groupby(tuple(r[k] for k in fields) for r in data)]


def film(name, frames, start, end):
    frames = frames[start:end+2]
    ns = [row["ns"] - frames[0]["ns"] for row in frames]
    probe = json.loads(subprocess.check_output(["ffprobe","-v","error","-select_streams","v:0","-threads","1",
        "-show_entries","frame=pts_time:stream=duration","-of","json",ROOT / (name+".mp4")]))
    pts = [Decimal(f["pts_time"]) for f in probe["frames"]]
    need(len(pts) == len(ns)-1, "length")
    error = max(abs(x*10**9-y) for x,y in zip(pts,ns))
    need(error <= 500000 and abs(Decimal(probe["streams"][0]["duration"])*10**9-ns[-1]) <= 1000000, "clock")
    print(name, len(pts), "frames, max error", float(error)/1e6, "ms")


def owner(r):
    places = [name for name in ("wheel", "shuttle", "served", "bag", "returned", "dropped", "chain") if r[name]]
    if r["lamp"] >= 0:
        places.append("table")
    need(len(places) == 1 and r["total"] == 1, ("lamp custody", r["t"], places))
    who = places[0]
    if who == "table":
        need(r["lamp"] <= 2, "dimmer")
    else:
        need(r[who] == 1, "stack size")
    need(r["mask"] in ((1, 2, 4, 8, 16, 32) if who == "chain" else (0,)), "hopper occupancy")
    return who


CUTS = [("borrow", 0, 100), ("read", 101, 251), ("return-lamp", 252, 422), ("wait", 423, 731)]


def verify():
    digest=hashlib.sha256((ROOT/"loanlight.nbt").read_bytes()).hexdigest()
    need(digest=="837240e745826cb299bcbd44b3ac3146cf4ce6ace53c2b4faae2e9bb9601a960", "changed structure")
    steps = rows("walk")
    need(len(steps)==1086 and steps[0]["world"]==492 and steps[-1]["world"]==1577,"whole session")
    need(steps[0]["stage"]==2 and steps[0]["gate"]==2 and steps[0]["gauge"],"starting state")
    need(trace(steps,"presented")==[(0,),(1,),(0,)],"delivery counter")
    need(trace(steps,"ready")==[(0,),(1,),(0,)],"return counter")
    need(all(not r["gate"] for r in steps if not r["wheel"] and r["world"]>=608), "gate while away")
    need(all(not r["gauge"] or r["wheel"] or r["world"]<580 for r in steps), "stock reading")
    need(all(b["t"] - a["t"] == b["world"] - a["world"] == 1 for a,b in zip(steps, steps[1:])), "tick gap")
    need(trace(steps, "stage") == [(i,) for i in range(steps[0]["stage"], 21)], "stage order")
    need(all(r["pin"] == 0 and r["lit"] == r["pad"] and 0 <= r["gate"] <= 2 and r["y"] >= .91 for r in steps), "wiring or player")
    need(trace(steps,"pad") == [(0,), (1,), (0,)], "one press")
    need(trace(steps,"order") == [(-1,), (0,), (-1,)], "one order")
    owners = [k for k,group in groupby(map(owner, steps))]
    need(owners == ["wheel","shuttle","served","bag","table","dropped","bag","returned","chain","wheel"], owners)
    need(trace(steps, "mask") == [(i,) for i in (0,1,2,4,8,16,32,0)], "transfer order")
    need(trace(steps,"lamp") == [(n,) for n in (-1,2,1,0,2,-1)], "lamp modes")
    need(trace([r for r in steps if r["stage"] >= 3],"gauge") == [(1,), (0,), (1,)], "shelf light")
    need(all(r["gate"] == 0 and not r["gauge"] for r in steps if 5 <= r["stage"] <= 17 or r["chain"]), "premature closing")
    need(all(r["lamp"] == 2 for r in phase(steps,12)), "reading")
    for stage,sign in [(7,-1),(15,1)]:
        crossing = phase(steps,stage)
        need(sign*(crossing[-1]["z"]-crossing[0]["z"]) > 5, "short crossing")
        need(all(r["bag"] == 1 and -4 < r["x"] < -2 for r in crossing), "doorway")
    held = [r for r in steps if r["blocked"]]
    need(len(held)==94 and held[-1]["world"]-held[0]["world"]==93 and all(r["gate"] == 0 and r["wheel"] == r["gauge"] == 1 for r in held), "obstruction")
    need(all(r["gate"] == 2 and not r["blocked"] and r["wheel"] == 1 for r in phase(steps,20)), "restart")
    print(len(steps), "ticks", steps[0]["world"], steps[-1]["world"], "blocked", len(held), "ticks")
    print(" -> ".join(owners))
    frames = rows("frames")
    need(all(f["i"] == i and (not i or f["ns"] > frames[i-1]["ns"]) for i,f in enumerate(frames)), "frame clock")
    need(len(frames)==733 and [k for _,a,b in CUTS for k in range(a,b+1)]==list(range(len(frames)-1)), "clip coverage")
    gaps=[(b["ns"]-a["ns"])/1e6 for a,b in zip(frames,frames[1:])]
    print(len(frames), "client frames, max gap ms",max(gaps),"over 250 ms",sum(v>250 for v in gaps))
    if "--decode" in sys.argv:
        for film_name, first, last in CUTS:
            film(film_name, frames, first, last)


if __name__ == "__main__":
    verify()
