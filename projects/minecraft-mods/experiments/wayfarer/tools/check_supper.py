"""Verify lectern, dining interlock, order and signed book on the placed copy."""
import csv
import hashlib
import sys
from itertools import groupby
from pathlib import Path

from check_boarding import transitions
from check_tidehouse import decode, require


ROOT = Path(__file__).resolve().parents[1] / "evidence/gauge/supper"


def table(name):
    with (ROOT / (name+".csv")).open(encoding="utf8") as f:
        return list(csv.DictReader(f))


def playback(suffix):
    client = table("client"+suffix)
    ledger = table("frames"+suffix)
    require(len(ledger)==len(client)>0, "partial record")
    for i,(a,b) in enumerate(zip(client,ledger)):
        require(a["frame"]==b["frame"]==str(i) and a["step"]==b["step"], i)
        require(float(a["ms"])==float(b["ms"]), i)
        require(not i or float(a["ms"])>float(client[i-1]["ms"]), a)
    for key in ("lit_n", "lit_e", "lit_w", "red_lamp", "blind_folded",
                "window_folded", "table_folded"):
        seq = transitions(int(r[key]) for r in client)
        require(seq == ([1,0,1] if key.endswith("folded") else [0,1,0]), (key,seq))
    # The second run takes the book directly from the third page.
    for lamp in ("lit_n","lit_e","lit_w"):
        menus = {r["menu"] for r in client if r[lamp]=="1"}
        if suffix and lamp=="lit_w":
            require(menus == {"class_3935"}, "third page still in lectern screen")
        else:
            require("-" in menus, lamp)
    hand = transitions(r["hand"] for r in client)
    expected_hand = (["air","written_book","air","pumpkin_pie","air","written_book"]
                     if suffix else ["written_book","air","written_book"])
    require(hand == expected_hand, hand)
    names=[]
    for name,part in groupby(ledger, key=lambda r:r["clip"]):
        names.append(name)
        rows=list(part)
        start=float(rows[0]["ms"])
        times=[float(r["elapsed"]) for r in rows]
        require(all(abs(float(r["ms"])-start-t)<.002 for r,t in zip(rows,times)),name)
        if "--decode" in sys.argv:
            decode(ROOT,name,times)
    expected=["new","bake","late"] if suffix else ["first","page","meal","third","rest"]
    require(names==expected, names)
    print(f"{len(client)} frames in {len(names)} parts")


def evidence(suffix):
    lines=(ROOT/("play"+suffix+".txt")).read_text(encoding="utf8").splitlines()
    require(not [s for s in lines if s.startswith("FAIL")], "game assertion")
    for label in ["write","dine","wait","rest"]:
        require("OK "+label in lines,label)
    extra = ["workshop template","signed book from barrel","relative link across chunk",
             "original stock no handouts","open barrel","supper from westbound rail",
             "collected by hand","one book one supper empty barrel"] if suffix else [
             "paired by rule","taught first key","ready for workshop copy","real supper on table",
             "meal waits after book removed","received first supper","interlock holds",
             "empty pulse","no delayed order","rearmed","second delivery","two pies received",
             "retained book both pies and chalk","kitchen reset"]
    for label in extra:
        require("OK "+label in lines,label)
    uses=[s for s in lines if s.startswith("click ")]
    require(uses and all(c.endswith(" SUCCESS") for c in uses),uses)


def service(suffix):
    rows=[{k:int(v) for k,v in row.items()} for row in table("server"+suffix)]
    cols=("wheel","rail","plate","bag")
    changes=[]
    orders=[]
    previous=None
    for i,r in enumerate(rows):
        require(r["world"]==rows[0]["world"]+i, r)
        require(sum(r[k] for k in cols)==r["total"],r)
        require(not r["ready"] or r["plate"]==1,r)
        state=tuple(r[k] for k in cols)
        if not changes or changes[-1]!=state:
            changes.append(state)
            print(r["world"], *state)
        if r["turning"] and not (previous and previous["turning"]):
            require(r["linked"] and r["key"]==0 and r["power"] and r["page"]==8,r)
            require(r["left"]==r["right"]==r["end"]==1,r)
            require(previous and not previous["power"], r)
            orders.append(r["world"])
        previous=r
    for order in orders:
        before = rows[:order-rows[0]["world"]]
        # Only consider this open cycle, all three stages stay up to the order.
        starts = []
        for col in ("left", "right", "end"):
            prior = next(r for r in reversed(before) if r[col] != 1)
            starts.append(prior["world"]+1)
        require(starts[0] < starts[1] < starts[2] <= order, starts)
        arrived = next(r for r in rows if r["world"]>order and r["plate"])
        ready = next(r for r in rows if r["world"]>order and r["ready"])
        require(order < arrived["world"] < ready["world"],ready)
        print("Set",starts,"order",order,"arrived",arrived["world"],"ready",ready["world"])
    route=[(1,0,0,0),(0,1,0,0),(0,0,1,0),(0,0,0,1)]
    require(changes==(route if suffix else route+[(a,b,c,d+1) for a,b,c,d in route]),changes)
    require(len(orders)==(1 if suffix else 2),orders)
    pages=transitions(r["page"] for r in rows)
    if suffix:
        require(pages==[0,1,8,15,0],pages)
        require(all(r["linked"] and r["key"]==0 for r in rows), "lost pairing")
    else:
        require(pages==[0,1,8,15,0,1,8,1,8,0],pages)
        held=[r for r in rows if r["left"]==3]
        require(len(held)>20 and all(r["page"]==8 and not any(r[k] for k in
            ("power","turning","rail","plate","right","end")) for r in held), "interlock")
        restock=next(i for i,r in enumerate(rows) if r["total"]==2)
        require(rows[restock-1]["power"]==rows[restock]["power"]==1,"refill with power off")
        dark=next(i for i in range(restock,len(rows)) if not rows[i]["power"])
        quiet=rows[restock:dark]
        require(len(quiet)>20 and all(r["wheel"]==1 and not r["turning"] for r in quiet), "queued")
        print(f"Blocked {len(held)} ticks, quiet after refill {len(quiet)} ticks")
    require(rows[-1]["home"] and not any(rows[-1][k] for k in
        ("power","turning","left","right","end","ready")), "not reset")
    print(len(rows),"world ticks, orders",orders)


if __name__=="__main__":
    require(hashlib.sha256((ROOT/"supper.nbt").read_bytes()).hexdigest()=="a321167d99b48a87efbdf3361e7049758ad76f001b525703137f8a6a5638a4ea", "template")
    for suffix in ("","-copy"):
        evidence(suffix)
        service(suffix)
        playback(suffix)
