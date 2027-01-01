"""Pair native and fallback results by query, not by end-of-client callback number."""
import gzip,sys,math
from collections import Counter
from pathlib import Path
here=Path(__file__).resolve().parent

def sample(name):
    def read(suffix):
        with gzip.open(here/(name+suffix+'.txt.gz'),'rt') as f:return [s.split() for s in f if s.strip()]
    events=read('')
    orig=[r for r in events if r[0]=='origin']
    last=[r for r in events if r[0]=='after']
    assert orig and len(orig)==len(last)
    print(name,'query count',len(orig),'first entity tick',orig[0][1])
    native=[]; hidden=[]; restored=[]; pending=None; aft=None
    for r in events:
        if r[0]=='origin':
            assert pending is None
            pending=r
        elif r[0]=='after':
            assert pending and r[1]==pending[1]
            n=int(r[1])
            present,mask=(v=='true' for v in pending[2:])
            assert mask==(32<=n<44) and (r[2]=='true')==(present and not mask)
            if not present:native.append(n)
            if present and mask:hidden.append(n)
            if r[2]=='false' and r[3]=='true':
                assert r[4:10]==['false','true','3','true','true','true']
                assert abs(float(r[11])-121)<1e-5 and all(float(v)<1e-8 for v in r[13:15])
                restored.append(n)
            if mask:aft=r
            pending=None
        elif r[0]=='arrival' and aft:
            print('at entity tick',aft[1],'raw/out/done/held/ship/tread/support/aboard',*aft[2:10],
                  'client sample',r[1],'feet Y',r[3].rstrip(','))
            aft=None
    assert not pending
    print('naturally absent',native,'masked non-empty',hidden,'restored',restored)
    if name=='Ghost24':
        assert hidden==list(range(32,44)) and not restored
        assert last[0][4:10]==['false','true','3','true','false','true']
        assert abs(float(last[0][11])-121)<1e-5
        assert len([r for r in events if r[0]=='FAIL' and 'stop' in r])==1
    if name=='Rail24':
        assert hidden==restored==[39,40,41,42,43] and not native
        assert not any(r[0]=='FAIL' for r in events)
        assert [r[1] for r in events if r[0]=='OK']==['ashore','aboard','ashore']
        assert all(abs(float(r[3].strip(','))-69.92)<1e-5 for r in events if r[0] in ('arrival','entry'))
    marks=read('-times')
    stacks=read('-stacks')
    assert len(marks)==360 and stacks
    pairs=list(zip(marks[::2],marks[1::2]))
    assert all(s[0]=='start' and e[0]=='end' and int(s[1])+1==int(e[1]) for s,e in pairs)
    s,e=max(pairs,key=lambda t:int(t[1][2])-int(t[0][2]))
    inside=[r for r in stacks if int(s[2])<=int(r[0])<int(e[2])]
    print('first 180, peak tick',s[1],'wall ms',round((int(e[2])-int(s[2]))/1e6,3),
          'thread CPU ms',round((int(e[3])-int(s[3]))/1e6,3),'samples',len(inside))
    def tag(r):
        flags=[k for k,name in [('dry','wayfarer.Drive.dry'),('fluid','collectShipFluidPush')] if any(name in f for f in r[3:])]
        return '+'.join(flags) or 'other'
    print('sample counts',dict(Counter(tag(r) for r in inside)))
    for k in ('dry','fluid'):
        if any(tag(r)==k for r in inside):
            selected=[r for r in inside if tag(r)==k]
            print(k,'getChunk',sum('net.minecraft.class_3215.method_12121' in r for r in selected),
                  'states',dict(Counter(r[2] for r in selected)))
    print('sample query max ms',round(max(int(r[1])-int(r[0]) for r in stacks)/1e6,3))

if __name__=='__main__':
    for name in sys.argv[1:] or ['Ghost24','Rail24']:sample(name)
