"""Report both transient and persistent height errors before any probe input."""
from pathlib import Path
import gzip,json,sys
base=Path(__file__).resolve().parent

def snapshot(i,folder=base):
    return json.loads((folder/f't{i}.json').read_text(encoding='utf-8'))

def entry(n,folder=base):
    with gzip.open(folder/f't{n}.txt.gz','rt',encoding='utf-8') as f:
        rows=[line.split()[2:] for line in f if line.strip()]
    find=lambda key:[e[1:] for e in rows if e[0]==key]
    origin=snapshot('71')
    end=snapshot(n,folder)
    y0=origin['pos'][1]
    print('T'+n,'expected',y0)
    passed=True
    for key,count in [('entry',125),('arrival',105)]:
        a=find(key)
        assert [int(v[0]) for v in a]==list(range(1,count+1))
        y=[float(v[2].rstrip(',')) for v in a]
        ticks=[i for i,h in enumerate(y,1) if abs(h-y0)>.1]
        print(key,'min',min(y),'at',1+y.index(min(y)),'off deck',len(ticks),'last',y[-1])
        passed &= not ticks
    print('notices',find('notice')[:4])
    print('checks',find('FAIL')[:3])
    server=find('entry')
    assert server[-1][4:6]==['true','true']
    if not find('trim'):
        assert not find('RMB') and not find('arrive') and not find('order')
        assert find('FAIL') and 'old berth' in ' '.join(find('FAIL')[0])
        for data in (origin,end):
            data.pop('time');data.pop('pos')
            data['wheel']['contents'].pop('Clock');data['press']['contents'].pop('Time')
        assert origin==end
        print('Stopped at height guard, no inputs, inventory unchanged')
        return False
    return passed

if __name__=='__main__':
    for n in sys.argv[1:] or ['72']:
        print('Cold entry:',entry(n))
