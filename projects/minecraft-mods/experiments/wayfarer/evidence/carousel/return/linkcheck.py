"""Check that a coupled, extended gate returns before the cargo can be collected."""
from retry import trace, series, read, LOAD


def gate():
    t = trace("gate")
    assert series(t,"linked")==["false","true"]
    assert series(t,"job")==["IDLE"]
    assert series(t,"root")==["IDLE","OUT","BACK","IDLE"]
    assert series(t,"gateMotion")==["0","1","0","-1","0"]
    assert series(t,"gateTravel")==[str(i) for i in (*range(20),*range(18,-1,-1))]
    assert series(t,"port")==series(t,"motion")==series(t,"travel")==["0"]
    assert series(t,"tray")==["-",LOAD,"-"]
    assert series(t,"obstruction")==["false","true","false"]
    assert len(series(t,"wheel"))==len(series(t,"box"))==1
    jam=next(i for i,r in enumerate(t) if r["obstruction"]=="true")
    back=next(i for i,r in enumerate(t) if r["root"]=="BACK")
    shut=next(i for i,r in enumerate(t) if i>back and r["root"]=="IDLE")
    taken=next(i for i,r in enumerate(t) if i>jam and r["tray"]=="-")
    assert jam<back<shut<taken and t[jam]["gateTravel"]==t[back]["gateTravel"]=="19"
    assert all(r["tray"]==LOAD and r["linked"]=="true" for r in t[jam:taken])
    assert all(r["gateTravel"]=="0" and "船煤=1|" in r["bag"] for r in t[taken:])
    disk = read("gate","disk")
    assert disk.count("船煤")==1 and disk.count('Job: "IDLE"')==2 and "Cargo:" not in disk
    assert "After:" in disk and "Before:" in disk
    world = read("gate","world")
    assert "ground items in 3x3 chunks 0" in world and "gate wayfarer:shutter minecraft:air" in world
    print("jam, reverse, home, collect",[t[i]["world"] for i in (jam,back,shut,taken)])


if __name__=="__main__":
    gate()
