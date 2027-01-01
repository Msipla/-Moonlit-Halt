"""Compare identical return save copies from the first recorded server tick, including the next ticks."""
import sys
from pathlib import Path
sys.path.insert(0,str(Path(__file__).resolve().parent.parent/'entry'))
from entry import records


def report(name):
    times=records(name+'-times.txt'+suffix)
    log=records(name+'.txt'+suffix)
    marks={int(r[1]):int(r[2]) for r in times if r[0]=='start'}
    boundaries={int(r[1])-1:int(r[2]) for r in times if r[0]=='end'}
    assert len(marks)==180 and min(marks)==10600
    start=marks[10600]
    ms=lambda t:round((t-start)/1e6,3)
    print(name,'ms from server START 10600')
    for e in log:
        if e[0]=='lead':print('arm',e[1:4],ms(int(e[4])),ms(int(e[5])))
        if e[0]=='visible' and int(e[1])<5:print('visibility',e[1:5],ms(int(e[5])))
    arm,=[e for e in log if e[0]=='lead']
    joined=int(arm[2])-1
    assert marks[joined]<=int(arm[4])<=boundaries[joined]
    print('JOIN during START',joined,'first visible relative to JOIN ms',
          round((int(next(r[5] for r in log if r[0]=='visible' and r[3]=='true'))-int(arm[4]))/1e6,3))
    for t in sorted({joined-1,joined,joined+1,joined+2,joined+3,10620,10640,10660,10700}):
        print(t,'start',ms(marks[t]),'inside',round((boundaries[t]-marks[t])/1e6,3),
              'until next START',round((marks[t+1]-marks[t])/1e6,3))
    frame=int(next(r[2] for r in log if r[0]=='frame'))
    print('first frame',ms(frame),'relative to JOIN',round((frame-int(arm[4]))/1e6,3))
    print('maximum interval',round(max(marks[t+1]-marks[t] for t in range(10600,10700))/1e6,3))
    print('entry ground, aboard',
          next((r[1] for r in log if r[0]=='entry' and r[5]=='true'),'none'),
          next((r[1] for r in log if r[0]=='entry' and r[6]=='true'),'none'))
    print('entry lowest feet',min(float(r[3].strip(',')) for r in log if r[0]=='entry'))


if __name__=='__main__':
    for world in sys.argv[1:]:
        suffix='.gz' if Path(world+'.txt.gz').exists() else ''
        report(world)
