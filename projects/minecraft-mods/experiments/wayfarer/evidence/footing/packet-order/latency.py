"""Align frame and server start clocks, then inspect JFR samples inside the gaps."""
from collections import Counter
import sys

from check import ROOT, rows, require
from quayside import data, events


def intervals(samples):
    require(all(t[1] < u[1] for t, u in zip(samples, samples[1:])), "clock moved backwards")
    return [(n, a, b) for (n, a), (_, b) in zip(samples, samples[1:])]


def report(name):
    folder = ROOT / "whitecap" / name
    journal = folder / "journal.txt.gz"
    timers, frames = [], []
    if journal.exists():
        entries = events(journal)
        starts = [(int(i), int(n)) for i, n in data(entries, "start")]
        frames = [(int(i), int(n)) for i, n in data(entries, "frame")]
        timers = [tuple(map(int, r[0].split(',')[1:])) for r in entries if r[0].startswith('timer,')]
    else:
        timers = [(int(r["wall"]), int(r["ns"]), int(r["world"])) for r in rows(folder, "timer")]
        starts = [(w, n) for _, n, w in timers]
    require(starts and all(a[0] + 1 == b[0] for a, b in zip(starts, starts[1:])), "tick gap")
    trace = []
    if timers:
        require(starts == [(w, n) for _, n, w in timers], "mismatched timers")
        t0, n0, _ = timers[0]
        jitter = max(abs(wall - t0 - (n - n0) / 1e6) for wall, n, _ in timers)
        print("maximum clock difference", round(jitter, 3), "ms")
        require(jitter <= 3, "clock discontinuity")
        trace = rows(folder, "events")
    server, client = intervals(starts), intervals(frames)
    if name == "footfall":
        queries = rows(folder, "index")
        observed = int(queries[0]["ns"])
        forced = min(int(q["ns"]) for q in queries if q["omit"] == "true")
        spikes = [(i, b) for i, a, b in server if b - a > 250000000]
        require([i for i, _ in spikes] == [5661, 5663, 5664] and
                max(b for _, b in spikes) < observed < forced, "overlap with deck query")
        print("first index and forced omission after start", (observed-n0)/1e6, (forced-n0)/1e6, "ms")
    for side, own, other in (("server", server, client), ("client", client, server)):
        if not own:
            continue
        slow = [(i, a, b) for i, a, b in own if b - a > 250000000]
        print(name, side, len(own), "intervals,", len(slow), "above 250 ms")
        for i, a, b in slow:
            ov = [(j, round((y-x)/1e6, 3)) for j, x, y in other if x < b and a < y]
            print(i, round((b-a)/1e6, 3), "ms, longest concurrent interval",
                  max(ov, key=lambda pair: pair[1], default=None))
            # Times in the JFR extract are milliseconds from the first observed server tick.
            if not trace:
                continue
            excerpt = [r for r in trace if a <= n0 + int(r["ms"])*1000000 < b]
            samples = [r["frames"].split() for r in excerpt if r["thread"] == side and
                       r["event"].endswith("Sample") and r["frames"]]
            print("  samples", len(samples), "mod", sum(any(f.startswith("dev.mispla.wayfarer.")
                  for f in stack) for stack in samples), "VS", sum(any(f.startswith("org.valkyrienskies.")
                  for f in stack) for stack in samples))
            print("  leaf", Counter(s[0] for s in samples).most_common(3))
            for r in excerpt:
                if r["thread"] in (side, "gc") and int(r["ns"]) >= 15000000:
                    print(" ", r["event"], round(int(r["ns"])/1e6, 3), r["frames"].split()[:1])


if __name__ == "__main__":
    for name in sys.argv[1:]:
        report(name)
