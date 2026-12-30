#!/usr/bin/env python3
"""Validate the galley bread conservation and cold-reload ledgers.

The check covers sampled CSV rows only. It does not replace a continuous
first-person client run.
"""
from __future__ import annotations

import argparse
import csv
from pathlib import Path


def read_rows(path: Path, required: set[str]) -> list[dict[str, str]]:
    with path.open(encoding="utf-8-sig", newline="") as stream:
        rows = list(csv.DictReader(stream))
    if not rows:
        raise ValueError(f"{path.name}: empty ledger")
    missing = required - set(rows[0])
    if missing:
        raise ValueError(f"{path.name}: missing columns {sorted(missing)}")
    return rows


def check_bread(path: Path) -> str:
    rows = read_rows(
        path,
        {
            "client_tick", "aboard", "wheat_wheel", "wheat_press",
            "bread_press", "bread_bag",
        },
    )
    active = False
    totals: list[int] = []
    for line, row in enumerate(rows, 2):
        if row["aboard"].lower() != "true":
            raise ValueError(f"{path.name}:{line}: item left the ship")
        try:
            total = (
                int(row["wheat_wheel"])
                + int(row["wheat_press"])
                + 3 * (int(row["bread_press"]) + int(row["bread_bag"]))
            )
        except (TypeError, ValueError) as error:
            raise ValueError(f"{path.name}:{line}: invalid count") from error
        if total == 0 and not active:
            continue
        active = True
        if total not in {3, 6}:
            raise ValueError(f"{path.name}:{line}: unexpected total {total}")
        if totals and total < totals[-1]:
            raise ValueError(f"{path.name}:{line}: conservation total decreased")
        totals.append(total)
    if not active or 3 not in totals or 6 not in totals:
        raise ValueError(f"{path.name}: missing both active recipe totals")
    return (
        f"PASS {path.name}: {len(rows)} rows, active totals 3→6, "
        "aboard=true and no sampled loss"
    )


def check_reload(path: Path) -> str:
    rows = read_rows(
        path,
        {
            "bread_in_bag", "taught_and_autofeed", "ordering", "needs_stow",
            "wheel_still", "press_empty", "wheel_empty", "docked", "aboard",
        },
    )
    bag = rows[0]["bread_in_bag"]
    if not bag.isdigit() or int(bag) <= 0:
        raise ValueError(f"{path.name}: invalid bread count {bag!r}")
    for line, row in enumerate(rows, 2):
        if row["bread_in_bag"] != bag:
            raise ValueError(f"{path.name}:{line}: bread count changed")
        if row["taught_and_autofeed"].lower() != "true":
            raise ValueError(f"{path.name}:{line}: recipe/autofeed not restored")
        for key in ("ordering", "needs_stow"):
            if row[key].lower() != "false":
                raise ValueError(f"{path.name}:{line}: {key} unexpectedly active")
        for key in ("wheel_still", "press_empty", "wheel_empty", "docked", "aboard"):
            if row[key].lower() != "true":
                raise ValueError(f"{path.name}:{line}: {key} is not safe")
    return (
        f"PASS {path.name}: {len(rows)} rows, bread_in_bag={bag}, "
        "recipe retained, stopped, docked and aboard"
    )


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("bread", type=Path)
    parser.add_argument("reload", type=Path)
    args = parser.parse_args()
    try:
        print(check_bread(args.bread))
        print(check_reload(args.reload))
    except (OSError, csv.Error, ValueError) as error:
        raise SystemExit(f"FAIL {error}") from error
