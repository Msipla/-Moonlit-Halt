"""Check the shore walk transcript, including the serve before collection."""
from pathlib import Path

rows = Path(__file__).with_name("actual.txt").read_text(encoding="utf8").splitlines()
assert not any("FAIL" in r for r in rows)
stops = [r.split()[3] for r in rows if " arrive " in r]
assert stops == ("ship berth work cross galley aisle dinner take back port salon mid "
                 "central bunk return door wheel out left leftback rightback crossback "
                 "lamp bridge home").split()
watch = [r for r in rows if " watch " in r]
assert any("signal=1" in r and "folded=true" in r and "light=0" in r for r in watch)
assert any("SEA" in r and "signal=2" in r and "folded=false" in r and "light=2" in r for r in watch)
assert "aboard=false static=true" in watch[-1]
path = []
for r in rows:
    if " meal " not in r:
        continue
    a, b, c, d, ready, rail = r.split()[-6:]
    counts = list(map(int, (a, b, c, d)))
    assert sum(counts) == 1
    phase = counts.index(1), ready
    if not path or phase != path[-1]:
        path.append(phase)
    if c == "1":
        assert rail == "true" and "folded=false" in r
assert path == [(0, "false"), (1, "false"), (2, "false"), (2, "true"), (3, "false")]
assert [r.split()[-1] for r in rows if " OK " in r] == ["collected", "returned"]
print(len(stops), "stops, one pie in sampled states, back ashore")
