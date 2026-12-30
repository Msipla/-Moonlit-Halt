"""Replay the observed kitchen and four-section valance samples. Python 3.9+."""
import csv
import re
import sys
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


if __name__ == "__main__":
    root = Path(sys.argv[1]) if len(sys.argv) > 1 else Path(__file__).resolve().parents[1] / "evidence/tidehouse"
    data = (root / "service.txt").read_text(encoding="utf8").splitlines()
    kitchen, valance = check(data)
    print(f"OK: {kitchen} kitchen, {valance} valance samples")
    with (root / "service-frames.csv").open(encoding="utf8") as f:
        rows = list(csv.DictReader(f))
    for clip in ("service", "valance"):
        times = [float(r["elapsed_ms"]) for r in rows if r["clip"] == clip]
        gaps = [b - a for a, b in zip(times, times[1:])]
        require(len(times) > 1 and times[0] == 0 and min(gaps) > 0, clip)
        print(f"{clip}: {len(times)} frames, longest interval {max(gaps):.1f} ms")
