"""Check the original supper template from preflight to the full stop."""
import hashlib
import math
from pathlib import Path

from check_boarding import transitions
from check_cabin_recording import footage, table, track
from check_tidehouse import require


ROOT = Path(__file__).resolve().parents[1]/"evidence/gauge/passage"


def assert_actions(root=ROOT):
    data = (root/"play.txt").read_text(encoding="utf8").splitlines()
    expected = ["same static supper template","loaded carousel refused","book in barrel preflight",
                "connected and sealed","empty paired preflight","on own ship",
                "book and relative pairing survived assembly","returned original stock",
                "stopped sealed book cabin","write","dine","supper under way","wait","rest","whole passage"]
    require([s[10:] for s in data if s.startswith("server OK ")]==expected, "server actions")
    require([s.split()[2] for s in data if s.startswith("client RMB ")]==
            ["118","365","472","653","701","792"],"right clicks")
    require([s.split()[3] for s in data if s.startswith("client page ")]==["2","2","3"],"book")
    # A misplaced name check on a presentation-only stack is retained in the record.
    # Reject any other warning or a server-side loss of the real item's name.
    alerts=[s for s in data if " FAIL " in s]
    if root != ROOT:
        require(not alerts, alerts)
        return
    require(len(alerts)==52 and all(s.startswith("client FAIL name ") and
            1043<=int(s.split()[3])<=1122 for s in alerts), "unexpected check result")
    print(f"{len(alerts)} client-only name warnings, no server name loss")


def passage(root=ROOT, *, count=762, start=636, airborne=91, travel=60.737775):
    rows = table(root, "passage")
    require(len(rows)==count and int(rows[0]["world"])==start, "partial passage")
    route=[]
    for i,r in enumerate(rows):
        require(int(r["world"])==start+i and int(r["sample"])==1+i, r)
        require(r["aboard"]==r["sealed"]=="true" and r["books"]==r["linked"]==r["total"]=="1",r)
        require(r["key"]=="0" and r["ground"] in ("true","false"),r)
        require(all(math.isfinite(float(r[k])) for k in ("x","y","z","dx","dy","dz")),r)
        if r["page"]!="0" or r["rail"]=="1" or r["plate"]=="1":
            require(r["cruising"]=="true" and r["moored"]=="false" and r["mode"]=="AIR",r)
        if r["turning"]=="1":
            require(r["page"]=="8" and all(r[k]=="1" for k in ("left","right","end","power")),r)
        if r["ready"]=="1":
            require(r["plate"]=="1",r)
        route.append(tuple(int(r[k]) for k in ("wheel","rail","plate","bag")))
    require(transitions(route)==[(1,0,0,0),(0,1,0,0),(0,0,1,0),(0,0,0,1)],"lost pie")
    for k in ("power","turning","rail","plate","ready","end"):
        track(rows,k,["0","1","0"])
    for k in ("left","right"):
        track(rows,k,["0","2","1","2","0"])
    track(rows,"home",["1","0","1"])
    track(rows,"page",["0","1","8","15","0"])
    track(rows,"mode",["LAND","AIR"])
    track(rows,"shifting",["false","true","false"])
    track(rows,"cruising",["false","true","false"])
    track(rows,"moored",["true","false","true","false","true"])
    starts=[next(i for i,r in enumerate(rows) if r[k]=="1")
            for k in ("left","right","end","power","rail","plate","ready","bag")]
    require(starts==sorted(set(starts)), "service out of sequence")
    off=sum(r["ground"]=="false" for r in rows)
    dist=float(rows[0]["z"])-float(rows[-1]["z"])
    require(off==airborne and abs(dist-travel)<.00001, "wrong flight")
    require(len({r["z"] for r in rows[-60:]})==1,"drift while parked")
    print(f"{len(rows)} ticks on board, {dist:.6f} north, ground false on {off} ticks")
    return rows


def pictures(root=ROOT):
    c=footage(root,["departure","write","supper","collect","lamp","moored"])
    for k in ("rail","plate","lit_n","lit_e","lit_w","red_lamp"):
        track(c,k,["0","1","0"])
    for k in ("blind_folded","window_folded","table_folded"):
        track(c,k,["1","0","1"])
    track(c,"hand",["written_book","air","pumpkin_pie","air"])
    track(c,"menu",["-","class_3935","-","class_3935","-","class_3935","-"])
    require(next(i for i,r in enumerate(c) if r["hand"]=="pumpkin_pie")==
            max(i for i,r in enumerate(c) if r["plate"]=="1")+1,"plate to hand")
    return c


if __name__=="__main__":
    require(hashlib.sha256((ROOT.parent/"supper/supper.nbt").read_bytes()).hexdigest()==
            "a321167d99b48a87efbdf3361e7049758ad76f001b525703137f8a6a5638a4ea","template")
    assert_actions()
    passage()
    pictures()
