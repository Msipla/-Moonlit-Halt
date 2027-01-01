"""Compare held jumps from the first forward input. Raw queries are counted before masking."""
import csv,gzip,hashlib,json,math,sys
from pathlib import Path

here=Path(__file__).resolve().parent
fields={
    'arrival':'ns,ticks,paused,retired,done,held2,move2,vx,vy,vz,x2,y2,z2',
    'client':'ns,world,ticks,x,y,z,ground,hp,vy,last,age,ship,core,drive,floor,block,solid,contains,unloaded,status,pilot',
    'depth':'ns,client,ticks,x,y,z,local_x,local_y,local_z,min_y,vx,vy,vz,faces,out_x,out_y,out_z',
    'epoch':'ns,ticks,raw,resolved,ship,generation,changed,retired,exists,removed,supported,contains',
    'index':'ns,ticks,query,nearby,omit',
    'server':'ns,world,ticks,x,y,z,ground,hp,vy,last,age,ship,core,drive,floor,block,solid,contains,unloaded,known,aboard,owner',
    'timer':'wall,ns,world',
    'touch':'ns,ticks,phase,ground,last,age,original,jumping,done',
}
free='56cc283a115d6b743a1c667f3699d5babefefa5845ab539685e9b916a6a470b5'
mask='bfd48b3da25440cf67bab299484c51589e058ae9b78df73538410847f98218db'
original='7eb21966ebf2ab7e53c648ba81cf87314e0cc6a55f7852ad718da00916172fe7'
patch='fea6dfd7fec4ab6f9809d1ed9bfee1ca58669d3d80d26d86a59c739e3fde307d'
world='99035923a6e38eb156b820a10234486911ea2d96982c7bfd42942695e8b9d1c2'

def saved(path):
    import nbtlib
    level=path/'level.dat'
    d=nbtlib.load(level)['Data']
    p=d['Player']
    assert p['playerGameType']==0 and p['Health']==20
    return dict(feet=list(map(float,p['Pos'])),hp=float(p['Health']),ground=bool(p['OnGround']),
                ship=int(p.get('LastShipId',-1)),time=int(d['Time']),sha256=hashlib.sha256(level.read_bytes()).hexdigest())


def record(root,name):
    path=root/('air'+name)
    inputs={Path(s).name:h for h,s in (line.split() for line in (root/(name+'-inputs.txt')).read_text().splitlines())}
    for jar in (path/'mods').glob('*.jar'):
        assert hashlib.sha256(jar.read_bytes()).hexdigest()==inputs[jar.name]
    events=[]
    warnings=0
    closed=False
    for line in (root/(name+'.log')).read_text().splitlines():
        if 'CHECK/ ' in line:
            events.append(line.split('CHECK/ ',1)[1].strip())
        if 'moved while colliding with unloaded ships' in line:warnings+=1
        if 'All dimensions are saved' in line:closed=True
        assert 'moved too quickly' not in line and 'moved wrongly' not in line
    assert closed
    out=here/(name+'.txt.gz')
    out.write_bytes(gzip.compress(('\n'.join(events)+'\n').encode(),mtime=0))
    return dict(inputs=inputs,warnings=warnings,disk=saved(path/'saves/Whitecap34'),
                sha256=hashlib.sha256(out.read_bytes()).hexdigest())


def xyz(row):
    return tuple(float(row[k]) for k in 'xyz')


def replay(name,info,first):
    print(name)
    raw=(here/(name+'.txt.gz')).read_bytes()
    assert hashlib.sha256(raw).hexdigest()==info['sha256']
    logs=gzip.decompress(raw).decode().splitlines()
    rows={k:[] for k in fields}
    for s in logs:
        tag,_,line=s.partition(',')
        if tag in fields:
            values=next(csv.reader([line]))
            rows[tag].append(dict(zip(fields[tag].split(','),values,strict=True)))
    hashes=info['inputs']
    assert hashes['level.dat']==first['sha256']==world
    assert hashes['probe.jar']==(free if 'Free' in name else mask)
    assert hashes['wayfarer.jar']==(original if name.startswith('Base') else patch)
    start,=[int(s.split()[1]) for s in logs if s.startswith('walk ')]
    assert f'walk {start} screen=false' in logs and f'jump {start+1}' in logs and f'stop {start+11}' in logs
    assert not any(s.startswith('FAIL') or s.startswith('correction ') and int(s.split()[2])>=start for s in logs)
    assert all(float(r['move2'])==0 and all(r['v'+k]==r[k+'2'] for k in 'xyz') for r in rows['arrival'])
    assert [int(t['ticks'])-start for t in rows['touch'] if t['phase']=='solve' and t['jumping']=='true']==list(range(2,18))
    client,server=rows['client'],rows['server']
    assert min(len(server),len(client))>=180 and all(float(r['hp'])==20 for r in client+server)
    path={int(r['ticks'])-start:r for r in client}
    y=first['feet'][1]
    points=[xyz(path[n]) for n in range(38)]
    heights=[p[1]-y for p in points]
    land=[n for n in range(2,38) if path[n]['ground']=='true' and path[n-1]['ground']=='false']
    assert abs(heights[2]-.42)<.001
    idx=[r for r in rows['index'] if int(r['ticks'])<=100]
    depth=[r for r in rows['depth'] if r['client']=='true' and int(r['ticks'])<=100]
    forced=[];erased=[];native=[];restored=[];absent=[]
    for query,h,solve in zip(idx,rows['epoch'],depth,strict=True):
        assert query['ticks']==h['ticks']==solve['ticks']
        assert int(query['ns'])<int(h['ns'])<int(solve['ns'])
        n=int(query['ticks'])-start
        omit=query['omit']=='true'
        nearby=query['nearby']=='true'
        assert (h['raw']=='true')==(nearby and not omit)
        if omit:forced.append(n)
        if omit and nearby:erased.append(n)
        if not nearby:native.append(n)
        if h['raw']=='true':assert h['resolved']=='true'
        elif h['resolved']=='true':
            assert h['exists']==h['contains']=='true' and h['removed']=='false' and h['ship']=='3'
            restored.append(n)
        else:absent.append(n)
    assert forced==([] if 'Free' in name else list(range(4,37)))
    contacts={int(r['ticks'])-start:r for r in depth}
    for n in (5,11):
        c=contacts[n]
        print('offset',n,'faces',c['faces'],'dy',round(float(c['vy']),6),'to',round(float(c['out_y']),6))
        if name=='BaseGap23':
            assert int(c['faces'])==0 and c['vy']==c['out_y']
        else:
            assert int(c['faces'])>0
            if n==5:assert 0<float(c['out_y'])<float(c['vy'])
            else:assert float(c['vy'])<float(c['out_y'])<0
    disk=info['disk']
    dy=disk['feet'][1]-y
    print('W',start,'client/server',len(client),len(server),'unloaded warnings',info['warnings'])
    print('forced',len(forced),'erased nonempty',len(erased),'native empty through tick 100',len(native),
          'restored',len(restored),'still empty',len(absent))
    print('landing offsets',land,'maxima at 0..11 and 12..21',*(round(v,6) for v in [max(heights[:12]),max(heights[12:22])]),
          'disk Y delta',round(dy,6),'ship',disk['ship'],'ground',disk['ground'])
    print('before masking, empty at offsets',native)
    print('after fallback, empty at offsets',absent)
    print('server last to disk distance',round(math.dist(xyz(server[-1]),disk['feet']),6))
    if 'Free' in name or name.startswith('Fix'):
        assert abs(heights[5]-1.153125)<.001
        assert land[:2]==[11,21] and abs(heights[15]-1.153125)<.001
        assert min(float(r['y']) for r in client+server)>y-.001
        assert disk['ground'] and disk['ship']==3 and abs(dy)<.001
        assert server[-1]['aboard']==client[-1]['pilot']=='true'
        if 'Gap' in name:assert set(forced)<=set(restored)
    else:
        assert name=='BaseGap23' and not land and not restored
        assert abs(heights[7]-1.2522)<.001 and heights[12]>0>heights[13]
        assert not disk['ground'] and disk['ship']==-1 and dy<-10
        assert server[-1]['aboard']=='false'
    return points


if __name__=='__main__':
    file=here/'runs.json'
    if len(sys.argv)>1:
        root=Path(sys.argv[1])
        data={'source':saved(root/'T34in/Whitecap34'),'runs':{n:record(root,n) for n in sys.argv[2:]}}
        file.write_text(json.dumps(data,indent=2)+'\n')
    data=json.loads(file.read_text())
    base=None
    common={k:val for k,val in data['runs']['BaseFree23']['inputs'].items() if k not in ('probe.jar','wayfarer.jar')}
    for name,info in data['runs'].items():
        assert all(info['inputs'][k]==val for k,val in common.items())
        track=replay(name,info,data['source'])
        if base is None:base=track
        else:
            d=[math.dist(a,b) for a,b in zip(base,track)]
            print('3D max gap to first run over 38 points',max(d))
            if name=='BaseGap23':
                assert max(d[:5])<.001 and d[5]>.01 and max(d)>6
            else:
                assert max(d)<.001
