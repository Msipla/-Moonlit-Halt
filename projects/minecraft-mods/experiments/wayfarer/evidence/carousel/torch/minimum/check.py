"""Reconcile three server tick series, saved stock, menu moves and complete films."""
import csv
import math
import re
import runpy
from pathlib import Path

ROOT = Path(__file__).resolve().parent
films = runpy.run_path(str(ROOT.parent / "check.py"))["films"]


def count(r, item, keys=("wheel", "press", "bag", "hopper")):
    return sum(int(n) for k in keys
               for n in re.findall(r"\." + item + r"=(\d+)\|", r[k]))


def session(name, first, last, samples, start, parts, torches, batches, take, hand):
    with (ROOT / (name+".csv")).open(encoding="utf-8", newline="") as data:
        seq = list(csv.DictReader(data))
    assert [int(r["world"]) for r in seq] == list(range(first, last+1))
    for r in seq:
        t = int(r["world"])
        assert r["recipe"] == "minecraft:torch" and r["calling"] == "true"
        assert int(r["minimum"]) == 6 * (t >= start)
        assert r["jam"] == "false" and float(r["life"]) == 20 and count(r, "link_rule") == 1
        made = sum(t >= n for n in batches)
        assert count(r, "coal") == count(r, "stick") == parts - made, t
        assert count(r, "torch") + int(r["barrel"]) == torches + 4 * made, t
        assert count(r, "torch", ("bag",)) == (hand if t >= take else 6)
        if name == "compete":
            assert r["hopper"] == ("0.torch=1|" if t < 2172 else "-")
            if 2171 <= t < 2368:
                assert r["press"] == "1.coal=1|4.stick=1|" and r["wheel"] == "0.coal=1|1.stick=1|"
            if t == 2184:
                assert r["stroke"] == "16" and r["reading"] == r["barrel"] == "6"
        if t >= last-40:
            assert r["barrel"] == "8" and r["reading"] == "6"
            assert r["target"] == "-1" and r["stroke"] == "0" and r["press"] == "-"
    for t in batches:
        assert seq[t-first]["press"] == "9.torch=4|" and seq[t-first]["stroke"] == "16"
    if name in ("quiet", "repeat", "cross"):
        films(name+"-frames.csv", samples, [(name, 0, samples-1)] if name=="cross" else [], ROOT)
        tick_ms = sorted(int(r["tickNs"])/1e6 for r in seq)
        assert min(tick_ms) > 0
        print(name, len(seq), "tick ms", [round(tick_ms[math.ceil(q * len(seq))-1],3)
                                          for q in (.50, .95, .99, 1)])
        return
    disk = (ROOT / (name+"-disk.txt")).read_text(encoding="utf-8")
    assert "Minimum: 6" in disk and "Reading:" not in disk and "Call: 1b" in disk
    assert 'id: "minecraft:torch", Count: 8b' in disk.split("bag ")[0]
    assert f'id: "minecraft:torch", Count: {hand}b' in disk.split("bag ")[1]
    for part in ("coal", "stick"):
        n = parts - 2
        assert (f'id: "minecraft:{part}", Count: {n}b' in disk if n else f'id: "minecraft:{part}"' not in disk)
    print(name, len(seq), "ticks, balanced")
    films(name+"-frames.csv", samples, [(name, 0, samples-1)], ROOT)


if __name__ == "__main__":
    session("quota", 1992, 2566, 958, 2039, 5, 6, [2208, 2336], 1992, 6)
    session("quotaagain", 2688, 3204, 610, 2688, 3, 14, [2864, 2992], 2778, 14)
    session("compete", 2016, 2622, 1142, 2043, 2, 12, [2368, 2496], 2346, 12)
    session("quiet", 2697, 3213, 791, 2697, 3, 14, [2872, 3000], 2788, 14)
    session("repeat", 2685, 3201, 789, 2685, 3, 14, [2856, 2984], 2775, 14)
    session("cross", 2732, 3247, 493, 2732, 3, 14, [2904, 3032], 2823, 14)
