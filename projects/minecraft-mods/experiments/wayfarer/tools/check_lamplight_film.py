"""Check the rebuilt harbor, the new film and its source clocks."""
from pathlib import Path
import argparse
import json
import subprocess
from itertools import groupby

from check_cabin_recording import table, require, track
from check_tidehouse import decode

BASE = Path(__file__).resolve().parents[1] / "evidence" / "lamplight"
RESTORED = BASE / "restored"


def episode(path):
    ticks = table(path, "world")
    ts = [int(r["world"]) for r in ticks]
    require(ts == list(range(ts[0], ts[-1]+1)), path)
    require(all(float(t["health"]) == 20 for t in ticks), "health")
    actions = (path / "play.txt").read_text(encoding="utf-8").splitlines()
    require(not any("FAIL" in s for s in actions), "failure in log")
    taps = [int(s.split()[1]) for s in actions if s.startswith("RMB ")]
    print(path.name, ts[0], ts[-1], len(ticks), "ticks")
    return ticks, taps, actions


def change(rows, keys):
    names = keys.split()
    return [v for v, _ in groupby("".join(t[k] for k in names) for t in rows)]


def walk():
    rows, taps, actions = episode(RESTORED / "walk")
    require("OK survival spawn" in actions and "OK walk completed" in actions, "incomplete walk")
    require(taps == [258,309,369,420,503,591,695,751,913], "uses")
    require((float(rows[0]["x"]), float(rows[0]["z"])) == (-19.5,-16.5), "spawn")
    track(rows, "page", ["0","1","8","15"])
    track(rows, "seated", ["false","true","false"])
    for col, values in (("chair",["0","15","0"]),("blue",list("010")),("amber",list("01"))):
        track(rows, col, values)
    for place, side, bag, g in [("west","w","pie","wg"),("east","e","note","eg")]:
        for n in ("1","2"):
            track(rows, place+n, list("02120"))
        track(rows, g, list("010"))
        seq = change(rows, f"wheel_{side} rail_{side} tray_{side} {bag}")
        require(seq == ["1000","0100","0010","0001"], seq)
        def at(key, value="1"):
            return next(i for i, r in enumerate(rows) if r[key] == value)
        events = [at(place+"1"),at(place+"2"),at(g),at("rail_"+side),at("tray_"+side),at(bag)]
        require(events == sorted(set(events)), events)
        if bag == "pie":
            require(at("page","8") < events[0] and events[-2] < at("page","15") < events[-1], "wait")
            require(rows[events[-1]-1]["west2"] == "0", "serve across fold")
        else:
            require(at("pie") < at("seated","true") <= events[0], "seating")
            require(rows[events[-1]]["blue"] == rows[events[-1]]["amber"] == "1", "both windows")
        print(place, [int(rows[i]["world"]) for i in events])
    require(all((r["seated"] == "true") == (r["chair"] == "15") for r in rows), "seat signal")
    require(rows[-1]["amber"] == "1" and rows[-1]["blue"] == "0", "empty house")
    client = table(RESTORED / "walk", "client")
    track(client, "menu", "- class_476 - class_3935 - class_3935 - class_3872 -".split())
    track(client, "hand", "air written_book air pumpkin_pie air written_book air".split())


def workshop():
    build, taps, actions = episode(RESTORED / "night")
    require("OK bare wall" in actions and "OK night watch" in actions, "build")
    require(taps == [191,329,352,375,398,421,444,492,543,591,705,866,936], taps)
    track(build, "input", list("01212103"))
    track(build, "reverse", ["-1","0","1"])
    jam = [i for i,r in enumerate(build) if r["hinge"]=="3"]
    require(len(jam)>=40 and jam==list(range(jam[0],jam[-1]+1)), "wait")
    keys = "input hinge last folded light"
    require(change(build[jam[0]:jam[-1]+1], keys)==["23010"], "downstream advanced")
    require(change(build[jam[-1]+1:jam[-1]+26],keys)==["22000","21000","21102"], "retry")
    require(float(build[jam[0]]["z"])>14 and float(build[jam[-1]+1]["z"])<14, "obstacle")
    print("blocked",build[jam[0]]["world"],build[jam[-1]]["world"],len(jam),"ticks")
    reopen, taps, actions = episode(RESTORED / "morning")
    require(not taps and all("OK "+s in actions for s in ("loaded watch","dawn","dusk","original stock -29","original stock -9")), "reload")
    prior = table(RESTORED, "first-dawn")
    require(all((r["books"],r["beams"])==("1","3") for r in build+reopen+prior), "materials")
    for r in build[-10:]+reopen+prior:
        require((r["input"],r["reverse"],r["lecterns"],r["clocks"],r["empty"])==("3","1","1","0","true"),r)
    # A reversed table opens on REST. It does not turn the chain's signal on.
    # Compare both cold starts, including the early probe's bad OPEN expectation.
    require([int(r["world"]) for r in prior] == list(range(3208,3592)), "first cold run")
    fields = "input first hinge last folded light reverse"
    require(change(prior, fields) == change(reopen, fields), "cold start mismatch")
    require(change(reopen, fields) == [
        "3111121", "3011121", "3021021", "3001021", "3000001",
        "3100001", "3120101", "3110101", "3111121"], "reverse cycle")
    track(reopen,"light",list("202"))
    track(reopen,"hinge",list("12021"))
    for key in ("folded","first","last"):
        track(reopen,key,list("101"))
    require(int(next(t for t in reopen if t["light"]=="0")["day"])%24000 < 1000,"dawn")
    require(int(reopen[-1]["day"])%24000 >= 12000, "dusk")


def clocks():
    for path in [RESTORED/"walk",RESTORED/"night",RESTORED/"morning",BASE/"underway"]:
        frames = table(path,"client")
        ns = [int(r["elapsed_ns"]) for r in frames]
        require(ns[0] == 0 and all(int(f["frame"])==i and abs(float(f["ms"])-ns[i]/1e6)<.00051
                                  for i,f in enumerate(frames)), "sample clock")
        gaps = [(b-a)/1e6 for a,b in zip(ns,ns[1:])]
        require(min(gaps)>0,"frame order")
        print(f"{path.name} {len(ns)} frames, {sum(d>250 for d in gaps)} over 250 ms, peak {max(gaps):.3f} ms")
        yield ns


def film(path, parts):
    info = json.loads(subprocess.check_output([
        "ffprobe","-v","error","-threads","1","-select_streams","v:0",
        "-show_entries","stream=duration:chapter=start_time,end_time:frame=pts_time","-of","json",path]))
    frames = [float(f["pts_time"]) for f in info["frames"]]
    require(len(info["chapters"])==len(parts) and all(u<v for u,v in zip(frames,frames[1:])), "sequence")
    i = 0
    end = 0
    for chapter, ns in zip(info["chapters"], parts):
        start = float(chapter["start_time"])
        require(abs(start-end)<.000001,"join")
        end = float(chapter["end_time"])
        times = frames[i:i+len(ns)]
        require(len(times)==len(ns) and times[-1]<end,"frames")
        peak = max(abs((pts-start)*1000-t/1e6) for pts,t in zip(times,ns))
        require(peak<=.51,"PTS")
        print(f"{start:.3f} s, {len(ns)} frames, max error {peak:.6f} ms")
        i += len(ns)
    require(i==len(frames) and abs(end-float(info["streams"][0]["duration"]))<.001,"tail")


if __name__=="__main__":
    parser=argparse.ArgumentParser()
    parser.add_argument("--film", type=Path)
    parser.add_argument("--decode", action="store_true", help="check the bundled night excerpt")
    args=parser.parse_args()
    walk()
    workshop()
    parts=list(clocks())
    if args.decode:
        night = parts[1]
        decode(RESTORED, "wait", [(t - night[255])/1e6 for t in night[255:337]])
    if args.film:
        film(args.film,parts)
