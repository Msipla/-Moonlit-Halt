"""Offline straight-leg diagnostics for the recorded Lamplight flights.

Use the original server clock for feet vs keel. Render samples use a different
clock and never stand in for missing server positions or individual packets.
"""
import argparse
import csv
import math
from pathlib import Path

HERE = Path(__file__).resolve().parent
LIMIT = 0.1


def rows(path):
    with path.open(encoding="utf-8", newline="") as fh:
        data = list(csv.DictReader(fh))
    if not data or any(None in r or None in r.values() for r in data):
        raise ValueError(f"Incomplete trace {path}")
    return data


def num(row, key):
    x = float(row[key])
    if not math.isfinite(x):
        raise ValueError(f"Nonfinite {key}")
    return x


def active(row, flag):
    if row[flag] not in ("true", "false"):
        raise ValueError(flag)
    return row[flag] == "true"


def paired(a, b, key):
    first = int(a[0][key])
    for j, (x, y) in enumerate(zip(a, b, strict=True)):
        if int(x[key]) != first+j or x[key] != y[key]:
            raise ValueError(f"Mismatched {key} at {first+j}")
        yield x, y


def report(name, trace):
    tick, keel, local, moving = zip(*trace)
    run = [i for i, m in enumerate(moving) if m]
    if not run or run[0] < 5 or moving[-1]:
        raise ValueError("Need a static reference, a flight and a stop")
    drift = [v-local[0] for v in local]
    peak = max(run, key=lambda i: abs(drift[i]))
    hits = sum(abs(drift[i]) > LIMIT for i in run)
    print(f"{name}: moving {len(run)}/{len(trace)}, |dz|>{LIMIT} {hits}, "
          f"peak {drift[peak]:+.6f} at {tick[peak]}, final {drift[-1]:+.6f}")
    # Straight travel along world -Z only. Test a constant pose delay,
    # never realign each row to its best match or overwrite the raw trace.
    residual = [max(abs(keel[i]-keel[i-lag]+drift[i]) for i in run) for lag in range(6)]
    print("  worst axial residual for 0..5 ticks:", " ".join(f"{v:.6f}" for v in residual))
    return hits


def workshop(path):
    trace, feet = [], []
    for q, p in paired(rows(path/"return.csv"), rows(path/"position.csv"), "world_tick"):
        if q["sample_tick"] != p["sample_tick"] or q["ground"] != p["ground"]:
            raise ValueError("Server samples disagree")
        trace.append((int(q["world_tick"]), num(q, "keel_z"), num(p, "local_z"), active(q, "moving")))
        feet.append(num(p, "feet_z"))
    hits = report(path.name, trace)
    # Independent world-space check. No conversion from the measured local_z.
    jumps = []
    for i, (t, k, z, moving) in enumerate(trace):
        if not moving:
            continue
        dk, df = k-trace[i-1][1], feet[i]-feet[i-1]
        if dk < 0 and df > LIMIT:
            jumps.append((df, t, dk))
    if jumps:
        df, t, dk = max(jumps)
        print(f"  {len(jumps)} reverse feet steps >{LIMIT}, largest at {t}: feet {df:+.6f}, keel {dk:+.6f}")
    return hits


def supper(path):
    trace, errors = [], []
    deck = rows(path/"deck.csv")
    for end, world in paired(deck, rows(path/"passage.csv"), "world"):
        errors.extend(abs(num(world, k)-num(end, k)) for k in ("x", "y", "z", "dx", "dy", "dz"))
        trace.append((int(end["world"]), num(end, "z"), num(end, "dz"), not active(end, "moored")))
    print(f"  {len(trace)} paired world/server ticks, largest difference across six coordinates {max(errors):.9f}")
    if max(errors) > 0.00000051:
        raise ValueError("World-end and server-end positions diverge beyond CSV precision")
    hits = report(path.name, trace)
    frames = rows(path/"client.csv")
    steps = [int(f["step"]) for f in frames]
    if any(j < i for i, j in zip(steps, steps[1:])):
        raise ValueError("Client step order")
    seen = set(steps)
    peak = max((r for r in trace if r[3]), key=lambda r: abs(r[2]-trace[0][2]))
    s = int(deck[peak[0]-trace[0][0]]["step"])
    if s not in seen and min(steps) < s < max(steps):
        print(f"  no render sample at server-reported client step {s}, neighbors "
              f"{max(v for v in seen if v < s)} and {min(v for v in seen if v > s)}")
    return hits


if __name__ == "__main__":
    args = argparse.ArgumentParser(description=__doc__)
    args.add_argument("--underway", type=Path, help="C's deck, passage and client CSV folder")
    use = args.parse_args()
    failures = workshop(HERE.parent/"wake") + workshop(HERE.parent/"crossing/sail")
    if use.underway:
        failures += supper(use.underway)
    if failures:
        print("KNOWN_BOUNDARY: longitudinal excursion on the server")
        raise SystemExit(1)
