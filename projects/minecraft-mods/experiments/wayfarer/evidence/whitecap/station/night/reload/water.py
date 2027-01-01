"""Reconcile the natural entry and the two sides of a rejoin. Times in tide are tick-end samples."""
import gzip,json
from pathlib import Path
root=Path(__file__).resolve().parent

def traces(path):
    with gzip.open(path,'rt',encoding='utf8') as f:
        return [s.split()[2:] for s in f if s.strip()]

def load(path):
    return json.loads(path.read_text(encoding='utf8'))

def leave():
    for n in (100,101,102):
        raw=traces((root if n==102 else root.parent)/f't{n}.txt.gz')
        assert not any(r[0]=='FAIL' for r in raw)
        rows=[r[1:] for r in raw if r[0]=='tide']
        start=next(i for i,r in enumerate(rows) if r[7]=='true')
        drain=next(i for i,r in enumerate(rows) if int(r[6])<300)
        head=next(i for i,r in enumerate(rows) if r[8]=='true')
        assert start>0 and start+5==drain==head-1
        assert [r[6] for r in rows[drain-1:head+1]]==['300','299','298']
        assert rows[drain][8]=='false' and abs(float(rows[drain][3])-66.30962)<1e-5
        assert [int(r[0]) for r in rows]==list(range(int(rows[0][0]),int(rows[-1][0])+1))
        print(n,*(rows[i][0] for i in (start,drain,head)))
    state=load(root/'pose102.json')
    assert state['mode']==0 and not state['ship'] and not state['ground'] and state['health']==20
    assert state['oxygen']==int(rows[-1][6])==292 and state['time']==int(rows[-1][0])+1
    assert state['feet']==list(map(float,rows[-1][2:5]))
    assert [s['Name'] for s in state['column']]==['minecraft:water']*3+['minecraft:air']*2
    assert load(root/'route102.json')==load(root.parent/'route100.json')
    return state

if __name__=='__main__':
    leave()
