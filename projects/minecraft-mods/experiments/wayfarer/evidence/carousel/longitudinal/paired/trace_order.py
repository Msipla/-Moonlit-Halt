"""Reproduce a correspondence in the original, stationary, straight-line flight only."""
from bisect import bisect_right
from collections import Counter, defaultdict
from math import isfinite
from pathlib import Path
import sys

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "capture"))
from analyze import ROOT, load, need

CALLBACKS = ("ship_in", "ship_out", "walk_in", "walk_out")


def packets(server):
    events = [(i, r) for i, r in enumerate(server) if r["event"] in CALLBACKS]
    need(len(events) == 201 * len(CALLBACKS), "incomplete original capture")
    groups = []
    for i in range(0, len(events), 4):
        window = events[i:i+4]
        need(tuple(r["event"] for _, r in window) == CALLBACKS, "callback order")
        need([r["event"] for r in server[window[0][0]+1:window[1][0]]] == ["set_in", "set_out"],
             "ship position write")
        need(window[1][0]+1 == window[2][0], "intervening event")
        group = [r for _, r in window]
        a, b, c, d = group
        need(len({r["world"] for r in group}) == 1, "tick split")
        need(len({r["keel_z"] for r in group}) == 1, "keel changed")
        need(a["packet_ship_local_z"] == b["contact_z"], "wrong contact")
        need(abs(b["contact_z"]-b["local_z"]) < 1e-8, "first position")
        need(c["packet_walk_world_z"] == d["packet_walk_world_z"] or
             all(not isfinite(r["packet_walk_world_z"]) for r in (c, d)), "walk payload")
        groups.append(group)
    return groups


def correlate(groups, client):
    # An equality in this particular recording, never a network identifier.
    steps = defaultdict(list)
    for r in client:
        if r["event"] == "step":
            need(isfinite(r["feet_z"]), "invalid client coordinate")
            steps[r["feet_z"]].append(r)
    joined = []
    for _, _, _, walk in groups:
        z = walk["packet_walk_world_z"]
        if not isfinite(z):
            continue
        hits = steps.get(z, ())
        need(len(hits) == 1, "missing or ambiguous client position")
        sample = hits[0]
        need(not joined or sample["step"] > joined[-1][0]["step"], "client step reused or reversed")
        need(walk["z"] == z, "reported position did not survive")
        joined.append((sample, walk))
    need(len(joined) == 174, "unexpected number of finite packets")
    return joined


def timing(edges, client, ref):
    # Both tables use the same static System.nanoTime origin within one JVM.
    times = [r["elapsed_ns"] for r in client if r["event"] == "render"]
    need(len(times) == 102 and all(a < b for a, b in zip(times, times[1:])), "render clock")
    bins = defaultdict(list)
    for r in edges:
        i = bisect_right(times, r["elapsed_ns"])
        if 0 < i < len(times):
            dt = (times[i]-times[i-1])/1e6
            bucket = "<100" if dt < 100 else "100..250" if dt <= 250 else ">250"
        else:
            bucket = "outside"
        bins[bucket].append(r)
    for label in ("outside", "<100", "100..250", ">250"):
        rows = bins[label]
        moving = [r for r in rows if r["moving"]]
        bad = sum(abs(r["local_z"]-ref) > .1 for r in moving)
        print(f"{label} ms: {len(rows)} ticks, {len(moving)} moving, {bad} moving over 0.1")


def report(server, client):
    groups = packets(server)
    joined = correlate(groups, client)
    edges = [r for r in server if r["event"] == "server_end"]
    need(len(edges) == 365 and all(r["world"] == 2784+i for i, r in enumerate(edges)), "ticks")
    ref = edges[0]["local_z"]
    counts = Counter(a["world"] for a, _, _, _ in groups)
    print("pairs by tick multiplicity", sorted(Counter(counts.values()).items()))
    print("distinct ticks", len(counts), "pairs crossing a client step",
          sum(a["step"] != d["step"] for a, _, _, d in groups))
    print("unique, increasing exact Z matches", len(joined), "without Z", len(groups)-len(joined))
    bad = [(s, w) for s, w in joined if abs(w["local_z"]-ref) > .1]
    need(bad, "original fault not found")
    print("over 0.1", len(bad), "same step", sum(s["step"] == w["step"] for s, w in bad),
          "same world", sum(s["world"] == w["world"] for s, w in bad))
    print("max |(server local - client local) - (client keel - server keel)| over 0.1",
          max(abs((w["local_z"]-s["local_z"])-(s["keel_z"]-w["keel_z"])) for s, w in bad))
    a, b = max(bad, key=lambda pair: abs(pair[1]["local_z"]-ref))
    for r in (a, b):
        print(r["event"], r["world"], r["step"], "keel", r["keel_z"], "local", r["local_z"])
    print("world Z", a["feet_z"], "observer time difference ms", (b["elapsed_ns"]-a["elapsed_ns"])/1e6)
    timing(edges, client, ref)
    return 1  # the original recording exhibits drift


def self_test(server, client):
    groups = packets(server)
    joined = correlate(groups, client)
    source = joined[0][0]
    first = next(i for i, r in enumerate(server) if r["event"] == "ship_in")
    swapped = list(server)
    second = next(i for i, r in enumerate(server) if r["event"] == "ship_out")
    swapped[first], swapped[second] = swapped[second], swapped[first]
    displaced = list(server)
    displaced[first], displaced[first+1] = displaced[first+1], displaced[first]
    for message, operation in [
        ("missing or ambiguous", lambda: correlate(groups, [r for r in client if r is not source])),
        ("missing or ambiguous", lambda: correlate(groups, client+[source])),
        ("reused or reversed", lambda: correlate(groups+groups, client)),
        ("incomplete", lambda: packets(server[:first]+server[first+1:])),
        ("callback order", lambda: packets(swapped)),
        ("ship position write", lambda: packets(displaced)),
    ]:
        try:
            operation()
        except ValueError as exc:
            need(message in str(exc), str(exc))
        else:
            raise AssertionError("missed "+message)
    print("original joined, six malformed inputs rejected")
    return 0


if __name__ == "__main__":
    if sys.argv[1:] not in ([], ["--self-test"]):
        raise SystemExit("usage: python3 -B trace_order.py [--self-test]")
    run = self_test if sys.argv[1:] else report
    raise SystemExit(run(load(ROOT, "server"), load(ROOT, "client")))
