"""Record the .23 cold-start failure even when the bridge and inventories survive."""
import sys,gzip,json
from pathlib import Path

folder=Path(__file__).resolve().parent.parent
read=lambda k:json.loads((folder/(k+'.json')).read_text(encoding='utf-8'))
a,b=read('edge/feet90'),read('edge/feet92')
with gzip.open(folder/'t92.txt.gz','rt',encoding='utf-8') as log:
    events=[line.split()[2:] for line in log if line.strip()]
data=lambda key:[r[1:] for r in events if r[0]==key]
server,client=data('entry'),data('arrival')
assert len(server)==125 and len(client)==105
assert len(data('FAIL'))==1 and 'not at the old stop' in ' '.join(data('FAIL')[0])
assert not data('ready') and not data('arrive') and not data('RMB')
assert a['gate']==b['gate'] and a['quay']==b['quay']
assert [s['Name'] for s in a['gate']]==['wayfarer:gangway','wayfarer:gangway_step','wayfarer:gangway_step','minecraft:air']
assert [s['Name'] for s in a['quay']]==['minecraft:barrel','minecraft:air','minecraft:air']
assert a['ground'] and b['ground'] and a['health']==b['health']==20 and a['air']==b['air']==300
assert a['ship'] and not b['ship'] and len(a['local'])==3 and not b['local']
assert abs(a['feet'][1]-69.92)<.0001 and b['feet'][1]==69.0 and b['velocity'][1]<-3.9
assert all(abs(a['feet'][i]-b['feet'][i])<1e-7 for i in (0,2))
assert server[-1][4:6]==['true','true'] and float(server[-1][-1])<-2.8
assert read('t90')['bridge']==read('t92')['bridge'] and read('t90')['player']==read('t92')['player']
for key in ('route','away/marks'):
    assert read(key+'90')==read(key+'92')
def y(r):return float(r[2][:-1])
for samples,i in [(server,43),(client,13)]:
    assert all(abs(y(r)-69.92)<.001 for r in samples[:i-1])
    assert abs(y(samples[i-1])-69.403)<.001 and all(y(r)==69 for r in samples[i:])
    print('foot height',i-1,y(samples[i-2]),i,y(samples[i-1]),i+1,y(samples[i]))
print('last saved vertical speed',b['velocity'][1])
assert '--trace' in sys.argv[1:],'T92 dropped before the walk. No lateral step tested.'
