"""Check the release playthrough. Optional arguments --decode and --film PATH.mp4."""
import argparse
import csv
import json
import math
from pathlib import Path
import subprocess

import check_quay as quay
from check_workshop import require, samples

ROOT = Path(__file__).resolve().parents[1] / "evidence/quay/release"
quay.ROOT = quay.workshop.ROOT = ROOT


def windows(r):
    require(r["linked"] == "true" and 0 <= float(r["distributor"]) <= 3, "lost routing", r)
    for side in ("east", "west"):
        door, tray = (float(r[side + "_" + k]) for k in ("gate", "tray"))
        require(0 <= door <= 1 and 0 <= tray <= 2 and door * tray == 0, "window collision", r)


def totals(r, *keys):
    result = tuple(int(r[k]) for k in keys)
    require(min(result) >= 0, "negative inventory", r)
    return result


def mill():
    rows = samples("mill.csv", 1)
    require(quay.changes(rows, "phase") == [str(i) for i in range(19)], "unfinished mill tour")
    require(quay.changes(rows, "reserve") == ["12", "0", "11"]
            and quay.changes(rows, "cursor") == ["0", "12", "11", "0"]
            and quay.changes(rows, "hand") == ["0", "1", "0"], "did not split one log")
    require(float(rows[0]["x"]) == -19.5 and float(rows[0]["span"]) == 0, "spawn")
    arrivals = []
    delivered = (0, 0)
    for r in rows:
        quay.crossing(r)
        windows(r)
        x, y, z = (float(r[k]) for k in ("x", "y", "z"))
        require(71 <= y <= 74, "left the walkways", r)
        logs = sum(totals(r, "reserve", "cursor", "hand", "feed"))
        upper, west, east = totals(r, "upper_planks", "west_planks", "east_planks")
        sticks, plates, left, right, a, b = totals(r, "sticks", "plates", "in_west", "in_east",
                                                  "held_sticks", "held_plates")
        require(8*logs + 2*(upper + west + east) + sticks + 4*plates == 96,
                "lost material through a menu, tray or recipe", r)
        require(left + a <= sticks <= 4 and right + b <= plates <= 1 and sticks % 2 == 0, "output", r)
        require(a in (0, 4) and b in (0, 1) and left+a >= delivered[0] and right+b >= delivered[1],
                "barrel to hand transfer", r)
        delivered = left+a, right+b
        if int(r["feed"]):
            require(y == 74 and -39 < x < -38 and -18 < z < -17, "intake out of reach", r)
        load = west + sticks//2, east + 2*plates
        if not arrivals or load != arrivals[-1]:
            arrivals.append(load)
    require(arrivals == [(0, 0), (1, 0), (1, 1), (2, 1), (2, 2)], "unbalanced or extra delivery")
    require(quay.changes(rows, "in_west") == ["0", "1", "2", "3", "4", "0"]
            and quay.changes(rows, "in_east") == ["0", "1", "0"], "missed a barrel")
    require((a, b, left, right, logs) == (4, 1, 0, 0, 11) and 71 <= y <= 72 and -44 < x < -43, "collection")
    print("mill deliveries", arrivals, "held", a, b)


def flight(prefix):
    quay.visit(prefix + "walk.csv")
    walk = samples(prefix + "walk.csv", 1)
    rows = samples(prefix + "flight.csv", 1)
    require(all(r["ground"] == "true" and float(r["y"]) < 71.01 for r in walk),
            "lamp or lost ground on the way to the helm")
    require(int(walk[-1]["world_tick"]) + 1 == int(rows[0]["world_tick"]), "gap after boarding")
    require(quay.changes(rows, "signal") == ["2", "1", "0"], "berth")
    require(quay.changes(rows, "moving") == ["false", "true", "false"]
            + ([] if prefix else ["true", "false"]), "expected climb, then stop")
    height = float(rows[0]["keel_y"])
    previous = 3
    offsets = []
    for r in rows:
        step = float(r["gangway"])
        require(0 <= step <= previous and (r["signal"] != "2" or step == 3), "unsafe gangway", r)
        previous = step
        require(r["dinner"] == r["owner"] == "true" and r["bread"] == "1", "lost passenger or delivery", r)
        offsets.append(float(r["feet_y"]) - float(r["keel_y"]) - .5)
    gain = float(r["keel_y"]) - height
    require(previous == 0 and 2.8 < gain < 3.2 and abs(offsets[-1]) < .05, "hover height", r)
    require(len({q["keel_y"] for q in rows[-12:]}) == 1, "unstable landing", r)
    if not prefix:
        active = [i for i, q in enumerate(rows) if q["moving"] == "true"
                  and i and rows[i-1]["moving"] == "false"]
        i = active[-1]
        require(float(rows[i-1]["speed"]) > 0 and float(rows[i]["speed"]) == 0
                and rows[i-1]["travel"] == rows[i]["travel"], "wake did not clear speed", rows[i])
        require(max(float(q["speed"]) for q in rows[i:]) > 1, "never moved after climbing")
        require(float(r["travel"]) > 1 and len({q["travel"] for q in rows[-12:]}) == 1,
                "no cruise or no final stop", r)
    print("rise", round(gain, 5), "ground=false", sum(t["ground"] == "false" for t in rows),
          "max vertical offset", round(max(map(abs, offsets)), 5), "last VS speed", r["speed"])


def redeploy():
    rows = samples("change.csv", 1)
    require(quay.changes(rows, "phase") == [str(i) for i in range(24)], "short retooling")
    require(quay.changes(rows, "taught") == ["true", "false", "true"], "unchanged recipe")
    require(quay.changes(rows, "step") == ["0", "1"], "step was not built")
    require(quay.changes(rows, "held_buttons") == ["0", "3"], "button collection")
    require(quay.changes(rows, "buttons") == ["0", "1", "2", "3"], "unexpected button production")
    require(quay.changes(rows, "in_west") == ["0", "1", "2", "3", "4"]
            and quay.changes(rows, "in_east") == ["0", "1", "2", "3", "0"], "missing shipment")
    require(quay.changes(rows, "pieces") == ["20", "19"]
            and quay.changes(rows, "hand") == ["0", "1", "0"]
            and quay.changes(rows, "feed") == ["0", "1", "0"], "wrong second intake")
    collected = 0
    arrivals = []
    for r in rows:
        windows(r)
        logs = sum(totals(r, "reserve", "cursor", "hand", "feed"))
        boards = sum(totals(r, "upper_planks", "west_planks", "east_planks", "pieces"))
        sticks, plates, buttons = totals(r, "sticks", "plates", "buttons")
        require((int(r["held_sticks"]), int(r["held_plates"]), int(r["timber"])) == (4, 1, 64)
                and plates == 1, "lost old order or step material", r)
        require(8*logs + 2*(boards + buttons) + sticks + 4*plates == 136, "retooling inventory", r)
        require(collected <= sum(totals(r, "in_east", "held_buttons")) <= buttons
                and int(r["in_west"]) + 4 <= sticks, "products counted twice", r)
        collected = int(r["in_east"]) + int(r["held_buttons"])
        require(sticks in (4, 8) and 71 <= float(r["y"]) <= 74, "old order or walkway", r)
        if int(r["step"]) == 0:
            require(r["taught"] == "true" and buttons == 0, "changed early", r)
        if int(r["pieces"]) == 19:
            # Discount the loose oak plank supplied by hand and the four sticks from the first log.
            load = int(r["west_planks"]) + (sticks - 4)//2, int(r["east_planks"]) + buttons - 1
            if not arrivals or arrivals[-1] != load:
                arrivals.append(load)
        if r["taught"] == "false":
            require(int(r["step"]) == 1 and float(r["y"]) == 72, "inaccessible press", r)
        if int(r["feed"]):
            require(buttons == 1 and r["taught"] == "true", "no test button", r)
    require(arrivals == [(0, 0), (1, 0), (1, 1), (2, 1), (2, 2)], "lost alternating delivery")
    require(totals(r, "reserve", "pieces", "in_west", "in_east", "held_buttons") == (10, 19, 4, 0, 3),
            "final collection", r)


def interrupted():
    # Keep the earlier failed observation in the corpus. Its owner flag combined
    # two predicates, so it does not show whether support or ownership was lost.
    rows = samples("interrupted.csv", 1)
    require(quay.changes(rows, "owner") == ["true", "false"]
            and rows[-2]["owner"] == "true" and int(rows[-1]["world_tick"]) == 3523,
            "missing or changed final failed sample")
    require(all(r["dinner"] == "true" and totals(r, "bread", "wheat", "books") == (1, 12, 1)
                for r in rows), "lost supplies during interruption")
    print("earlier run interrupted at", rows[-1]["world_tick"])


def return_trip():
    rows = samples("return.csv", 1)
    pos = samples("position.csv", 1)
    require(len(rows) == len(pos), "missing position log")
    for a, b in zip(rows, pos):
        require(a["world_tick"] == b["world_tick"] and a["ground"] == b["ground"]
                and a["feet_y"] == b["feet_y"], "detached player sample", b)
        require(b["removed"] == "false" and float(b["health"]) == 20
                and all(b[k] == "true" for k in ("aboard", "same_core", "aboard_is_current",
                         "owner_at_start_core", "contains", "owner_at_current")), "on-deck recognition", b)
    old = samples("flight.csv", 1)[-1]
    require(int(rows[0]["world_tick"]) > int(old["world_tick"]), "same session")
    require(abs(float(rows[0]["keel_y"]) - float(old["keel_y"])) < .02, "altitude changed on reload")
    require(quay.changes(rows, "moving") == ["false", "true", "false"]
            and quay.changes(rows, "phase") == ["11", "12", "13", "14"], "expected manual restart")
    rest = next(i for i, q in enumerate(rows) if q["moving"] == "true")
    x, z = float(rows[0]["keel_x"]), float(rows[0]["keel_z"])
    for i, r in enumerate(rows):
        require(r["dinner"] == r["owner"] == "true" and totals(r, "bread", "wheat", "books") == (1, 12, 1),
                "ship or supplies lost on return", r)
        require(float(r["gangway"]) == 0 and r["signal"] == "0", "false berth", r)
        distance = math.hypot(float(r["keel_x"]) - x, float(r["keel_z"]) - z)
        require(abs(distance - float(r["travel"])) < 1e-6, "travel", r)
        if i < rest:
            require(distance < 1e-5, "drift before departure", r)
    require(rest >= 50 and rows[rest]["phase"] == "12" and float(rows[rest]["speed"]) == 0
            and distance > 1, "did not resume from rest")
    require(len({(q["keel_x"], q["keel_y"], q["keel_z"]) for q in rows[-30:]}) == 1, "brake drift")
    print("return from save", rest, "stationary ticks before wake, second trip", round(distance, 5))


def timeline(movie):
    with (ROOT / "reel.csv").open(newline="", encoding="utf-8") as stream:
        rows = list(csv.DictReader(stream))
    require(quay.changes(rows, "scene") == ["bridge", "mill", "change", "flight"], "missing chapter")
    timestamps = []
    for i, r in enumerate(rows):
        if not i or rows[i-1]["scene"] != r["scene"]:
            first, tick = i, 0
        t = int(r["pts_us"])
        require(int(r["frame"]) == i and int(r["source_frame"]) == i-first
                and int(r["client_tick"]) >= tick, "skipped or out-of-order frame", r)
        require((t == 0 if not i else t > timestamps[-1]), "invalid timeline", r)
        tick = int(r["client_tick"])
        timestamps.append(t)
    if movie:
        data = subprocess.check_output(["ffprobe", "-v", "error", "-select_streams", "v:0",
            "-show_entries", "frame=pts_time", "-of", "json", str(movie)])
        decoded = [round(float(r["pts_time"]) * 1e6) for r in json.loads(data)["frames"]]
        require(timestamps == decoded, "private film timestamp mismatch")
    print("reel", len(rows), "frames", "last frame at", timestamps[-1] / 1e6, "s")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--decode", action="store_true", help="also decode the repository clips")
    parser.add_argument("--film", type=Path, help="verify all frame times in the private MP4")
    args = parser.parse_args()
    quay.workshop.support()
    mill()
    redeploy()
    flight("first-")
    flight("")
    interrupted()
    return_trip()
    for name in ("mooring", "steps", "interrupted-play", "wake"):
        quay.clip(name)
    timeline(args.film)
