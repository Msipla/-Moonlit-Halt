"""Use the old blocked save as a reference, including the literal tagged item."""
from collections import Counter
import csv
from itertools import groupby
from pathlib import Path
import re
import runpy

here=Path(__file__).resolve().parent
old=here.parent/'return'
slide=runpy.run_path(str(old/'check.py'))
contents,films=slide['contents'],slide['films']

def rows(path):
    with path.open(encoding='utf-8',newline='') as f:
        return list(csv.DictReader(f))

def check(name,ref):
    def text(ext,source=False):
        return ((old if source else here)/((ref if source else name)+ext)).read_text(encoding='utf-8')
    assert text('-actions.txt')==text('-actions.txt',True)
    commands=text('-actions.txt').splitlines()
    log=text('-inputs.txt').splitlines()
    assert [s.split(' ',1)[1] for s in log if re.match(r'^\d+ \d+ ',s)]==commands
    assert not any(' cmd ' in s for s in commands)
    hits=[s for s in log if ' RAY ' in s]
    assert len(hits)==sum(s.endswith(' tap') for s in commands) and all(s.endswith(' SUCCESS') for s in hits)
    data=rows(here/(name+'.csv'))
    base=rows(old/'stuck.csv')[-1]
    ticks=[int(r['world']) for r in data]
    assert ticks==list(range(ticks[0],ticks[-1]+1))
    fields='clips filtered distribute nearest job motion travel port last hopper tray wheel box bag'.split()
    for field in fields:
        assert data[0][field]==base[field]
        assert slide['series'](data,field)==slide['series'](rows(old/(ref+'.csv')),field),field
    for r in data:
        assert r['mode']=='survival' and float(r['hp'])==20
        stock=sum((contents(r[k]) for k in ('tray','wheel','box','bag','hopper')),Counter())
        assert stock==Counter(coal=65,stick=3,岩炭=1,船煤=2,iron_nugget=2,link_rule=1,cobblestone=1536)
    changes=[(r['world'],k) for k,rs in groupby(data,lambda r:(r['job'],r['clips'],r['tray'],r['bag'])) for r in [next(rs)]]
    assert changes[-1][1]==('IDLE','7','-',base['tray']+base['bag'])
    assert re.sub(r'Clock: \d+L','*',text('-disk.txt'))==re.sub(r'Clock: \d+L','*',text('-disk.txt',True))
    assert 'ground items in 3x3 chunks 0' in text('-world.txt')==text('-world.txt',True)
    n=len(rows(here/(name+'-frames.csv')))
    print(name,len(ticks),ticks[0],ticks[-1],changes)
    films(name+'-frames.csv',n,[(name,0,n-1)],here)

if __name__=='__main__':
    check('pocket19','pocket')
