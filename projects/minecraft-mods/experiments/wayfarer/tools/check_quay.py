"""Replay the two survival walks. Use --decode to compare every MP4 timestamp with ffprobe."""
import csv
import json
from pathlib import Path
import subprocess
import sys

import check_workshop as workshop
from check_workshop import require, samples

ROOT = Path(__file__).resolve().parents[1] / "evidence/quay"
workshop.ROOT = ROOT


def clip(stem):
    with (ROOT / (stem + ".csv")).open(newline="", encoding="utf-8") as f:
        rows = list(csv.DictReader(f))
    at = [int(r["pts_us"]) for r in rows]
    require(len(at) > 1 and at[0] == 0, "no timeline")
    for i, r in enumerate(rows):
        require(int(r["frame"]) == i, "frame count", r)
        if i:
            require(at[i] > at[i-1] and int(r["client_tick"]) >= int(rows[i-1]["client_tick"]),
                    "time went backwards", r)
    if "--decode" in sys.argv:
        data = subprocess.check_output(["ffprobe", "-v", "error", "-select_streams", "v:0",
            "-show_entries", "frame=pts_time", "-of", "json", str(ROOT / (stem + ".mp4"))])
        decoded = [round(float(r["pts_time"]) * 1e6) for r in json.loads(data)["frames"]]
        require(decoded == at, "missing or retimed frame in " + stem)
    print(stem, len(at), "frames", at[-1] / 1e6, "s to last frame, longest interval",
          max(y-x for x, y in zip(at, at[1:])) / 1000, "ms")


def changes(rows, key):
    return [r[key] for i, r in enumerate(rows) if not i or r[key] != rows[i-1][key]]


def crossing(r):
    span, door = float(r["span"]), float(r["gate"])
    require(r["linked"] == "true" and 0 <= span <= 3 and 0 <= door <= 2
            and (span == 3 or door == 2), "unpaired or premature opening", r)
    x = float(r["x"])
    if -27 <= x <= -24:
        require(span == 3 and door == 0, "walked on absent span", r)
    if -24 <= x <= -23:
        require(door == 0, "walked through a closed gate", r)


def visit(filename):
    rows = samples(filename, 1)
    require(int(rows[0]["sample_tick"]) == 1 and float(rows[0]["span"]) == 0
            and float(rows[0]["x"]) == -19.5 and float(rows[-1]["x"]) > -3.2, "short walk")
    require(changes(rows, "phase") == list(map(str, range(10))), "incomplete itinerary")
    for field in ("taught", "aboard", "pilot"):
        require(changes(rows, field) == ["false", "true"], field)
    require(changes(rows, "wheat_in_barrel") == ["15", "0"]
            and changes(rows, "wheat_on_press") == ["0", "1", "2", "3", "0"]
            and changes(rows, "bread_on_press") == ["0", "1", "0"]
            and changes(rows, "bread_in_pack") == ["0", "1"], "missed a step")
    airborne = []
    for r in rows:
        crossing(r)
        x, y = float(r["x"]), float(r["y"])
        require(71 <= y < 71.20 and float(r["gangway"]) == 3, "lost deck or gangway", r)
        if r["ground"] != "true":
            airborne.append(int(r["world_tick"]))
            require(r["ground"] == "false" and x > -4.5 and r["aboard"] == "true", "lost footing", r)
        barrel, pack, press, loaf, hand = (int(r[k]) for k in ("wheat_in_barrel", "wheat_in_pack",
            "wheat_on_press", "bread_on_press", "bread_in_pack"))
        require(min(pack, press, loaf, hand) >= 0 and barrel + pack + press + 3*(loaf + hand) == 15,
                "wheat or bread lost", r)
        if press or loaf:
            require(-31 < x < -28 and abs(float(r["z"]) + 14) < .6, "out of reach", r)
        if loaf or hand:
            require(r["taught"] == "true", "untaught", r)
        if r["pilot"] == "true":
            require(x > -4.5 and r["aboard"] == "true" and hand == 1, "premature claim", r)
        if -8 <= x <= -4.5:
            require(-16 < float(r["z"]) < -15 and y == 71 and hand == 1, "missed gangway", r)
    require(pack == 12 and hand == 1 and rows[-1]["ground"] == "true", "unsafe arrival")
    print(filename, "height", max(float(r["y"]) for r in rows), "ground=false", airborne)


if __name__ == "__main__":
    workshop.support()
    visit("walk.csv")
    for name in ("assemble", "walkin"):
        clip(name)
