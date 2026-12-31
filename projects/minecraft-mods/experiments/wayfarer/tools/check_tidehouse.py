"""Replay the observed kitchen and four-section valance samples. Python 3.9+."""
import csv
import re
import sys
import json
import subprocess
from pathlib import Path


def require(ok, reason):
    if not ok:
        raise ValueError(reason)


def check(lines):
    states = []
    rows = []
    for line in lines:
        require(not line.startswith("FAIL"), line)
        if line.startswith("row"):
            sample, *row = line.split()
            require(len(row) == 4 and set(row) <= set("0123"), line)
            rows.append((int(sample[3:]), "".join(row)))
            continue
        if not re.match(r"t\d+ ", line):
            continue
        nums = {k: int(v) for k, v in re.findall(
            r"(gate|slide|payload|plate|hopper|stove|stock)=(\d+)", line)}
        n = int(line.split()[0][1:])
        require(0 <= nums["gate"] <= 19 and 0 <= nums["slide"] <= 28, line)
        require(not nums["gate"] or not nums["slide"], "gate crosses tray " + line)
        require(nums["plate"] <= 1 and nums["payload"] <= 1, "double load " + line)
        if "ready=true" in line:
            require(nums["plate"] == 1, "ready without item " + line)
        if 250 <= n <= 580:
            total = sum(nums[k] for k in ("stove", "hopper", "payload", "plate", "stock"))
            require(total == 2 and "iron_pickaxe" not in line, "meal count " + line)
        if n >= 590:
            require(nums["plate"] + nums["payload"] == 1 and "1 iron_pickaxe" in line, line)
        states.append((n, line))
    require([n for n, _ in states] == list(range(30, 731, 10)), "missing kitchen sample")
    require([n for n, _ in rows] == list(range(730, 1116, 5)), "missing row sample")
    for n, s in states:
        if 220 <= n <= 260:
            require("z=1} job=OUT" in s and "slide=0" in s and "payload=1 cooked_salmon plate=0" in s, s)
        if 410 <= n <= 460:
            require("z=2} job=SERVE" in s and "payload=1 cooked_salmon plate=1 cooked_salmon ready=true" in s, s)
        if n == 580:
            require("gate=19 slide=0 halted=null job=IDLE" in s and "stock=2" in s, s)
        if n == 730:
            require("plate=1 iron_pickaxe ready=true" in s, s)
    for n, r in rows:
        if 810 <= n <= 835:
            require(r == "1130", f"occupied desk at {n} {r}")
        if n in (770, 960, 1115):
            require(r == "0000", f"not settled at {n} {r}")
        if n in (885, 1030):
            require(r == "1111", f"incomplete at {n} {r}")
    return len(states), len(rows)


def handoff(root, run):
    """Compare two block entities at each observed frame, from first load to pickup."""
    log = (root / (run + ".txt")).read_text(encoding="utf8").splitlines()
    require(not any(s.startswith("FAIL") for s in log), run + " failed checks")
    for key in ("cold full pass holds both names", "original pages returned", "book view",
                "two distinct originals exactly once", "no delayed movement after cancel",
                "hopper delivery bypasses rail animation", "hopper removed one"):
        require("OK " + key in log, run + " missing " + key)
    with (root / (run + ".csv")).open(encoding="utf8") as f:
        frames = list(csv.DictReader(f))
    require(all(i == int(r["frame"]) for i, r in enumerate(frames)), "frame order")
    require(all(float(b["ms"]) > float(a["ms"]) for a, b in zip(frames, frames[1:])), "frame time")
    for item in ("written_book", "pumpkin_pie", "iron_pickaxe", "golden_apple", "amethyst_block"):
        section = [r for r in frames if r["segment"] == item]
        loaded = [i for i, r in enumerate(section) if r["shuttle"] == item]
        received = [i for i, r in enumerate(section) if r["plate"] == item]
        require(received, run + " no display " + item)
        if item == "pumpkin_pie":
            require(not loaded and all(section[i]["from_rail"] == "0" for i in received), "hopper as rail")
            continue
        require(loaded and loaded[-1] + 1 == received[0], run + " gap or overlap " + item)
        require(loaded + received == list(range(loaded[0], received[-1] + 1)), run + " interrupted " + item)
        if item != "written_book":
            for event in ("rail presentation ", "collect ", "idle after "):
                require("OK " + event + item in log, event + item)
        arc = [section[i] for i in received if float(section[i]["step"]) < 10]
        require(all(r["from_rail"] == "1" for r in arc), run + " missing direction " + item)
        a, b = section[loaded[-1]], section[received[0]]
        print(f'{run} {item}: {a["frame"]} -> {b["frame"]}, {len(arc)} samples before step 10')
    if "--decode" in sys.argv:
        clips = [(run, 616, 707), ("read" if run == "before" else "return", 62, 234)]
        for clip, lo, hi in clips:
            t = [float(r["ms"]) for r in frames if lo <= int(r["tick"]) <= hi]
            decode(root, clip, [x - t[0] for x in t])


def decode(root, clip, times):
    output = subprocess.check_output([
        "ffprobe", "-v", "error", "-threads", "1", "-select_streams", "v:0",
        "-show_frames", "-show_entries", "frame=pts_time", "-of", "json", root / (clip + ".mp4")])
    frames = json.loads(output)["frames"]
    require(len(frames) == len(times), f"{clip} decodes {len(frames)} of {len(times)} frames")
    error = max(abs(float(frame["pts_time"]) * 1000 - t) for frame, t in zip(frames, times))
    require(error < 0.51, f"{clip} timestamps")
    print(f"{clip}: decoded {len(frames)}/{len(times)}, max error {error:.3f} ms")


if __name__ == "__main__":
    args = [s for s in sys.argv[1:] if s != "--decode"]
    root = Path(args[0]) if args else Path(__file__).resolve().parents[1] / "evidence/tidehouse"
    data = (root / "service.txt").read_text(encoding="utf8").splitlines()
    kitchen, valance = check(data)
    print(f"OK: {kitchen} kitchen, {valance} valance samples")
    rows = []
    for name in ("service", "pass"):
        with (root / (name + "-frames.csv")).open(encoding="utf8") as f:
            rows.extend(csv.DictReader(f))
    if "--decode" in sys.argv:
        with (root / "counter-frames.csv").open(encoding="utf8") as f:
            decode(root, "counter", [float(r["elapsed_ms"]) for r in csv.DictReader(f)])
    for clip in ("service", "valance", "fitout", "delivery", "queue"):
        times = [float(r["elapsed_ms"]) for r in rows if r["clip"] == clip]
        gaps = [b - a for a, b in zip(times, times[1:])]
        require(len(times) > 1 and times[0] == 0 and min(gaps) > 0, clip)
        print(f"{clip}: {len(times)} frames, longest interval {max(gaps):.1f} ms")
        if "--decode" in sys.argv:
            decode(root, clip, times)
    handoff(root, "before")
    handoff(root, "after")
