"""Replay the measured key, stock, ownership and film invariants of the tide room."""
import csv
import hashlib
from pathlib import Path
import subprocess
import sys

ROOT = Path(__file__).parent


def rows(name):
    with (ROOT / name).open(encoding="utf-8", newline="") as data:
        return list(csv.DictReader(data))


def owners(r):
    return " ".join(r[k] for k in ("dishes", "delivery", "low", "high", "hoppers", "bag"))


def check():
    assert hashlib.sha256((ROOT.parent / "lightcut_tide.nbt").read_bytes()).hexdigest() == (
        "a3ffa9660df9c587b9bdd72281b3a15605498de3bd2ddaab88f64537c57e9e4e")
    run, cold = rows("states.csv"), rows("cold.csv")
    for seq, start, end in [(run, 1973, 3521), (cold, 3583, 3628)]:
        assert [int(r["world"]) for r in seq] == list(range(start, end + 1))
        for r in seq:
            t = int(r["world"])
            assert int(r["mask"]) == (0 if t < 1989 else 1 if t < 2033 else 5)
            assert r["red"] == "0" and float(r["life"]) == 20
            assert r["stock"] == str(int(t < 2092 or t >= 3459))
            assert (r["lit"] == "true") == (t < 2100 or t >= 3460)
            assert r["gate"] == str(min(28, max(0, 2128 - t) + max(0, t - 3460)))
            for tool, strike in [("留月", 2792), ("拾星", 3029)]:
                assert owners(r).count(tool) == 1 and tool + str(int(t >= strike)) in owners(r), t
            assert "8.comparator=1|" in r["bag"]
            if t >= 3459:
                assert r["dishes"] == "0.留月1|2.拾星1|"
                assert r["bag"] == "0.prismarine_crystals=3|8.comparator=1|"
    assert all(r["dishes"] == "0.留月1|" for r in run if 3353 <= int(r["world"]) < 3459)
    assert any("sea_lantern=1" in r["bag"] for r in run)
    for tool in ["拾星", "留月"]:
        hops = [int(r["hoppers"][0]) for r in run if tool in r["hoppers"]]
        assert list(dict.fromkeys(hops)) == list(range(6))
    for name in ("disk.txt", "cold-disk.txt"):
        disk = (ROOT / name).read_text(encoding="utf-8")
        assert disk.count("Damage: 1,") == 2 and "Watched: 5b" in disk
        assert "minecraft:silk_touch" in disk and "minecraft:fortune" in disk
    print("1549 consecutive game ticks + 46 cold ticks, 2 distinct tools, 6 hoppers, 106 ticks waiting")
    frames = rows("frames.csv")
    times = [int(r["ns"]) for r in frames]
    assert len(times) == 2024 and [int(r["frame"]) for r in frames] == list(range(len(times)))
    gaps = [(b-a)/1e6 for a,b in zip(times, times[1:])]
    assert min(gaps) > 0
    print("frames", len(times), ">250ms", sum(g > 250 for g in gaps), "max ms", max(gaps))
    for name, start, end in [("blue", 0, 424), ("moon", 826, 947), ("star", 1152, 1324), ("return", 1538, 2023)]:
        file = ROOT / (name + ".mp4")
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
