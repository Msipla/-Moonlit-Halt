"""Cross-check an old stop at the outer edge of the gangway. Read-only, optional save directories."""
import sys,hashlib,gzip,math
from pathlib import Path
here=Path(__file__).resolve().parent
sys.path.insert(0,str(here/'../../crossing23/approach'))
sys.path.insert(0,str(here.parent))
from clocks24 import cost
from dock23 import block,chunk,state,keel_position,decode,clock,persisted,nbtlib
k=(-28669952,119,12290048)
barrel=(12,70,-103)
def local(root,feet):
    tr=persisted(root)
    q=tr['shipCoordinatesToWorldCoordinatesRotation']
    vec=tuple(q[c] for c in 'xyz')
    assert all(tr['shipCoordinatesToWorldCoordinatesScaling'][i]==1 for i in 'xyz')
    delta=tuple(a-b for a,b in zip(feet,keel_position(root)))
    def cross(v):
        return tuple(vec[i-2]*v[i-1]-vec[i-1]*v[i-2] for i in range(3))
    s=cross(delta)
    return tuple(.5+d+2*(u-q['w']*v) for d,u,v in zip(delta,cross(s),s))

def read(root,source=False):
    data=nbtlib.load(root/'level.dat')['Data']
    p=data['Player']
    assert not p['playerGameType'] and p['Health']==20
    feet=tuple(map(float,p['Pos']))
    pose=local(root,feet)
    last=int(p.get('LastShipId',-1))
    gangway=block(root,*k)['WayfarerGangway']
    assert decode(int(gangway['Root']))==(9,1,17) and gangway['Length']==2 and gangway['Side']==3
    for i in (1,2):
        b=state(root,k[0]+9+i,k[1]+1,k[2]+17)
        assert b['Name']=='wayfarer:gangway_step' and b['Properties']['section']==str(i)
        assert b['Properties']['facing']=='east'
    assert state(root,*barrel)['Name']=='minecraft:barrel'
    assert not block(root,*barrel)['Items'] and state(root,14,73,-103)['Name']=='minecraft:lantern'
    def lanterns(stacks):return sum(int(i['Count']) for i in stacks if i['id']=='minecraft:lantern')
    assert lanterns(p['Inventory'])==lanterns(block(root,k[0]+9,121,k[2]+16)['Items'])==2
    print(root.parent.name,'closed at',int(data['Time']),hashlib.sha256((root/'level.dat').read_bytes()).hexdigest())
    print('world',feet,'local',pose,'vy',float(p['Motion'][1]),'ground',bool(p['OnGround']),'ship',last)
    if source:
        saved=tuple(float(p['RelativeShip'+c])-offset for c,offset in zip('XYZ',k))
        assert last==3 and math.dist(saved,pose)<1e-6
        assert 11<pose[0]<12 and 17<pose[2]<18 and abs(pose[1]-2)<.0001
        assert abs(feet[0]+.3-barrel[0])<1e-6 and feet[2]-.3<barrel[2]+1
        print('tread remaining east',12-pose[0],'min body z',feet[2]-.3,
              'distance to clear south',barrel[2]+1-feet[2]+.3)
    return feet,last


def pos(row):return tuple(float(v.strip('(),')) for v in row[2:5])
def replay(path):
    with gzip.open(path,'rt') as f:events=[s.split() for s in f if s.strip()]
    def rows(k):return [r for r in events if r[0]==k]
    print(path.name)
    for k,n in [('entry',125),('arrival',105)]:
        track=rows(k)
        assert len(track)==n and list(map(lambda t:int(t[1]),track))==list(range(1,n+1))
        changes=[int(r[1]) for r in track if abs(pos(r)[1]-69.92)>.01]
        print(k,len(track),'first drop over .01',changes[:1],'max drop',round(69.92-min(pos(r)[1] for r in track),6))
        print(k,'last',*track[-1][1:])
        grounded=next((int(r[1]) for r in track if r[5]=='true' and (k=='arrival' or r[6]=='true')),None)
        print(k,'first grounded (server also aboard)',grounded)
        if path.name=='Edge24.txt.gz':
            assert not changes and max(abs(pos(r)[1]-69.92) for r in track)<1e-5
            assert grounded==(19 if k=='arrival' else 53)
    print('failures',rows('FAIL')[:3],'steps',[r[2] for r in rows('arrive')],rows('OK'))
    for k in ('frame','start'):clock(k,rows(k))
    cost(events)
    if path.name=='Edge24.txt.gz':
        assert not rows('FAIL') and len(rows('done'))==1
        assert [r[2] for r in rows('arrive')]=='step work hall lane lip deck turn quay hall2'.split()
        assert [r[1] for r in rows('OK')]==['ashore','aboard','ashore']
        assert len(rows('edge'))==len(rows('trim'))==len(rows('cargo'))==503
    if rows('edge'):
        coords=[tuple(map(float,r[2:])) for r in rows('edge')]
        opening=[minz for x,z,minz in coords if x>11.7+1e-5 and x<13.3]
        print('passing the barrel n, southern clearance',len(opening),min(opening)+102 if opening else None)
        if path.name=='Edge24.txt.gz':assert len(opening)==55 and min(opening)+102>.135
        t=rows('trim')
        assert all(a[1]==b[1]==c[1] for a,b,c in zip(t,rows('edge'),rows('cargo'),strict=True))
        assert all(int(b[1])-int(a[1])==1 for a,b in zip(t,t[1:]))
        print('trim',len(t),'y range',min(float(r[21]) for r in t),max(float(r[21]) for r in t))
        assert all(r[4]==r[20]=='true' and r[19]==r[12]=='false' and float(r[14])==20 for r in t)
        assert all(r[2:9]==['2','2','0','2','2','2','0'] for r in rows('cargo'))

if __name__=='__main__':
    for i,d in enumerate(sys.argv[1:]):read(Path(d),i==0)
    for path in sorted(here.glob('*24.txt.gz')):replay(path)
