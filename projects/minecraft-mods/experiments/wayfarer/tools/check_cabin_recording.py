"""Timing and frame checks shared by the seated reader and the flying study."""
import csv
import math
import sys
from itertools import groupby

from check_boarding import transitions
from check_tidehouse import decode, require


def table(root, name):
    with (root / (name+".csv")).open(encoding="utf8") as stream:
        return list(csv.DictReader(stream))


def track(rows, key, states):
    sequence = transitions(row[key] for row in rows)
    require(sequence == states, (key, sequence))


def footage(root, clips):
    client = table(root, "client")
    ledger = table(root, "frames")
    require(len(ledger) == len(client) > 1, "partial recording")
    prev = -1
    for index, (c, r) in enumerate(zip(client, ledger)):
        require(c["frame"] == r["frame"] == str(index) and c["step"] == r["step"], index)
        stamp = float(r["ms"])
        require(prev < stamp == float(c["ms"]) and math.isfinite(stamp), index)
        prev = stamp
    require(float(ledger[0]["ms"]) == 0, "first frame")
    track(ledger, "clip", clips)
    for clip, group in groupby(ledger, key=lambda row: row["clip"]):
        frames = list(group)
        start = float(frames[0]["ms"])
        times = [float(r["elapsed"]) for r in frames]
        require(len(times)>1 and times[0]==0 and
                all(abs(float(r["ms"])-start-t) < .002 for r,t in zip(frames,times)), clip)
        if "--decode" in sys.argv:
            decode(root, clip, times)
    print(f"{len(client)} frames, {prev/1000:.3f} s from first to last frame")
    return client
