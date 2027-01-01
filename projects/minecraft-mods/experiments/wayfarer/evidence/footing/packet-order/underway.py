"""Check each 3-D report against its own movement. No tick bucketing."""
import math
import check
from quayside import ROOT, events, data, voyage, require, json


def vec(row, field):
    v = [float(row[field + k]) for k in "xyz"]
    require(all(map(math.isfinite,v)), "invalid " + field)
    return v


def run(name):
    folder = ROOT / "whitecap" / name
    route = (folder / "route.txt").read_text().splitlines()
    require(route[1].startswith("a9948887") and route[2].startswith("c9c08ae0") and
            route[4].startswith("54ffe5c0") and "All dimensions are saved" in route[-1], "build")
    voyage(folder/"journal.txt.gz")
    e = events(folder/"journal.txt.gz")
    sea = data(e,"sea")
    crossing(folder,e,sea,min_moving=1201)
    saved = json.loads((folder / "after.json").read_text())
    pose = json.loads((folder / "pose.json").read_text())
    require(saved["hp"]==20 and saved["ship"]==3 and saved["ground"] and
            saved["food"]=={"minecraft:glow_berries":1,"minecraft:cooked_salmon":1} and
            saved["sha256"]==pose["level"] and pose["feet_error"]<.001 and
            math.dist(saved["position"],list(map(float,sea[-1][18:21])))<.001, "save")


def trace(folder, sea):
    server, client = (check.rows(folder, side) for side in ("server", "client"))
    ticks = [r for r in server if r["event"]=="server_end"]
    frames = [r for r in client if r["event"]=="render"]
    steps = [r for r in client if r["event"]=="step"]
    require([r["world"] for r in ticks] == [r[0] for r in sea] and
            all(r["same"]=="true" and float(r["health"])==20 for r in ticks), "missing tick or ship")
    require(all(int(a["step"])+1==int(b["step"]) for a,b in zip(steps,steps[1:]))
            and all(r["first_person"]=="true" for r in frames), "client")
    print("ticks",len(ticks),"steps",len(steps),"frames",len(frames))
    print("render",check.gaps(frames,"elapsed_ns"))
    print("server",check.server_times(server))
    errors, ends, queues = check.pairs(server,ticks)
    track = [r for r in server if r["event"] in ("ship_in","ship_out","walk_in","walk_out")]
    offsets = []
    for first, sent, incoming, applied in zip(*(track[i::4] for i in range(4)), strict=True):
        packet = vec(first,"packet_ship_local_")
        require(packet == vec(sent,"packet_ship_local_"), "ship coordinates changed")
        vec(sent,"queued_")
        offsets.append(math.dist(packet,vec(applied,"local_")))
    end = [math.dist(vec(r,"local_"),vec(r,"contact_")) for r in ticks]
    moving = sum(r["moving"]=="true" for r in track[3::4])
    print("pairs",len(offsets),"queued",queues,"moving",moving,"3D max",max(offsets),"end",max(end))
    require(queues==len(errors)==len(offsets) and max(offsets+end)<1e-6,
            "unpaired or displaced")
    return ticks, steps, frames, len(offsets), moving


def crossing(folder, e, sea, *, min_moving):
    ticks, steps, frames, pairs, moving = trace(folder,sea)
    require(len(ticks)>1900 and len(steps)>1900 and len(frames)>2400 and
            pairs>1400 and moving>=min_moving, "incomplete voyage")
    leaps = data(e,"leap")
    require([r[1:] for r in leaps] == [["away","true","true"],["in","true","true"]], "leaps")
    arcs(leaps,ticks,steps,frames)
    return pairs, moving


def arcs(leaps, ticks, steps, frames):
    for leap in leaps:
        t = int(leap[0])
        # END_CLIENT_TICK observer registered before the driver increments its counter.
        jump = [r for r in steps if 0<=int(r["step"])-t<11]
        server_jump = [r for r in ticks if 0<=int(r["step"])-t<13]
        camera = [r for r in frames if 0<=int(r["step"])-t<13]
        require(len(jump)==11 and [r["ground"] for r in jump]==["false"]*10+["true"] and
                abs(float(jump[0]["local_y"])-2.42)<.001 and abs(float(jump[-1]["local_y"])-2)<.001
                and abs(max(float(r["local_y"]) for r in jump)-3.2)<.001, "arc")
        require(all(r["moving"]=="true" for r in server_jump) and
                any(r["ground"]=="false" for r in server_jump) and
                max(float(r["local_y"]) for r in server_jump)>3.15, "server jump")
        print(leap[1],"server airborne",sum(r["ground"]=="false" for r in server_jump),
              "camera peak Y",max(float(r["camera_local_y"]) for r in camera))


if __name__=="__main__":
    run("underway21")
