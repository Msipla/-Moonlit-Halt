"""Cold-start the previous shift, route the gauge back to the knot, then replenish by hand."""
import csv
from itertools import groupby
from pathlib import Path
import re
import runpy

ROOT = Path(__file__).resolve().parent
shift = runpy.run_path(str(ROOT / "check.py"))
read, count, films = (shift[k] for k in ("read", "count", "films"))


def check(name):
    corner = name == "corner"
    previous = read("shift.csv")[-1]
    rows = read(name + ".csv")
    ticks = [int(r["world"]) for r in rows]
    assert ticks == list(range(ticks[0], ticks[-1] + 1))
    for k in ("paired", "watched", "knot", "bell", "target", "front", "remaining",
              "waiting", "wheel", "box", "chute", "bag", "litGauge", "ore"):
        assert previous[k] == rows[0][k], k
    actions = (ROOT / (name + "-actions.txt")).read_text(encoding="utf-8").splitlines()
    log = (ROOT / (name + "-inputs.txt")).read_text(encoding="utf-8").splitlines()
    assert [s.split(" ", 1)[1] for s in log if re.match(r"^\d+ \d+ ", s)] == actions
    start = actions.index("10 rec cold")
    assert start == (4 if corner else 5)
    assert all(" cmd setblock " in s for s in actions[:start])
    assert not any(" cmd " in s for s in actions[start:])
    assert not any("MISS" in s or "Exception" in s for s in log)
    panel = [s for s in log if "RAY" in s and "x=34, y=71, z=52" in s]
    assert len(panel) == 1 and "redstone SUCCESS" in panel[0]
    for move in ("borrow 海盐=9", "return 海盐=9", "borrow bread=2", "return bread=2"):
        assert sum(move in s for s in log) == 1, move
    for r in rows:
        items = "".join(r[k] for k in ("bag", "wheel", "box", "chute"))
        assert r["paired"] == "true" and r["watched"] == "14" and r["knot"] == "1"
        assert r["waiting"] == r["stopping"] == "false"
        assert r["mode"] == "survival" and float(r["hp"]) == 20
        for item, n in (("bread", 3), ("torch", 4), ("string", 1), ("comparator", 1), ("link_rule", 1)):
            assert count(items, item) == n, (r["world"], item)
        assert items.count(".海盐=9|") == 1
        assert r["pulse"] == r["lit"]
    pause = [r for r in rows if r["mark"] == "half"]
    assert len(pause) > 40
    assert all(r["wheel"] == "1.bread=1|2.torch=2|3.海盐=9|" and r["pulse"] == "false"
               and r["target"] == "-1" for r in pause)
    def changes(key):
        events = [(int(next(g)["world"]), v) for v, g in groupby(rows, key=lambda r:r[key])]
        print(key, events)
        return [v for _, v in events]
    assert changes("bell") == ["-1", "1"]
    wire = (ROOT / (name + "-wire.txt")).read_text(encoding="utf-8").splitlines()
    def block(x, z):
        return next(line for line in wire if line.startswith(f"{x} 71 {z} "))
    if corner:
        assert changes("litGauge") == ["false", "true"]
        assert changes("pulse") == ["false"] and changes("target") == ["-1"]
        assert 'power: "14"' in block(33, 50)
        assert 'powered: "false"' in block(34, 50) and 'facing: "north"' in block(34, 50)
        assert rows[-1]["box"] == "1.torch=2|" and rows[-1]["wheel"] == "1.bread=3|2.torch=2|3.海盐=9|"
    else:
        assert "redstone_wire" in block(34, 50) and "repeater" in block(34, 51)
        assert changes("litGauge") == changes("pulse") == ["false", "true", "false"]
        assert changes("target") == ["-1", "1", "2", "3", "-1"]
        assert next(r["world"] for r in rows if r["pulse"] == "true") == next(
            r["world"] for r in rows if r["target"] == "1")
        assert rows[-1]["box"] == "0.bread=1|1.torch=3|2.海盐=9|"
        assert rows[-1]["wheel"] == "1.bread=2|2.torch=1|" and rows[-1]["chute"] == "-"
    disk = (ROOT / (name + "-disk.txt")).read_text(encoding="utf-8")
    assert all(s in disk for s in ("Watched: 14b", "Knot: 1b", "BellKey: 1b", "BellPowered: 0b",
                                    "Damage: 9", "海盐", "Clips: 6b", "ToolRest3:", "Filtered: 1b"))
    assert disk.count('id: "minecraft:iron_pickaxe"') == 1
    print("ticks", len(rows), ticks[0], ticks[-1])
    n = len(read(name + "-frames.csv"))
    films(name + "-frames.csv", n, [(name, 0, n-1)], ROOT)


if __name__ == "__main__":
    check("corner")
    check("relay")
    def after_wiring(name):
        return (ROOT / (name + "-actions.txt")).read_text().split("10 rec cold")[1]
    assert after_wiring("corner") == after_wiring("relay")
