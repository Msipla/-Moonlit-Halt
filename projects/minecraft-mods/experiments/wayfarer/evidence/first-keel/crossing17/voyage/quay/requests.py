"""Convert the origin-relative shipyard chunk and measure only traced server requests."""
from pathlib import Path
import sys
sys.path.insert(0,str(Path(__file__).resolve().parent.parent/'entry'))
from entry import records


def report(requests,timing):
    bounds=records(timing)
    calls=records(requests)
    assert calls[-1][0]=='calls'
    print('requests observed',calls[-1][1],'recorded if pending or >= 1 ms',len(calls)-1)
    for row in calls[:-1]:
        assert row[0]=='get'
        tick,x,z=map(int,row[1:4])
        begin,decision,end=map(int,row[9:12])
        i=next(i for i,mark in enumerate(bounds) if mark[0]=='start' and int(mark[1])==tick)
        start,finish,following=[int(a[2]) for a in bounds[i:i+3]]
        assert start<=begin<=end<=following
        print('tick',tick,'coords',x,z,'keel-relative lower X,Z',16*x-(-28669952),16*z-12290048)
        print('wanted, load, holder visible, best status, hasChunk',row[4:9])
        print('future status -1 no future, 0 pending, 1 ready',row[12],'returned',row[13],'depth',row[14])
        print('wall ms START to END, END to next START',round((finish-start)/1e6,3),round((following-finish)/1e6,3))
        print('relative begin/end ms',round((begin-start)/1e6,3),round((end-start)/1e6,3))
        print('request ms',round((end-begin)/1e6,3),'after future sample',round((end-decision)/1e6,3) if decision else None)
        print('ship fluid caller',any('collectShipFluidPush' in s for s in row[15:]))


if __name__=='__main__':
    report(*sys.argv[1:])
