"""Whitecap T83, a turn after leaving the berth astern."""
from quayside import ROOT, data, events, json, math, require, sequence, stats
from underway import trace, arcs


def voyage(name, build, observer):
    folder = ROOT / "whitecap" / name
    route = (folder / "route.txt").read_text().splitlines()
    before = json.loads((folder.parent / "lamp23/ledger.json").read_text())[0]
    after, = json.loads((folder / "ledger.json").read_text())
    saved = json.loads((folder / "after.json").read_text())
    require(route[1].startswith(build) and route[2].startswith(observer) and
            route[4].startswith(before["pose"]["level"]) and "All dimensions are saved" in route[-1]
            and not any("moved wrongly" in s or "too quickly" in s for s in route), "fixture")
    require(all(after[key]==before[key] for key in ("survival","health","inventory","aboard",
            "shore","light","dropped")) and saved["sha256"]==after["pose"]["level"] and
            saved["ground"] and saved["ship"]==3 and after["pose"]["feet_error"]<1e-6, "save")
    e = events(folder / "journal.txt.gz")
    stats(e)
    sea, lamps, bend = (data(e,k) for k in ("sea","lamps","bend"))
    for t,(s,l,b) in enumerate(zip(sea,lamps,bend,strict=True),int(sea[0][0])):
        require(s[0]==l[0]==b[0]==str(t) and s[9:11]==["true","20.0"] and
                s[13:18]==["0","false","0","0","1"] and
                l[1] in ("1","-1") and l[2:7]==["1","false","true","false","0"] and
                l[8]==s[12] and l[9]=="1","sample")
    require(sequence(sea,11)==["false","true","false"] and sequence(sea,12)==["true","false","true"]
            and data(e,"done") and after["time"]==int(sea[-1][0])+1 and
            math.dist(saved["position"],list(map(float,sea[-1][18:21])))<.001, "stop")
    return e, sea, bend, trace(folder,sea)


def control():
    e, sea, bend, (ticks,steps,frames,pairs,moving) = voyage("bend23","7eb21966","0e1509ca")
    require([len(ticks),len(steps),len(frames),pairs,moving]==[1586,1585,1913,1294,1005], "trace")
    leaps = data(e,"leap")
    require(leaps==[["1031","away","true","true"]], "jump")
    arcs(leaps,ticks,steps,frames)
    pivot = [float(b[1]) for s,b in zip(sea,bend) if 1031<=int(s[1])<=1042]
    require(pivot[0]-pivot[-1]>16 and min(pivot)>320, "not a turning jump")
    desk = data(e,"desk")
    require(sequence(desk,2)==["0","1","2","0"] and
            [int(r[0]) for r in desk if r[2]=="1" and int(r[3])>0]==[570,571,572] and
            sequence([r for r in desk if r[2]=="1"],3)==["2","-2","-1","0"], "initial reading")
    take, = data(e,"take")
    require(take[0]=="1535" and 1.84<float(take[1])<1.85 and take[2]=="1" and
            all(r[3]=="0" and "已收至空挡" in r for r in desk if 1538<=int(r[0])<=1580),
            "manual helm")
    require([r[0] for r in desk if r[1]=="true"][-1]=="1576" and
            254.7<float(bend[-1][1])<254.9 and
            [r[:3] for r in data(e,"FAIL")]==[["Missing","制动驻停","screen"]], "late brake")


if __name__=="__main__":
    control()
