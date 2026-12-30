#!/usr/bin/env python3
"""Check the named-item custody ledger from the deck integration capture.

This validates the sampled evidence only. It does not infer what happened
between rows and does not replace a real client run.
"""
from __future__ import annotations

import argparse
import csv
from pathlib import Path


def check(path: Path) -> str:
    with path.open(encoding="utf-8-sig", newline="") as stream:
        rows = list(csv.DictReader(stream))
    if not rows:
        raise ValueError("empty custody ledger")
    fields = set(rows[0])
    required = {
        "stage", "world_tick", "aboard", "sealed", "blocked", "stowed",
        "outer_tray", "outer_counter", "inner_tray", "inner_counter",
        "inventory", "loose", "total", "name",
    }
    missing = required - fields
    if missing:
        raise ValueError(f"missing columns: {sorted(missing)}")

    expected_name = rows[0]["name"]
    if not expected_name:
        raise ValueError("missing item name")
    previous_tick = -1
    stages = set()
    for line, row in enumerate(rows, 2):
        try:
            tick = int(row["world_tick"])
            total = int(row["total"])
            locations = sum(int(row[key]) for key in (
                "outer_tray", "outer_counter", "inner_tray",
                "inner_counter", "inventory", "loose"
            ))
        except (TypeError, ValueError) as exc:
            raise ValueError(f"row {line}: invalid integer") from exc
        if tick < previous_tick:
            raise ValueError(f"row {line}: world time moved backwards")
        previous_tick = tick
        stages.add(row["stage"])
        if row["name"] != expected_name:
            raise ValueError(f"row {line}: item name changed")
        if total != 1 or locations != 1:
            raise ValueError(
                f"row {line}: custody total={total}, locations={locations}"
            )
        if row["aboard"].lower() != "true":
            raise ValueError(f"row {line}: item left the ship")
        if row["loose"] != "0":
            raise ValueError(f"row {line}: loose duplicate or drop")
        if row["blocked"].lower() not in {"true", "false"}:
            raise ValueError(f"row {line}: invalid blocked flag")
        if row["stowed"].lower() not in {"true", "false"}:
            raise ValueError(f"row {line}: invalid stowed flag")

    return (
        f"PASS {path.name}: {len(rows)} rows, stages={','.join(sorted(stages))}, "
        f"name={expected_name!r}, total=1 and one owner at every sample"
    )


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument(
        "ledger",
        type=Path,
        nargs="?",
        default=Path(__file__).resolve().parents[1] / "evidence/deck/custody.csv",
    )
    try:
        print(check(parser.parse_args().ledger))
    except (OSError, csv.Error, ValueError) as error:
        raise SystemExit(f"FAIL {error}") from error
