"""Check the failed first stop and the same save under real player interactions."""
from pathlib import Path
import runpy

ROOT = Path(__file__).resolve().parent
checks = runpy.run_path(str(ROOT / "check.py"))
trace, series, contents = (checks[k] for k in ("trace", "series", "contents"))
LOAD = "0.船煤=1|"


def read(name, suffix):
    return (ROOT / f"{name}-{suffix}.txt").read_text(encoding="utf-8")


def saved(name, *, tray, wheel, bag):
    lines = read(name, "disk").splitlines()
    def line(kind):
        match, = (s for s in lines if kind in s)
        return match

    shuttle = line('id: "wayfarer:shuttle"')
    assert ("Cargo:" in shuttle) == tray and shuttle.count("船煤")==int(tray)
    assert 'Nearest: 1b' in shuttle and 'Port: 0' in shuttle and 'Step: 0' in shuttle
    assert ('Job: "OUT"' if name=="stuck" else 'Job: "IDLE"') in shuttle
    disk = line('id: "wayfarer:carousel"')
    assert disk.count("船煤")==1 and f'Count: {wheel}b' in disk.split("船煤")[0]
    assert "船煤" not in line('id: "minecraft:barrel"')
    assert line("bag [").count("船煤")==bag
    world = read(name, "world")
    assert "ports wayfarer:carousel minecraft:barrel" in world
    assert "ground items in 3x3 chunks 0\n" in world and world.count("船煤")==bag


def same_copy(base, name):
    rows = trace(name)
    for k in ("clips","job","motion","travel","port","last","hopper","tray","wheel","box"):
        assert base[k]==rows[0][k], (name,k,base[k],rows[0][k])
    assert all(r["box"]==base["box"] for r in rows)
    return rows


def waiting():
    rows = trace("stuck")
    checks["diverted"](rows)
    assert series(rows,"port")==["0","1","0"] and series(rows,"tray")==["-",LOAD]
    assert len(series(rows,"box"))==1 and len(series(rows,"wheel"))==2
    base = rows[-1]
    assert base["job"]=="OUT" and base["travel"]=="0" and base["motion"]=="0"
    assert contents(base["wheel"])["船煤"]==1
    saved("stuck", tray=True, wheel=1, bag=0)
    return base


def retry(base):
    rows = same_copy(base,"rejoin")
    assert series(rows,"clips")==["6","7"] and series(rows,"port")==["0","1","0"]
    assert series(rows,"tray")==[LOAD,"-"] and len(series(rows,"wheel"))==2
    assert all(r["bag"]==base["bag"] for r in rows)
    assert all(r["port"]=="0" and r["tray"]==LOAD for r in rows if r["clips"]=="6")
    delivered = next(r for r in rows if r["tray"]=="-")
    assert delivered["port"]=="1" and contents(delivered["wheel"])["船煤"]==2
    assert rows[-1]["job"]=="IDLE" and rows[-1]["travel"]=="0"
    saved("rejoin", tray=False, wheel=2, bag=0)
    print("reopened, clipped, delivered",rows[0]["world"],
          next(r["world"] for r in rows if r["clips"]=="7"),delivered["world"])


if __name__=="__main__":
    retry(waiting())
