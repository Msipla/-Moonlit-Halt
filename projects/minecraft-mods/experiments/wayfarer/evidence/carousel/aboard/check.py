"""Check the two playbacks from the same stop. Python 3.9+. FFprobe for --decode."""
from decimal import Decimal
from itertools import groupby
from pathlib import Path
import csv
import json
import subprocess
import sys

ROOT = Path(__file__).resolve().parent


def verify(value, msg):
    if not value:
        raise ValueError(msg)


def read(name):
    with (ROOT / (name + ".csv")).open(encoding="utf-8", newline="") as f:
        rows = list(csv.DictReader(f))
    verify(rows and all(None not in r and None not in r.values() for r in rows), name)
    return rows


def previous(values):
    return list(zip(values, values[1:]))


def custody(rows, item, clock):
    result = []
    for r in rows:
        counts = [int(r[item + "_" + place]) for place in ("wheel", "rail", "plate", "pack")]
        verify(min(counts) >= 0 and sum(counts) == 1, (clock, r[clock], item, counts))
        result.append(counts.index(1))
    expected = [2, 3, 0] if item == "pick" else [3, 0, 1, 2, 3]
    verify([k for k, _ in groupby(result)] == expected, (clock, item, "route"))
    print(item, clock, len(rows), [(r[clock], p) for i, (r, p) in enumerate(zip(rows, result))
                                  if i == 0 or p != result[i-1]])


def server(name, stride):
    rows = read(name + "-server")
    verify(all(int(b["tick"]) - int(a["tick"]) == stride for a, b in previous(rows)), "server gap")
    verify(len(rows) == (559 if stride == 1 else 184), "partial server run")
    if stride == 1:
        verify(rows[0]["world"] == "987" and rows[-1]["world"] == "1545", "world range")
        verify(all(int(b["world"]) == int(a["world"]) + 1 for a, b in previous(rows)), "world gap")
    verify(all(r["mode"] == "AIR" and r["link"] == "true" and r["total_pick"] == "1" for r in rows),
           "flight, link or count")
    aboard = next(i for i, r in enumerate(rows) if r["aboard"] == "true")
    verify(all(r["phase"] == "10" for r in rows[:aboard]), "early play")
    verify(all(r["aboard"] == "true" for r in rows[aboard:]), "left ship")
    phases = [int(key) for key, _ in groupby(r["phase"] for r in rows)]
    verify(phases == list(range(10, 23)), "missing step")
    print(name, "server", len(rows), "aboard", len(rows) - aboard)
    custody(rows, "pick", "tick")
    start = next(i for i, r in enumerate(rows) if r["book_phase"])
    verify(all(int(r["phase"]) <= 15 for r in rows[:start]), "missing book at start")
    verify(int(rows[start]["book_phase"]) == 16, "book inserted late")
    verify(all(r["book_phase"] for r in rows[start:]), "book gap")
    verify(len(rows) - start == (353 if stride == 1 else 103), "book interval")
    custody(rows[start:], "book", "tick")
    verify(rows[-1]["wheel_parked"] == rows[-1]["rail_parked"] == "true", "still running")


def aiming(name):
    rays = read(name + "-aim")
    for stage, pos, local, raw, count in [
        (14, "2/1/-3", 2, 1, 1), (16, "2/1/-3", 0, 1, 1),
        (18, "1/2/1", 2, -1, 0), (19, "1/2/1", 0, -1, 0),
    ]:
        hits = [r for r in rays if r["stage"] == str(stage) and r["ready"] == "true"]
        verify(hits and all(r["dx_dy_dz"] == pos and int(r["local"]) == local and
                            int(r["raw"]) == raw and int(r["held"]) == count for r in hits),
               (name, stage, "ray mismatch"))
        if stage in (18, 19):
            verify(all(r["title_only"] == "true" for r in hits), "title or data")
    print(name, "aim checks passed")


def frames(name):
    rows = read(name + "-frames")
    verify(all(i == int(r["frame"]) for i, r in enumerate(rows)), "frame sequence")
    verify(all(int(b["ns"]) > int(a["ns"]) for a, b in previous(rows)), "bad time")
    start = next(i for i, r in enumerate(rows) if all(int(r["pick_" + key]) >= 0
                 for key in ("wheel", "rail", "plate", "pack")))
    verify(rows[start]["pick_plate"] == "1", "too late to see pickup")
    custody(rows[start:], "pick", "frame")
    begin = next(i for i, r in enumerate(rows[start:], start) if r["book_pack"] == "1")
    verify(int(rows[begin]["phase"]) <= 16, "missed signed book")
    custody(rows[begin:], "book", "frame")
    return rows


def video(clip, rows):
    first, last = int(clip["first"]), int(clip["last"])
    verify(len(rows) == int(clip["frames"]) and 0 <= first < last < len(rows)-1, "range")
    pts = [int(r["ns"]) - int(rows[first]["ns"]) for r in rows[first:last+2]]
    if "--decode" in sys.argv:
        media = json.loads(subprocess.check_output([
            "ffprobe", "-loglevel", "error", "-threads", "1", "-of", "json", "-select_streams", "v:0",
            "-show_entries", "frame=pts_time:stream=duration", ROOT / clip["file"]]))
        stamps = [Decimal(f["pts_time"]) for f in media["frames"]]
        verify(len(media["streams"]) == 1 and len(stamps) == len(pts)-1, "video length")
        errors = [abs(x * 10**9 - y) for x, y in zip(stamps, pts)]
        verify(max(errors) <= 500000, "retimed footage")
        verify(abs(Decimal(media["streams"][0]["duration"]) * 10**9 - pts[-1]) <= 1000000, "end time")
        print(clip["file"], len(stamps), "frames, max timestamp error", float(max(errors))/1e6, "ms")


if __name__ == "__main__":
    clips = read("clips")
    verify([(c["run"], c["stride"]) for c in clips] == [("wake", "3"), ("sail", "1")], "missing run")
    for clip in clips:
        take = clip["run"]
        server(take, int(clip["stride"]))
        aiming(take)
        video(clip, frames(take))
    print("Playback checks passed.")
