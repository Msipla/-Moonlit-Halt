"""Checked intervals in the instrumented client. The toggle only controls submission."""
from pathlib import Path
from statistics import median
from collections import defaultdict

root = Path(__file__).resolve().parent
before = (root / "t13.txt").read_text(encoding="utf8").splitlines()
after = (root / "t16.txt").read_text(encoding="utf8").splitlines()

def compare(rows):
    seen = defaultdict(list)
    for row in rows:
        if " frame " not in row:
            continue
        t, skip, visible, size, allocated, nanos = row.split()[-6:]
        assert size == "136"
        assert (int(t) >= 410) == (visible == "true")
        seen[visible, skip].append((int(allocated), int(nanos)))
    assert len(seen) == 4
    for key, data in sorted(seen.items()):
        assert len(data) >= 30
        b, ns = map(median, zip(*data))
        print("visible/guard", *key, "n", len(data), "median bytes/ms", b, ns / 1e6)

def signatures(rows):
    return {r.split(" DIFF ")[1].split(" Block{")[0].split(" ",1)[1] for r in rows if " DIFF " in r and "smooth_quartz" not in r}

def sample(rows, text):
    return next(i for i,r in enumerate(rows) if text in r)

compare(before)
assert signatures(before) == signatures(after) == {
    "-4, 2, 11", "-5, 2, 11", "-3, 3, 11", "-4, 3, 11", "-5, 3, 11"}
assert sample(before,"滑轨或固定结构发生变化") < sample(before,"开顶升舱已展开")
assert not any(" FAIL " in r for r in after)
assert (sample(after,"开顶升舱已展开") < sample(after,"OK night locks") <
        sample(after,"OK returned") < sample(after,"OK change during movement") <
        sample(after,"smooth_quartz") < sample(after,"滑轨或固定结构发生变化") <
        sample(after,"OK stop retained build edit"))
print("Night lighting accepted. Replacement rejected and preserved.")
