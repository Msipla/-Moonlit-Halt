"""Check ship/rider longitudinal drift in paired server/client samples.

Usage:
  python3 tools/check_longitudinal_sync.py deck.csv client.csv

The two captures need not share a clock. The checker reports each side
relative to its own first sample and never fuses unlike timestamps.
"""
from __future__ import annotations

import argparse
import csv
import math
from pathlib import Path


def load(path: Path):
    with path.open(newline="", encoding="utf-8") as f:
        rows = list(csv.DictReader(f))
    if len(rows) < 2:
        raise SystemExit(f"FAIL {path}: fewer than two samples")
    return rows


def finite(rows, key, path):
    vals = []
    for row in rows:
        try:
            value = float(row[key])
        except (KeyError, ValueError) as exc:
            raise SystemExit(f"FAIL {path}: invalid {key}") from exc
        if not math.isfinite(value):
            raise SystemExit(f"FAIL {path}: non-finite {key}")
        vals.append(value)
    return vals


def main() -> int:
    ap = argparse.ArgumentParser()
    ap.add_argument("deck", type=Path)
    ap.add_argument("client", type=Path)
    ap.add_argument("--server-threshold", type=float, default=0.1)
    ap.add_argument("--client-threshold", type=float, default=0.1)
    ap.add_argument("--frame-fail-ms", type=float, default=250.0)
    args = ap.parse_args()

    deck = load(args.deck)
    client = load(args.client)
    server_z = finite(deck, "dz", args.deck)
    client_z = finite(client, "dz", args.client)
    server_drift = max(abs(value - server_z[0]) for value in server_z)
    client_drift = max(abs(value - client_z[0]) for value in client_z)

    elapsed_ns = finite(client, "elapsed_ns", args.client)
    if any(b < a for a, b in zip(elapsed_ns, elapsed_ns[1:])):
        raise SystemExit(f"FAIL {args.client}: frame time moves backwards")
    gaps = [(b - a) / 1e6 for a, b in zip(elapsed_ns, elapsed_ns[1:])]
    max_gap = max(gaps, default=0.0)
    print(f"server_rows={len(deck)} server_z_drift={server_drift:.6f}")
    print(f"client_rows={len(client)} client_z_drift={client_drift:.6f} max_frame_gap_ms={max_gap:.3f}")

    failed = []
    if server_drift > args.server_threshold:
        failed.append(f"server drift>{args.server_threshold}")
    if client_drift > args.client_threshold:
        failed.append(f"client drift>{args.client_threshold}")
    if max_gap > args.frame_fail_ms:
        failed.append(f"frame gap>{args.frame_fail_ms}ms")
    if failed:
        print("KNOWN_BOUNDARY " + ", ".join(failed))
        return 1
    print("PASS longitudinal sync and frame gap thresholds")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
