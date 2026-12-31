"""Check both sessions, including the stock pockets, rendered frames and VFR films."""
import csv
import hashlib
import math
from pathlib import Path
import re
import subprocess
import sys

ROOT = Path(__file__).parent


def rows(name, root=ROOT):
    with (root / name).open(encoding="utf-8", newline="") as data:
        return list(csv.DictReader(data))


def count(r, item):
    return sum(int(n) for k in ("wheel", "press", "bag")
               for n in re.findall(r"\." + item + r"=(\d+)\|", r[k]))


def check():
    assert hashlib.sha256((ROOT / "torch.nbt").read_bytes()).hexdigest() == (
        "1bfa4a8aca93488f186469433b70173f9f752dc0428af38243828288f805bc8a")
    for name, start, end in [("states", 1981, 2682), ("cold", 2711, 2877)]:
        seq = rows(name + ".csv")
        assert [int(r["world"]) for r in seq] == list(range(start, end + 1))
        for r in seq:
            t = int(r["world"])
            made = int(t >= 2228) + int(t >= 2600)
            assert count(r, "coal") == count(r, "stick") == 2 - made
            assert count(r, "torch") + int(r["barrel"]) == 60 * (t >= 2106) + 4 * made
            assert count(r, "link_rule") == 1 and float(r["life"]) == 20
            assert r["recipe"] == ("minecraft:torch" if t >= 2214 else "")
            assert r["calling"] == ("true" if t >= 2434 else "false")
            barrel = (0 if t < 2106 else 60 + sum(t >= 2249 + 8*i for i in range(4))
                      if t < 2794 else sum(t >= 2801 + 8*i for i in range(4)))
            assert int(r["barrel"]) == barrel and int(r["fill"]) == 26 * (t >= 2106) + (barrel > 0)
            if 2451 <= t < 2572:
                assert r["press"] == "1.coal=1|"
            if 2600 <= t < 2801:
                assert r["press"] == "9.torch=4|"
            if t >= 2794:
                assert r["bag"] == "5.link_rule=1|8.torch=64|"
        print(name, len(seq), "ticks, balanced")
    for name in ("disk.txt", "cold-disk.txt"):
        disk = (ROOT / name).read_text(encoding="utf-8")
        assert disk.count('id: "minecraft:cobblestone", Count: 64b') == 26
        assert 'Recipe: "minecraft:torch"' in disk and 'Call: 1b' in disk
        assert disk.count('id: "minecraft:torch"') == 2
        assert ('Slot: 9b, id: "minecraft:torch", Count: 4b' in disk) == (name == "disk.txt")
    films("frames.csv", 1314, [("teach", 0, 618), ("wait", 714, 1313)])
    films("cold-frames.csv", 98, [("resume", 0, 97)])


def films(csv_name, length, cuts, root=ROOT):
    frames = rows(csv_name, root)
    times = [int(r["ns"]) for r in frames]
    assert len(times) == length and [int(r["frame"]) for r in frames] == list(range(length))
    gaps = sorted((b-a)/1e6 for a,b in zip(times, times[1:]))
    assert min(gaps) > 0
    print(csv_name, length, ">250ms", sum(g > 250 for g in gaps),
          "p50/95/99/max ms", [round(gaps[math.ceil(q * len(gaps)) - 1], 3) for q in (.50, .95, .99, 1)])
    for name, start, end in cuts:
        file = root / (name + ".mp4")
        pts = subprocess.check_output(["ffprobe", "-v", "error", "-select_streams", "v:0",
            "-show_entries", "frame=pts_time", "-of", "csv=p=0", file], text=True)
        stamps = [float(v.split(",")[0]) for v in pts.splitlines() if v.strip()]
        assert len(stamps) == end + 1 - start
        assert all(abs(p - (times[i] - times[start])/1e9) < .000501 for i,p in enumerate(stamps, start))
        if "--decode" in sys.argv:
            subprocess.run(["ffmpeg", "-v", "error", "-xerror", "-i", file, "-fps_mode", "passthrough", "-enc_time_base", "1/1000", "-f", "null", "-"], check=True)
        print(name, len(stamps), stamps[-1])


if __name__ == "__main__":
    check()
