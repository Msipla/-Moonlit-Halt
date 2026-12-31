"""Audit the three client sessions, and the presentation time of every captured frame."""
import itertools
import json
from pathlib import Path
import subprocess

root = Path(__file__).resolve().parent
runs = {i: (root / f"t{i}.txt").read_text(encoding="utf8").splitlines() for i in (7, 8, 9)}

def rows(i, kind):
    data = [r.split()[3:] for r in runs[i] if r.split()[2] == kind]
    assert data, (i, kind)
    return data

def changes(series):
    return [a for a, _ in itertools.groupby(series)]

for i in runs:
    assert not any("FAIL" in r for r in runs[i])
    for r in rows(i, "manifest"):
        assert sum(map(int, r[1:5])) == 4 and sum(map(int, r[5:8])) == 1, r
    assert rows(i, "manifest")[-1][1:] == "0 0 4 0 0 0 1 候潮三事 0 0".split()
    assert rows(i, "meal")[-1][-6:-2] == "0 0 0 1".split()
    if i != 7:
        assert "static=true" in rows(i, "watch")[0] and "SEA" in rows(i, "watch")[0]
        assert rows(i, "OK") == [["retained"]]
        for r in rows(i, "tally"):
            assert sum(map(int, r[4:8])) == 1 and sum(map(int, r[9:10] + r[11:14])) == 1, r

assert changes("".join(r[1:8]) for r in rows(7, "manifest")) == [
    "0004100", "2002100", "4000100", "0400010", "0040010", "0040001"]
assert [r[0] for r in rows(7, "arrive")][-1] == "home"
assert rows(7, "OK") == [["collected"], ["returned"]]
assert [" ".join(r) for r in rows(7, "open")] == [
    "work Crafting", "galley Fitted Locker", "bunk Fitted Locker", "wheel 航行控制台"]
assert changes("".join(r[9:14]) for r in rows(8, "tally")) == ["11000", "00100", "00010", "00001"]
assert changes(r[2:4] for r in rows(8, "tally")) == [["0", "true"], ["3", "true"]]
assert rows(9, "cold")[0] == "3 true true 栖灯 · 瞭望镜 1 true".split()
assert changes(r[3] for r in rows(9, "tally")) == ["true", "false", "true"]
assert changes("".join(r[4:8]) + r[8] for r in rows(9, "tally")) == [
    "1000false", "0100false", "0010false", "0010true", "0001false"]
assert rows(9, "tally")[-1][14:] == "栖灯 · 瞭望镜".split()

def times(name):
    return [int(r.split()[1]) for r in (root / name).read_text().splitlines()]

ns = times("frames.txt")
assert ns == times("readback.txt")
pts = [round((t - ns[0]) / 1e6) for t in ns]
frames = subprocess.check_output(["ffprobe", "-v", "error", "-show_entries", "frame=pts_time",
    "-select_streams", "v:0", "-of", "json", str(root / "scope.mp4")])
assert [round(float(f["pts_time"]) * 1000) for f in json.loads(frames)["frames"]] == pts
deltas = sorted((b - a) / 1e6 for a, b in zip(ns, ns[1:]))
print("4 torches, book, pie, cooked fish, key 3 and spyglass OK")
print(len(pts), "frames, median/p95/p99/max (ms)",
      *(round(deltas[int(len(deltas)*q)], 3) for q in (.5, .95, .99)), round(max(deltas), 3),
      "over 250 ms", sum(d > 250 for d in deltas))
