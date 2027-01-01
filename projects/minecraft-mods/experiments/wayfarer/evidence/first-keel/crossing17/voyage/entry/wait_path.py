"""Count only samples fully inside/outside each observed tick boundary."""
from entry import records
from collections import Counter
import sys
times=records(sys.argv[1])
samples=records(sys.argv[2])
for i in range(0,len(times)-2,2):
    a,b,c=times[i:i+3]
    lo,mid,hi=[int(row[2]) for row in (a,b,c)]
    if hi-lo<150000000:continue
    print(a[1],'gap',round((hi-lo)/1e6,3))
    for label,start,end in [('tick',lo,mid),('following',mid,hi)]:
        part=[r for r in samples if int(r[0])>=start and int(r[1])<end]
        count=Counter()
        for row in part:
            path=' '.join(row[3:])
            if 'collectShipFluidPush' in path:
                count['ship fluid']+=1
                if 'class_3215.method_12121' in path:
                    count['fluid with getChunk']+=1
                    if 'class_1255.method_18857' in path and 'Unsafe.park' in path:
                        count['fluid with getChunk and parked managedBlock']+=1
            for key in ('toDenseVoxelUpdate','postTickGame','sendToClient','jackson','kotlin.reflect','dev.mispla.wayfarer.'):
                if key in path:count[key]+=1
        print(label,len(part),dict(count))
