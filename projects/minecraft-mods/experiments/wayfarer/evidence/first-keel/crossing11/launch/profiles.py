"""Only count sampling points in the recorded template-placement span. No attribution by sample count alone."""
from collections import Counter
from stages import read
import sys

def study(prefix):
    data={name:read(prefix+'-'+name+'.csv.gz') for name in ('trace','stamps','chunks')}
    for r in '123':
        seq={k:[v for v in rows if v['run']==r] for k,rows in data.items()}
        start,end=(int(v['wall_ns']) for v in seq['stamps'] if v['phase'] in ('paste','moved'))
        assert all(start<=int(v['wall_ns'])<end for v in seq['chunks']+seq['trace'])
        hits=seq['trace']
        print('run',r,'samples',len(hits),'thread states',dict(Counter(v['state'] for v in hits)))
        print('top frames',Counter(x['stack'].split(';')[0] for x in hits).most_common(4))
        print('chunk loads',[(round((int(v['wall_ns'])-start)/1e6,1),int(v['x']),int(v['z'])) for v in seq['chunks']])
        print('chunk cache stack',sum('net.minecraft.class_3215.' in v['stack'] for v in hits))
        print('including park',sum('net.minecraft.class_3215.' in v['stack'] and 'Unsafe.park;' in v['stack'] for v in hits))
if __name__=='__main__':
    for path in sys.argv[1:]:study(path)
