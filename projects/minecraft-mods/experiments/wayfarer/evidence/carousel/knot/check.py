"""Audit every tick of the blocked dispatch and each independent restart."""
import csv
import math
import re
import runpy
from pathlib import Path

ROOT = Path(__file__).resolve().parent
films = runpy.run_path(str(ROOT.parent / "torch/check.py"))["films"]


def read(name):
    with (ROOT / name).open(encoding="utf-8", newline="") as stream:
        return list(csv.DictReader(stream))


def amount(inv, item):
    return sum(int(n) for n in re.findall(r"\." + item + r"=(\d+)\|", inv))


def receipt(r):
    return (amount(r["box"], "bread"), amount(r["box"], "torch"), r["box"].count(".海盐=8|"))


def check(name, parent=None):
    rows = read(name + ".csv")
    ticks = [int(r["world"]) for r in rows]
    assert ticks == list(range(ticks[0], ticks[-1] + 1))
    log = (ROOT / (name + "-inputs.txt")).read_text(encoding="utf-8").splitlines()
    commands = [s.split(" ", 1)[1] for s in log if re.match(r"^\d+ \d+ ", s)]
    assert commands == (ROOT / (name + "-actions.txt")).read_text(encoding="utf-8").splitlines()
    assert not any("MISS" in s or "unexpected" in s for s in log)
    assert not any(" cmd " in s for s in commands[commands.index(next(s for s in commands if " rec " in s)):]
                   if "setblock 33 71 52 minecraft:" not in s)
    for r in rows:
        assert r["mode"] == "survival" and float(r["hp"]) == 20
        items = r["wheel"] + r["box"] + r["bag"]
        for item, count in (("bread", 3), ("torch", 4), ("cobblestone", 26), ("link_rule", 1),
                            ("comparator", 1), ("string", 1), ("redstone", 1)):
            assert amount(items, item) == count, (name, r["world"], item)
        assert items.count(".海盐=8|") == 1
        if r["waiting"] == "true":
            if name == "split" and r["target"] == "3":
                assert r["remaining"] == "0" and receipt(r) == (2, 1, 0)
            else:
                assert r["target"] == "2" and r["remaining"] == "8"
                assert receipt(r) == (1, 0, 0)
        if parent is not None or r["mark"] != "open":
            assert r["paired"] == "true" and r["watched"] == "14" and r["knot"] == r["bell"] == "1"
    if parent is None:
        short = [r for r in rows if r["mark"] == "short"]
        assert len(short) > 20 and all(receipt(r) == (0, 0, 0) and r["target"] == "-1" for r in short)
        assert ".海盐=8|" in short[0]["bag"] and ".海盐=8|" in short[-1]["wheel"]
        assert rows[-1]["waiting"] == "true" and rows[-1]["remaining"] == "8"
        assert any(r["target"] == "1" and r["remaining"] == "12" for r in rows)
        assert any("RAY" in line and "1 string SUCCESS" in line for line in log)
    else:
        for k in ("wheel", "box", "bag", "front", "target", "remaining", "waiting", "stroke", "stopping", "lit"):
            assert parent[k] == rows[0][k], k
        assert sum("take 1 cobblestone" in s for s in log) == 2
        last = rows[-1]
        assert last["remaining"] == "0" and amount(last["bag"], "cobblestone") == 2
        if name == "split":
            assert last["target"] == "3" and last["waiting"] == "true"
            assert "0.bread=1|" in last["box"] and "26.bread=1|" in last["box"]
        else:
            assert last["target"] == "-1" and last["waiting"] == "false"
        if name in ("cancel", "split"):
            assert any(r["sneak"] == "true" and r["stopping"] == "true"
                       and r["remaining"] == "0" for r in rows)
            assert all(receipt(r) == (1, 0, 0) for r in rows if r["mark"] == "restart")
            assert sum(b["lit"] == "true" and a["lit"] == "false" for a,b in zip(rows, rows[1:])) == 2
            assert any(r["mark"] == "restart" and amount(r["bag"], "cobblestone") == 2
                       and r["target"] == "-1" for r in rows)
            again = [r for r in rows if r["mark"] == "shortage"]
            assert len(again) > 20 and again[-1]["lit"] == "true"
            if name == "cancel":
                assert all(receipt(r) == (2, 1, 1) and r["target"] == "-1" for r in again)
                assert "26.bread=2|" in last["box"] and "0.torch=1|1.海盐=8|" in last["box"]
            else:
                assert all(receipt(r) == (2, 1, 0) and r["waiting"] == "true" for r in again)
        else:
            assert all(r["lit"] == r["stopping"] == "false" for r in rows)
    changes = [(int(r["world"]), receipt(r)) for i, r in enumerate(rows)
               if not i or receipt(r) != receipt(rows[i-1])]
    expected = {"take": [(0, 0, 0), (1, 0, 0)],
                "resume": [(1, 0, 0), (1, 1, 0), (1, 1, 1)],
                "split": [(1, 0, 0), (2, 0, 0), (2, 1, 0)],
                "cancel": [(1, 0, 0), (2, 0, 0), (2, 1, 0), (2, 1, 1)]}
    assert [v for _,v in changes] == expected[name]
    disk = (ROOT / (name + "-disk.txt")).read_text(encoding="utf-8")
    assert all(s in disk for s in ("Watched: 14b", "Knot: 1b", "BellKey: 1b",
               "Damage: 8", "海盐", "Source: 274877906944L"))
    assert disk.count('id: "minecraft:iron_pickaxe"') == 1
    assert ("Remaining: 8b" in disk) == (parent is None)
    barrel = next(line for line in disk.splitlines() if 'id: "minecraft:barrel"' in line)
    if name == "cancel":
        assert 'Slot: 26b, id: "minecraft:bread", Count: 2b' in barrel
        assert 'Slot: 0b, id: "minecraft:torch"' in barrel and 'Slot: 1b, id: "minecraft:iron_pickaxe"' in barrel
    if name == "split":
        assert barrel.count('id: "minecraft:bread", Count: 1b') == 2 and "iron_pickaxe" not in barrel
    assert ("Waiting: 1b" in disk) == (name in ("take", "split"))
    assert ("BellPowered: 1b" in disk) == (name in ("cancel", "split"))
    print(name, len(rows), ticks[0], ticks[-1], changes)
    cost = sorted(int(r["tickNs"]) / 1e6 for r in rows)
    print("server >250ms", sum(t > 250 for t in cost), "median/p95/p99/max",
          [round(cost[math.ceil(len(cost)*q)-1], 3) for q in (.5,.95,.99,1)])
    n = len(read(name + "-frames.csv"))
    films(name + "-frames.csv", n, [(name, 0, n-1)], ROOT)
    return rows[-1]


if __name__ == "__main__":
    saved = check("take")
    check("resume", saved)
    check("split", saved)
    assert (ROOT / "split-actions.txt").read_bytes() == (ROOT / "cancel-actions.txt").read_bytes()
    check("cancel", saved)
