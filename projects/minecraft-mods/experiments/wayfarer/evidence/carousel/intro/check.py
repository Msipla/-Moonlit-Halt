"""Check the first-use actions on an empty panel and the same shots after pairing."""
from pathlib import Path
import csv
import re
import runpy

ROOT = Path(__file__).resolve().parent
films = runpy.run_path(str(ROOT.parent / "torch/check.py"))["films"]


def read(name):
    with (ROOT / name).open(encoding="utf-8", newline="") as stream:
        return list(csv.DictReader(stream))


def check():
    rows = read("intro.csv")
    ticks = [int(r["world"]) for r in rows]
    assert ticks == list(range(ticks[0], ticks[-1]+1))
    log = (ROOT / "intro-inputs.txt").read_text(encoding="utf-8").splitlines()
    actions = (ROOT / "intro-actions.txt").read_text(encoding="utf-8").splitlines()
    assert [s.split(" ", 1)[1] for s in log if re.match(r"^\d+ \d+ ", s)] == actions
    rays = [s for s in log if " RAY " in s]
    assert [s.split()[-2] for s in rays] == ["air", "paper", "fishing_rod", "link_rule", "link_rule", "air", "air"]
    assert [s.split()[-1] for s in rays] == ["SUCCESS","PASS","PASS","SUCCESS","SUCCESS","SUCCESS","SUCCESS"]
    for i in (0,1,2,3,5):
        x,y,z = map(float,re.search(r"\(([^)]+)\) south",rays[i]).group(1).split(","))
        assert abs(x-34.5) < .002 and abs(y-71.5) < .002 and abs(z-52.25) < .002
    linked = next(r for r in rows if r["paired"] == "true")
    assert int(rays[4].split()[0])-1 <= int(linked["step"]) < int(rays[5].split()[0])
    assert rows[0]["present"] == "true" and rows[-1]["present"] == "false"
    assert sum(a["present"] != b["present"] for a,b in zip(rows,rows[1:])) == 1
    for r in rows:
        assert r["paired"] == ("true" if int(r["world"]) >= int(linked["world"]) else "false")
        assert r["mode"] == "survival" and float(r["hp"]) == 20
        assert r["target"] == r["knot"] == r["bell"] == "-1" and r["watched"] == "0"
        assert r["box"] == r["chute"] == r["wheel"] == "-"
        assert r["bag"] == "1.paper=3|2.fishing_rod=1|5.link_rule=1|"
    disk = (ROOT / "intro-disk.txt").read_text(encoding="utf-8")
    assert 'Source: 274877906944L' in disk and 'id: "wayfarer:carousel"' not in disk
    print("paired", linked["world"], "ticks", len(rows), ticks[0], ticks[-1])
    n = len(read("intro-frames.csv"))
    films("intro-frames.csv", n, [("intro", 0, n-1)], ROOT)


if __name__ == "__main__":
    check()
