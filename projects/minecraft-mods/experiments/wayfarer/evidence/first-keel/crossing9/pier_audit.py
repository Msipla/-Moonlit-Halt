"""Verify cold-reload traces and, optionally, the closed copies. Python 3, nbtlib for disk."""
from pathlib import Path
import sys
def trial(path,fixed):
    lines=Path(path).read_text().splitlines()
    assert 'PASS cold start' in lines and 'PASS one after opening' in lines and 'PASS second order received' in lines
    issues=[line for line in lines if line.startswith('FAIL')]
    if fixed:
        assert issues==[] and 'PASS merge first / front 0 back 2' in lines
    else:
        assert issues==['FAIL merge first / front 1 back 1']
    rows=[line.split() for line in lines if line.startswith('audit ')]
    assert rows
    last=int(rows[0][1])-1
    stages={}
    for _,t,part,src,dst,status in rows:
        t,part,src,dst=map(int,(t,part,src,dst))
        assert t==last+1
        last=t
        assert min(src,dst)>=0 and src+dst==(0 if part<23 else 1 if part<27 else 2)
        if part<26:assert dst==0
        states=stages.setdefault(part,[])
        if not states or status!=states[-1]:states.append(status)
    assert list(stages)==list(range(21,28))
    expect='ENOUGH STOCK BLOCKED SPACE BARRELS ENOUGH ENOUGH'.split()
    for part,flag in enumerate(expect,21):
        assert stages[part][-1]==flag
        assert ('MOVED' in stages[part])==(part>=26)
    display=[line for line in lines if line.startswith('display ')]
    assert all('lamp=true running=false' in s for s in display)
    assert [s.split()[1] for s in display]==expect[1:]
    assert all('warning=已制动' in s for s in display[:3])
    print(Path(path).name,len(rows),'ticks',stages)
    print('merge check', 'pass' if fixed else 'failed as expected')
def disk(root,fixed):
    from portsaved_core import read
    import nbtlib
    def tile(x,y,z):
        return next(v for v in read(root,x//16,z//16) if tuple(int(v[k]) for k in 'xyz')==(x,y,z))
    quay=tile(12,70,-15)
    deck=tile(-28669943,121,12290064)
    assert not quay['Items']
    bread={int(v['Slot']):int(v['Count']) for v in deck['Items'] if str(v['id'])=='minecraft:bread'}
    assert bread==({26:2} if fixed else {1:1,26:1})
    def torches(items):
        return sum(int(v['Count']) for v in items if str(v['id'])=='minecraft:torch' and '白桅 · 夜泊' in str(v['tag']['display']['Name']))
    player=nbtlib.load(root/'level.dat')['Data']['Player']
    assert torches(deck['Items'])==torches(player['Inventory'])==7
    assert sum(int(v['Count']) for v in player['Inventory'] if str(v['id'])=='minecraft:bread')==2
    d=tile(-28669943,121,12290061)
    q=tile(12,70,-18)
    assert 'Delivery' not in d and 'Delivery' not in q
    assert list(d['Freight']['Seal'])==list(q['Freight']['Target'])
    assert d['Freight']['Request']['id']=='minecraft:bread' and d['Freight']['Request']['Count']==2
    print(root.name,'bread',bread,'sample 2, named torches 7 + 7, matching seal, transient state not saved')
if __name__=='__main__':
    assert len(sys.argv) in (3,5)
    for i in range(2):
        trial(sys.argv[1+i],bool(i))
        if len(sys.argv)==5:disk(Path(sys.argv[3+i]),bool(i))
