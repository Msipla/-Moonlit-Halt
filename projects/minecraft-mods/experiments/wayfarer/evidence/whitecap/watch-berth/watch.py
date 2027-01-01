"""Replay the player observations. Tick numbers in the first column of 'watch'
are client counters, not consecutive integrated-server ticks."""
from pathlib import Path
from itertools import groupby
from math import dist
import gzip,sys
base=Path(__file__).resolve().parent

def watch(n):
    with gzip.open(base/f't{n}.txt.gz','rt',encoding='utf8') as f:
        lines=[s.split()[2:] for s in f if s.strip()]
    errors=[s[1:] for s in lines if s[0]=='FAIL']
    if n=='44':
        assert errors==[x.split() for t in ('370','788') for x in ('travel '+t,'posts 3 '+t,'posts 9 '+t)],errors
    else:
        assert not errors,errors[:5]
    rejected=[s for s in lines if s[0]=='notice' and '固定结构发生变化' in s[2]]
    if n=='47':
        assert ['OK','fixed','961','errors=0'] in lines
        assert [s[2] for s in lines if s[:2]==['OK','control']]==['start','rotate','reverse','protected']
        assert len(rejected)==1 and int(rejected[0][1])>1090
    elif n=='44':assert len(rejected)==2
    assert any(s[0]=='blueprint' and s[-1]=='blocks=4771' for s in lines)
    assert [s[1] for s in lines if s[0]=='RMB']==['436','820']
    survey=[s for s in lines if s[0]=='room']
    assert len(survey)==2 and survey[0][-1]=='weight=112'
    if n=='40':
        assert '暗海晶石' in survey[1][2] and survey[1][-1]=='weight=0'
    else:
        assert all(s[2:4]==['null','null'] and s[-1]!='weight=0' for s in survey)
        expected={'started':2,'light':4}
        if n=='47':expected.update(travel=2,posts=4)
        for key,total in expected.items():
            ok=[s for s in lines if s[:2]==['OK',key]]
            assert len(ok)==total,ok
            if key=='light':assert all(int(s[3])<9<=int(s[4]) for s in ok)
    a=[s[1:] for s in lines if s[0]=='watch']
    assert [int(r[0]) for r in a]==list(range(169,1051))
    assert all(int(r[1])<=int(q[1]) for r,q in zip(a,a[1:]))
    assert all(r[9]==r[10] and r[11]=='true' and r[15:]==['true','true','true','20.0'] for r in a)
    def xyz(s):return tuple(map(float,s[12:15]))
    settled=[]
    groups=[list(g) for _,g in groupby(a,key=lambda s:s[9])]
    assert len(groups)==5
    for sign,sleep,morning in zip((1,-1),groups[1::2],groups[2::2]):
        assert all(s[9]=='true' and float(s[12])*sign>3 and s[3:9]==['1111','00','2']*2 for s in sleep)
        assert int(morning[0][2])%24000<100 and int(morning[0][2])>int(sleep[-1][2])
        # STOP_SLEEPING queues CabinRest's return as a separate server task.
        returned=next(i for i,r in enumerate(morning) if dist(xyz(a[0]),xyz(r))<.01)
        print("wake delay observed",int(morning[returned][1])-int(morning[0][1]),"server ticks")
        assert int(morning[returned][1])-int(morning[0][1])<=2
        settled.extend(morning[returned:])
        print(n,'bed/wake',sleep[0][:3],morning[0][:3],xyz(morning[returned]))
    for i in (3,6):
        values=[v for v,g in groupby(a,key=lambda r:' '.join(r[i+1:i+3]))]
        assert values==['11 0']+['01 0','00 0','00 2','10 2','11 2','11 0']*2,values
        for old,new in zip(a,a[1:]):
            if old[i+2]=='0' and new[i+2]=='2':assert new[i]=='1111' and new[i+1]=='00'
        assert not any('3' in r[i] for r in a)
    print(n,len(a),'samples',len(set(s[1] for s in a)),'server ticks observed')
    print('max displacement after return',max(dist(xyz(a[0]),xyz(r)) for r in settled))

if __name__=='__main__':
    for n in sys.argv[1:] or ('40','44','47'):watch(n)
