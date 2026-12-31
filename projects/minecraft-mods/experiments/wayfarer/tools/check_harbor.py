"""Check the book loan, room sequence and captured client frames in the harbor trial."""
import csv
import math
import re
import sys
from itertools import groupby
from pathlib import Path

from check_tidehouse import decode, require


root = Path(__file__).resolve().parents[1] / "evidence/harbor"


def table(file):
    with (root / file).open(encoding="utf8") as f:
        return list(csv.DictReader(f))


def check_ledger(log):
    lines = (root / log).read_text(encoding="utf8").splitlines()
    checks = [l for l in lines if " total=" in l]
    labels = ["stock", "moving", "arrived", "hand", "reading", "home", "desk"]
    require([l.split()[0] for l in checks] == labels, "missing server counts")
    for label, line in zip(labels, checks):
        counts = re.findall(r"(?:wheel|shuttle|pass|inventory)=(\d+)", line)
        reading = label == "reading"
        require(len(counts) == 4 and sum(map(int, counts)) + reading == 1, line)
        flags = "stand=true lamp=2 folded=false" if reading else "stand=false lamp=0 folded=true"
        require(line.endswith(flags + " total=1"), line)
        if label != "moving":
            require(counts == list({"stock": "1000", "arrived": "0010", "reading": "0000"}
                                   .get(label, "0001")), line)
        require("OK one book and other slots unchanged " + label in lines, label)
    for action in ("joint structure placed", "panel linked to empty four-place wheel", "empty pass",
                   "actual book at window", "entry open", "book GUI", "return and close",
                   "empty 27-slot locker", "paper in local hand", "paper opens cartography", "locker opens"):
        require("OK " + action in lines, action)
    clicks = [l for l in lines if l.startswith("click ")]
    require(len(clicks) == 7 and all(l.endswith(" SUCCESS") for l in clicks), "crosshair uses")
    require("held=1 paper" in clicks[-2], "paper in client hand")
    require("held=1 written_book" in clicks[2] and "held=1 written_book" in clicks[3],
            "carry the signed book through door to lectern")
    failed = [line for line in lines if line.startswith("FAIL ")]
    if log == "first.txt":
        require(failed == ["FAIL walk 391"], failed)
        chair = next(l for l in lines if l.startswith("walk 391 "))
        require(", 71.375," in chair and float(chair.split("left=")[1]) < .43, chair)
        print("first.txt reported FAIL walk 391 at the 6/16-block chair")
    else:
        require(not failed, failed)
    for step in (330, 341, 381, 391, 607, 678):
        if log == "first.txt" and step == 391:
            continue
        require(f"OK walk {step}" in lines, f"walk {step}")
    print(f"{log} verified 7 inventory counts, 7 interactions")


def check_route(track):
    changes = []
    last_ms = -1
    for i, row in enumerate(track):
        require(int(row["frame"]) == i and float(row["ms"]) > last_ms, row)
        last_ms = float(row["ms"])
        require(row["lectern"] in ("0", "1") and
                all(row[k] in ("empty", "written_book") for k in ("shuttle", "counter", "mainhand")), row)
        state = [k for k in ("shuttle", "counter", "mainhand") if row[k] == "written_book"]
        if row["lectern"] == "1":
            state.append("lectern")
        require(len(state) <= 1, f"overlap in frame {i}")
        owner = state[0] if state else "-"
        if not changes or changes[-1][1] != owner:
            changes.append((i, owner))
    owners = [o for i, o in changes]
    require(owners[:4] == ["-", "shuttle", "counter", "mainhand"], owners)
    require([o for o in owners if o != "-"] == ["shuttle", "counter", "mainhand", "lectern", "mainhand"], owners)
    distance = sum(math.hypot(float(a["x"])-float(b["x"]), float(a["z"])-float(b["z"]))
                   for a, b in zip(track, track[1:]))
    require(32 < distance < 38, "wrong walking route")
    i = changes[3][0]
    gap = float(track[i]["ms"]) - float(track[i-1]["ms"])
    print(f"{len(track)} frames, {distance:.2f} m, counter to hand interval {gap:.3f} ms", changes)


def check_film():
    track, frames = table("holders.csv"), table("frames.csv")
    require(len(track) == len(frames) > 0, "different sample counts")
    check_route(track)
    for i, (row, frame) in enumerate(zip(track, frames)):
        require(str(i) == frame["frame"] and row["tick"] == frame["tick"]
                and row["ms"] == frame["time_ms"], str(i))
    clips = []
    for clip, data in groupby(frames, key=lambda r: r["clip"]):
        clips.append(clip)
        rows = list(data)
        origin = float(rows[0]["time_ms"])
        for row in rows:
            require(abs(float(row["time_ms"]) - origin - float(row["elapsed_ms"])) < .002, row)
        if "--decode" in sys.argv:
            decode(root, clip, [float(r["elapsed_ms"]) for r in rows])
    require(clips == ["order", "walk", "read"], clips)


if __name__ == "__main__":
    check_ledger("first.txt")
    check_route(table("first.csv"))
    check_ledger("play.txt")
    check_film()
