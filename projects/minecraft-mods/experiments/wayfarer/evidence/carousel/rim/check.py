"""Offline checks for the lit rim on the 76-block deck. Python 3.9+."""
import csv
from decimal import Decimal
from itertools import groupby
import json
from pathlib import Path
import subprocess
import sys

ROOT = Path(__file__).resolve().parent


def need(value, label):
    if not value:
        raise ValueError(label)


def rows(name):
    with (ROOT / (name + ".csv")).open(encoding="utf-8", newline="") as stream:
        result = list(csv.DictReader(stream))
    need(result and all(None not in r and None not in r.values() for r in result), name)
    return result


def route(records, item, sequence):
    path = []
    for row in records:
        places = [row[k] for k in row if k.startswith(item + "_") and k not in ("book_phase", "axe_icon")]
        if not any(places):
            need(not path, "lost " + item)
            continue
        need(places.count("1") == 1 and places.count("0") == len(places)-1, "count " + item)
        path.append("".join(places))
    need([code for code, _ in groupby(path)] == sequence, "route " + item)
    print(item, len(path), sequence)


def server():
    deck = rows("deck")
    need([int(r["world"]) for r in deck] == list(range(977, 1979)), "world gap")
    need(all(int(r["world"]) - int(r["tick"]) == 968 and r["link"] == "true" for r in deck), "link or clock")
    need(all((r["aboard"] == "true") == (i >= 48) for i, r in enumerate(deck)), "aboard")
    need({r["request"] for r in deck} == {"-1", "0"}, "unasked delivery")
    need(all(r["request"] == "-1" for r in deck if r["phase"] in ("18", "23", "24")), "sight became order")
    for item, start in [("book", 1205), ("axe", 1436)]:
        need(all(bool(r[item + "_pack"]) == (int(r["world"]) >= start) for r in deck), "timing " + item)
    route(deck, "pick", ["0010", "0001", "1000"])
    route(deck, "book", ["0001", "1000", "0100", "0010", "0001"])
    route(deck, "axe", ["01", "10"])
    print(len(deck), "server ticks, 954 aboard")


def guide():
    aims = rows("aim")
    for phase, key, pos in [(18, 1, "1/2/1"), (19, 0, "1/2/1"), (21, 1, "2/1/-3"), (23, 3, "1/2/1")]:
        group = [r for r in aims if int(r["phase"]) == phase and r["ready"] == "true"]
        need(group and all(int(r["local"]) == key and r["offset"] == pos for r in group), ("aim", phase))
    frames = rows("frames")
    need([int(r["frame"]) for r in frames] == list(range(552)), "missing frame")
    need(all(int(b["ns"]) > int(a["ns"]) for a, b in zip(frames, frames[1:])), "clock")
    need([i for i in range(10, 552) if frames[i]["phase"] != frames[i]["rim_phase"]] == [170], "phase split")
    need((frames[170]["phase"], frames[170]["rim_phase"]) == ("19", "18"), "phase change")
    route(frames[11:], "pick", ["0010", "0001", "1000"])
    route(frames[104:], "book", ["0001", "1000", "0100", "0010", "0001"])
    for start, end, key in [(10, 152, -1), (152, 280, 1), (280, 299, -1), (299, 474, 3), (474, 552, -1)]:
        need(all(int(r["rim"]) == key for r in frames[start:end]), ("lit key", start))
    turning = frames[152:280]
    need(turning[0]["front"] == "2" and turning[-1]["front"] == "0", "half turn")
    angles = [(float(r["index"]) - 2) % 4 for r in turning]
    need(angles[0] == 0 and angles[-1] == 2 and all(a <= b for a, b in zip(angles, angles[1:])), "motion")
    need(len(set(angles)) > 6, "no intermediate positions")
    for i, r in enumerate(frames[10:], 10):
        need((int(r["stock_1"]), r["axe_icon"]) == ((1, "true") if i >= 280 else (0, "false")), "refill")
    elapsed = [int(frames[i]["age"]) - int(frames[319]["age"]) for i in (473, 474)]
    need(elapsed[0] < 300 <= elapsed[1], "timeout")
    print("guide follows key 1 through half a turn. Expiration bounded by", elapsed, "client ticks")
    return frames


def film(frames):
    data = json.loads(subprocess.check_output([
        "ffprobe", "-loglevel", "error", "-threads", "1", "-of", "json", "-select_streams", "v:0",
        "-show_entries", "frame=pts_time:stream=duration", ROOT / "find.mp4"]))
    ns = [int(r["ns"]) - int(frames[152]["ns"]) for r in frames[152:536]]
    pts = [Decimal(f["pts_time"]) for f in data["frames"]]
    need(len(pts) == len(ns)-1, "length")
    err = max(abs(x * 10**9 - y) for x, y in zip(pts, ns))
    need(err <= 500000 and abs(Decimal(data["streams"][0]["duration"]) * 10**9 - ns[-1]) <= 1000000, "retime")
    print(len(pts), "video frames, max error", float(err) / 1e6, "ms")


if __name__ == "__main__":
    server()
    recorded = guide()
    if "--decode" in sys.argv:
        film(recorded)
    print("Lit rim checks passed.")
