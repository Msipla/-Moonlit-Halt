"""Check the signed book on the shore, gangplank and moving deck."""
import csv
import math
import sys
from pathlib import Path
from itertools import groupby

from check_tidehouse import decode, require


ROOT = Path(__file__).resolve().parents[1] / "evidence/harbor/boarding"


def table(name):
    with (ROOT / (name + ".csv")).open(encoding="utf8") as f:
        return list(csv.DictReader(f))


def transitions(sequence):
    return [v for v, _ in groupby(sequence)]


def log_checks():
    lines = (ROOT / "play.txt").read_text(encoding="utf8").splitlines()
    require(not [s for s in lines if s.startswith("FAIL")], "probe reported a failure")
    uses = [s for s in lines if s.startswith("click ")]
    require(len(uses) == 2 and all(line.endswith(" SUCCESS") for line in uses), uses)
    for label in ("loaded stopped ship", "first three cells clear, fourth hits real hull",
                  "moored and bridge open", "presented at window", "client hand received",
                  "signed pages intact", "walk 371", "walk 388", "walked aboard",
                  "departure and retract", "docked after travel", "shore disconnected",
                  "still holding original", "earlier supper aboard"):
        require("OK " + label in lines, label)


def delivery(rows):
    holders = ("wheel", "shuttle", "counter", "bag", "dropped")
    seq = []
    for i, row in enumerate(rows):
        require(int(row["index"]) == i+1 and int(row["world"]) == int(rows[0]["world"])+i, row)
        require(not i or float(row["ms"]) > float(rows[i-1]["ms"]), row)
        counts = [int(row[key]) for key in holders]
        require(set(counts) == {0, 1} and sum(counts) == 1 and counts[-1] == 0, row)
        seq.append(holders[counts.index(1)])
    require(transitions(seq) == list(holders[:-1]), "wrong direction or extra handoff")
    i = seq.index("bag")
    require(rows[i-1]["presented"] == "true" and rows[i]["presented"] == "false", rows[i])
    require(rows[seq.index("counter")]["from_rail"] == "true", "wrong arrival direction")
    return rows[i:]


def server(rows):
    path = delivery(rows)
    require(len(rows) == 871 and path[0]["world"] == "1827", "incomplete rerun")
    require(transitions(r["aboard"] for r in path) == ["false", "true"], "lost deck contact")
    require(transitions(r["docked"] for r in path) == ["true", "false", "true"], "motion")
    crossing = [r for r in path if -7.0 <= float(r["x"]) < -4.0 and r["aboard"] == "false"]
    require(crossing and all(float(r["reach"]) == 3 and r["signal"] == "2" for r in crossing),
            "unstable gangway")
    require(all(70.9 <= float(r["y"]) < 71.3 for r in path), "deck height")
    require(path[-1]["stowed"] == "true" and path[-1]["signal"] == "0", "gangway left open")
    require(transitions(r["signal"] for r in path) == ["2","1","0"], "quay lamp")
    require(all(r["ground"] == "true" for r in crossing), "foot support")
    require(sum(r["ground"] == "false" for r in path) == 21, "preserve transient departures")
    at = next(r for r in path if r["docked"] == "false")
    distance = math.hypot(*(float(path[-1][k])-float(at[k]) for k in ("x", "z")))
    require(at["aboard"] == "true" and distance > 2, "departure")
    print(f"{len(rows)} server ticks, accepted on {path[0]['world']}, {len(crossing)} ticks "
          f"over bridge, {distance:.2f} m player displacement after release")
    return float(path[0]["ms"])


def client(rows, accepted, *, first_try=False):
    owners = []
    for i, r in enumerate(rows):
        require(i == int(r["frame"]) and (not i or float(r["ms"]) > float(rows[i-1]["ms"])), r)
        live = []
        for k in ("shuttle", "counter", "hand"):
            require(r[k] in ("empty", "written_book"), r)
            if r[k] == "written_book":
                live.append(k)
        require(len(live) <= 1, f"overlap in frame {i}")
        owners.append(live[0] if live else "-")
    order = ["-", "shuttle", "counter", "hand"]
    if not first_try:
        order.insert(-1, "-")
    require(transitions(owners) == order, transitions(owners))
    require(rows[owners.index("counter")]["from_rail"] == "1", "client missed the arrival")
    first = owners.index("hand")
    empty = 1 + max(i for i, who in enumerate(owners) if who == "counter")
    # Keep the observed gap visible. Any new empty frame must fail this check.
    require((empty, first) == ((74, 74) if first_try else (152, 153)), (empty, first))
    start, end = float(rows[empty]["ms"]), float(rows[first]["ms"])
    require(accepted < end, "server tick vs client frames")
    require((accepted < start) == first_try, "reported server and first empty-frame ordering")
    print(f"{len(rows)} frames, first empty tray {empty}, first occupied hand {first}, "
          f"gap {end-start:.3f} ms, server tick sample to hotbar {end-accepted:+.3f} ms")


def misstep():
    log = (ROOT / "first.txt").read_text(encoding="utf8").splitlines()
    for message in ("FAIL first extension", "FAIL power follows berth", "FAIL walked aboard"):
        require(message in log, "lost failure record " + message)
    rows = table("server-first")
    require(len(rows) == 1000, "first sample length")
    held = delivery(rows)
    by_tick = {int(r["world"]): r for r in rows}
    require(float(by_tick[1453]["reach"]) < 3 and float(by_tick[1461]["reach"]) == 3,
            "first extension record")
    require(held[0]["stowed"] == "true" and held[0]["signal"] == "2", "unexpected first bridge")
    require(any(float(r["y"]) <= 68.01 for r in held), "missing fall")
    require(all(r["aboard"] == "false" for r in held), "unexpected boarding")
    print("First attempt retained: 1000 ticks, control used too early, crossing failed")
    frames = table("client-first")
    client(frames, float(held[0]["ms"]), first_try=True)
    if "--decode" in sys.argv:
        decode(ROOT, "misstep", [float(r["ms"]) for r in frames])


def recordings(client):
    frames = table("frames")
    require(len(frames) == len(client), "missing frames")
    clips = []
    for i, (r, f) in enumerate(zip(client, frames)):
        require(i == int(f["frame"]) and r["step"] == f["tick"]
                and float(r["ms"]) == float(f["time_ms"]), i)
    for clip, group in groupby(frames, key=lambda r: r["clip"]):
        clips.append(clip)
        rows = list(group)
        start = float(rows[0]["time_ms"])
        local = [float(r["elapsed_ms"]) for r in rows]
        require(all(abs(float(r["time_ms"])-start-ms) < .002 for r, ms in zip(rows, local)), clip)
        if "--decode" in sys.argv:
            decode(ROOT, clip, local)
    require(clips == ["book", "bridge", "departure"], clips)


if __name__ == "__main__":
    misstep()
    log_checks()
    frames = table("client")
    client(frames, server(table("server")))
    recordings(frames)
