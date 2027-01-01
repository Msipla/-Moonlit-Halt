"""Audit a real change of quota away from the lighthouse. The pier may be out of view."""
import gzip,json,sys,math
from pathlib import Path
from itertools import groupby

root=Path(__file__).resolve().parent
def report(label,values):
    data=sorted(values)
    if not data:return
    indexes=[math.ceil(len(data)*p)-1 for p in (.50,.95,.99,1)]
    print(label,len(data),'median / p95 / p99 / max ms',*(round(data[j]/1e6,3) for j in indexes),
          '>250ms',sum(x>250000000 for x in data))
def timing(data):
    starts,ends=data('start'),data('end')
    print('Renderer',data('renderer'))
    end={int(k):int(v) for k,v in ends}
    for label,active in [('startup',False),('route',True)]:
        for key,bound in [('frame',164),('start',int(data('trim')[0][0]))]:
            times=[(int(k),int(t)) for k,t in data(key) if (int(k)>=bound)==active]
            report(label+' '+key,(b-a for (_,a),(_,b) in zip(times,times[1:])))
            if key=='start':
                report(label+' tick',(end[k+1]-t for k,t in times if k+1 in end))
def replay(n,trace=False):
    with gzip.open(root/f't{n}.txt.gz','rt',encoding='utf-8') as f:
        events=[r.split()[2:] for r in f if r.strip()]
    data=lambda key:[r[1:] for r in events if r[0]==key]
    def runs(rows,i):
        return [(v,int(next(g)[0])) for v,g in groupby(rows,key=lambda p:p[i])]
    read=lambda key:json.loads((root/(key+'.json')).read_text(encoding='utf-8'))
    trip,holds=data('trim'),data('cargo')
    print('Failures',data('FAIL')[:5])
    print('Length',len(trip),'ticks',trip[0][0],trip[-1][0])
    timing(data)
    for idx,label in [(1,'signal'),(2,'bridge'),(3,'shore'),(4,'ship'),(6,'offhand'),(8,'torch'),(9,'dish'),(10,'coal')]:
        print(label,runs(holds,idx)[:14])
    for idx,label in [(10,'aboard'),(12,'feet'),(14,'sealed'),(18,'cruise'),(19,'docked')]:
        print(label,runs(trip,idx)[:14])
    pos=[(float(r[4]),float(r[6])) for r in trip]
    length=sum(math.dist(a,b) for a,b in zip(pos,pos[1:]))
    error=math.dist(pos[0],pos[-1])
    print('xz',round(length,6),'return',round(error,6),'peak',round(max(math.dist(p,pos[0]) for p in pos),6))
    print('off ground',[(r[0],r[20]) for r in trip if r[12]!='true'][:8])
    assert len(holds)==len(trip)>1200
    away = n=='90'
    if away:
        assert 527<length<528 and .52<error<.54
        assert [v for v,t in runs(holds,1)]==['2','1','0','-1','0','1','2']
        missing=[int(c[0]) for c in holds if c[1]=='-1']
        assert missing==list(range(22133,24881))
        assert all((c[1]=='-1')==(c[i]=='-1') for c in holds for i in [3,8,9,10])
        assert read('away/marks87')=={'Mooring0':[0,0,-32]}
        assert read('away/marks90')=={'Mooring0':[0,0,-32],'Mooring1':[0,0,-120]}
        assert [r[-1] for r in data('OK') if r[0]=='started']==['z=-208}','z=-296}','z=-384}','z=-120}']
        assert data('spawn')==[['512,','71,','4']]
        chunks={(str(x),str(z)) for x in range(3) for z in (-7,-6)}
        port=data('port')
        for kind in ['in','out']:
            assert {(x,z) for t,k,x,z in port if k==kind}==chunks
        assert len(port)==12 and not any(int(trip[0][0])<=int(r[0])<=int(trip[-1][0]) for r in port)
        print(len(missing),'unreadable samples, NO unload during voyage')
    else:
        assert length>160 and error<.12
        assert [v for v,t in runs(holds,1)]==['2','1','0','1','2']
        assert all(row[3]!='-1' for row in holds)
    legs=4 if away else 2
    assert all(row[14]=='true' for row in (trip[0],trip[-1]))
    assert [v for v,t in runs(trip,14)]==['true']+['false','true']*4
    assert read('ship'+n)['mode']==0 and read('ship'+n)['door 2']['Properties']['open']=='false'
    assert all(row[5]=='2' and row[6]=='2' for row in holds if int(row[0])>=runs(holds,6)[-1][1])
    assert [v for v,t in runs(trip,19)]==['true']+['false','true']*legs
    for i,(r,c) in enumerate(zip(trip,holds)):
        assert r[0]==c[0] and int(r[0])==int(trip[0][0])+i
        assert r[2]=='SEA' and r[11]=='false' and r[13]=='20.0'
        assert r[16:18]==['5','1']
        if r[18]=='true':assert r[10]=='true' and c[2]=='0'
        assert int(c[5])+int(c[7])==2
        if c[3]!='-1':assert int(c[3])+int(c[4])==2
    assert [v for v,t in runs(trip,10)]==(['false','true'] if away else ['false','true','false'])
    assert [v for v,t in runs(holds,2)]==['2','-1','0','-1','2']
    assert [v for v,t in runs(trip,18)]==['false']+['true','false']*legs
    assert [v for v,t in runs(holds,6)]==['1','2']
    click,=[int(r[0]) for r in data('RMB') if 'link_rule' in r]
    action=next(i for i,r in enumerate(trip) if int(r[1])>=click)
    print('rule client tick',click,'nearest sample',trip[action][0],trip[action][18:20],
          'displacement',round(math.dist(pos[action],pos[0]),4))
    assert math.dist(pos[action],pos[0])>60
    assert read('t'+n)['bridge']['Length']==2
    assert read('shore'+n)['ceiling']==read('shore87')['ceiling']
    assert len((root/f'items{n}.txt').read_text().splitlines())==1
    if n=='88':
        assert data('FAIL')==[['delivery','receipt']]
        assert any('先停稳上船' in ''.join(r) for r in data('notice'))
        assert trip[action][18:20]==['true','false']
        assert all(c[3:5]==['1','1'] for c in holds)
        before,after=read('route87'),read('route88')
        assert after.pop('offhand')==[{'Slot':-106,'id':'minecraft:lantern','Count':2}]
        before.pop('offhand')
        assert before==after
        assert trace,'T88 setting was rejected while moving'
        print('Rejected change, original order intact')
        return
    assert trip[action][18:20]==['false','true']
    if away:
        fail,=data('FAIL')
        assert fail[:2]==['stuck','work'] and holds[action][3]=='-1'
        x,y,z=read('t90')['pos']
        assert abs(x-11.7)<.001 and abs(y-69.92)<.001 and z-.30<-102
        assert all(abs(float(r[7])-11.9332)<.001 and r[12]=='true' for r in trip[-200:])
        assert trace,'T90 delivered but blocked at the barrel on the way ashore'
    else:
        assert not data('FAIL')
    assert any('船桶补到2件就停' in ''.join(r) for r in data('notice'))
    ship=runs(holds,4)
    assert [v for v,t in ship]==['1','2']
    moment=ship[1][1]-int(trip[0][0])
    assert holds[moment-1][3]=='1' and holds[moment][3]=='0' and holds[moment][1]=='2'
    assert trip[moment][18:20]==['false','true'] and moment>0
    old,stop=read('route87'),read('route'+n)
    for k in ('owner','barrels_match','routed','offsets','ship_block'):
        assert old[k]==stop[k]
    assert old['quota']=={'id':'minecraft:lantern','Count':1} and stop['quota']=={'id':'minecraft:lantern','Count':2}
    assert not stop['quay_items'] and stop['ship_items']==[{'id':'minecraft:lantern','Count':2,'Slot':0}]
    assert stop['offhand']==[{'id':'minecraft:lantern','Count':2,'Slot':-106}]
    assert ship[1][1]==runs(holds,1)[-1][1] and holds[moment][2]=='0'
    # Compare the two readable segments. Do not infer shore inventory during the gap.
    holds=[c for c in holds if c[3]!='-1']
    assert [v for v,t in runs(holds,3)]==['1','0']
    assert [v for v,t in runs(holds,8)]==['0','1']
    assert [v for v,t in runs(holds,9)]==['5','4','5','6','7','8']
    assert [v for v,t in runs(holds,10)]==['1','0']
    assert ship[1][1]<runs(holds,8)[1][1]==runs(holds,9)[1][1]<runs(holds,10)[1][1]
    store=read('shore'+n)['cabinet']
    assert [cell['data']['Items'] for cell in store]==[
        [],[{'Slot':4,'id':'minecraft:torch','Count':1}],
        [{'Slot':3,'id':'minecraft:torch','Count':8}],[],[]]
    assert store[2]['data']['Clips']==8
    player=read('t'+n)['player']
    assert sum(s['Count'] for s in player if s['id']=='minecraft:torch')==5
    assert sum(s['Count'] for s in player if s['id']=='minecraft:lantern')==2
    print('Quota changed, one delivery after return')

if __name__=='__main__':
    for number in sys.argv[1:]:
        if number.isdigit():replay(number,'--trace' in sys.argv[1:])
