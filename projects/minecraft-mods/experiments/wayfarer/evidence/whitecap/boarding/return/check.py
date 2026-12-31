from pathlib import Path
from itertools import groupby

rows=Path(__file__).with_name("t23.txt").read_text(encoding="utf8").splitlines()
assert not any(" FAIL " in r for r in rows)
def rows_for(kind):
    return [r.split()[3:] for r in rows if r.split()[2]==kind]

def changes(series):
    return [k for k,g in groupby(series)]

for check in ["same bread","same berth","survival aboard retained","bridge open","bridge return"]:
    assert any(" OK "+check in r for r in rows)
entry=rows_for("entry")
assert entry[0][:2]==["join","0"]
assert [int(r[1]) for r in entry[1:101]]==list(range(1,101))
assert max(abs(float(r[5])-float(entry[0][5])) for r in entry[1:101])<.1
assert len(rows_for("RMB"))==4 and any("第 3 格未伸出" in r for r in rows)
cargo=rows_for("freight")
assert all(r[4]=="海盐面包" for r in cargo)
assert changes(r[1:4] for r in cargo)==[["0","0","1"],["0","1","0"],["1","0","0"]]
steps=rows_for("steps")
assert len(steps)==len(cargo)
assert changes(r[4] for r in steps)==["000","100","110","100","000"]
assert steps[-1][3]=="false" and steps[-1][-1]=="true"
print(len(cargo),"server samples; named bread carried back to shore, bridge stowed")
