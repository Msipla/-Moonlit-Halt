import csv,gzip,sys
from pathlib import Path
for name in sys.argv[1:]:
    with gzip.open(name,'rt') if name.endswith('.gz') else open(name) as f:rows=list(csv.DictReader(f))
    is_client=rows[0]['event']=='client'
    top=float(rows[0]['y'])
    end=[r for r in rows if r['event']!='start' and r['event']!='join']
    print(Path(name).name,'end samples',len(end))
    def state(r):
        return tuple(r[k] for k in ['unloaded','shape','support','ground','retries','crew','staticShip'])
    changes=[(j,r) for j,r in enumerate(end,1) if j==1 or state(r)!=state(end[j-2])]
    print('sample, player tick, y, vy, unloaded, shape, support, grounded, attempts left, crew, stationary')
    for j,r in changes[:18]:
        print(j,r['tick'],round(float(r['y']),5),round(float(r['vy']),5),*(v or '-' for v in state(r)))
    for delta in [.1,1.05,3.0]:
        print('first drop >',delta, next((j for j,r in enumerate(end,1) if top-float(r['y'])>delta),None))
