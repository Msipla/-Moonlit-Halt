"""Only compare requested shipyard chunks to real Fabric load events inside the measured paste."""
from pathlib import Path
import sys,ast,csv,gzip
prefix=sys.argv[1]
with gzip.open(prefix+'-chunks.csv.gz','rt') as f:
    chunks=list(csv.DictReader(f))
actions=Path(prefix+'-actions.txt').read_text()
runs=[s.split(maxsplit=3) for s in actions.splitlines() if s.startswith('YARD ')]
assert [r[1] for r in runs]==['1','2','3']
for _,run,n,pairs in runs:
    points={tuple(p) for p in ast.literal_eval(pairs)}
    loaded={(int(v['x']),int(v['z'])) for v in chunks if v['run']==run}
    assert int(n)==4757 and len(points)==8 and points<loaded
    print(run,'requested',len(points),'also loaded',sorted(loaded-points))
