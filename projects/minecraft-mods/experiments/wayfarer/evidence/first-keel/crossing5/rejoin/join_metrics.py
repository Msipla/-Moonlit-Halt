"""Compare observations within one run only. The first client tick and first server tick need not coincide."""
import re,sys
from pathlib import Path

def inspect(log):
    print(Path(log).name)
    lines=Path(log).read_text()
    def sample(key):
        return [x.split() for x in re.findall('FREIGHT '+key+' ([^\\n]+)',lines)]
    def first(items,field,value='true'):
        return next((int(r[0]) for r in items if r[field]==value),'-')
    watches=sample('watch');views=sample('view')
    assert all(len(x)==16 for x in watches) and watches
    assert [int(x[0]) for x in watches]==list(range(1,len(watches)+1))
    for name,i in [('deck blocks',5),('support',6),('same ship',7),('static',8),('owner drive',9),('headroom',10),('fall',11),('ready',12),('inside',14),('crew',15)]:
        print(name,first(watches,i),end=" /")
    print()
    print('server count',len(watches),'Y first, min, final',*[round(x,4) for x in (float(watches[0][2]),min(float(r[2]) for r in watches),float(watches[-1][2]))])
    print('client first chunk',first(views,3),'ship',first(views,4),'ready',first(views,5))
    print('Y steps > 0.6',[(int(b[0]),round(float(b[2])-float(a[2]),2)) for a,b in zip(watches,watches[1:]) if float(b[2])-float(a[2])>.6])
    print('server ticks with verified floor/headroom/static hull, fall and no major XZ movement',
          sum(all(x[i]=='true' for i in (5,6,7,8,9,10,11)) and float(x[13])<=.4 for x in watches))
    print('client min Y',round(min(float(r[1]) for r in views),4) if views else '-')
    for fail in re.findall("FREIGHT FAIL (.*)",lines):print(fail)
for arg in sys.argv[1:]:inspect(arg)
