"""Follow a single signed letter and the reader in two independent client boots."""
import hashlib
from pathlib import Path

from check_cabin_recording import footage, table, track
from check_tidehouse import require


ROOT = Path(__file__).resolve().parents[1] / "evidence/gauge/letters"


def room(root):
    rows = [{k:int(v) for k,v in x.items()} for x in table(root,"room")]
    for i, r in enumerate(rows):
        require(r["world"] == rows[0]["world"]+i, "tick gap")
        require(r["marked"] == r["linked"] == 1, "lost setting or red pin")
        require(0 <= r["busy"] <= r["chair"] <= 1 and r["signal"] == 15*r["busy"], r)
        cargo = [r[k] for k in ("wheel","rail","plate","bag")]
        require(min(cargo)>=0 and sum(cargo)==1 and 0<=r["ready"]<=r["plate"], r)
        if i and r["power"] and not rows[i-1]["power"]:
            require(r["busy"]==r["left"]==r["right"]==r["end"]==1, "early order")
    print(f'{len(rows)} ticks from {rows[0]["world"]} to {rows[-1]["world"]}')
    return rows


def events(root, labels):
    lines = (root/"play.txt").read_text(encoding="utf8").splitlines()
    require(not any(line.startswith("FAIL") for line in lines), "game assertion")
    for label in labels:
        require("OK "+label in lines, label)


def first(root):
    require(hashlib.sha256((root/"letters.nbt").read_bytes()).hexdigest()==
            "e5c2ccca71d06ad6f4c7d62f33486ed059bdb03fb23eef942725ef434dceb6d5", "room template")
    events(root, ["south comparator by survival placement","quiet before opening",
                  "first seated","letter arrived once","signed original to seated reader",
                  "letter on screen","stood up and reset","second sit does not duplicate book",
                  "removed chair releases rider","empty gap reset","seated logout"])
    rows = room(root)
    track(rows,"chair",[1,0,1])
    for k in ("busy","comparator","gauge","sign","end","power"):
        track(rows,k,[0,1]*3)
    for k in ("left","right"):
        track(rows,k,[0,2,1,2]*2+[0,2,1])
    for k in ("turning","rail","plate","ready"):
        track(rows,k,[0,1,0])
    track(rows,"wheel",[1,0])
    track(rows,"bag",[0,1])
    first_seat = next(i for i,r in enumerate(rows) if r["busy"])
    leave = next(i for i,r in enumerate(rows) if i>first_seat and not r["busy"])
    for i, r in enumerate(rows):
        if r["turning"] or r["rail"] or r["plate"]:
            require(first_seat < i < leave and r["power"]==1, "duplicate or early dispatch")
        if i>=leave:
            require(r["bag"]==1, "lost book")
    client = footage(root, ["place","sitting","book","leave","remove","again"])
    for key in ("mounted","comparator","gauge","sign","power"):
        track(client,key,["0","1"]*3)
    track(client,"hand",["comparator","air","written_book","air"])
    track(client,"menu",["-","class_3872","-"])
    require(all(r["hand"]=="written_book" and r["mounted"]=="1"
                for r in client if r["menu"]=="class_3872"), "reader stood up")
    return rows[-1]["world"]


def restart(root, prior):
    before = room(root/"before")
    require(len(before)==253 and before[0]["world"]>prior and
            all(r["busy"]==r["gauge"]==r["sign"]==r["bag"]==1 and
                r["comparator"]==r["left"]==r["right"]==r["power"]==0
                for r in before), "lost the cold start counterexample")
    require("FAIL cold wait 104" in (root/"before/play.txt").read_text(encoding="utf8"), "timeout")
    cold = root/"cold"
    events(cold, ["room persisted","book persisted","actual occupancy after restart",
                  "empty chair no stale signal","seat works after restart","stowed after restart"])
    rows = room(cold)
    require(rows[0]["world"]>prior and len(rows)==369, "restart window")
    for k in ("busy","comparator"):
        track(rows,k,[1,0,1,0])
    for k in ("gauge","sign"):
        track(rows,k,[0,1,0,1,0])
    for k in ("left","right"):
        track(rows,k,[0,2,1,2,0,2,1,2,0])
    # The saved end of the valance goes low before the restored seat opens it.
    for k in ("end","power"):
        track(rows,k,[1,0,1,0,1,0])
    for r in rows:
        require(r["bag"]==r["chair"]==r["home"]==r["empty"]==1 and
                r["turning"]==r["ready"]==0, r)
    client = footage(cold,["return"])
    for k in ("mounted","comparator","gauge","sign","power"):
        track(client,k,["1","0","1","0"])
    for k in ("left","right"):
        track(client,k,["1","2","0","2","1","2","0"])


if __name__=="__main__":
    restart(ROOT, first(ROOT))
