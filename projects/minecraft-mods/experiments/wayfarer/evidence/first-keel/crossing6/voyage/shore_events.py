"""Prove receipt after actual unload/load events, alongside the existing tick ledger."""
from pathlib import Path
import csv,gzip,sys
f=Path(sys.argv[1])
with (gzip.open(f,'rt') if f.suffix=='.gz' else f.open()) as stream:
    rows=list(csv.DictReader(stream))
log=[r.split() for r in Path(sys.argv[2]).read_text().splitlines() if r.startswith('chunk ')]
assert rows and log
for key in ['awning','lantern']:
    seq=[(int(s[1]),s[3]) for s in log if s[2]==key]
    print(key,seq)
    first=int(rows[0]['tick'])
    far=int(next(r for r in rows if r['stage']=='10')['tick'])
    back=int(next(r for r in rows if r['stage']=='12')['tick'])
    assert all(int(r[key])>=-1 for r in rows)
    assert any(t<first and e=='load' for t,e in seq)
    if key=='awning':
        assert any(first<t<=far and e=='unload' for t,e in seq)
        assert any(far<t<=back and e=='load' for t,e in seq)
        assert all(r[key]=='-1' for r in rows if r['stage']=='10')
    else:
        assert any(t<far and e=='unload' for t,e in seq)
        assert any(first<t<=far and e=='load' for t,e in seq)
        assert any(far<t<=back and e=='unload' for t,e in seq)
        assert all(r[key]=='-1' for r in rows if r['stage']=='12')
print('station unload and reload witnessed')
