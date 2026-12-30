"""Replay the two waterfront rooms, hands-on build and subsequent cold start."""
from pathlib import Path

from check_boarding import transitions
from check_cabin_recording import footage, require, table, track


ROOT = Path(__file__).resolve().parents[1]/"evidence/lamplight"


def sequence(ticks, cols):
    return transitions(tuple(row[k] for k in cols.split()) for row in ticks)


def first(ticks, key, value="1"):
    return next(i for i, row in enumerate(ticks) if row[key]==value)


def recording(root, clips, ticks, frames, end, clicks):
    require([int(r["world"]) for r in ticks]==list(range(end[0],end[1]+1)), root)
    actions=(root/"play.txt").read_text(encoding="utf8").splitlines()
    require(not any("FAIL" in s for s in actions) and actions[-1]=="OK "+end[2], actions[-2:])
    require([int(s.split()[1]) for s in actions if s.startswith("RMB ")]==clicks, "actions")
    c=footage(root,clips.split()) if clips else table(root,"client")
    require(len(c)==frames, "client length")
    time=[int(r["elapsed_ns"]) for r in c]
    require(time[0]==0 and all(int(r["frame"])==i and abs(float(r["ms"])-time[i]*1e-6)<.00051
                               for i,r in enumerate(c)), "frame index or timestamp")
    delays=[(b-a)*1e-6 for a,b in zip(time,time[1:])]
    require(min(delays)>0, "frame order")
    print(f"{root.name}: {len(ticks)} ticks, {len(c)} frames, {sum(d>250 for d in delays)} gaps over 250 ms, peak {max(delays):.3f} ms")
    return c


def tray(rows, guest):
    require(len(rows)==len(guest), "tray samples")
    for r,g in zip(rows,guest):
        require(r["world"]==g["world"] and r["linked"]=="true", r)
        require(r["plate"]==r["on_tray"] and (r["presented"]=="false" or r["plate"]=="1"), r)
    require(sequence(rows,"wheel rail plate bag")==[tuple(s) for s in ("1000","0100","0010","0001")],
            "item lost, duplicated or out of order")
    for k in ("left","right"):
        track(rows,k,list("02120"))
    for k in ("power","plate","rail"):
        track(rows,k,list("010"))
    for k in ("wheel_home","rail_home"):
        track(rows,k,["true","false","true"])
    track(rows,"presented",["false","true","false"])
    order=[first(rows,k) for k in ("left","right","power","rail","plate")]
    order.extend([first(rows,"presented","true"),first(rows,"bag")])
    require(order==sorted(set(order)) and rows[order[-1]-1]["presented"]=="true", order)
    return order


def walk(root, frames, span, clips=""):
    g=table(root,"guest")
    c=recording(root,clips,g,frames,(*span,"walk completed"),
                [258,309,369,420,503,591,695,751,913])
    require(float(g[0]["x"])==-19.5 and float(g[0]["z"])==-16.5, "spawn")
    for row in g:
        require(row["hp"]=="20.00" and row["books"]=="1",row)
        require(row["signal"]=={"true":"15","false":"0"}[row["seated"]],row)
    track(g,"page",["0","1","8","15"])
    track(g,"amber",list("01"))
    track(g,"seated",["false","true","false"])
    for k in ("comparator","blue"):
        track(g,k,list("010"))
    pie=tray(table(root,"pie"),g)
    letter=tray(table(root,"letter"),g)
    require(first(g,"page","8")<pie[0]<pie[-2]<first(g,"page","15")<=first(g,"amber")<pie[-1], "unattended pie")
    sit=first(g,"seated","true")
    stand=max(i for i,r in enumerate(g) if r["seated"]=="true")+1
    require(pie[-1]<sit<=first(g,"comparator")<letter[0]<letter[-1]<stand, "letter delivered without guest")
    require(all(r["amber"]=="1" for r in g[sit:]) and g[letter[-1]]["blue"]=="1", "windows")
    require(all(r["blue"]==r["comparator"]=="0" for r in g[stand+11:]), "vacated chair")
    track(c,"menu","- class_476 - class_3935 - class_3935 - class_3872 -".split())
    track(c,"hand","air written_book air pumpkin_pie air written_book air".split())
    for k in ("pie","letter","blue"):
        track(c,k,list("010"))
    print("tick differences from switch to pickup",pie[-1]-first(g,"page","8"),letter[-1]-sit)


def workshop(root,frames,span,cold=False):
    ticks=table(root,"studio")
    c=recording(root,"again" if cold else "parts folio place beam open jam free axe clock night",
                ticks,frames,(*span,"cold watch" if cold else "house changed"),
                [] if cold else [191,329,352,375,398,421,444,492,543,591,705,866,936])
    for row in ticks:
        require(row["books"]=="1" and row["count"]=="3",row)
    keys="input first hinge last folded light reverse lecterns clocks empty"
    night=tuple("311112110")+("true",)
    require(sequence(ticks[-15:],keys)==[night], "inventory after change")
    if cold:
        require(sequence(ticks[:15],keys)==[night], "changed on disk")
        require(all(r["input"]=="3" and r["reverse"]=="1" and r["lecterns"]=="1" and
                    r["clocks"]=="0" and r["empty"]=="true" for r in ticks), "cold inventory")
        track(ticks,"hinge",list("12021"))
        for k in ("first","last","folded"):
            track(ticks,k,list("101"))
        track(ticks,"light",list("202"))
        dawn=first(ticks,"light","0")
        require(int(ticks[dawn]["day"])%24000<1000 and int(ticks[-1]["day"])%24000>=12000,"time")
        track(c,"light",list("202"))
        return
    track(ticks,"input",list("01212103"))
    track(ticks,"last",["-1",*list("010101")])
    track(ticks,"light",["-1",*list("2020202")])
    track(ticks,"reverse",["-1","0","1"])
    track(ticks,"hinge",["-1",*list("0202120321202121")])
    track(ticks,"empty",["false","true"])
    jam=[i for i,r in enumerate(ticks) if r["hinge"]=="3"]
    require(len(jam)>=30 and jam==list(range(jam[0],jam[-1]+1)), "short or repeated wait")
    for i in jam:
        r=ticks[i]
        require(r["input"]=="2" and r["last"]==r["light"]=="0" and r["folded"]=="1",r)
    require(float(ticks[jam[0]]["z"])>14 and float(ticks[jam[-1]+1]["z"])<14,"obstacle")
    resumed=ticks[jam[-1]+1:jam[-1]+26]
    require(sequence(resumed,"input hinge last folded light")==[tuple(s) for s in ("22000","21000","21102")],"retry")
    require(any(r["hinge"]=="3" for r in c) and any(r["hand"]=="iron_axe" for r in c),"missing interaction")
    print(f"waited {len(jam)} ticks, input still high on recovery")


if __name__=="__main__":
    walk(ROOT/"comparison",1298,(1780,3519))
    walk(ROOT/"heap",747,(1800,3572))
    workshop(ROOT/"atelier",939,(1782,3085))
    workshop(ROOT/"reopen",334,(3248,3647),cold=True)
