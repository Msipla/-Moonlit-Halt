"""Replay the 520-block room on the integrated build. No fabricated departure signals."""
from pathlib import Path
from math import dist, isfinite

from check_boarding import transitions
from check_cabin_recording import table
from check_sailing_study import assert_actions, passage, pictures
from check_tidehouse import require


ROOT = Path(__file__).resolve().parents[1]/"evidence/lamplight"


def deck(path, *, count, start, travel, world_off, server_off, parked, samples, gaps):
    assert_actions(path)
    ticks = passage(path, count=count, start=start, travel=travel, airborne=world_off)
    rows = table(path, "deck")
    require(len(rows)==len(ticks), "missing server tick end")
    below = []
    for t, r in zip(ticks,rows):
        require(t["world"]==r["world"], r)
        require(r["aboard"]==r["owner"]=="true" and r["health"]=="20.000", r)
        require(r["moored"]==t["moored"] and r["ground"] in {"true","false"}, r)
        require(all(isfinite(float(r[k])) for k in ("x","y","z","dx","dy","dz","speed","omega","fall")), r)
        if r["ground"]=="false":
            below.append(int(r["world"]))
        if r["moored"]=="true":
            require(float(r["speed"])==float(r["omega"])==0, r)
    require(below==server_off, ("server-end ground loss",below))
    require(rows[-parked-1]["moored"]=="false", "earlier stop")
    held = rows[-parked:]
    require(parked>=60 and all(r["moored"]=="true" for r in held), "partial hold")
    changes = []
    for keys in (("x","y","z"),("dx","dy","dz")):
        positions = [tuple(float(x[k]) for k in keys) for x in held]
        changes.append(max(dist(p,positions[0]) for p in positions))
    require(changes[0]==0 and changes[1]<.015625, ("displacement",changes))
    frames = pictures(path)
    require(len(frames)==samples, "incomplete replay")
    ns = [int(r["elapsed_ns"]) for r in frames]
    require(all(abs(n*.000001-float(r["ms"]))<=.00051 for n,r in zip(ns,frames)), "frame timestamps")
    delays = [(b-a)*1e-6 for a,b in zip(ns,ns[1:])]
    n = sum(d>250 for d in delays)
    require(n==gaps, "timing record changed")
    print(f"{path.name}: {parked} ticks at rest, drift {changes[0]}, relative excursion {changes[1]:.7f}")
    print(f"server ground false ticks {below}, max presentation gap {max(delays):.3f} ms, {n} over 250 ms")


def off_axis(path):
    """A failed click is not a completed flight, even when the pie arrives."""
    p=table(path,"passage")
    d=table(path,"deck")
    c=table(path,"client")
    actions=(path/"play.txt").read_text(encoding="utf8").splitlines()
    require(len(p)==len(d)==582 and len(c)==419,"off-axis run")
    require(actions[-1].startswith("FAIL timeout 493") and
            any(s.startswith("event 904 1 1 0 1 1 0 1 15 ") for s in actions), "lost failure")
    for i,(a,b) in enumerate(zip(p,d)):
        require(a["world"]==b["world"]==str(i+583) and a["ground"]==b["ground"]=="true", i)
        require(a["total"]=="1" and a["bag"]=="0" and a["linked"]=="1",a)
    for key,states in (("page","01"),("rail","010"),("plate","01")):
        require(transitions(r[key] for r in p)==list(states),key)
    require(all(r["e_mark"]==("8" if i<242 else "1") and r["menu"]=="-"
                for i,r in enumerate(c)), "unrecorded change")
    print("Preserved off-axis timeout: 582 ticks, mark 8 -> 1, no second page")


def reach_from_carpet(path):
    deck(path, count=798, start=517, travel=61.038669, world_off=0,
         server_off=[], parked=93, samples=648, gaps=5)
    for source, peak, over in (("deck",.713793,335),("client",.132221,26)):
        rows=table(path,source)
        distance=[abs(float(r["dz"])+2.48) for r in rows]
        require(abs(max(distance)-peak)<.000001 and sum(x>.1 for x in distance)==over,source)
        if source=="deck":
            require(rows[distance.index(max(distance))]["world"]=="1196", "peak tick")
            require(all(float(r["fall"])==0 and abs(float(r["dy"])-1.046875)<.00001
                        and abs(float(r["dx"])+4.08)<.00001 for r in rows), "footing")
        print(f"{source}: |change in local Z| peak {max(distance):.6f}, {over} samples over 0.1")


if __name__=="__main__":
    off_axis(ROOT/"offaxis")
    deck(ROOT/"flight", count=843, start=528, travel=60.28416, world_off=1,
         server_off=[1075], parked=101, samples=353, gaps=9)
    reach_from_carpet(ROOT/"underway")
