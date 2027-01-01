"""Replay T83. Distinguish the intermediate stop from the home berth."""
import math
from quayside import ROOT, data, events, json, require, sequence, stats
from underway import crossing

FOLDER = ROOT / "whitecap/lamp23"
LAMP, TORCH = "minecraft:lantern", "minecraft:torch"


def ledger(before, after):
    barrel = ["minecraft:barrel", [[0,LAMP,1]]]
    for a in (before, after):
        require(a["survival"] and a["health"] == 20 and not a["dropped"] and
                a["light"] == LAMP and a["aboard"] == barrel and
                a["pose"]["feet_error"] < 1e-6, "save")
    require(before["inventory"] == [[-106,LAMP,1],[2,"wayfarer:link_rule",1],[3,TORCH,1],[4,TORCH,4]]
            and after["inventory"] == sorted(before["inventory"]+[[0,LAMP,1]]), "inventory")
    source, dest = before["shore"], after["shore"]
    require(source[0] == barrel and dest[0] == ["minecraft:barrel",[]] and
            source[1:3] == [["wayfarer:pattern_press",[]],["wayfarer:carousel",[[3,TORCH,6]]]] and
            dest[1:3] == [["wayfarer:pattern_press",[[4,TORCH,1]]],["wayfarer:carousel",[[3,TORCH,5]]]]
            and source[3:] == dest[3:], "shore")


def run():
    before, after = json.loads((FOLDER/"ledger.json").read_text())
    ledger(before,after)
    saved = json.loads((FOLDER/"after.json").read_text())
    route = (FOLDER/"route.txt").read_text().splitlines()
    require(route[1].startswith("7eb21966ebf2ab7e53c648ba81cf87314e0cc6a55f7852ad718da00916172fe7")
            and route[2].startswith("f81ec086") and route[4].startswith(before["pose"]["level"])
            and route[4].startswith("234d6c04") and "All dimensions are saved" in route[-1]
            and not any("moved wrongly" in s or "too quickly" in s for s in route), "build")
    e = events(FOLDER/"journal.txt.gz")
    stats(e)
    sea, lamps = data(e,"sea"), data(e,"lamps")
    require(not data(e,"FAIL") and len(data(e,"RMB"))==5 and len(data(e,"OK"))==5 and
            data(e,"done")==[["2162","1153"]] and len(sea)==len(lamps)==2054, "voyage")
    require(sequence(sea,11)==["false","true","false","true","false"] and
            sum(s[11]=="true" for s in sea)==1153, "two legs")
    for t,(s,l) in enumerate(zip(sea,lamps,strict=True),14380):
        require(int(s[0])==int(l[0])==t and s[9]=="true" and float(s[10])==20 and
                s[13:17]==["0","false","0","0"] and l[6]=="0", "passenger or cursor")
        moored = t<14839 or 15472<=t<15610 or t>=16130
        require(s[12]==l[7]==l[8]==str(moored).lower(), "mooring")
        taken = t>=15172
        full = not taken or t>=16138
        require(l[1]==str(int(t<16138)) and s[17]==l[2]==str(int(full)) and
                l[3]==str(taken).lower() and l[4]=="true" and int(l[9])==1+taken and
                int(l[1])+int(l[2])+int(l[9])==3, "lamp ledger")
        require(l[5]==str(15148<=t<15213 or 16264<=t<16331).lower(), "barrel")
        if t==15172:
            require(s[11]=="true" and float(s[5])>2.87, "took lamp at rest")
    xz = [(float(s[2]),float(s[4])) for s in sea]
    travel = sum(math.dist(a,b) for a,b in zip(xz,xz[1:]))
    error = math.dist(xz[0],xz[-1])
    print("travel",travel,"return",error)
    require(154<travel<155 and error<.032 and after["time"]==int(sea[-1][0])+1 and
            saved["ground"] and saved["ship"]==3 and saved["sha256"]==after["pose"]["level"] and
            saved["position"]==after["position"] and
            math.dist(saved["position"],list(map(float,sea[-1][18:21])))<.001, "berth")
    require(crossing(FOLDER,e,sea,min_moving=1150)==(1510,1150), "packet count")


if __name__ == "__main__":
    run()
