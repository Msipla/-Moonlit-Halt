"""Judge cold entry separately from the later six waypoint walk on the saved gangway berth."""
import sys
from pathlib import Path
sys.path.insert(0,str(Path(__file__).resolve().parent.parent/'entry'))
from entry import records

def report(path):
    trace=records(path)
    stable=True
    expected=69.92000053686606
    print(path)
    for label,n in [('entry',125),('arrival',105)]:
        rows=[e for e in trace if e[0]==label]
        assert len(rows)==n and [int(e[1]) for e in rows]==list(range(1,n+1))
        assert not any(r[0]=='arrive' and int(r[1])<=n for r in trace)
        y=[float(r[3].rstrip(',')) for r in rows]
        assert all(abs(h)<1024 for h in y)
        stable &= all(abs(h-expected)<=.1 for h in y)
        print(label,'minimum Y',round(min(y),6),'at',1+y.index(min(y)),
              'max error vs saved Y',round(max(abs(h-expected) for h in y),6))
        print('restored height changes >0.2',[(i+1,round(a,5),round(b,5))
               for i,(a,b) in enumerate(zip(y,y[1:]),1) if b-a>.2])
        print('cold', 'FAIL' if any(abs(h-expected)>.1 for h in y) else 'within 0.1')
    print('later crossing samples',sum(r[0]=='cross' for r in trace))

    return stable


if __name__=='__main__':
    import argparse
    cli=argparse.ArgumentParser()
    cli.add_argument('logs',nargs='+')
    cli.add_argument('--require-stable',action='store_true')
    args=cli.parse_args()
    results=[report(path) for path in args.logs]
    if args.require_stable and not all(results):
        raise SystemExit(1)
