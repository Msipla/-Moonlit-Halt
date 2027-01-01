"""Compare the recorded point, VS pivot, keel and walk to the desk separately."""
from quayside import ROOT, events, data, stats, math, json, require, sequence
from pathlib import Path
import sys


def snapshot(world):
    import nbtlib
    import hashlib
    from whitecap.door.audit import chunk
    from whitecap.lamp23.ledger import contents, drops
    level=world/"level.dat"
    saved=nbtlib.load(level)["Data"]
    player=saved["Player"]
    x,y,z=-28669952,119,12290048
    with (world/"region"/f"r.{x>>9}.{z>>9}.mca").open("rb") as stream:
        stream.seek((((z>>4)&31)*32+((x>>4)&31))*4)
        part=chunk(stream,int.from_bytes(stream.read(3),"big"))
    unit,=[v for v in part["block_entities"] if tuple(v[k] for k in "xyz")== (x,y,z)]
    log={k:v.unpack() for k,v in unit.items() if k.startswith(("Mooring","Return")) and k!="ReturnTrack"}
    log["ReturnTrack"]=list(map(int,unit["ReturnTrack"]))
    vs=world/"data/vs_ship_data.dat"
    payload=nbtlib.load(vs)["data"]["vs_pipeline"].tobytes()
    hull,=[s for s in json.loads(payload)["ships"] if s["id"]==3]
    p=hull["transform"]
    def vector(key,axes="xyz"):
        return [p[key][k] for k in axes]
    return dict(level=hashlib.sha256(level.read_bytes()).hexdigest(),
                vs=hashlib.sha256(vs.read_bytes()).hexdigest(), log=log,
                origin=vector("shipPositionInWorldCoordinates"),
                pivot=vector("shipPositionInShipCoordinates"),
                rotation=vector("shipCoordinatesToWorldCoordinatesRotation","xyzw"),
                scale=vector("shipCoordinatesToWorldCoordinatesScaling"),
                time=int(saved["Time"]), survival=int(player["playerGameType"])==0,
                health=float(player["Health"]), position=list(map(float,player["Pos"])),
                ground=bool(player["OnGround"]), ship=int(player.get("LastShipId",-1)),
                inventory=sorted([int(i["Slot"]),str(i["id"]),int(i["Count"])] for i in player["Inventory"]),
                aboard=contents(world,-28669943,121,12290064), dropped=drops(world),
                shore=[contents(world,x,70,-103) for x in range(12,17)])


def voyage(path):
    e=events(path)
    stats(e)
    sea,cargo=data(e,"trim"),data(e,"cargo")
    require(len(sea)>5500 and all(int(s[0])==int(sea[0][0])+i and s[0]==c[0] and
            s[2]=="SEA" and s[11]=="false" and float(s[13])==20 and
            all(v==w for v,w in zip(s[15:18],("300","5","1"),strict=True)) and
            (s[3]=="true" or s[10]=="true") for i,(s,c) in enumerate(zip(sea,cargo,strict=True))),
            "lost sample, safety or supplies")
    require(sequence(sea,3)==["true"]+["false","true"]*4 and
            sequence(sea,18)==["false"]+["true","false"]*4 and
            sequence(cargo,2)==["2","-1","0","-1","2"] and sequence(cargo,4)==["1","2"] and
            sequence(cargo,3)==["1","-1","1","0"] and cargo[-1][5:8]==["2","2","0"],"order")
    nav=data(e,"nav")
    require(len(nav)==4 and len(data(e,"berths"))==1 and
            [r[1] for r in data(e,"OK") if r[0]=="started"]==["out"]*3+["return"],"voyage")
    keel=[(float(r[4]),float(r[6])) for r in sea]
    error=math.dist(keel[0],keel[-1])
    print("keel",keel[0],keel[-1],"distance",sum(map(math.dist,keel,keel[1:])),"error",error)
    print("bridge",sequence(cargo,2),"end",sea[-1][10:],"fail",data(e,"FAIL"))
    return e,sea,cargo,error



def validate(folder,baseline):
    from whitecap.quay.span import corner
    import hashlib
    prior,current,trial=json.loads((folder/"snapshots.json").read_text())
    require(prior["level"].startswith("6d251d2c") and current["level"].startswith("00f41e45")
            and all(s["ground"] and s["health"]==20 and s["survival"] and not s["dropped"]
                for s in (prior,current,trial)), "input")
    raw=baseline.read_bytes()
    require(hashlib.sha1(b"blob "+str(len(raw)).encode()+b"\0"+raw).hexdigest()==
            "2ee1ebbfa97470cbae36da94d594e773b75a866d","C trace")
    for log,record in ((baseline,current),(folder/"journal.txt.gz",trial)):
        e,sea,cargo,error=voyage(log)
        require(record["time"]==int(sea[-1][0])+1 and record["log"]["Mooring1"]==274877415424
                and record["log"]["Mooring0"]==prior["log"]["Mooring0"],"record")
        for pose,row in ((prior,sea[0]),(record,sea[-1])):
            require(math.dist(corner(pose,(-28669951.5,119.5,12290048.5)),
                              list(map(float,row[4:7])))<.00001,"keel")
        if log==baseline:
            require(.529<error<.530 and record["ship"]==3 and
                    data(e,"FAIL")[0][:2]==["stuck","work"] and
                    "MooringPose1" not in record["log"],"different reference")
    route=(folder/"route.txt").read_text().splitlines()
    require(route[2].startswith("40a7a380") and route[4].startswith(prior["level"])
            and "All dimensions are saved" in route[-1] and
            not any("moved wrongly" in s or "too quickly" in s for s in route),"run")
    mark=trial["log"]["MooringPose1"]
    pos=[mark["X"],mark["Z"]]
    require(math.dist(pos,list(map(float,data(e,"nav")[0][1:3])))<.00001 and
            abs(mark["Heading"]-.622223)<.0001 and "MooringPose0" not in trial["log"] and
            trial["log"]["ReturnTrack"]==current["log"]["ReturnTrack"],"saved mark")
    require(all(current[key]==trial[key] for key in ("inventory","aboard","shore","dropped")),
            "reserves")
    print("record",mark,"error to final centre",math.dist(pos,trial["origin"][::2]))
    require(not data(e,"FAIL") and ["ashore"] in data(e,"OK") and
            sea[-1][10]=="false" and trial["ship"]==-1 and trial["position"][0]>16 and
            error<.10 and math.dist(pos,trial["origin"][::2])<.10,"return or landing")
    require(route[1].startswith("f8551f16") and len(sea)==6199 and sum(r[3]=="false" for r in sea)==3628
            and sum(r[1]=="-1" for r in cargo)==2739 and
            [r[0] for r in sea if r[3]=="true"][-1]==sea[-1][0],"coverage")
    lock = next(r[0] for r in sea if int(r[0])>23975 and r[3]=="true")
    transfer = next(r[0] for r in cargo if r[4]=="2")
    require(lock=="25924" and transfer=="25938" and
            all((s[3]=="true" and c[3]=="0") if int(s[0])>=int(transfer)
                else c[3] in ("1","-1") for s,c in zip(sea,cargo,strict=True)), "cargo")
    # Only reconstruct the last walk from the final fixed pose.
    walk = [r for r in sea if 5979<=int(r[1])<6050]
    require(all(r[3]=="true" and r[4:7]==sea[-1][4:7] for r in walk), "not fixed")
    points = [corner(trial,[a+float(b) for a,b in zip((-28669952,119,12290048),r[7:10])])
              for r in walk]
    margins = [p[2]-.30-(-102) for p in points if 11.70<=p[0]<=13.30]
    require(len(margins)==8 and min(margins)>.22 and points[0][0]<11 and points[-1][0]>13,
            "barrel collision")
    print("minimum sampled margin",min(margins),"after locking",int(transfer)-int(lock))
    from check import stats as samples
    elapsed = []
    for (t,start),(u,end) in zip(data(e,"start"),data(e,"end"),strict=True):
        require(int(u)==int(t)+1,"clock")
        elapsed.append((int(u),(int(end)-int(start))/1e6))
    print("tick including startup",samples([ms for _,ms in elapsed]))
    print("tick after entry",samples([ms for t,ms in elapsed if int(sea[0][0])<=t<=int(sea[-1][0])]))


if __name__=="__main__":
    if len(sys.argv)>1:
        print(json.dumps([snapshot(Path(p)) for p in sys.argv[1:]],indent=2))
    else:
        folder=ROOT/"whitecap/mark23"
        validate(folder,folder/"t90.txt.gz")
