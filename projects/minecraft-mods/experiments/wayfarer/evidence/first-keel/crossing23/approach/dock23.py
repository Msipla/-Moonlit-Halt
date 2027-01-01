"""Recheck A's pilot trace against the closed world, including D's LastKeel and the original meal."""
import gzip,json,math,sys
from pathlib import Path
import nbtlib

base=Path(__file__).resolve().parent
sys.path[:0]=[str(base/'../../crossing17/voyage'),str(base/'../../crossing14/garden')]
from manifest17 import block,check
from door_disk import state,chunk
from tide_check import clock

def decode(q):
    def signed(x,n):
        m=1<<(n-1)
        return (x+m)%(m*2)-m
    return signed(q>>38,26),signed(q,12),signed(q>>12,26)


def persisted(root):
    pipeline=nbtlib.load(root/'data/vs_ship_data.dat')['data']['vs_pipeline'].tobytes()
    ship,=[s for s in json.loads(pipeline)['ships'] if s['id']==3]
    return ship['transform']


def keel_position(root):
    """Rotate the actual keel centre about the VS pivot, then translate."""
    pose=persisted(root)
    def vec(key,axes='xyz'):
        return tuple(pose[key][k] for k in axes)
    centre=vec('shipPositionInWorldCoordinates')
    pivot=vec('shipPositionInShipCoordinates')
    scale=vec('shipCoordinatesToWorldCoordinatesScaling')
    keel=(-28669951.5,119.5,12290048.5)
    delta=tuple((p-q)*s for p,q,s in zip(keel,pivot,scale))
    rotation='shipCoordinatesToWorldCoordinatesRotation'
    axis=vec(rotation)
    w=pose[rotation]['w']
    assert abs(sum(k*k for k in axis)+w*w-1)<1e-6
    def cross(a,b):
        return tuple(a[i-2]*b[i-1]-a[i-1]*b[i-2] for i in range(3))
    turn=cross(axis,delta)
    again=cross(axis,turn)
    return tuple(c+d+2*(w*t+u) for c,d,t,u in zip(centre,delta,turn,again))


def disk(root,stone):
    content=check(root,0)
    for region in (root/'entities').glob('r.*.*.mca'):
        with region.open('rb') as f:
            for index in range(1024):
                assert not any(e['id']=='minecraft:item' for e in (chunk(f,index) or {}).get('Entities',[]))
    keel=block(root,-28669952,119,12290048)
    assert state(root,0,82,0)['Name']==('minecraft:stone' if stone else 'minecraft:air')
    route=lambda key:[decode(int(t))[::2] for t in keel.get(key,[])]
    dest=tuple(float(keel['Return'+k]) for k in ['X','Z','Heading'])
    pos=persisted(root)['shipPositionInWorldCoordinates']
    centre=pos['x'],pos['z']
    print('centre',centre,'target',dest,'home',route('ReturnTrack'),'draft',route('UnfinishedStops'))
    return content,centre,dest,route('ReturnTrack'),route('UnfinishedStops')


def trial(source,root,log,stone):
    before,start,goal,home,draft=source
    stock,end,berth,track,left=disk(root,stone)
    assert stock==before
    fix,=nbtlib.load(root/'data/wayfarer_last_keel.dat')['data']['Fixes']
    assert tuple(fix['Captain'])==stock[1] and fix['Dimension']=='minecraft:overworld'
    point=decode(int(fix['Keel']))
    exact=keel_position(root)
    print('last known keel',point,'projected from disk',tuple(round(u,6) for u in exact))
    assert point==tuple(map(math.floor,exact))
    with gzip.open(log,'rt') as f:
        lines=[s.split() for s in f if s.strip()]
    rows=lambda name:[r[1:] for r in lines if r[0]==name]
    assert not rows('FAIL') and ['locked'] in rows('OK') and ['still','parked'] in rows('OK')
    assert (['cleared'] in rows('OK'))!=stone
    assert rows('action')==[['261','确认靠泊','true','true']]
    assert len(rows('press'))==3 and all(x[-1]=='true' for x in rows('press'))
    sea=rows('sea')
    tips=rows('tip')
    assert len(sea)>=500 and [x[0] for x in sea]==[x[0] for x in tips]
    assert all(int(b[0])==int(a[0])+1 for a,b in zip(sea,sea[1:]))
    assert all(x[5]==str(stone).lower() for x in tips)
    first,last=int(sea[0][0]),int(sea[-1][0])
    frames=[r for r in lines if r[0]=='frame']
    starts=[r for r in lines if r[0]=='start']
    clock('frame',frames)
    clock('server START',starts)
    clock('frame during observed steps',[r for r in frames if int(sea[0][1])<=int(r[1])<=int(sea[-1][1])])
    clock('server START during observed ticks',[r for r in starts if first<=int(r[1])<=last])
    feet=tuple(map(float,nbtlib.load(root/'level.dat')['Data']['Player']['Pos']))
    assert math.dist(feet,tuple(map(float,sea[-1][18:21])))<.001
    assert all(x[9]=='true' and float(x[10])==20 and x[15:18]==['1']*3
               and abs(float(x[19])-69.92)<.001 for x in sea)
    assert all(x[11:13]==['false','true'] for x in sea if int(x[1])<277)
    assert sea[-1][12]=='true' and math.dist(end,tuple(map(float,sea[-1][2:5:2])))<.001
    pos=lambda r:(float(r[2]),float(r[4]))
    peak=max(math.dist(start,pos(r)) for r in sea)
    error=math.dist(goal[:2],end)
    notices=sorted({' '.join(r[3:]) for r in rows('stop')})
    print('samples',len(sea),'cruise',sum(x[11]=='true' for x in sea),'peak travel',round(peak,6),
          'error',round(error,6),'messages',notices)
    print('max vertical drift',max(abs(float(r[3])-float(sea[0][3])) for r in sea),
          'final speed',float(sea[-1][5]))
    if stone:
        assert max(abs(float(r[3])-float(sea[0][3])) for r in sea)<1e-7
        assert peak<.001 and all(pos(x)==pos(sea[0]) and float(x[5])<2e-7 for x in sea)
        assert (berth,track,left)==(goal,home,draft) and max(float(t[4]) for t in tips)<-2
        assert any(s.startswith('船尾受阻') for s in notices)
    else:
        assert error<.02 and not left and track==[(0,-31),(0,-34)] and math.dist(berth[:2],start)<.001
        assert float(sea[-1][5])==0 and any(s.startswith('抵达') for s in notices)


if __name__=='__main__':
    source=disk(Path(sys.argv[1]),True)
    assert source[-2:]==([(0,-47),(0,-31)],[(0,-31)])
    for name in sys.argv[2:]:
        root=Path(name)
        assert root.name in ('Hold23','Clear23')
        trial(source,root,base/(root.name+'.txt.gz'),root.name=='Hold23')
