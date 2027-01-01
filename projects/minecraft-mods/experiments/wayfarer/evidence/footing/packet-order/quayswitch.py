"""Aboard, ashore, and the first fresh ship packet after coming back."""
from underway import ROOT, check, json, math, require, vec
from walkquay import trip


def crossing():
    folder = ROOT / "whitecap/pierJump21"
    route = (folder / "route.txt").read_text().splitlines()
    pose = json.loads((folder.parent / "underway21/pose.json").read_text())
    trip(folder.name,"underway21",pose)
    require(route[1].startswith("a9948887") and route[2].startswith("0df60cab") and
            route[4].startswith(pose["level"]) and "All dimensions are saved" in route[-1], "inputs")
    s,c = [check.rows(folder, side) for side in ("server","client")]
    moves = [r for r in s if r["event"] in ("ship_in","ship_out","walk_in","walk_out")]
    offsets, queued, direct = [], [], []
    i = plain = 0
    while i < len(moves):
        if moves[i]["event"]=="ship_in":
            ship,sent,walk,done = moves[i:i+4]
            require(sent["event"]=="ship_out" and vec(ship,"packet_ship_local_")==vec(sent,"packet_ship_local_"),
                    "ship dispatch")
            packet = vec(ship,"packet_ship_local_")
            offsets.append(math.dist(packet,vec(done,"local_")))
            if math.isfinite(float(sent["queued_z"])):
                require(vec(sent,"queued_")==vec(walk,"queued_"), "different queue entry")
                queued.append(len(offsets))
            else:
                require(ship["same"]=="false" and int(ship["age"])==110 and sent["same"]=="true" and
                        sent["age"]=="0" and math.dist(packet,vec(sent,"local_"))<1e-6 and
                        abs(float(sent["y"])-69.9216)<.001, "return foot")
                direct.append((len(offsets),plain))
            i += 4
        else:
            walk,done = moves[i:i+2]
            plain += 1
            require(len(offsets)==31 and not math.isfinite(float(walk["queued_z"])), "stale packet on shore")
            i += 2
        require(walk["event"]=="walk_in" and done["event"]=="walk_out" and
                all(math.isnan(float(done["queued_"+k])) for k in "xyz"), "move or dangling queue")
    print("paired",len(offsets),"queued",len(queued),"plain",plain,"direct",direct,"peak",max(offsets))
    require(len(offsets)==76 and len(queued)==75 and plain==52 and direct==[(32,52)] and max(offsets)<1e-6,
            "handover")
    ticks = [r for r in s if r["event"]=="server_end"]
    steps = [r for r in c if r["event"]=="step"]
    frames = [r for r in c if r["event"]=="render"]
    require(len(ticks)==len(steps)==373 and len(frames)==535 and
            all(r["first_person"]=="true" for r in frames), "missing sample")
    off, = [r for r in ticks if r["ground"]=="false"]
    require(off["world"]=="10930" and abs(float(off["y"])-70)<1e-6, "server seam")
    air, = [i for i,r in enumerate(steps) if r["ground"]=="false"]
    require(all(abs(float(r["feet_y"])-y)<1e-5 for r,y in
            zip(steps[air-1:air+2],(70,69.9216,69.92),strict=True)), "client seam")
    camera = [float(r["camera_y"]) for r in frames]
    peak = max(abs(u-v) for u,v in zip(camera,camera[1:]))
    require(min(camera)>71.539 and max(camera)<71.621 and peak<.045, "view")
    print("vertical camera step",peak,"intervals",check.gaps(frames,"elapsed_ns"))


if __name__=="__main__":
    crossing()
