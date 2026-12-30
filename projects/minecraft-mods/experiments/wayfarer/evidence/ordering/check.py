"""Audit captures made on this build. Python >=3.9, optional ffprobe with --decode."""
import csv
import json
import math
from pathlib import Path
import subprocess
import sys

ROOT = Path(__file__).resolve().parent


def require(test, reason):
    if not test:
        raise ValueError(reason)


def read(name):
    with (ROOT / (name + ".csv")).open(encoding="utf-8", newline="") as f:
        rows = list(csv.DictReader(f))
    require(rows and all(None not in r and None not in r.values() for r in rows), name)
    return rows


def sequence(rows, field):
    values = []
    for row in rows:
        if not values or values[-1] != row[field]:
            values.append(row[field])
    return values


def sessions(name, passes):
    rows = read(name + "-server")
    require(sequence(rows, "pass") == passes, name + " runs")
    require(all(a["pass"] != b["pass"] or int(b["tick"]) > int(a["tick"]) for a, b in zip(rows, rows[1:])),
            name + " server clock")
    frames = read(name + "-frames")
    require(sequence(frames, "pass") == passes, name + " footage")
    for mode in passes:
        run = [s for s in frames if s["pass"] == mode]
        require(all(int(r["frame"]) == i for i, r in enumerate(run))
                and all(int(b["ns"]) > int(a["ns"]) for a, b in zip(run, run[1:])), "frame clock")
    return rows, frames


def kitchen(name, passes):
    rows, frames = sessions(name, passes)
    require(sequence(rows, "total_salmon") == (["0", "1", "2"] if "first" in passes else ["2"]), "meal count")
    pending = []
    for s in rows:
        for label, suffix in (("book", ".written_book"), ("salmon", ".cooked_salmon")):
            count = int(s["wheel_" + label]) + int(s["held_" + label])
            count += sum(s[end + "_item"].endswith(suffix) for end in ("rail", "plate"))
            # Whole-system totals also include the stove and the feeder before stocking.
            diff = int(s["total_" + label]) - count
            if diff:
                require(diff == 1 and label == "salmon" and s["pass"] == "first", ("upstream", s))
                pending.append(int(s["tick"]))
    require(pending == ([100, 104, 200, 204] if name == "shop" else []), "stove or feeder")
    for s in rows:
        require(s["total_book"] == "1" and (float(s["gate"]) == 0 or float(s["rail"]) == 0), "book or gate")
    for mode in passes:
        held = [s for s in rows if s["pass"] == mode and s["plate_item"].endswith(".cooked_salmon")
                and s["rail_item"].endswith(".written_book") and float(s["rail"]) == 2 and s["signal"] == "15"]
        require(len(held) >= 2 and all(s["total_salmon"] == "2" for s in held), name + " waiting " + mode)
    end = rows[-1]
    require(end["wheel_salmon"] == end["held_salmon"] == end["held_book"] == "1"
            and end["signal"] == "0" and float(end["gate"]) == 1, "cafe not closed")
    overlap = [i for i, r in enumerate(frames) if r["pass"] == "reload" and r["salmon_pack"] == r["salmon_plate"] == "1"]
    ms = sum(int(frames[i+1]["ns"]) - int(frames[i]["ns"]) for i in overlap) / 1e6
    print(name, len(rows), "server samples, client overlay at", [int(frames[i]["frame"]) for i in overlap], ms, "ms")
    return frames


def deck():
    rows, frames = sessions("ship", ["first", "reload"])
    active = [s for s in rows if int(s["phase"]) >= 4]
    require(active and all(s["link"] == "true" and s["total_pick"] == "1" and
            sum(int(s["pick_" + i]) for i in ("wheel", "rail", "plate", "pack")) == 1
            for s in active), "deck link or tool count")
    require(sequence(active, "mode") == ["LAND", "AIR"]
            and abs(float(active[-1]["y"]) - float(active[0]["y"]) - 1) < .04, "takeoff height")
    require(any(s["phase"] == "4" and s["slot"] == "2" for s in active)
            and any(s["phase"] == "5" and s["slot"] == "-1" and s["pick_wheel"] == "1" for s in active), "recall")
    require(all(any(s["pass"] == run and s["pick_plate"] == s["total_pick"] == "1"
                    and s["ready"] == "true" and s["aboard"] == "true" for s in active)
                for run in ("first", "reload")) and active[-1]["pick_pack"] == "1", "pickup")
    require(all(s["aboard"] == "true" for s in active), "unseated including restart")
    require(all(a["pass"] != b["pass"] or int(b["tick"])-int(a["tick"]) == 3
                for a, b in zip(active, active[1:])), "deck clock")
    print("deck", len(active), "active rows, aboard", sum(s["aboard"] == "true" for s in active))
    return frames


def pickup():
    rows, frames = sessions("receive", ["reload"])
    require(all(s["mode"] == "AIR" and s["link"] == "true" and s["total_pick"] == "1"
                and int(s["pick_plate"]) + int(s["pick_pack"]) == 1 for s in rows), "restart tool")
    require(all(s["aboard"] == "true" for s in rows if int(s["phase"]) >= 11), "rider")
    require(any(s["phase"] == "11" and s["ready"] == "true" for s in rows)
            and rows[-1]["phase"] == "13" and rows[-1]["pick_pack"] == "1", "restart not complete")
    valid = [s for s in frames if int(s["phase"]) >= 11]
    plate, hand = "pick_plate", "pick_pack"
    require(sum(s["phase"] == "11" for s in valid) >= 15 and sum(s[hand] == "1" for s in valid) >= 20,
            "insufficient footage")
    require(sequence(valid, plate) == ["1", "0"] and sequence(valid, hand) == ["0", "1"],
            "pickup state transition")
    last = max(i for i, r in enumerate(valid) if r[plate] == "1")
    first = next(i for i, r in enumerate(valid) if r[hand] == "1")
    print("pickup", len(rows), "rows", len(frames), "frames, last on plate", valid[last]["frame"],
          "first in pack", valid[first]["frame"], "frame overlap (+) or gap (-)", last - first + 1)
    return frames


def vector(r, prefix):
    return math.hypot(*(float(r[prefix + axis]) for axis in "xyz"))


def flight(name):
    chase = read(name)
    require(all(s["aboard"] == s["sealed"] == "true" for s in chase)
            and sequence(chase, "mode") == ["LAND", "AIR"] and chase[-1]["static"] == "true", "cabin, rider or brake")
    travel = abs(float(chase[-1]["z"]) - float(chase[0]["z"]))
    peak = max(float(s["drift"]) for s in chase)
    print(name, len(chase), "chase samples, travel", travel, "peak", peak)
    if name == "stress":
        require(peak >= .18 and travel > 11, "original raw world-position failure missing")
        return
    if name == "late":
        require(travel < .01, "expected early command rejection")
    else:
        require(travel > 11 and peak < .18, "matched legacy test")
    step, eye = read(name + "-step"), read(name + "-eye")
    require(all(int(a["tick"])+1 == int(b["tick"]) and int(a["ns"]) < int(b["ns"])
                for a, b in zip(step, step[1:])), "server sample sequence")
    require(all(int(r["frame"]) == n for n, r in enumerate(eye)), "eye sample sequence")
    if name == "sparse":
        require(len(eye) == 16, "missing low-frame capture")
        print("Discarded as motion proof. Only", len(eye), "frames.")
        return
    require(len(eye) > 20, "too few eye samples")
    require(all(float(s["health"]) == 20 for s in step), "health")
    require(all(int(b["ns"])>int(a["ns"]) for a,b in zip(eye,eye[1:])), "eye clock")
    for gear, phases in (("2", ("4", "5")), ("4", ("7", "8"))):
        feet = [r for r in step if r["phase"] in phases]
        images = [r for r in eye if r["phase"] in phases]
        require(feet and images and {r["gear"] for r in feet} == {gear, "0"}, "gear and stop")
        delta = abs(float(feet[-1]["z"]) - float(step[step.index(feet[0])-1]["z"]))
        reported = max(vector(r, "reported_") for r in feet if r["reported_x"])
        raw = max(vector(r, "d") for r in feet)
        view = max(vector(r, "eye_") for r in images)
        client = max(vector(r, "feet_") for r in images)
        if name == "short" and gear == "2":
            require(delta < 10, "missing short trial")
            print("Original 60-tick distance test missed its target.")
        else:
            require(delta > 10, "distance")
        require(max(view, client, reported, vector(feet[-1], "d")) < .18, "relative position and stop")
        print(name, gear, len(feet), "ticks", len(images), "frames", delta, "blocks",
              "raw", raw, "VS packet", reported, "eye", view, "feet", client)
    outside = [s for s in step if vector(s, "d") >= .18]
    ungrounded = [s for s in step if s["on_ground"] == "false"]
    print(name, "raw >= 0.18", len(outside), "on_ground=false", len(ungrounded), "/", len(step),
          "both", sum(s["on_ground"] == "false" for s in outside),
          "peak absolute vertical", max(abs(float(s["dy"])) for s in step))
    if name in ("control", "star"):
        require(outside and ungrounded, "original raw-coordinate discrepancy missing")
        require(all(s["packet_age"] == s["floor_age"] == "0" for s in step), "VS sample counters")
def handoff(rows, run, item):
    seen = []
    for row in rows:
        if row["pass"] != run:
            continue
        rail, plate = (int(row[item + loc]) for loc in ("_rail", "_plate"))
        if not seen and rail != 1:
            continue
        require(rail + plate == 1, (item, row["frame"], rail, plate))
        seen.append(row)
        if plate == 1:
            require(row["landing"] == "true" and len(seen) > 1, "unknown arrival " + item)
            print(item, run, "rail to plate at frames", seen[-2]["frame"], row["frame"])
            return
    raise ValueError("no transfer " + item)


def decode(clip, rows):
    frames = [s for s in rows if s["pass"] == clip["pass"] and int(clip["start"]) <= int(s["frame"]) <= int(clip["end"])]
    path = ROOT / clip["file"]
    pts = json.loads(subprocess.check_output(["ffprobe", "-v", "error", "-select_streams", "v:0",
            "-show_entries", "frame=pts_time", "-of", "json", str(path)]))["frames"]
    require(len(pts) == len(frames) == int(clip["end"]) - int(clip["start"]) + 1, path.name)
    error = max(abs(round(float(f["pts_time"]) * 1e9) - int(s["ns"]) + int(frames[0]["ns"])) for f, s in zip(pts, frames))
    require(error <= 500000, path.name + " timestamps")
    print(path.name, len(pts), "frames, max error", error / 1e6, "ms")


if __name__ == "__main__":
    shop = kitchen("shop", ["first", "reload"])
    journal = kitchen("journal", ["reload"])
    ship = deck()
    receive = pickup()
    handoff(shop, "first", "salmon")
    handoff(shop, "reload", "book")
    handoff(journal, "reload", "book")
    handoff(ship, "first", "pick")
    for name in ("stress", "late", "sparse", "short", "control", "star"):
        flight(name)
    if "--decode" in sys.argv:
        sources = {"shop": shop, "journal": journal, "ship": ship, "receive": receive}
        clips = read("clips")
        require(len(clips) == len(sources) and {c["scene"] for c in clips} == set(sources), "missing clip")
        for entry in clips:
            decode(entry, sources[entry["scene"]])
    print("Order and delivery checks passed with documented exceptions (raw drift, early command, sparse run, short run, pickup overlay).")
