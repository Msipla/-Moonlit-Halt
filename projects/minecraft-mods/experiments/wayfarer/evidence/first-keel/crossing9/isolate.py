"""Repeatable review of pre-departure server ticks, separate from the render clock."""
import csv,gzip,sys
from pathlib import Path
for name in sys.argv[1:]:
    p=Path(name)
    with (gzip.open(p,'rt') if p.suffix=='.gz' else p.open()) as f:
        tick=0
        past=None
        records=[]
        for r in csv.DictReader(f):
            if r['event']=='start':
                assert past==None
                past=(int(r['wall_ns']),int(r['cpu_ns']))
            if r['event']=='end':
                tick+=1
                if past!=None:
                    records.append((tick,(int(r['wall_ns'])-past[0])/1e6,(int(r['cpu_ns'])-past[1])/1e6))
                    past=None
            if tick>=240:break
    assert tick==240
    print(p.name,'tick: wall ms / server CPU ms')
    for i,a,b in records:
        if i in (25,50,108,138) or a>=200:
            print(f'{i}: {a:.2f} / {b:.2f}')
