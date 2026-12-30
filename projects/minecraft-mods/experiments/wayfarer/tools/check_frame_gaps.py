"""Report long presentation-frame gaps in a captured CSV.

The sampler may expose elapsed_ns, output_pts_ms, or timestamp_ms.
This is evidence-side only: it does not pretend to measure a live client's
render loop when the capture itself is incomplete.
"""
from __future__ import annotations

import argparse
import csv
import math
from pathlib import Path

DEFAULT = Path(__file__).resolve().parents[1] / "evidence/deck/flight-frames.csv"


def read_times(path: Path):
    with path.open(newline="", encoding="utf-8") as f:
        rows = list(csv.DictReader(f))
    if not rows:
        raise SystemExit("FAIL empty frame CSV")
    for key, scale in (("elapsed_ns", 1e-6), ("timestamp_ns", 1e-6),
                       ("pts_us", 1e-3), ("output_pts_ms", 1.0), ("timestamp_ms", 1.0),
                       ("time_ms", 1.0), ("elapsed_ms", 1.0)):
        if key in rows[0]:
            times = [float(r[key]) * scale for r in rows]
            if len(times) < 2:
                raise SystemExit("FAIL fewer than two frames")
            if any(not math.isfinite(t) for t in times):
                raise SystemExit(f"FAIL non-finite {key}")
            if any(b < a for a, b in zip(times, times[1:])):
                raise SystemExit(f"FAIL time moves backwards in {key}")
            return times, key
    raise SystemExit("FAIL no elapsed_ns/timestamp_ns/pts_us/output_pts_ms/timestamp_ms/time_ms/elapsed_ms column")


def main() -> int:
    ap = argparse.ArgumentParser()
    ap.add_argument("path", nargs="?", type=Path, default=DEFAULT)
    ap.add_argument("--warn-ms", type=float, default=100.0)
    ap.add_argument("--fail-ms", type=float, default=250.0)
    args = ap.parse_args()
    times, key = read_times(args.path)
    gaps = [b - a for a, b in zip(times, times[1:])]
    maximum = max(gaps, default=0.0)
    over_warn = sum(g > args.warn_ms for g in gaps)
    over_fail = sum(g > args.fail_ms for g in gaps)
    print(f"PASS rows={len(times)} source={key} max_gap_ms={maximum:.3f} "
          f"over_warn={over_warn} over_fail={over_fail}")
    if over_fail:
        print("KNOWN_BOUNDARY long presentation gaps remain")
    return 1 if over_fail else 0


if __name__ == "__main__":
    raise SystemExit(main())
