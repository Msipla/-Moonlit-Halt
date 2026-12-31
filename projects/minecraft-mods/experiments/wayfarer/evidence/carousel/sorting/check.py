"""Check the order of real deliveries, the interrupted fifth item, and observed timing."""
import csv
import math
import re
import runpy
from pathlib import Path

ROOT = Path(__file__).resolve().parent
films = runpy.run_path(str(ROOT.parent / "torch/check.py"))["films"]


def count(r, item):
    return sum(int(n) for k in ("hopper", "slide", "left", "right", "bag")
               for n in re.findall(r"\." + item + r"=(\d+)\|", r[k]))


def run(name, first, last, samples, video=True):
    with (ROOT / (name+".csv")).open(encoding="utf-8", newline="") as data:
        rows = list(csv.DictReader(data))
    assert [int(r["world"]) for r in rows] == list(range(first, last + 1))
    ports = []
    for r in rows:
        t = int(r["world"])
        assert count(r,"coal") == count(r,"stick") == 3
        assert count(r,"quartz") == 2 and count(r,"link_rule") == 1
        assert float(r["health"]) == 20
        if r["port"] != "0" and (not ports or ports[-1] != r["port"]):
            ports.append(r["port"])
        if name == "sort":
            assert r["modeL"] == str(t >= 2144).lower() and r["modeR"] == str(t >= 2206).lower()
            assert int(r["clipsL"]) == 2*(t >= 2107) and int(r["clipsR"]) == 2*(t >= 2179)
            l, h = sum(t >= n for n in (2049, 2344, 2456)), sum(t >= n for n in (2076, 2288, 2400))
            assert r["left"] == (f"1.coal={l}|" if l else "-")
            assert r["right"] == (f"1.stick={h}|" if h else "-")
            if t >= 2480:
                assert r["slide"] == "0.quartz=1|" and r["blocked"] == "true" and r["travel"] == "0"
    disk = (ROOT / (name+"-disk.txt")).read_text(encoding="utf-8")
    if name == "sort":
        assert ports == ["2", "1", "2", "1"] and disk.count("Filtered: 1b") == 2
        assert 'Cargo: {id: "minecraft:quartz", Count: 1b}' in disk and 'Job: "OUT"' in disk
    else:
        assert ports == ["2"]
        events = []
        for r in rows:
            assert r["hopper"] == "-" and r["left"] == "1.coal=3|" and r["modeL"] == "true"
            event = (r["slide"], r["right"], r["clipsR"], r["modeR"])
            if not events or events[-1] != event:
                events.append(event)
            if r["clipsR"] == "2":
                assert r["blocked"] == "true" and r["travel"] == "0"
        stone, sticks = "0.quartz=1|", "1.stick=3|"
        both = "0.quartz=2|" + sticks
        assert events == [(stone,sticks,"2","true"), (stone,stone+sticks,"2","true"),
                          (stone,stone+sticks,"3","true"), ("-",both,"3","true"), ("-",both,"3","false")]
        assert disk.count("Filtered: 1b") == 1 and "Clips: 3b" in disk
        assert 'Job: "IDLE"' in disk and 'id: "minecraft:quartz", Count: 2b' in disk
    timing = sorted(int(r["tickNs"])/1e6 for r in rows)
    print(name, len(rows), "balanced ticks, ports", ports, "ms",
          [round(timing[math.ceil(len(timing)*q)-1],3) for q in (.5, .95, .99, 1)])
    films(name+"-frames.csv", samples, [(name, 0, samples-1)] if video else [], ROOT)


if __name__ == "__main__":
    run("sort", 2021, 2622, 811)
    run("unjam", 2706, 3017, 332)
    run("checksort", 2704, 3014, 438, False)
    run("checkvideo", 2705, 3011, 386, False)
    run("notice", 2701, 3007, 321, True)
