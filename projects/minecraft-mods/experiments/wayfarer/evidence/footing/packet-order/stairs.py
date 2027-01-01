"""Separate lost membership on the last tread from a real cross-tick packet pair."""
from pathlib import Path
import sys
import check
from quayside import ROOT, data, events, json, math, require, sequence, stats
from underway import trace, vec

BASE = ROOT / "whitecap"


def floor(world):
    import hashlib
    from whitecap.door.audit import state
    def block(y):
        return str(state(world, -28669947, 119+y, 12290070)["Name"])
    return dict(level=hashlib.sha256((world/"level.dat").read_bytes()).hexdigest(),
                blocks=[block(y) for y in range(1,5)],
                step=state(world,-28669947,121,12290069).unpack())


def load(name, build, observer="4555fb57"):
    folder = BASE / name
    route = (folder / "route.txt").read_text().splitlines()
    start = json.loads((BASE/"lamp23/ledger.json").read_text())[0]
    after, = json.loads((folder/"ledger.json").read_text())
    slab = json.loads((folder/"column.json").read_text())
    saved = json.loads((folder/"after.json").read_text())
    require(route[1].startswith(build) and route[2].startswith(observer) and
            route[4].startswith(start["pose"]["level"]) and "All dimensions are saved" in route[-1]
            and not any("moved wrongly" in s or "too quickly" in s for s in route), "build")
    require(slab["level"]==saved["sha256"]==after["pose"]["level"] and
            slab["blocks"]==["wayfarer:teak_floor"]+["minecraft:air"]*3 and
            after["pose"]["feet_error"]<1e-6 and saved["ship"]==3 and saved["ground"] and
            all(start[k]==after[k] for k in ("health","survival","inventory","light","dropped",
                                              "aboard","shore")), "save")
    e = events(folder/"journal.txt.gz")
    stats(e)
    sea, desk, angles = (data(e,k) for k in ("sea","desk","bend"))
    require(not data(e,"FAIL") and data(e,"done") and
            [r[1] for r in data(e,"climb")]==["2","3"] and
            sequence(desk,2)==["0","1","2","3","0"], "route")
    require(sequence(sea,12)==["true","false","true"] and
            all(s[0]==b[0] and int(s[0])==int(sea[0][0])+i and float(s[10])==20
                for i,(s,b) in enumerate(zip(sea,angles,strict=True))) and
            after["time"]==int(sea[-1][0])+1 and
            math.dist(list(map(float,sea[-1][18:21])),saved["position"])<.001, "samples")
    client = check.rows(folder,"client")
    steps = [r for r in client if r["event"]=="step"]
    for phase,first,last in (("18",2,7),("19",7,2)):
        leg = [r for r in steps if r["phase"]==phase]
        y = [float(r["local_y"]) for r in leg]
        turns = [float(a[1]) for s,a in zip(sea,angles) if
                 int(leg[0]["step"]) <= int(s[1]) < int(leg[0]["step"])+35]
        # The daybed next to the last step is 7/16 above the deck.
        end = 2.4375 if phase=="19" and name in ("riser23","stairs24") else last
        require(len(y)>=35 and abs(y[-1]-end)<.001 and abs(y[0]-first)<.5 and
                any(abs(h-last)<.001 for h in y) and
                min(y)>1.999 and max(y)<7.001 and
                max(abs(b-a) for a,b in zip(y,y[1:]))<.501 and
                (turns[0]-turns[-1])*(last-first)>100, "stairs")
        print(phase, len(leg), "Y",min(y),max(y),"turn",turns[0],turns[-1])
    exit_step = [r for r in steps if r["phase"]=="20"][-1]
    require(abs(float(exit_step["local_y"])-2)<.001 and exit_step["ground"]=="true", "deck")
    # In this footprint the old search examines only the two air cells.
    outside = [s[0] for s in sea if 5.26<float(s[6])<5.74 and 3.65<float(s[7])<4
               and 22.26<float(s[8])<22.74]
    print("outside ordinary support",outside,"off ship",[s[0] for s in sea if s[9]=="false"])
    return folder,e,sea,desk,outside


def original():
    folder,e,sea,desk,outside = load("stairs23","7eb21966")
    require(outside==[s[0] for s in sea if s[9]=="false"]==["15901"] and
            any("驾驶员离开基地" in r for r in desk) and
            next(r for r in sea if int(r[0])>15901 and r[12]=="true")[0]=="15910" and
            abs(float(sea[-1][4])+65.55)<.01, "missed interruption")
    server = check.rows(folder,"server")
    ticks = [r for r in server if r["event"]=="server_end"]
    require(len(ticks)==len(sea)==1637 and all(t["world"]==s[0] and t["same"]=="true"
            for t,s in zip(ticks,sea)), "lost VS contact")
    errors, _, queued = check.pairs(server,ticks)
    require(len(errors)==1396 and queued==1395, "queue")
    track = [r for r in server if r["event"] in ("ship_in","ship_out","walk_in","walk_out")]
    crossed, missing = [], []
    for incoming, sent, walk, out in zip(*(track[i::4] for i in range(4)),strict=True):
        gap = math.dist(vec(incoming,"packet_ship_local_"),vec(out,"local_"))
        if incoming["world"]!=walk["world"]:
            held, = [r for r in ticks if r["world"]==walk["world"]]
            require(int(sent["elapsed_ns"]) < int(held["elapsed_ns"]) < int(walk["elapsed_ns"])
                    and vec(held,"queued_")==vec(sent,"queued_")!=vec(walk,"queued_")
                    and math.dist(vec(held,"contact_"),vec(incoming,"packet_ship_local_"))<1e-6
                    and .01913<math.dist(vec(held,"local_"),vec(held,"contact_"))<.01914,
                    "transient while queued")
            crossed.append(incoming["world"])
        if not math.isfinite(float(sent["queued_z"])):
            require(incoming["same"]==incoming["handled"]=="true" and
                    incoming["age"]=="3" and .51006<gap<.51007,"unpaired")
            missing.append(sent["world"])
        else:
            require(gap<1e-6, "other discrepancy")
    end = [r["world"] for r in ticks if math.dist(vec(r,"local_"),vec(r,"contact_"))>1e-6]
    require(crossed==["15111"] and missing==["15901"] and end==["15112","15902"],"order")
    print("crossed",crossed,"not queued",missing,"displaced at end",end)



def first_attempt():
    folder,e,sea,desk,outside = load("riser23","88a19011")
    tread = json.loads((folder/"column.json").read_text())["step"]
    require(tread["Name"]=="minecraft:spruce_stairs" and
            [tread["Properties"][k] for k in ("half","shape","facing")]==["bottom","straight","north"],
            "not the top tread")
    off = [r for r in sea if r[9]=="false"]
    require([r[0] for r in off]==["15894","15895"] and outside==["15900","15901"] and
            all(math.dist(list(map(float,r[6:9])),[5.65176,4.92160,21.32804])<.0001 for r in off)
            and any("驾驶员离开基地" in r for r in desk) and
            next(r for r in sea if int(r[0])>15895 and r[12]=="true")[0]=="15903"
            and abs(float(sea[-1][4])+65.55)<.01, "interruption")
    server = check.rows(folder,"server")
    ticks = [r for r in server if r["event"]=="server_end"]
    require(len(ticks)==len(sea)==1636 and all(t["world"]==s[0] and t["same"]=="true"
            for t,s in zip(ticks,sea)), "lost VS contact")
    errors, _, queued = check.pairs(server,ticks)
    require(len(errors)==1396 and queued==1394, "queue")
    track = [r for r in server if r["event"] in ("ship_in","ship_out","walk_in","walk_out")]
    direct = []
    for incoming, sent, walk, out in zip(*(track[i::4] for i in range(4)),strict=True):
        gap = math.dist(vec(incoming,"packet_ship_local_"),vec(out,"local_"))
        require(incoming["world"]==out["world"], "unexpected crossing")
        if not math.isfinite(float(sent["queued_z"])):
            require(.76<gap<.985, "discrepancy")
            direct.append(sent["world"])
        else:
            require(gap<1e-6, "other discrepancy")
    end = [r["world"] for r in ticks if math.dist(vec(r,"local_"),vec(r,"contact_"))>1e-6]
    require(direct==["15895","15896"] and end==["15896"],"order")
    print("first patch, not queued",direct,"displaced at end",end)


def second_attempt():
    folder,e,sea,desk,outside = load("step23","bed90397")
    require(all(r[9]=="true" for r in sea) and
            data(e,"OK")[-1]==["at","rest","抵达","·","自动制动"] and
            not any("驾驶员离开基地" in r for r in desk) and
            math.dist([float(sea[-1][i]) for i in (2,4)],[-79.5,-119.5])<.42,"incomplete trip")
    ticks,steps,frames,n,m = trace(folder,sea)
    require([len(ticks),len(steps),len(frames),n,m]==[1975,1974,2200,1733,1450],"trace")
    upper = [r[0] for r in sea if 5.26<float(r[6])<5.74 and 4.65<float(r[7])<5 and
             21.26<float(r[8])<21.50]
    require(not upper and not outside, "different landing")
    print("arrived, neither previous gap sampled")


def crossing24():
    folder,e,sea,desk,outside = load("stairs24","65b2711b")
    off = [r for r in sea if r[9]=="false"]
    require([s[0] for s in off]==["15895","15901"] and outside==["15901"]
            and all(math.dist(list(map(float,s[6:9])),p)<.0001 for s,p in zip(off,(
                (5.65049,4.92160,21.34891),(5.656246, 3.921603, 22.41281))))
            and "驾驶员离开基地" in data(e,"OK")[-1]
            and next(r for r in sea if int(r[0])>15895 and r[12]=="true")[0]=="15904"
            and abs(float(sea[-1][4])+65.55)<.01, "incomplete voyage")
    server = check.rows(folder,"server")
    ticks = [r for r in server if r["event"]=="server_end"]
    errors, _, queued = check.pairs(server,ticks)
    require(len(ticks)==len(sea)==1635 and len(errors)==1395 and queued==1391 and
            all(t["world"]==s[0] and t["same"]=="true" for t,s in zip(ticks,sea)), "contacts")
    track = [r for r in server if r["event"] in ("ship_in","ship_out","walk_in","walk_out")]
    direct, crossed = [], []
    for first,sent,walk,applied in zip(*(track[i::4] for i in range(4)),strict=True):
        gap = math.dist(vec(first,"packet_ship_local_"),vec(applied,"local_"))
        if first["world"]!=walk["world"]:
            held, = [t for t in ticks if t["world"]==walk["world"]]
            require(int(sent["elapsed_ns"]) < int(held["elapsed_ns"]) < int(walk["elapsed_ns"])
                    and vec(held,"queued_")==vec(sent,"queued_") and gap<1e-6, "crossing")
            crossed.append(first["world"])
        if math.isfinite(float(sent["queued_z"])):
            require(gap<1e-6, "unexpected error")
        else:
            direct.append((sent["world"],round(gap,6)))
    end = [r["world"] for r in ticks if math.dist(vec(r,"local_"),vec(r,"contact_"))>1e-6]
    require(crossed==["14881"] and direct==[("15895",.594653),("15896",.569623),
            ("15901",.146484),("15902",.083645)] and end==["15896","15897","15902","15903"],
            "unpaired")
    print("crossing.24",direct,"crossed",crossed)

if __name__=="__main__":
    if len(sys.argv)>1:
        print(json.dumps(floor(Path(sys.argv[1])),indent=2))
    else:
        original()
        first_attempt()
        second_attempt()
        crossing24()
