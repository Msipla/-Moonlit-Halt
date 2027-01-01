"""Replay client inputs and the corresponding server postconditions, without a game install."""
from pathlib import Path
from itertools import groupby
import re

def read(n):
    rows = [s.split()[2:] for s in Path(__file__).with_name(f"t{n}.txt").read_text(encoding="utf8").splitlines()]
    assert all(r[0] != "FAIL" for r in rows)
    return lambda name: [r[1:] for r in rows if r[0] == name]

def box(row):
    counts = tuple(map(int,row[2:5]))
    assert row[5] == '航海纪念'
    a,b = (re.search(r'crop=(\w+)',r).group(1) for r in row[6:8])
    return counts, (a,b), tuple(map(int,row[8:10]))

one = read(25)
assert len(one('RMB')) == 8
assert ['twenty', 'unique', 'box', 'poses'] in one('OK')
assert ['legacy', 'herb', 'box'] in one('OK')
first = [box(r) for r in one('box')]
ripe = ((1,0,1),('red','gold'),(15,15))
cut = ((2,1,1),('sweet','vine'),(1,1))
assert first == [
    ((2,1,3),('herbs','herbs'),(0,0)),
    ((1,1,3),('sweet','herbs'),(1,0)),
    ((1,0,3),('sweet','vine'),(1,1)),
    ((1,0,2),('red','vine'),(15,1)),
    ripe, ripe, ripe, ripe,
    ((1,1,1),('red','vine'),(15,1)),
    cut
]
assert [r[12] for r in one('box')[6:8]]==['true','false']
assert len(one('cargo'))==2 and one('cargo')[0]==one('cargo')[1]
print("Old troughs, two cuttings, 2 feeds, raised and lowered, one fruit of each kind picked")


def changes(series):
    return [item for item, _ in groupby(series)]


two = read(26)
assert len(two("RMB")) == 5
assert ["plants", "reloaded"] in two("OK")
assert ["blocked", "and", "returned"] in two("OK")
assert changes(r[1:] for r in two("motion")) == [
    ["false","false","false"], ["true","false","false"],
    ["true","true","false"], ["false","false","false"]]
assert [box(r) for r in two("box")[:3]] == [cut]*3
gauge = two("gauge")
assert changes(r[3] for r in gauge) == ["0","1","15","1"]
assert changes(r[-3:] for r in gauge) == [
    ["2","1","1"], ["1","1","1"], ["1","1","0"], ["2","1","0"]]
assert all("lit=true" in r[4] and "lit=true" in r[5] for r in gauge if r[3]=="15")
assert "lit=false" in gauge[-1][4] and "lit=false" in gauge[-1][5]
assert box(two("box")[-1])[0] == (2,1,0)
light = two("shade")
assert changes((r[2],re.search(r'crop=(\w+)',r[4]).group(1)) for r in light) == [
    ("11","herbs"), ("7","vine"), ("11","gold")]
assert int(light[-1][1])-int(light[0][1]) >= 1200
assert all(r[2:5] == ["17500","11","12"] and "crop=vine" in r[6] for r in two("growth"))
assert "crop=red" in two("growth")[-1][5]
print("Two cuttings reloaded and rolled back, deck 0/1/15/1, no second harvest, port light 11/7/11")
