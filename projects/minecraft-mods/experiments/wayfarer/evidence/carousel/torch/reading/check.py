"""Check the empty-output transition on both server and client, then every recorded video frame."""
from pathlib import Path
import csv
import math
import re
import runpy
import subprocess

ROOT = Path(__file__).resolve().parent
films = runpy.run_path(str(ROOT.parent / "check.py"))["films"]


def read(name):
    with (ROOT / name).open(encoding="utf-8", newline="") as stream:
        return list(csv.DictReader(stream))


def check(name):
    rows = read(name + ".csv")
    ticks = [int(r["world"]) for r in rows]
    assert ticks == list(range(ticks[0], ticks[-1] + 1))
    log = (ROOT / (name + "-inputs.txt")).read_text(encoding="utf-8").splitlines()
    actions = (ROOT / "actions.txt").read_text(encoding="utf-8").splitlines()
    assert [s.split(" ", 1)[1] for s in log if re.match(r"^\d+ \d+ ", s)] == actions
    for r in rows:
        items = r["wheel"] + r["box"] + r["bag"] + r["press"]
        def count(item):
            return sum(int(n) for n in re.findall(r"\." + item + r"=(\d+)\|", items))
        assert r["mode"] == "survival" and float(r["hp"]) == 20
        assert count("coal") == count("stick")
        assert count("torch") + 4 * count("coal") == 18
        assert count("link_rule") == 1
    assert rows[-1]["wheel"] == "1.coal=1|2.stick=1|"
    assert rows[-1]["box"] == "0.torch=8|" and rows[-1]["press"] == "-"
    assert rows[-1]["minimum"] == rows[-1]["reading"] == "6"
    frames = read(name + "-frames.csv")
    # Sample the same small window on the side of the bench, from the actual MP4.
    lamp = subprocess.check_output(["ffmpeg", "-loglevel", "error", "-threads", "2", "-i",
        ROOT / (name + ".mp4"), "-vf", "crop=8:2:548:344,scale=1:1:flags=area,format=rgb24",
        "-fps_mode", "passthrough", "-enc_time_base", "1/1000", "-f", "rawvideo", "-"])
    assert len(lamp) == 3 * len(frames)
    for data, field in ((rows, "press"), (frames, "output")):
        handoffs = [i for i,r in enumerate(data) if i and r[field] == "-" and ".torch=" in data[i-1][field]]
        assert len(handoffs) == 2
        for i, expected in zip(handoffs, ("4", "6")):
            first = next(j for j in range(i, len(data)) if data[j]["reading"] == expected)
            print(name, field, "handed over", data[i].get("world", i), "displayed", expected,
                  "after", first-i, "ticks" if field=="press" else "frames")
            assert (first == i) == (name in ("fixed", "sealed"))
            if field == "press":
                assert data[i]["box"] == ("0.torch=4|" if expected == "4" else "0.torch=8|")
            elif expected == "6":
                green = next(j for j in range(i, len(data)) if lamp[3*j+1] > lamp[3*j+2] + 30)
                assert first == green
                print("green lamp frame", green)
    disk = (ROOT / (name + "-disk.txt")).read_text(encoding="utf-8")
    assert "Minimum: 6" in disk and "Reading:" not in disk and "Clips: 6b" in disk
    assert 'id: "minecraft:torch", Count: 8b' in disk
    cost = sorted(int(r["tickNs"]) / 1e6 for r in rows)
    print(len(rows), "server >250ms", sum(t > 250 for t in cost), "median/p95/p99/max",
          [round(cost[math.ceil(len(cost)*q)-1], 3) for q in (.5,.95,.99,1)])
    films(name + "-frames.csv", len(frames), [(name, 0, len(frames)-1)], ROOT)


if __name__ == "__main__":
    check("before")
    check("fixed")
    check("sealed")
    def stock(name):
        return re.sub(r"Clock: \d+L", "Clock", (ROOT / (name + "-disk.txt")).read_text(encoding="utf-8"))
    assert stock("fixed") == stock("sealed")
