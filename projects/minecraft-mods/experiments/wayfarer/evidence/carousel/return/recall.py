"""One identical crouch-use on each build. Opening the receiver afterwards must not restart it."""
from retry import LOAD, read, same_copy, saved, series, waiting


def check(base,name,collect):
    rows = same_copy(base,name)
    assert series(rows,"clips")==["6","7"]
    assert series(rows,"job") in (["OUT","BACK","IDLE"],["OUT","IDLE"])
    assert series(rows,"tray")==([LOAD,"-"] if collect else [LOAD])
    assert series(rows,"bag")==([base["bag"], LOAD+base["bag"]] if collect else [base["bag"]])
    assert all(r["port"]==r["motion"]==r["travel"]=="0" and r["wheel"]==base["wheel"] for r in rows)
    assert all(r["job"]=="IDLE" for r in rows if r["clips"]=="7")
    saved(name,tray=not collect,wheel=1,bag=int(collect))
    end = next(r for r in rows if r["job"]=="IDLE")
    assert (end["tray"]=="-")==collect
    print(name,"idle",end["world"],"clip",next(r["world"] for r in rows if r["clips"]=="7"))


if __name__=="__main__":
    assert read("release","actions")==read("pocket","actions")
    base = waiting()
    check(base,"release",False)
    check(base,"pocket",True)
