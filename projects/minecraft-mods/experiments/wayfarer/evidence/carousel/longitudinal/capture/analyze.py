"""Recheck the captured straight flight. A nonzero exit flags a measured boundary."""
import csv
import gzip
from hashlib import sha256
from io import StringIO
import math
from pathlib import Path
import sys

ROOT = Path(__file__).resolve().parent
HASH = {"server": "f4857cf67fd5b353ed1c89d9a882b95a260a0b0755c3e9a9945944afdb762d4d",
        "client": "4efd3b679871dfd49c51b7870de67852bc6201525fe60a37827612b949c2f234"}


def need(ok, text):
    if not ok:
        raise ValueError(text)


def load(folder, name):
    raw = gzip.decompress((folder/(name+".csv.gz")).read_bytes())
    if folder == ROOT:
        need(sha256(raw).hexdigest() == HASH[name], "altered "+name)
    values = list(csv.DictReader(StringIO(raw.decode("utf-8"))))
    need(values and all(None not in r and None not in r.values() for r in values), name)
    for r in values:
        for key, x in r.items():
            if key == "event":
                continue
            if x in ("true", "false"):
                r[key] = x == "true"
            elif key in ("world", "step", "phase", "elapsed_ns"):
                r[key] = int(x)
            else:
                r[key] = float(x)
    need(all(a["elapsed_ns"] <= b["elapsed_ns"] for a, b in zip(values, values[1:])), "clock")
    return values


def describe(rows, key, ref):
    need(rows and all(math.isfinite(r[key]) for r in rows), key)
    peak = max(rows, key=lambda r: abs(r[key]-ref))
    count = sum(abs(r[key]-ref) > .1 for r in rows)
    print(f'{rows[0]["event"]} {key}: {len(rows)} samples, peak {peak[key]-ref:+.8f} at '
          f'{peak["world"]}/{peak["step"]}, over 0.1 = {count}')
    return count


def report(folder):
    s = load(folder, "server")
    c = load(folder, "client")
    edges = [r for r in s if r["event"] == "server_end"]
    need(all(b["world"] == a["world"]+1 for a, b in zip(edges, edges[1:])), "server gap")
    need(all(r["same"] and r["health"] == 20 for r in edges), "ship or health")
    print("server ground=false", sum(not r["ground"] for r in edges))
    ref = edges[0]["local_z"]
    failures = describe(edges, "local_z", ref)
    describe(edges, "contact_z", edges[0]["contact_z"])
    keys = ["ship_in", "ship_out", "walk_in", "walk_out"]
    events = [r for r in s if r["event"] in keys]
    need([r["event"] for r in events] == keys*(len(events)//4), "packet sequence differs")
    pairs = list(zip(*(events[i::4] for i in range(4))))
    need(pairs, "no pairs")
    same = sum(len({r["keel_z"] for r in group}) == 1 for group in pairs)
    print("pairs", len(pairs), "constant keel Z", same)
    describe(events[1::4], "local_z", ref)
    for finite in [True, False]:
        group = [r for r in events[3::4] if math.isfinite(r["packet_walk_world_z"]) == finite]
        print(f"walk has world Z={finite}, n={len(group)}")
        if finite:
            print("  exact end Z matches", sum(r["z"] == r["packet_walk_world_z"] for r in group))
        if group:
            describe(group, "local_z", ref)
    maximum = max(pairs, key=lambda group: abs(group[3]["local_z"]-ref))
    for q in maximum:
        print(f'{q["event"]} {q["world"]}/{q["step"]} Z={q["z"]:.6f}, local={q["local_z"]:.6f}, '
              f'keel={q["keel_z"]:.6f}, handled={q["handled"]}, queued={q["queued_z"]:.6f}')
    steps = [r for r in c if r["event"] == "step"]
    render = [r for r in c if r["event"] == "render"]
    need(render and steps and all(r["first_person"] for r in render), "view")
    for rows, key in [(steps, "local_z"), (render, "render_feet_z"), (render, "camera_local_z")]:
        describe(rows, key, rows[0][key])
    gaps = [(b["elapsed_ns"]-a["elapsed_ns"])/1e6 for a, b in zip(render, render[1:])]
    slow = sum(g > 250 for g in gaps)
    print(f"render max gap {max(gaps):.3f} ms, over 250 = {slow}")
    if failures or slow:
        print("KNOWN_BOUNDARY", "server drift" if failures else "", "frame gaps" if slow else "")
        return 1
    return 0


if __name__ == "__main__":
    raise SystemExit(report(Path(sys.argv[1]) if len(sys.argv) > 1 else ROOT))
