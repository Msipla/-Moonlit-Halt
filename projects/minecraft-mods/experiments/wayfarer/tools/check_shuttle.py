#!/usr/bin/env python3
"""Replay the one-apple obstruction and two-cod restart captures in evidence/shuttle.

Pass that directory from a mechanics checkout or a fresh capture. Requires the
same probe protocol (one-block gate, two-block slide, initially empty output for
the tracked item). Checks samples, not continuous client frames or disk writes.
"""
import argparse
import csv
from pathlib import Path


def check(path, kitchen):
    expected = [(0, 0), (1, 0), (0, 1)]
    if kitchen:
        expected += [(1, 1), (0, 2)]
    previous = None
    at_outlet = False
    inventory = []
    holds = set()
    arrivals = []
    restart = []
    parked = False
    rows = 0

    def require(ok, reason):
        if not ok:
            raise ValueError(f"{path.name}:{rows + 1} {reason}")

    with path.open(encoding="utf-8-sig", newline="") as stream:
        for rows, row in enumerate(csv.DictReader(stream), 1):
            tick = int(row["server_tick"])
            gate, tray = float(row["gate_blocks"]), float(row["tray_blocks"])
            job = row["job"]
            blocked = {"true": True, "false": False}[row["blocked"]]
            require(0 <= gate <= 1 and 0 <= tray <= 2, "invalid travel")
            require(not (gate and tray), "gate closed on slide")
            require(job in {"IDLE", "OUT", "SERVE", "BACK", "PARK"}, "unknown job")
            if kitchen:
                cargo = {"0 air": 0, "1 cooked_cod": 1}[row["tray_item"]]
                count = int(row["barrel_cod"])
                phase = row["pass"]
                require(phase in {"cook", "restart"}, "unknown pass")
            else:
                cargo, count = int(row["tray_count"]), int(row["barrel_apples"])
                phase = "window"

            if previous:
                last, old_gate, old_tray, old_phase = previous
                require(tick >= last, "server time reversed")
                if phase != old_phase:
                    require(old_phase == "cook" and phase == "restart", "unexpected restart")
                    require(inventory[-1] == (1, 1) and 0 < old_tray < 2,
                            "missing second loaded trip before save")
                    require(cargo + count == 2, "cargo changed across restart")
                else:
                    # SlidePlan.ease is quintic smoothstep. Peak slope is 15/8.
                    # These fixtures travel in 19 and 28 server ticks respectively.
                    limit = (tick - last) * 1.875
                    require(abs(gate - old_gate) <= limit / 19 + 1e-6 and
                            abs(tray - old_tray) <= 2 * limit / 28 + 1e-6, "position jump")
            previous = tick, gate, tray, phase

            if not inventory or inventory[-1] != (cargo, count):
                require(len(inventory) < len(expected) and expected[len(inventory)] == (cargo, count),
                        f"unexpected tray/output inventory {(cargo, count)} after {inventory}")
                if count and not cargo:
                    require(len(holds) > 1, "delivery without observed wait")
                    require(at_outlet or phase == "restart", "missing loaded arrival")
                    require(job == "BACK", "missing return after handoff")
                    arrivals.append(tick)
                inventory.append((cargo, count))
            if blocked:
                require(cargo == 1 and count == 0 and gate == 0, "blocked cargo missing")
                pose = (2, "SERVE") if kitchen else (0, "OUT")
                require((tray, job) == pose, "moved while blocked")
                holds.add(tick)
            if phase == "restart":
                if not restart or restart[-1] != job:
                    restart.append(job)
                if job == "PARK":
                    parked = True
                elif job == "BACK":
                    parked = False
                elif job == "IDLE":
                    require(gate == (0 if parked else 1), "wrong parked or restored pose")
            at_outlet = job == "SERVE"
            if at_outlet:
                require(tray == 2 and cargo == 1, "premature or empty delivery")
            if job == "IDLE":
                require(tray == 0, "slide left extended")

    require(inventory == expected, "incomplete delivery")
    require((gate, tray, job) == (1, 0, "IDLE"), "did not return home")
    if kitchen:
        require(restart == ["BACK", "IDLE", "PARK", "IDLE", "BACK", "IDLE"],
                f"incomplete restart, stow or restore: {restart}")
    return f"{path.name}: {rows} samples, blocked {min(holds)}..{max(holds)}, observed delivery {arrivals}"


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("directory", type=Path, nargs="?",
                        default=Path(__file__).resolve().parents[1] / "evidence/shuttle")
    folder = parser.parse_args().directory
    try:
        for name in ("window.csv", "kitchen.csv"):
            print("PASS", check(folder / name, name == "kitchen.csv"))
    except (OSError, csv.Error, KeyError, TypeError, ValueError) as error:
        raise SystemExit(f"FAIL {error}") from error
