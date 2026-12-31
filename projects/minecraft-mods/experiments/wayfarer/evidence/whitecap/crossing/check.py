"""Two distinct experiments, the first with manual carrying and the second without."""
from itertools import groupby
from pathlib import Path

root = Path(__file__).resolve().parent

def read(test):
    rows = (root / f"t{test}.txt").read_text(encoding="utf8").splitlines()
    assert not any(" FAIL " in line for line in rows)
    return rows

def records(rows, kind):
    return [line.split()[3:] for line in rows if line.split()[2] == kind]

def changes(values):
    return [v for v, _ in groupby(values)]

manual = read(14)
manifest = records(manual, "manifest")
assert changes("".join(v[1:8]) for v in manifest) == [
    "0004100", "2002100", "4000100", "0400010", "0040010", "0040001"]
assert records(manual,"OK") == [["collected"],["returned"]]
assert records(manual,"arrive")[-1][0] == "home"
assert records(manual,"meal")[-1][-6:-2] == ["0","0","0","1"]
assert manifest[-1][8] == "候潮三事"
print("Manual walk, cargo, meal and return OK")

auto = read(15)
assert not records(auto, "transfer")
clicks = records(auto,"RMB")
assert len(clicks) == 7 and all(hit[-1] == "link_rule" for hit in clicks[:6])
assert clicks[-1][-1] == "air"
assert records(auto,"screen") == [["木桶"]]
assert any("已开启岸到船补货" in line for line in auto)
ledger = records(auto,"freight")
assert len(ledger) > 200
for row in ledger:
    tick, world, a, b, x, y, z = map(int,row[:7])
    assert a+b == 1 and x+y == 4 and z == 0 and row[-2:] == ["0","0"]
    if tick <= int(clicks[5][0]):
        assert b+y == 0
    if b:
        assert " ".join(row[7:-2]) == "一号泊位 · 瞭望镜"
states = [(r[0],r[1],*r[2:6]) for r in ledger]
seen = [next(group) for _, group in groupby(states,lambda r:r[2:])]
assert ["".join(r[2:]) for r in seen] == ["1040","0140","0131","0122","0113","0104"]
print("Automatic transfer OK,", len(ledger), "samples")
for event in seen:
    print(*event)
