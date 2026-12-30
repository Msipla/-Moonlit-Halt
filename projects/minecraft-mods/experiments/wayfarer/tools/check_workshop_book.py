"""Replay the two books, window and moored boarding in the original workshop."""
import csv
import math
import sys
from pathlib import Path

from check_boarding import delivery, transitions
from check_tidehouse import decode, require


ROOT = Path(__file__).resolve().parents[1] / "evidence/harbor/workshop"


def table(name):
    with (ROOT / (name+".csv")).open(encoding="utf8") as f:
        return list(csv.DictReader(f))


def actions():
    log = (ROOT / "play.txt").read_text(encoding="utf8").splitlines()
    require(not [s for s in log if s.startswith("FAIL")], "probe failure")
    for label in ["natural survival spawn", "spawn location", "new visitor on shore",
                  "published book", "duty book in second hotbar slot", "connected and empty",
                  "lens moved off walkway", "client received original text", "walk 231",
                  "walk 401", "walk 420", "recognized as pilot", "mooring retained",
                  "both unedited books aboard"]:
        require("OK "+label in log, label)
    clicks = [s for s in log if s.startswith("click ")]
    require(len(clicks)==2 and all(s.endswith(" SUCCESS") for s in clicks), "interaction")
    require("-21, 72, -28" in clicks[0] and "-20, 71, -28" in clicks[1], clicks)
    disk = (ROOT / "reload.txt").read_text(encoding="utf8").splitlines()
    for label in ["original wheel and hotbar", "night story exact stack with pages and slot",
                  "duty book exact stack with pages and slot", "wheel emptied",
                  "shuttle home", "counter empty and home", "pilot matches visitor"]:
        require("OK "+label in disk, label)


def world(rows):
    path = delivery(rows)
    require(len(rows)==697 and rows[0]["world"]=="1891" and path[0]["world"]=="2317", "run")
    require(all(r["ground"]=="true" and 71<=float(r["y"])<=71.046875 for r in rows), "footing")
    require(sum(r["aboard"]=="true" for r in rows)==100, "deck contact")
    start = rows[0]
    require(math.dist([float(start[k]) for k in "xyz"],[-19.5,71,-16.5]) < .2, "spawn")
    require(float(path[0]["z"]) < -24.5 and float(path[-1]["x"]) > -4, "window to ship")
    for key in ["owner","aboard"]:
        require(transitions(r[key] for r in rows) == ["false","true"], key)
    bridge = [r for r in path if -7 <= float(r["x"]) < -4]
    require(len(bridge)==15 and all(r["ground"] == "true" for r in bridge), "footing")
    require(all(r["docked"]=="true" and r["signal"]=="2" and float(r["reach"])==3
                and r["stowed"]=="false" for r in rows), "mooring")
    steps = [math.dist([float(a[k]) for k in "xz"],[float(b[k]) for k in "xz"])
             for a,b in zip(rows,rows[1:])]
    require(34.73<sum(steps)<34.75 and max(steps)<.87, "route changed")
    print(f"World {rows[0]['world']}..{rows[-1]['world']} ({len(rows)} ticks), "
          f"received at {path[0]['world']}, bridge {len(bridge)} ticks, "
          f"{sum(steps):.2f} m, longest step {max(steps):.3f} m")
    print("Aboard",next(r["world"] for r in rows if r["aboard"]=="true"),
          "pilot",next(r["world"] for r in rows if r["owner"]=="true"),
          "off ground",sum(r["ground"]=="false" for r in rows))


def picture(client, frames):
    require(len(client)==len(frames)==290, "coverage")
    names = ["entry","loan","passage","ship"]
    require(transitions(f["clip"] for f in frames)==names, "clip order")
    order = []
    for i,(r,f) in enumerate(zip(client,frames)):
        require(int(r["frame"])==i==int(f["frame"]) and r["step"]==f["tick"], f)
        require(float(r["ms"])==float(f["time_ms"]) and
                (not i or float(r["ms"])>float(client[i-1]["ms"])), r)
        stacks = [r[k] for k in ("shuttle","counter","hand")]
        require(set(stacks)<={"empty","written_book"} and stacks.count("written_book")<=1, r)
        order.append(stacks.index("written_book") if "written_book" in stacks else -1)
    print("Client transitions",[(i,v) for i,v in enumerate(order) if not i or order[i-1]!=v])
    require(transitions(order)==[-1,0,1,2], "client continuity")
    require([order.index(k) for k in range(3)]==[26,38,71], "handoff frames")
    for name in names:
        part = [r for r in frames if r["clip"]==name]
        times = [float(r["elapsed_ms"]) for r in part]
        require(all(abs(float(r["time_ms"])-float(part[0]["time_ms"])-t)<.002
                    for r,t in zip(part,times)), name)
        if "--decode" in sys.argv:
            decode(ROOT, name, times)


if __name__ == "__main__":
    actions()
    world(table("server"))
    picture(table("client"),table("frames"))
