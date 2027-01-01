"""Check both cold copies. Only the tower run leaves the shore's loading range."""
from pathlib import Path
from itertools import groupby


def changes(series):
    return [key for key, _ in groupby(series)]


def check(n):
    rows = [s.split()[2:] for s in Path(__file__).with_name(f"t{n}.txt").read_text(encoding="utf8").splitlines()]

    def read(kind):
        return [r[1:] for r in rows if r[0] == kind]

    assert not read("FAIL")
    required = {"same bread", "same berth", "survival aboard retained", "bridge open", "bridge return"}
    if n == 24:
        required.update({"unloaded barrel", "reloaded barrel", "bridge after return", "loaf after return"})
    assert required <= {" ".join(r) for r in read("OK")}
    entry = read("entry")
    assert entry[0][:2] == ["join", "0"]
    assert [int(r[1]) for r in entry[1:101]] == list(range(1, 101))
    assert all(r[11] == "true" and r[13] == "20.0" for r in entry[4:101])
    assert changes(r[9] for r in entry) == ["false", "true"]
    arrival = read("arrival")
    assert [int(r[0]) for r in arrival] == list(range(1, 106))
    y = float(entry[0][5])
    drift = max(abs(h-y) for h in [float(r[5]) for r in entry[1:101]] + [float(r[1]) for r in arrival])
    assert drift < .1
    assert [r[0] for r in read("arrive")] == "cross turn ship open quay look cargo return aisle home".split()
    assert len(read("RMB")) == 4 and [r[0] for r in read("screen")] == ["ship", "quay"]
    assert any("第 3 格未伸出" in " ".join(r) for r in read("notice"))
    cargo = read("freight")
    assert all(r[4] == "海盐面包" for r in cargo)
    assert changes(r[1:4] for r in cargo) == [["0","0","1"], ["0","1","0"], ["1","0","0"]]
    steps = read("steps")
    assert len(steps) == len(cargo) == (338 if n == 23 else 337)
    assert changes(r[4] for r in steps) == ["000", "100", "110", "100", "000"]
    assert all(int(r[2]) == r[4].count("1") and r[5] == "2" for r in steps)
    assert changes(r[-1] for r in steps) == ["true", "false", "true"]
    assert steps[-1][3] == "false"
    assert min(float(r[8].rstrip(",")) for r in steps) > y-.1
    print(f"T{n}: {len(cargo)} samples, first aboard END {next(r[1] for r in entry if r[9]=='true')}, max |dY| {drift:.3g}")
    if n == 24:
        away = read("away")
        returning = int(next(r[1] for r in away if r[0] == "return"))
        for z in ("-1", "-2"):
            events = [(int(r[0]), r[3]) for r in read("terrain") if r[1:3] == ["0", z]]
            assert events[0][0] < returning < events[1][0]
            assert events[0][1] == "false" and events[1][1] == "true"
        probes = [r for r in away if r[0].isdigit()]
        assert [int(r[0]) for r in probes] == list(range(20, 641, 20))
        assert all(r[6] == "true" for r in probes)  # Core chunk still available.
        assert all(r[5] == "false" for r in probes[:25])
        assert all(r[5:] == ["true"]*4 for r in probes[25:])
        before = max(i for i, s in enumerate(steps) if int(s[1]) <= int(away[0][1]))
        after = next(i for i, s in enumerate(steps) if int(s[1]) > returning)
        for i in (before, after):
            assert cargo[i][1:4] == ["1","0","0"] and steps[i][4] == "110"


for case in (23, 24):
    check(case)
