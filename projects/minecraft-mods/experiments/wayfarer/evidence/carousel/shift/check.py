"""Follow the supplies, tool and lamp from an empty counter through two shifts."""
import csv
import hashlib
from itertools import groupby
from pathlib import Path
import re
import runpy

ROOT = Path(__file__).resolve().parent
films = runpy.run_path(str(ROOT.parent / "torch/check.py"))["films"]


def read(name):
    with (ROOT / name).open(encoding="utf-8", newline="") as stream:
        return list(csv.DictReader(stream))


def count(contents, item):
    return sum(int(n) for n in re.findall(r"\." + item + r"=(\d+)\|", contents))


def check():
    assert hashlib.sha256((ROOT / "shift.nbt").read_bytes()).hexdigest() == (
        "e124370c77f20b081a31f823a4a1e307d78555d2f05f20df6073c391140b84d3")
    rows = read("shift.csv")
    ticks = [int(r["world"]) for r in rows]
    assert ticks == list(range(ticks[0], ticks[-1] + 1))
    log = (ROOT / "shift-inputs.txt").read_text(encoding="utf-8").splitlines()
    actions = (ROOT / "shift-actions.txt").read_text(encoding="utf-8").splitlines()
    assert [s.split(" ", 1)[1] for s in log if re.match(r"^\d+ \d+ ", s)] == actions
    assert not any("MISS" in s or "Exception" in s for s in log)
    assert not any(" cmd " in s for s in actions[actions.index("10 aim 5 34.28 71.72 52.25"):])
    assert sum("borrow 海盐=8" in s for s in log) == sum("return 海盐=9" in s for s in log) == 1
    assert any(" Mine " in s for s in log)
    contents = ("bag", "wheel", "box", "chute")
    assert all(rows[0][key] == "-" for key in contents[1:])
    assert rows[0]["paired"] == "false" and rows[0]["watched"] == "0"
    for r in rows:
        all_items = "".join(r[k] for k in contents)
        assert r["mode"] == "survival" and float(r["hp"]) == 20
        assert r["waiting"] == r["stopping"] == "false"
        for item, n in (("bread", 3), ("torch", 4), ("string", 1), ("comparator", 1), ("link_rule", 1)):
            assert count(all_items, item) == n, (r["world"], item)
        assert all_items.count(".海盐=") == 1
        assert (".海盐=8|" if r["ore"] == "coal_ore" else ".海盐=9|") in all_items
        if r["mark"] != "counter":
            assert r["paired"] == "true" and r["watched"] == "14" and r["knot"] == "1"
    def sequence(label, value):
        events = [(int(next(group)["world"]), v) for v, group in groupby(rows, key=value)]
        print(label, events)
        return [v for _, v in events]
    assert sequence("coal ore", lambda r: r["ore"]) == ["coal_ore", "air"]
    # The first comparator clip is a one-item stock gauge until the other two are attached.
    assert sequence("clips", lambda r: int(r["watched"])) == [0, 2, 6, 14]
    lamp = [next(group) for _,group in groupby(rows, key=lambda r:r["litGauge"])]
    assert [(r["litGauge"], r["watched"], r["knot"]) for r in lamp] == [
        ("false", "0", "-1"), ("true", "2", "-1"), ("false", "6", "-1"),
        ("true", "14", "1"), ("false", "14", "1"), ("true", "14", "1"), ("false", "14", "1")]
    assert [r["wheel"] for r in lamp] == ["-", "1.bread=3|", "1.bread=3|",
        "1.bread=3|2.torch=4|3.海盐=8|", "1.bread=2|2.torch=3|",
        "1.bread=2|2.torch=3|3.海盐=9|", "1.bread=1|2.torch=3|3.海盐=9|"]
    print("lamp transitions", [r["world"] for r in lamp])
    assert any("RAY" in s and "x=35, y=71, z=53" in s and "SUCCESS" in s for s in log)
    assert any("RAY" in s and "x=35, y=71, z=51" in s and "SUCCESS" in s for s in log)
    assert sequence("tool", lambda r: next(k for k in contents if ".海盐=" in r[k])) == [
        "bag", "wheel", "box", "bag", "wheel", "box"]
    assert sequence("delivery", lambda r: (count(r["box"], "bread"), count(r["box"], "torch"))) == [
        (0, 0), (1, 0), (1, 1), (2, 1), (2, 2)]
    assert sequence("selected", lambda r: int(r["target"])) == [-1, 1, 2, 3, -1, 1, 2, 3, -1]
    last = rows[-1]
    assert last["wheel"] == "1.bread=1|2.torch=2|" and last["chute"] == "-"
    assert ".海盐=9|" in last["box"] and last["remaining"] == "0"
    disk = (ROOT / "shift-disk.txt").read_text(encoding="utf-8")
    assert disk.count('id: "minecraft:iron_pickaxe"') == 1
    assert all(k in disk for k in ("Damage: 9", "海盐", "ToolRest3:", "Clips: 6b", "Filtered: 1b",
                                   "Watched: 14b", "Knot: 1b", "Source: 274877906944L"))
    print(len(ticks), "ticks", ticks[0], ticks[-1])
    n = len(read("shift-frames.csv"))
    films("shift-frames.csv", n, [("shift", 0, n-1)], ROOT)


if __name__ == "__main__":
    check()
