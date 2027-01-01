"""Try a stopped approach with the rock in place or cleared. No game writes."""
from pathlib import Path
import sys
from quayside import ROOT, events, data, sequence, json, math, require

BASE = ROOT / "whitecap"


def snapshot(world):
    from whitecap.door.audit import chunk, state
    from whitecap.quay.span import extract
    pos = extract(world)
    x,y,z = -28669952,119,12290048
    with (world / "region" / f"r.{x>>9}.{z>>9}.mca").open("rb") as f:
        f.seek((((z>>4)&31)*32 + ((x>>4)&31))*4)
        column = chunk(f, int.from_bytes(f.read(3), "big"))
    keel = next(b for b in column["block_entities"] if (b["x"],b["y"],b["z"]) == (x,y,z))

    def points(key):
        def signed(v):
            return v if v < 1<<25 else v-(1<<26)
        return [[signed((int(q)>>38)&0x3ffffff), signed((int(q)>>12)&0x3ffffff)] for q in keel.get(key,[])]

    return dict(level=pos["level"], ship=pos["vs"], position=dict(zip("xyz",pos["origin"])),
                keel=state(world,x,y,z)["Name"].split(":")[1], obstacle=state(world,0,82,0)["Name"].split(":")[1],
                home=points("ReturnTrack"), draft=points("UnfinishedStops"),
                berth=[float(keel[k]) for k in ("ReturnX","ReturnZ","ReturnHeading")])


def check(name, build, stone, legacy=False):
    folder = BASE / name
    before = json.loads((BASE / "shortOld/before.json").read_text())
    source = json.loads((BASE / "wall19/after.json").read_text())
    saved = json.loads((folder / "after.json").read_text())
    voyage = json.loads((folder / "voyage.json").read_text())
    route = (folder / "route.txt").read_text().splitlines()
    require(route[1].startswith(build) and route[2].startswith("22f51d8b") and
            source["sha256"] == before["level"] == route[4].split()[0]
            and "All dimensions are saved" in route[-1], "build or save")
    require(before["obstacle"] == "stone" and before["draft"] == [[0,-31]] and
            before["home"] == [[0,-47],[0,-31]], "wrong test berth")
    require(voyage["level"] == saved["sha256"] and voyage["keel"] == "keel" and
            voyage["obstacle"] == ("stone" if stone else "air"), "disk")
    log = events(folder / "journal.txt.gz")
    ok = data(log, "OK")
    require(not data(log,"FAIL") and ["locked"] in ok and ["still","parked"] in ok and
            (["cleared"] in ok) != stone, "fixture")
    require(data(log, "action") == [["261","开始直航","true","false"] if legacy else
                                     ["261","确认靠泊","true","true"]], "confirmation")
    require(len(data(log, "press")) == (2 if legacy else 3) and
            all(p[-1] == "true" for p in data(log, "press")), "buttons")
    sea, tips = data(log, "sea"), data(log, "tip")
    require(len(sea) == len(tips) >= 500 and all(a[0] == b[0] for a,b in zip(sea,tips))
            and all(int(b[0]) == int(a[0])+1 for a,b in zip(sea,sea[1:])), "missing tick")
    require(all(p[9] == "true" and float(p[10]) == 20 and p[15:18] == ["1"]*3 and
                abs(float(p[19])-69.92) < .001 for p in sea), "passenger or supper")
    require(all(p[11] == "false" and p[12] == "true" for p in sea if int(p[1]) < 277), "auto-start")
    # VS can retain a tiny vertical velocity after locking. In the blocked
    # retry we also require identical X/Z and bound the full 3D trace.
    if name in ("shortHold","shortBrake"):
        require(all(p[2] == sea[0][2] and p[4] == sea[0][4] and
                    abs(float(p[3])-float(sea[0][3])) < 1e-7 and float(p[5]) < 2e-7 for p in sea),
                "moved before checking clearance")
    else:
        require(float(sea[-1][5]) == 0, "residual speed")
    require(sea[-1][12] == "true" and
            saved["ground"] and saved["ship"] == 3 and saved["hp"] == 20 and
            math.dist(saved["position"],list(map(float,sea[-1][18:21]))) < .001, "passenger on disk")
    require(sequence(tips,5) == [str(stone).lower()], "stone")
    origin = [before["position"][k] for k in "xz"]
    dest = before["berth"][:2]
    end = [voyage["position"][k] for k in "xz"]
    moved = max(math.dist(origin,(float(p[2]),float(p[4]))) for p in sea)
    error = math.dist(dest,end)
    require(math.dist(end,(float(sea[-1][2]),float(sea[-1][4]))) < .001, "ship on disk")
    status = [" ".join(p[3:]) for p in data(log,"stop")]
    print(name,len(sea),"under way",sum(p[11]=="true" for p in sea),"peak travel",round(moved,6),
          "berth error",round(error,6),set(status))
    if legacy or stone:
        require(all(voyage[k] == before[k] for k in ("home","berth","draft")), "lost return on stop")
        if stone:
            require(any(s.startswith("船尾受阻") for s in status) and max(float(t[4]) for t in tips)<-2,
                    "unsafe stop")
        if name == "shortBlock":
            require(.72 < moved < .73, "different early attempt")
        else:
            require(moved < .001, "moved toward obstacle")
    else:
        require(any(s.startswith("抵达") for s in status) and error < .02, "missed berth")
        require(not voyage["draft"] and voyage["home"] == [[0,-31],[0,-34]] and
                math.dist(voyage["berth"][:2],origin)<.001, "reversed voyage")


if __name__ == "__main__":
    if len(sys.argv)>1:
        print(json.dumps(snapshot(Path(sys.argv[1])), indent=2))
    else:
        check("shortOld","e6f816ed",False,True)
        check("shortBlock","4555ab1a",True)
        check("shortGo","4555ab1a",False)
        check("shortHold","62f4381a",True)
        check("shortFinal","62f4381a",False)
        check("shortView","e5d4e171",False)
        check("shortBrake","e5d4e171",True)
