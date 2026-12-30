"""Recheck the workshop, supply and bridge samples. Python 3, no save needed."""
import csv
from pathlib import Path
import sys

ROOT = Path(sys.argv[1]) if len(sys.argv) > 1 else Path(__file__).resolve().parents[1] / "evidence/shuttle"


def require(condition, message, row=None):
    if not condition:
        raise ValueError(f"{message} at {row}" if row else message)


def samples(filename, gap):
    with (ROOT / filename).open(encoding="utf-8", newline="") as stream:
        rows = list(csv.DictReader(stream))
    require(len(rows) > 1, filename)
    for a, b in zip(rows, rows[1:]):
        step = int(b["sample_tick"]) - int(a["sample_tick"])
        require(0 < step <= gap and int(b["world_tick"]) - int(a["world_tick"]) == step,
                "missing sample or non-monotone time", b)
    print(filename, len(rows), "samples")
    return rows


def window(row):
    door, tray = float(row["gate_blocks"]), float(row["tray_blocks"])
    require(0 <= door <= 1 and 0 <= tray <= 2 and door * tray == 0, "shared space", row)
    return door, tray


def bakery():
    made = 0
    rows = samples("press.csv", 4)
    for r in rows:
        window(r)
        a, b, c = (int(r["bread_" + k]) for k in ("in_bakery", "on_tray", "in_barrel"))
        require(a in (0, 1) and b in (0, 1) and c >= 0 and made <= a + b + c <= 2,
                "loaf lost or duplicated", r)
        made = a + b + c
        require(0 <= int(r["wheat_in_bakery"]) <= 3, "overfilled baking grid", r)
    require(any(r["bread_in_bakery"] == r["bread_on_tray"] == "1" for r in rows),
            "second batch never held for slide")
    last = rows[-1]
    require(tuple(int(last[key]) for key in ("wheat_in_bakery", "bread_in_barrel", "cake_in_side_barrel",
            "buckets_in_side_barrel", "sticks_in_side_barrel")) == (0, 2, 1, 3, 4), "products or buckets")


def restart():
    rows = samples("restart.csv", 3)
    intercept = parked = False
    for r in rows:
        door, tray = window(r)
        held, delivered = int(r["paper_on_tray"]), int(r["paper_in_barrel"])
        require((held, delivered) in ((1, 0), (0, 1)), "ticket conservation", r)
        if r["job"] == "PARK" and 0 < tray < 2:
            intercept = True
        if intercept and held and door == tray == 0 and r["job"] == "IDLE":
            parked = True
        if delivered:
            require(parked, "delivered before deliberate recovery", r)
    require(rows[0]["paper_on_tray"] == "1" and rows[-1]["paper_in_barrel"] == "1"
            and window(rows[-1]) == (1, 0), "restart endpoints")


def line():
    rows = samples("route.csv", 2)
    before = ["", "", ""]
    bypass = home = held = False
    for r in rows:
        tray = r["tray"]
        bins = [r["bin1"], r["bin2"], r["bin3"]]
        ledger = r["hopper"] + tray + "".join(bins)
        require("".join(sorted(ledger)) == "ABCDE" and len(tray) <= 1, "paper balance", r)
        require(all(b.startswith(a) for a, b in zip(before, bins)), "delivered item moved again", r)
        before = bins
        distance = float(r["blocks"])
        require(0 <= distance <= int(r["reach"]) <= 3, "tray out of bounds", r)
        if tray == "B" and distance > 2:
            bypass = True
        if bypass and tray == "B" and distance < .01:
            home = True
        if bins[1] == "B":
            require(home, "B must come home before second attempt", r)
        if r["waiting"] == "true":
            require(distance == 0 and tray, "empty wait or moving while all ports full", r)
            held |= tray == "D" and r["hopper"] == "E"
    require(held and before == ["ACE", "B", "D"], "missing retry, wrap or final assignment")


def crossing():
    walk = samples("walking.csv", 2)
    far, blocked = False, []
    for row in walk:
        span, gate = float(row["span_blocks"]), float(row["gate_blocks"])
        z = float(row["player_z"])
        require(0 <= span <= 3 and 0 <= gate <= 2 and (span == 3 or gate == 2),
                "door opened before the bridge was ready", row)
        require(row["ground"] == "true" and float(row["player_y"]) == 69, "loss of footing", row)
        if 6 <= z <= 9:
            require(span == 3, "bridge folded under player", row)
        if z > 10:
            require(gate == 0, "door closed on crossing", row)
            far = True
        if row["blocked"] == "true":
            require(far and row["job"] == "BACK" and span == 3 and gate == 2 and 5.7 <= z < 8.7,
                    "wrong direction, location or order while yielding", row)
            blocked.append(int(row["sample_tick"]))
    require(len(blocked) >= 7 and blocked[-1] - blocked[0] == 2 * (len(blocked) - 1),
            "no continuous wait for feet")
    for endpoint in (walk[0], walk[-1]):
        require(float(endpoint["span_blocks"]) == 0 and float(endpoint["gate_blocks"]) == 2
                and float(endpoint["player_z"]) < 5.7 and endpoint["job"] == "IDLE", "shore", endpoint)

    signal = samples("signal.csv", 2)
    holding = []
    restored = second = False
    for row in signal:
        span, gate = float(row["span_blocks"]), float(row["gate_blocks"])
        require(0 <= span <= 3 and 0 <= gate <= 2 and row["span_parked"] == row["gate_parked"],
                "paired parking", row)
        if row["span_parked"] == "true":
            if holding or row["job"] == "IDLE":
                require(span == gate == 0 and row["job"] == "IDLE", "power overrode park", row)
                if not holding or holding[-1] != row["powered"]:
                    holding.append(row["powered"])
        elif holding:
            restored |= span == 0 and gate == 2
            second |= restored and span == 3 and gate == 0
    require(holding == ["true", "false", "true"] and second and signal[-1]["powered"] == "false"
            and float(signal[-1]["span_blocks"]) == 0 and float(signal[-1]["gate_blocks"]) == 2,
            "missing held signal, power cycle, resumption or withdrawal")


def support():
    rows = samples("edges.csv", 1)
    fractions = [set(), set()]
    waiting = []
    outside = False
    for r in rows:
        for n, (seen, solid, limit) in enumerate((("span", "support", 3), ("gate", "barrier", 2))):
            length = float(r[seen])
            actual = float(r[solid])
            require(0 <= length <= limit and abs(length - actual) < .00001, "unsupported or ghost step", r)
            if 0 < length < limit and not length.is_integer():
                fractions[n].add(length)
        require(float(r["span"]) == 3 or float(r["gate"]) == 2, "gate opened too soon", r)
        require(float(r["height"]) == 69 and r["ground"] == "true", "lost footing", r)
        z = float(r["z"])
        if z > 9.8:
            outside = True
            require(float(r["gate"]) == 0, "crossed closed doorway", r)
        if 6 <= z <= 9:
            require(float(r["support"]) == 3, "occupied bridge withdrew", r)
        if r["blocked"] == "true":
            require(outside and r["job"] == "BACK" and float(r["support"]) == 3
                    and float(r["barrier"]) == 2, "occupied suspension", r)
            waiting.append(int(r["sample_tick"]))
    require(outside and len(waiting) >= 14 and waiting[-1] - waiting[0] + 1 == len(waiting)
            and all(len(v) > 10 for v in fractions), "incomplete crossing")
    require(float(rows[-1]["support"]) == 0 and float(rows[-1]["barrier"]) == 2
            and float(rows[-1]["z"]) < 5.4 and rows[-1]["job"] == "IDLE", "did not close after crossing")
    print("occupied wait", len(waiting), "ticks, distinct partial spans", *(len(v) for v in fractions))


def works():
    rows = samples("factory.csv", 1)
    require(int(rows[0]["sample_tick"]) == 85, "baseline missing")
    holding = isolated = restored = False
    for r in rows:
        tick = int(r["sample_tick"])
        wheat, oven, tray, barrels, waiting, busy, finished = (int(r[k]) for k in
            ("wheat", "in_press", "on_tray", "in_barrel", "blocked", "busy", "done"))
        require(wheat + 3 * (oven + tray + barrels) == (576 if tick >= 185 else 0), "material balance", r)
        require(0 <= waiting <= 8 and 0 <= busy <= 64 and 0 <= finished <= 64,
                "station counts", r)
        holding |= waiting == 8 and tray >= 8 and tick <= 343
        isolated |= waiting == 8 and barrels >= 56 and tick <= 343
        restored |= waiting == 0 and finished == 64 and barrels == 192 and tick > 343
    require(holding and isolated and restored and int(rows[-1]["done"]) == 64,
            "blockage not isolated or production incomplete")


def handoff():
    with (ROOT / "clock.csv").open(encoding="utf-8", newline="") as f:
        frames = list(csv.DictReader(f))
    last_pts = -1
    flights = []
    prev = None
    active = False
    corrected = False
    for r in frames:
        pts, clock = int(r["pts_us"]), float(r["world_clock"])
        require(pts > last_pts, "frame order", r)
        last_pts = pts
        extension = float(r["fork_extension"])
        if extension:
            require(r["wheat_press_bread"] == "0" and r["tray_bread"] == "1", "wrong owner", r)
            if not active:
                flights.append([])
            flights[-1].append(float(r["travel_remaining"]))
            if active and abs(clock - prev) > 5:
                corrected = True
        active, prev = bool(extension), clock
    require(len(flights) == 2 and corrected, "did not observe both deliveries and clock correction")
    for path in flights:
        require(len(path) >= 6 and path[0] > .5 and path[-1] == 0
                and all(a >= b for a, b in zip(path, path[1:])), "reverse or missing handoff")
    print("clock.csv", len(frames), "frames, visible fork", *(len(p) for p in flights))


def cakes():
    rows = samples("cake.csv", 2)
    phases = []
    stops = {1: [], 3: []}
    used = set()
    for r in rows:
        moving = [k for k in ("dry", "milk", "nest") if int(r[k]) != -1]
        require(len(moving) <= 1, "two simultaneous requests", r)
        used.update(moving)
        phase = int(r["phase"])
        if not phases or phases[-1] != phase:
            phases.append(phase)
        if phase in stops:
            require(r["call"] == ("true" if phase == 3 else "false") and r["enabled"] == "false",
                    "wrong cancel or stow state", r)
            require(not any(int(r["grid_"+k]) for k in ("wheat", "sugar", "egg", "milk")),
                    "cancelled part arrived anyway", r)
            if not stops[phase] or bool(moving) != stops[phase][-1]:
                stops[phase].append(bool(moving))
        if phase == 5:
            require(not moving and r["enabled"] == "true" and r["served"] == "2"
                    and r["returned"] == "6", "spent a held sample", r)
        wheat, sugar, eggs, milk, buckets, cake = (int(r[k]) for k in
            ("wheat", "sugar", "eggs", "milk_buckets", "buckets", "cakes"))
        require(1 <= cake <= 2 and buckets == 3 * cake and milk + buckets == 6, "bucket return", r)
        require(wheat == 4 - 3 * (cake - 1) and sugar == 3 - 2 * (cake - 1) and eggs + cake == 3,
                "cake ingredients", r)
    # Phase 2 lasted only one odd tick. The logging interval is two ticks.
    events = (ROOT / "calls.txt").read_text(encoding="utf-8").splitlines()
    require(not any(e.startswith("FAIL") for e in events), "server check failed")
    k = events.index("OK cancel left part in wheel")
    require(events[k-1].startswith("C,332,") and events[k+1] == "OK stop while a plate is moving"
            and events[k+2].startswith("C,334,"), "missing second dispatch between samples")
    require(phases == [0, 1, 3, 4, 5] and all(s == [True, False] for s in stops.values()), "cancellation")
    require(len(used) == 3 and int(rows[-1]["served"]) == 2
            and int(rows[-1]["returned"]) == 6, "supply, interruptions or service incomplete")


def mill(filename="mill.csv", first=18):
    rows = samples(filename, 2)
    ports = []
    previous = (0, 0, 0, 0)
    for r in rows:
        wood, top, a, b, sticks, plates, left, right = (int(r[k]) for k in
            ("log", "upper_planks", "west_planks", "east_planks", "sticks", "plates", "in_west", "in_east"))
        require(8 * wood + 2 * (top + a + b) + sticks + 4 * plates ==
                (8 if int(r["sample_tick"]) >= first else 0), "wood balance", r)
        require(wood in (0, 1) and top >= 0 and 0 <= a <= 2 and 0 <= b <= 2
                and 0 <= left <= sticks <= 4 and 0 <= right <= plates <= 1, "invalid stock", r)
        require(sticks in (0, 4), "incomplete batch", r)
        # Cumulative receipts include the planks already pressed in each lane.
        west, east = a + sticks // 2, b + plates * 2
        position = float(r["distributor"])
        require(0 <= position <= 3, "distributor range", r)
        for i, lane in enumerate(("west", "east")):
            door, tray = window({"gate_blocks": r[lane + "_gate"], "tray_blocks": r[lane + "_tray"]})
            received = (west, east)[i] - previous[i]
            sent = (left, right)[i] - previous[2 + i]
            require(received in (0, 1) and sent in (0, 1), "not a single handoff", r)
            if received:
                port = (1, 3)[i]
                require(position == port, "received from a different port", r)
                ports.append(port)
            if sent:
                require(tray == 2 and door == 0, "delivery through closed window", r)
        previous = west, east, left, right
    require(ports == [1, 3, 1, 3] and previous == (2, 2, 4, 1), "sawmill routing")
    require(position == 0 and all(float(r[k+"_gate"]) == 1 and float(r[k+"_tray"]) == 0
                                 for k in ("west", "east")), "window left open", r)


def openings(name, wide):
    with (ROOT / name).open(encoding="utf-8", newline="") as f:
        frames = list(csv.DictReader(f))
    phases = []
    last = -1
    for r in frames:
        stamp = int(r["pts_us"])
        require(stamp > last, "out-of-order drop frame", r)
        last = stamp
        for lane in ("west", "east"):
            q, gap, stock = (float(r[lane + "_" + k]) for k in ("progress", "gap", "planks"))
            require(0 <= q <= 1 and 0 <= gap < .212 and (q < 1 or gap == 0), "drop pose", r)
            if q == 1:
                continue
            require(stock in (1, 2) and r["on_tray"] == "0", "handoff ownership", r)
            if not phases or phases[-1][0] != lane:
                phases.append((lane, []))
            phases[-1][1].append((q, gap))
    require([p for p, _ in phases] == ["west", "east", "west", "east"], "missing arrival")
    for (_, path), full in zip(phases, wide):
        require(all(a[0] <= b[0] for a, b in zip(path, path[1:]))
                and (max(g for q, g in path) > .2) == full,
                "reversed or occluded drop")
    print(name, len(frames), "frames, moving parts", *(len(p) for name, p in phases))


def recut():
    rows = samples("recut.csv", 2)
    phases, ports = [], []
    previous = (0, 0, 4, 0, 0)
    for r in rows:
        log, spare, top, west, east, sticks, buttons, left, right, plates, bag = (int(r[k]) for k in
            ("log", "spare", "upper_planks", "west_planks", "east_planks", "sticks",
             "buttons", "in_west", "in_east", "plates", "bag"))
        require(log in (0, 1) and spare in (0, 1) and 0 <= top <= 4 and 0 <= west <= 2 and east in (0, 1)
                and sticks in (4, 8) and 4 <= left <= sticks and 0 <= right <= buttons <= 3
                and plates == 1 and bag in (0, 3), "invalid stock on restart", r)
        require(8 * log + 2 * (spare + top + west + east + buttons + bag) + sticks + 4 * plates == 18,
                "wood balance on restart", r)
        require(r["linked"] == "true", "unlinked", r)
        if not phases or phases[-1] != r["taught"]:
            phases.append(r["taught"])
        if len(phases) < 3:
            require(log == 1 and buttons == 0, "unexpected production during change", r)
        position = float(r["distributor"])
        # Omit the single demonstration plank at the east press and the four sticks from last night.
        amounts = (west + (sticks - 4) // 2, east + buttons + bag + spare - 1, left, right + bag, bag)
        require(0 <= position <= 3 and bag >= previous[4] and (not bag or previous[3] == 3),
                "unexpected retrieval or distributor position", r)
        for i, lane in enumerate(("west", "east")):
            door, tray = window({"gate_blocks": r[lane + "_gate"], "tray_blocks": r[lane + "_tray"]})
            received, sent = (amounts[j] - previous[j] for j in (i, i + 2))
            require(received in (0, 1) and sent in (0, 1), "handoff during change", r)
            if received:
                port = (1, 3)[i]
                require(position == port, "wrong receiver", r)
                ports.append(port)
            if sent:
                require(tray == 2 and door == 0, "closed delivery after change", r)
        previous = amounts
    require(phases == ["true", "false", "true"] and ports == [1, 3, 1, 3]
            and previous == (2, 2, 8, 3, 3) and position == 0
            and all(float(r[k+"_gate"]) == 1 and float(r[k+"_tray"]) == 0 for k in ("west", "east")),
            "incomplete change")


def detail():
    from statistics import median
    with (ROOT / "detail.csv").open(encoding="utf-8", newline="") as f:
        data = list(csv.DictReader(f))
    require(len(data) >= 272, "short render run")
    groups = {n: [] for n in range(3)}
    last = 0
    for n, row in enumerate(data, 1):
        tick = int(row["server_tick"])
        require(int(row["frame"]) == n and tick >= last and int(row["world_render_ns"]) > 0
                and row["force_full"] == ("true" if n % 4 in (0, 1) else "false"), "ABBA sequence", row)
        last = tick
        # Skip warmup, screenshot quartets and the quartet following each.
        if n % 4 or n <= 40 or n in (68, 72, 208, 212, 216):
            continue
        abba = data[n-4:n]
        if len({r["phase"] for r in abba}) != 1:
            continue
        a, b, c, d = [int(r["world_render_ns"]) / 1e6 for r in abba]
        groups[int(row["phase"])].append(((a+d)/2, (b+c)/2))
    for label, pairs in [*groups.items(), ("all", sum(groups.values(), []))]:
        require(len(pairs) >= 5, "too few same-phase quartets")
        print("phase", label, len(pairs), "pairs, median ms %.2f vs %.2f, saving %.1f%%, faster %d" %
              (median(a for a, b in pairs), median(b for a, b in pairs),
               100 * median(1 - b/a for a, b in pairs), sum(b < a for a, b in pairs)))


def saved(name, loaves):
    with (ROOT / name).open(encoding="utf-8", newline="") as f:
        depots = list(csv.DictReader(f))
    coords = set()
    for r in depots:
        x, z = int(r["column"]), int(r["row"])
        coords.add((x, z))
        require(all(r[k] == "0" for k in ("hopper_wheat", "bed_wheat", "bed_bread", "tray_bread", "span"))
                and int(r["barrel_bread"]) == loaves and r["door"] == "19" and r["paired"] == "1"
                and r["recipe"] == "minecraft:bread" and int(r["obstructions"]) == (1664 if x == 0 else 0),
                "saved station state", r)
    require(len(depots) == 64 and coords == {(x, z) for x in range(8) for z in range(8)}, "station grid")
    print(name, len(depots), "stations")


if __name__ == "__main__":
    bakery()
    restart()
    line()
    crossing()
    support()
    works()
    saved("factory_saved.csv", 3)
    saved("reopened.csv", 5)
    detail()
    cakes()
    handoff()
    mill()
    mill("gallery.csv", 1)
    # The first run missed the peak of the first drop under load. The second caught all four.
    openings("drop.csv", (False, True, True, True))
    openings("fall.csv", (True,) * 4)
    recut()
    print("Workshop samples consistent")
