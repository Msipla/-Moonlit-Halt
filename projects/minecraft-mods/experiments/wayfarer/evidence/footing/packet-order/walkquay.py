"""Verify the walk from the saved ship to shore and the player-operated retrieval."""
from quayside import ROOT, data, events, require, stats
from whitecap.quay.span import span
import re
import json
import sys


def trip(name, home, pose=None):
    path = ROOT / "whitecap" / name
    src = json.loads((ROOT / "whitecap" / home / "after.json").read_text())
    dst = json.loads((path / "after.json").read_text())
    require(src["sha256"] in (path / "route.txt").read_text(), "wrong save")
    require(src["food"] == dst["food"], "saved supplies")
    E = events(path / "journal.txt.gz")
    stats(E)
    s = data(E, "cross")
    require(s and all(int(b[0]) == int(a[0]) + 1 for a, b in zip(s, s[1:])), "missing game tick")
    print(name, len(s), "steps", [(r[1], r[0]) for r in data(E, "arrive")],
          "ground", sum(a[5] == "true" for a in s), "aboard", sum(a[7] == "true" for a in s),
          "failures", data(E, "FAIL"))
    print("x", float(s[0][2]), max(float(a[2]) for a in s), float(s[-1][2]),
          "min y", min(float(a[3]) for a in s), "bridge", s[0][9], s[-1][9])
    require(not data(E, "FAIL"), "failed crossing")
    if pose is None:
        poses = json.loads((ROOT / "whitecap/quay/poses.json").read_text())
        pose = next(p for p in poses if p["level"] == src["sha256"])
    predicted = span(pose)
    boxes = [r for r in data(E, "box") if r[0] == "2"]
    require(len(boxes) == 1 and boxes[0][-1] == "null", "clearance")
    physical = [float(n) for n in re.findall(r"-?\d+\.\d+", " ".join(boxes[0]))]
    require(len(physical) == 6 and all(abs(actual - predicted[i % 3][i // 3]) < .00001
            for i, actual in enumerate(physical)), "span does not match saved pose")
    require(["survival", "owner"] in data(E, "OK") and ["retracted"] in data(E, "OK"), "checks missing")
    require([r[1] for r in data(E, "arrive")] == ["lip", "ashore", "awning", "turn", "tread", "return"],
            "route")
    require(all(float(a[3]) > 69.25 and a[6] == "false" and float(a[8]) == 20 for a in s), "fell or damage")
    require(all(a[11:] == ["1", "1", "1"] for a in s), "inventory")
    require(any(float(a[2]) > 14 and a[5] == "true" and a[7] == "false" for a in s), "not ashore")
    require(float(s[0][2]) < 8 and float(s[-1][2]) < 8 and s[0][7] == s[-1][7] == "true", "not aboard")
    require(s[0][9:11] == ["2", "false"] and s[-1][9:11] == ["0", "false"]
            and len(data(E, "RMB")) == 1, "bridge not retracted")
    require(dst["ship"] == 3 and dst["ground"] and dst["hp"] == 20, "save")


if __name__ == "__main__":
    trip(*sys.argv[1:])
