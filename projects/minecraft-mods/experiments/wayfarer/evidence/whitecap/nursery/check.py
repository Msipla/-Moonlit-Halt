"""Check the two recorded server traces, including the change of quota after relaunch."""
from itertools import groupby
from pathlib import Path

def read(n, size):
    text = Path(__file__).with_name(f"t{n}.txt").read_text(encoding="utf-8")
    assert " FAIL " not in text
    rows = []
    for line in text.splitlines():
        if " Server feeds " not in line:
            continue
        values = line.split()[3:]
        step, tick, shore, ship, tray, hand, stock, press, bag = map(int, values[:-2])
        assert min(shore, ship, tray, hand, stock, press, bag) >= 0
        assert shore + ship + tray + bag + 3 * (hand + stock + press) == 29
        assert all(v in ("true", "false") for v in values[-2:])
        rows.append((step, tick, shore, ship, tray, hand, stock, press, bag, *values[-2:]))
    assert len(rows) == size
    assert all(a[0] < b[0] and a[1] <= b[1] for a, b in zip(rows, rows[1:]))
    assert any(r[-1] == "false" for r in rows)
    assert any(r[-2] == "false" for r in rows)
    return text, rows

def changes(rows, column):
    return [v for v, _ in groupby(r[column] for r in rows)]

first, a = read(17, 572)
assert "shore true 2081 / 2081" in first and "blocks=4757" in first
assert first.count(" Render RMB ") == 12 and "船桶补到 5 件" in first
assert "已开启岸到船补货" in first and "screen 木桶" in first
assert a[0][2:] == (0, 0, 0, 1, 5, 0, 11, "true", "true")
assert changes(a, 3) == [0, 1, 2, 3, 4, 5] and changes(a, 8) == [11]
assert changes(a, 6) == [5, 4, 3, 2]
assert all(r[3] == 0 for r in a if r[0] <= 1278)
assert a[-1][2:] == (7, 5, 0, 0, 2, 0, 11, "true", "true")
again, b = read(18, 420)
assert "OK survival aboard retained" in again and "船桶补到 6 件" in again
assert "take 6 bone_meal" in again and again.count(" 木桶") == 3
assert a[-1][2:] == b[0][2:] and b[0][1] > a[-1][1]
assert changes(b, 3) == [5, 6, 0, 1, 2, 3, 4, 5, 6]
assert changes(b, 8) == [11, 17] and changes(b, 6) == [2, 1, 0]
assert all(r[3] == 5 for r in b if r[0] <= 237)
assert all(r[3] == 6 for r in b if 275 <= r[0] <= 364)
end = (6, 6, 0, 0, 0, 0, 17, "true", "true")
assert b[-1][2:] == end
assert all(r[2:] == end for r in b if r[1] >= b[-1][1] - 360)
print(f"{len(a)} + {len(b)} observations. Ship limit 5 -> 6, withdrew 6, replenished 6.")
