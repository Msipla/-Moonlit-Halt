"""Independently classify observed local z against completed and still in-flight packets."""
import csv,gzip,math,sys
from pathlib import Path
for folder in sys.argv[1:]:
    last=latest=None
    post=[]; waiting=[]; caught=[]; ahead=[]
    lag=spans=count=orphan=0
    states=[]
    with gzip.open(Path(folder)/'server.csv.gz','rt') as fp:
        for r in csv.DictReader(fp):
            e=r['event'];loc=float(r['local_z']);contact=float(r['contact_z'])
            if e=='ship_in':
                assert latest is None
                latest=float(r['packet_ship_local_z']);lag=0
            if e=='walk_out':
                if latest is None:
                    orphan+=1
                else:
                    post.append(abs(loc-latest))
                    last=loc
                    latest=None
                    spans+=int(lag>0)
                    count=max(count,lag)
            if e!='server_end' or last is None: continue
            if latest is None:
                caught.append(abs(loc-contact))
            else:
                lag+=1
                delta=abs(loc-contact)
                waiting.append((delta,abs(loc-last),abs(contact-latest)))
                if delta>.1: states.append([r['world'],*[round(x,9) for x in waiting[-1]]])
    assert latest is None and all(map(math.isfinite,post+caught))
    print(folder,len(post),orphan,spans,count)
    print('post',max(post),sum(x>.1 for x in post),'settled',max(caught),sum(x>.1 for x in caught))
    print('waiting maxima',list(map(max,zip(*waiting))),states[:10])
