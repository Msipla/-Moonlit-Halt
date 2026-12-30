"""Offline checks for the shop trials only. Python 3.9+."""
import csv
from itertools import groupby
from pathlib import Path

ROOT = Path(__file__).resolve().parent


def verify(value, error):
    if not value:
        raise ValueError(error)


def read(name):
    with (ROOT / (name + ".csv")).open(encoding="utf-8", newline="") as stream:
        rows = list(csv.DictReader(stream))
    verify(rows and all(None not in r and None not in r.values() for r in rows), name)
    return rows


def stock():
    rows = read("stock")
    verify([k for k, _ in groupby(rows, lambda r: r["pass"])] == ["first", "reload"], "passes")
    verify(all(x["pass"] != y["pass"] or int(y["tick"]) - int(x["tick"]) == 3
               for x, y in zip(rows, rows[1:])), "missing server step")
    for r in rows:
        n, left, arrived, feeding = (int(r[k]) for k in ("stock", "can_send", "barrel", "hopper"))
        phase = int(r["stage"])
        verify(0 <= left <= n and n-left == int(r["pinned"] == "true"), ("available", r))
        verify(n + arrived + feeding == (4 if phase >= 9 else 2), ("total", r))
        if phase in (2, 4):
            verify(n == 2 and arrived == 0 and (r["waiting"] == "true" if phase == 2 else r["target"] == "-1"),
                   ("blocked and recalled", r))
        if phase in (6, 7, 8) or phase == 0 and r["pass"] == "reload":
            verify(n == 1 and left == 0 and arrived == 1 and r["target"] == "-1", ("reserved", r))
        if phase == 12:
            verify(n == left == arrived == 2 and not feeding, ("released", r))
    verify({int(r["stage"]) for r in rows} == set(range(13)), "missing stage")
    verify(any(r["stage"] == "9" and r["hopper"] == "1" for r in rows), "refill")
    print("reserve and refill", len(rows), "samples")


def positions(r, item):
    return "".join(r[item + "_" + k] for k in ("wheel", "rail", "plate", "pack"))


def revisit():
    server = read("revisit-server")
    verify(all((r["total_salmon"], r["total_book"]) == ("2", "1") for r in server), "server count")
    video = read("revisit-frames")
    verify(all(n == int(r["frame"]) for n, r in enumerate(video)), "frame sequence")
    for item, route in (("salmon", ["1010", "1001"]), ("book", ["0100", "0010", "0001"])):
        track = [positions(r, item) for r in video]
        verify([k for k, _ in groupby(track)] == route, item)
        for i in range(1, len(video)):
            dt = int(video[i]["ns"]) - int(video[i-1]["ns"])
            verify(dt > 0, "frame clock")
            if track[i-1] != track[i]:
                print(item, i-1, i, round(dt / 1e6, 2), "ms")


def pulse():
    rows = read("pulse")
    verify(all(n == int(r["seq"]) for n, r in enumerate(rows)), "missing probe")
    for kind in ("frame", "tick"):
        data = [r for r in rows if r["origin"] == kind]
        verify(data and all(int(b["ns"]) > int(a["ns"]) for a, b in zip(data, data[1:])), kind)
        for item, total in (("fish", 2), ("book", 1)):
            track = [positions(r, item) for r in data]
            overlap = [r["seq"] for r, code in zip(data, track) if sum(map(int, code)) > total]
            gaps = [r["seq"] for r, code in zip(data, track) if sum(map(int, code)) < total]
            print(kind, len(data), item, "overlap", overlap, "gap", gaps)
            verify(not overlap and track[-1] == ("1001" if item == "fish" else "0001"), "unexpected duplicate or end")
            if item == "fish":
                verify(not gaps, "fish gap")
                continue
            expected = ["0100", "0010", "0001"] + ["0010", "0001"] * 6
            verify([key for key, _ in groupby(track) if key != "0000"] == expected, "six returns")
            verify(gaps == (["769", "858"] if kind == "frame" else ["767", "768", "857"]), "known gaps")
            if kind == "frame":
                for a, b in zip(data, data[1:]):
                    if a["seq"] in gaps:
                        print("handover", a["seq"], round((int(b["ns"]) - int(a["ns"])) / 1e6, 2), "ms")


def counter():
    frames = read("counter-view")
    verify(len(frames) == 280 and all(int(r["frame"]) == i for i, r in enumerate(frames)), "counter capture")
    verify(all(int(r["ns"]) > int(q["ns"]) for q, r in zip(frames, frames[1:])), "counter clock")
    for i, stage, front in [(85, 0, 0), (95, 0, 0), (195, 3, 3), (222, 4, 3)]:
        r = frames[i]
        verify(int(r["stage"]) == stage and float(r["index"]) == front, "south dish")
        verify(r["book_wheel"] == "1", "book on wheel")
    verify(frames[195]["fish_plate"] == frames[195]["fish_wheel"] == "1", "fish refilled")
    print("counter", len(frames), "frames, south 0 to 3")


if __name__ == "__main__":
    stock()
    revisit()
    pulse()
    counter()
