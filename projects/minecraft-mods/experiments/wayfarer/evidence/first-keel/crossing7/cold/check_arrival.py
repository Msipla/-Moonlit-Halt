"""Read a matched client/server observation. Count end-of-step position only."""
import csv,sys,gzip,math
def read(name):
    with gzip.open(name,'rt') if name.endswith('.gz') else open(name) as f:
        return list(csv.DictReader(f))
def first(rows,key,match='true'):
    return next((i for i,r in enumerate(rows,1) if r[key]==match),None)
server,client=map(read,sys.argv[1:])
assert server[0]['event']=='join'
ref=server[0]
print('ref',*(ref[k] for k in ['x','y','z','health','retries']))
a=[r for r in server if r['event']=='end']
assert len(a)==160 and len(client)>=50
assert all(None not in r for r in server+client)
print('server owner',first(a,'owner'),'aboard',first(a,'crew'),'drop envelope',first(a,'shouldDrop'))
print('server entry transitions',[(i,r['retries']) for i,r in enumerate(server) if not i or r['retries']!=server[i-1]['retries']])
ok=True
for side,data in [('server',a),('client',client)]:
    visible=next((i for i,r in enumerate(data,1) if int(r['ship'])>=0),None)
    full=first(data,'support')
    shape=first(data,'shape')
    releases=[i for i in range(1,len(data)) if data[i-1]['unloaded']=='true' and data[i]['unloaded']=='false']
    print(side,'floor collision shape first',shape,'release(s) row, player tick, previous vy, delta from first shape',
        [(i+1,data[i]['tick'],round(float(data[i-1]['vy']),6),i+1-shape if shape else None) for i in releases])
    if not releases:print(side,'no true to false edge observed, first unloaded',data[0]['unloaded'])
    seen=next((i for i,r in enumerate(data,1) if int(r['ship'])>=0 and r['support']=='true'),None)
    down=[float(ref['y'])-float(r['y']) for r in data]
    drift=[math.hypot(float(r['x'])-float(ref['x']),float(r['z'])-float(ref['z'])) for r in data]
    print(side,len(data),'first ship',visible,'solid floor',full,'both',seen,'lowest vy before both',min((float(r['vy']) for r in data[:seen-1]),default=0) if seen else None,'max drop',round(max(down),6),'max dxz',round(max(drift),6),'end',data[-1]['y'],'hp',data[-1]['health'])
    ok &= bool(seen) and max(map(abs,down))<.1 and max(drift)<.1 and float(data[-1]['health'])==20
assert ok and a[-1]['crew']=='true' and a[-1]['staticShip']=='true'
