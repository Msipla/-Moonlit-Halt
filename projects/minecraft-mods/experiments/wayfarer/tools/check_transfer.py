#!/usr/bin/env python3
"""Replay a horizon-2 transfer capture. Run: python3 tools/check_transfer.py [capture-dir]

Input: measurements.csv (LAND/AIR runs including a reversal, optional legacy
'before' control) and camera.csv (panel/view, up/down, stationary passenger).
For the one-block fixture only. The tolerances below flag regressions in this
sample protocol, not gameplay limits. Review video and frame times separately.
"""
import argparse
import csv
import math
from collections import Counter
from pathlib import Path


def samples(path, numeric):
    with path.open(encoding="utf-8-sig", newline="") as stream:
        reader = csv.DictReader(stream)
        for row in reader:
            for key in numeric:
                value = float(row[key])
                if not math.isfinite(value):
                    raise ValueError(f"{path.name}:{reader.line_num} non-finite {key}")
                row[key] = value
            yield row


def check_ship(directory):
    counts = Counter()
    active = []
    previous = None
    # For the one-block lift fixture. Keep slack for sparse samples and the
    # initial 1.50 -> 1.64 landing trim. Only count motion INSIDE the stroke.
    for row in samples(directory / "measurements.csv", ("keel_y", "rack_cam", "clutch_cam")):
        run, phase = row["run"], row["phase"]
        where = f"{run} tick {row['server_tick']}"
        if previous and previous["run"] == run and int(row["server_tick"]) < int(previous["server_tick"]):
            raise ValueError(f"{where}: out-of-order sample")
        if row["aboard"] != "true" or row["sealed"] != "true":
            raise ValueError(f"{where}: passenger or seal lost")
        if active and run != active[0]["run"]:
            raise ValueError(f"{active[0]['run']}: missing latch")
        if phase in ("turn", "back"):
            if row["form"] not in ("LAND", "AIR") or not run:
                raise ValueError(f"{where}: invalid transfer")
            if not active and (phase != "turn" or not previous or previous["run"] != run or
                               previous["form"] != row["form"] or previous["phase"] not in ("dock", "guide")):
                raise ValueError(f"{where}: missing start")
            if active and (row["form"] != active[0]["form"] or
                           active[-1]["phase"] == "back" and phase != "back"):
                raise ValueError(f"{where}: unexpected transition")
            previous = row
            active.append(row)
            continue
        previous = row
        if not active:
            continue
        start, last = active[0], active[-1]
        if phase != "dock" or len(active) < 2:
            raise ValueError(f"{where}: incomplete stroke")
        lift = start["form"] == "LAND"
        sign = 1 if lift else -1
        travel = sign * (last["keel_y"] - start["keel_y"])
        end = sign * (row["keel_y"] - start["keel_y"])
        if run == "before":
            # The old vehicle changed shape without any vertical travel.
            if not lift or row["form"] != "AIR" or abs(travel) > 0.01:
                raise ValueError(f"{where}: unexpected legacy control")
            counts["legacy"] += 1
        elif last["phase"] == "back":
            if row["form"] != start["form"] or abs(end) > 0.05:
                raise ValueError(f"{where}: did not return to starting form/height")
            counts["reversed"] += 1
        else:
            expected = "AIR" if lift else "LAND"
            if row["form"] != expected or min(travel, end) < 0.5:
                raise ValueError(f"{where}: {travel:.3f} blocks in stroke, ended {row['form']}")
            # Check the first recorded half-fold or half-unload, not just the endpoint.
            mid = next((r for r in active if (r["rack_cam"] >= 0.5 if lift
                                               else r["clutch_cam"] <= 0.5)), None)
            if mid is None or sign * (mid["keel_y"] - start["keel_y"]) < 0.4:
                raise ValueError(f"{where}: gear overtook the hull or sample missing")
            counts["up" if lift else "down"] += 1
        active.clear()
    if active or not all(counts[k] for k in ("up", "down", "reversed")):
        raise ValueError("incomplete capture: need takeoff, landing and reversal")
    return counts


def check_camera(directory):
    ranges = {}
    largest = 0
    for r in samples(directory / "camera.csv", ("render_keel_y", "eye_minus_keel_and_eye_height")):
        phase = r["phase"]
        if r["view"] != ("panel" if phase.startswith("panel-") else "flight"):
            raise ValueError(f"{phase}: inconsistent camera view")
        drift = abs(r["eye_minus_keel_and_eye_height"] - 1.5)
        if drift > 0.00001:
            raise ValueError(f"{phase} probe {r['probe_tick']}: camera drift {drift:.8f}")
        largest = max(largest, drift)
        y = r["render_keel_y"]
        ranges.setdefault(phase, [y, y])[1] = y
    for phase in ("panel-up", "panel-down", "view-up", "view-down"):
        if phase not in ranges:
            raise ValueError(f"missing {phase}")
        a, b = ranges[phase]
        if (b - a if phase.endswith("-up") else a - b) < 0.5:
            raise ValueError(f"{phase}: insufficient camera travel")
    return largest


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("directory", type=Path, nargs="?",
                        default=Path(__file__).resolve().parents[1] / "evidence/horizon-2")
    folder = parser.parse_args().directory
    try:
        result = check_ship(folder)
        drift = check_camera(folder)
    except (OSError, ValueError, TypeError, KeyError, csv.Error) as error:
        raise SystemExit(f"FAIL {error}") from error
    print(f"PASS {dict(result)} max camera drift {drift:.8f} blocks")
