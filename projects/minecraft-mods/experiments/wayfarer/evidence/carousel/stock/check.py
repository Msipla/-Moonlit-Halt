"""Offline checks. Run with --decode to compare decoded PTS with capture timestamps."""
from pathlib import Path
from itertools import groupby
from decimal import Decimal
import csv
import sys
import subprocess
import json

ROOT = Path(__file__).resolve().parent


def need(test, message):
    if not test:
        raise ValueError(message)


def rows(name):
    with (ROOT / (name + ".csv")).open(encoding="utf-8", newline="") as handle:
        data = list(csv.DictReader(handle))
    need(data and all(None not in row and None not in row.values() for row in data), name)
    return [{k: (v if k in ("case",) else float(v) if "." in v else int(v)) for k, v in row.items()} for row in data]


def phase(seq, number):
    group = [r for r in seq if r["stage"] == number]
    need(group, "phase "+str(number))
    return group


def trace(data, *fields):
    return [key for key, rows in groupby(tuple(r[k] for k in fields) for r in data)]


def stocks():
    a = rows("stock")
    for r in a:
        need(r["wheel"] + r["shuttle"] + r["bag"] + r["counter"] + r["hopper"] == r["total"], "custody")
        need(r["clipped"] == r["books"] == 1 and r["blocks"] == 17 and r["direct"] == 0, "other stock")
        need(0 <= r["free"] == r["wheel"] - 1, "sample")
        need(r["stock"] == (min(15, r["free"]) if r["key"] == 0 else 0), "measurement")
        need(r["pin"] == r["line"], "pin state")
    need(trace(a, "total") == [(3,), (5,), (19,)], "incoming stock")
    need(trace(a, "target") == [(-1,), (0,), (-1,)], "only one order")
    need(trace(a, "key") == [(0,), (3,), (0,), (-1,)], "pin moves, clears")
    need(trace(a, "watching") == [(0,), (1,), (0,), (1,), (0,)], "comparator watch")
    need(trace(a, "plate") == [(0,), (1,), (0,)], "one physical press")
    early = [r for r in a if r["stage"] < 18]
    need(trace(early, "stock", "gauge", "lamp")[:3] == [(1,0,0), (1,1,1), (0,1,1)], "lit stock")
    need(not any(r["watching"] for r in early), "no reader poll for gauge")
    drop = next(r["t"] for r in early if not r["stock"])
    off = next(r["t"] for r in early if r["t"] >= drop and not r["gauge"])
    dark = next(r["t"] for r in early if r["t"] >= drop and not r["lamp"])
    refill = next(r["t"] for r in early if r["t"] > dark and r["stock"])
    bright = next(r["t"] for r in early if r["t"] >= refill and r["lamp"] and r["gauge"])
    need(0 <= off-drop <= 8 and dark-off == 4 and 0 <= bright-refill <= 8, "gauge response")
    need(trace(phase(a,18),"far") == [(1,), (3,)], "through one block")
    near = phase(a,19)
    need(3 in {r["near"] for r in near} and near[-1]["near"] == 15 and near[-1]["free"] == 17, "direct")
    need(phase(a,20)[-1]["near"] == phase(a,20)[-1]["lamp"] == 0, "empty pocket")
    need(phase(a,21)[-1]["near"] == 15, "restore")
    need(phase(a,22)[-1]["watching"] == 0, "sleep when removed")
    need(any(r["watching"] and r["near"] == 15 for r in phase(a,23)), "remount")
    need(all(r["watching"] == r["lamp"] == r["near"] == 0 and r["key"] == -1 for r in phase(a,24)), "unpin")
    led = rows("led")
    need(any(r["stage"] == 14 and r["lit"] and r["stock"] == 0 for r in led), "powered depleted sign")
    need(any(r["stage"] == 17 and not r["lit"] and r["stock"] == 1 for r in led), "restocked released sign")
    print("dark",drop,off,dark,"restored",refill,bright)
    return a


def withdraw():
    a = rows("withdraw")
    need(all(r["key"] == 0 and r["line"] and r["pin"] and r["clipped"] and r["books"] == 1 and
             r["blocks"] == 17 and r["apples"] == 1 and r["wheel"] == 2 and r["bag"] == 1 and
             r["counter"] == r["shuttle"] == 0 for r in a), "contents during recall")
    need(trace(a, "target") == [(0,), (-1,)], "one withdrawal")
    need(all(r["waiting"] and r["target"] == 0 for r in phase(a,11)), "wrong button")
    need(all(r["idle"] for r in phase(a,13)) and not a[-1]["paused"], "no new request")
    aim = rows("target")
    for key, location, active in ((11,2,0), (12,0,0), (13,0,-1)):
        hits = [r for r in phase(aim,key) if r["shift"] and r["aim"] == location and r["recall"] == active]
        need(hits and all(r["powered"] and r["pin"] == 0 for r in hits), ("frame", key))
        print("stage, aimed, cancellable, samples",key,location,active,len(hits))
    return a


def film(name, frames, start, end):
    frames = frames[start:end+2]
    ns = [row["ns"] - frames[0]["ns"] for row in frames]
    probe = json.loads(subprocess.check_output(["ffprobe","-v","error","-select_streams","v:0","-threads","1",
        "-show_entries","frame=pts_time:stream=duration","-of","json",ROOT / (name+".mp4")]))
    pts = [Decimal(f["pts_time"]) for f in probe["frames"]]
    need(len(pts) == len(ns)-1, "length")
    error = max(abs(x*10**9-y) for x,y in zip(pts,ns))
    need(error <= 500000 and abs(Decimal(probe["streams"][0]["duration"])*10**9-ns[-1]) <= 1000000, "clock")
    print(name, len(pts), "frames, max error", float(error)/1e6, "ms")


if __name__ == "__main__":
    saves = rows("disk")
    need(trace(saves,"case") == [("stock",), ("stock3",), ("rescue",)] and len(saves)==3, "saves")
    for r in saves:
        need((r["dx"], r["dy"], r["dz"]) == (1,-1,-4) and r["mode"] == 0, "saved link or mode")
        need(r["clips"] == r["bag"] == r["book"] == r["tag"] == 1 and r["blue"] == 17, "saved stock")
        need(r["target"] == -1 and r["waiting"] == 0, "saved order")
        expected = (0,1,2,1) if r["case"]=="rescue" else (-1,0,18,0)
        need((r["key"],r["latched"],r["wheel"],r["apple"]) == expected, "saved items or pin")
    samples = rows("frames")
    need(len(samples)==464 and trace(samples,"case")==[("stock",),("recall",)],"samples")
    need(trace(samples,"wheel_book","shuttle_book","counter_book","bag_book")==[(1,0,0,0)], "book")
    for name, data in (("stock", stocks()), ("recall", withdraw())):
        need((data[0]["world"], data[-1]["world"]) == ((895,1895) if name=="stock" else (1893,2320)), "range")
        need(all(b["world"] - a["world"] == b["t"]-a["t"] == 1 for a,b in zip(data,data[1:])), "ticks")
        frames = [row for row in samples if row["case"] == name]
        need(frames and [row["i"] for row in frames] == list(range(len(frames))), "frame IDs")
        need(all(a["ns"] < b["ns"] for a,b in zip(frames, frames[1:])), "capture clock")
        served = [r for r in frames if name=="recall" or r["stage"]<18]
        # Only the four displayed inventories are included. The hopper is server-side.
        gaps = [(r["i"],r["t"],sum(r[k] for k in ("wheel","shuttle","counter","bag"))) for r in served]
        need([row for row in gaps if row[2]!=3] == ([(106,411,2)] if name=="stock" else []), "display totals")
        print(name, data[0]["world"], data[-1]["world"], len(data), "ticks",len(frames),"render samples")
        if "--decode" in sys.argv:
            film(name, frames, *((11,168) if name == "stock" else (21,98)))
