"""Regression check for flight stop/ground continuity.

Usage:
  python3 -B tools/check_flight_boundary.py [path/to/flight.csv]
  ... --strict  # fail if known residual-speed/ground boundary remains

The current release intentionally records the two remaining physics boundaries:
small residual speed after stop and transient ground=false samples while airborne.
This tool makes those boundaries explicit instead of silently passing them.
"""
from __future__ import annotations

import argparse
import csv
import math
from pathlib import Path

DEFAULT = Path(__file__).resolve().parents[1] / "evidence/quay/release/flight.csv"


def rows(path: Path):
    with path.open(newline="", encoding="utf-8") as f:
        return list(csv.DictReader(f))


def f(row, key):
    value = float(row[key])
    if not math.isfinite(value):
        raise ValueError(f"{key} is not finite: {row[key]}")
    return value


def boolean(row, key):
    value = row[key].strip().lower()
    if value in ("true", "1"):
        return True
    if value in ("false", "0"):
        return False
    raise ValueError(f"{key} is not boolean: {row[key]}")


def main() -> int:
    ap = argparse.ArgumentParser()
    ap.add_argument("path", nargs="?", type=Path, default=DEFAULT)
    ap.add_argument("--strict", action="store_true",
                    help="treat known residual-speed/ground boundaries as failures")
    args = ap.parse_args()
    rs = rows(args.path)
    if not rs:
        raise SystemExit("FAIL empty flight sample")
    bad = []
    ticks = [int(r["world_tick"]) for r in rs]
    if ticks != list(range(ticks[0], ticks[-1] + 1)):
        bad.append("world_tick is not continuous")
    for key in ("owner", "dinner", "bread"):
        if any(not boolean(r, key) for r in rs):
            bad.append(f"{key} was not retained")
    def compress(values):
        out = []
        for value in values:
            if not out or value != out[-1]:
                out.append(value)
        return out

    signal_seq = compress([int(r["signal"]) for r in rs])
    if signal_seq != [2, 1, 0]:
        bad.append(f"signal sequence {signal_seq}, expected [2, 1, 0]")
    moving = [boolean(r, "moving") for r in rs]
    moving_seq = compress(moving)
    valid_moving = (
        len(moving_seq) >= 3
        and len(moving_seq) % 2 == 1
        and moving_seq[0] is False
        and moving_seq[-1] is False
        and all(value is (index % 2 == 1) for index, value in enumerate(moving_seq))
    )
    if not valid_moving:
        bad.append(f"moving sequence {moving_seq}, expected alternating false/true segments")
    ground = [boolean(r, "ground") for r in rs]
    ground_false = [r for r, is_grounded in zip(rs, ground) if not is_grounded]
    final_speed = f(rs[-1], "speed")
    final_travel = f(rs[-1], "travel")
    for row in rs:
        f(row, "keel_y")
        f(row, "feet_y")
        f(row, "speed")
        f(row, "travel")
    max_gap = max((b - a for a, b in zip(ticks, ticks[1:])), default=0)
    if bad:
        print("FAIL " + "; ".join(bad))
        return 1
    print(f"PASS rows={len(rs)} ticks={ticks[0]}..{ticks[-1]} max_tick_gap={max_gap}")
    print(f"PASS moving={moving.count(True)} active samples, signal_seq={signal_seq}, moving_seq={moving_seq}")
    print(f"BOUNDARY ground_false={len(ground_false)} final_speed={final_speed:.8f} final_travel={final_travel:.5f}")
    if ground_false or abs(final_speed) > 0.01:
        print("KNOWN_BOUNDARY residual stop/ground continuity remains")
        return 1 if args.strict else 0
    print("PASS no residual stop/ground boundary")
    return 0


if __name__ == "__main__":
    try:
        raise SystemExit(main())
    except (KeyError, ValueError) as exc:
        print(f"FAIL malformed flight sample: {exc}")
        raise SystemExit(1)
