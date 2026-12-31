"""Summarize the login separately from the actions taken later in the same client."""
from pathlib import Path
from itertools import groupby
import sys
import re

def read(path):
    lines=path.read_text(encoding="utf-8").splitlines()
    return [re.sub(r'^.*CHECK/ ', '', row) if 'CHECK/ ' in row else ' '.join(row.split()[2:]) for row in lines]

def analyse(path):
    log=read(path)
    table=[s.split()[1:] for s in log if s.startswith("entry ")]
    assert table[0][0]=='join'
    ends=[s for s in table if s[0]=='end']
    assert [int(s[1]) for s in ends[:110]]==list(range(1,111))
    assert all(float(s[5])==float(s[5]) for s in ends)
    def first(label,f):
        sample=next((s for s in ends if f(s)),None)
        print(label, "none" if sample is None else f"obs {sample[1]} player {sample[2]} world {sample[3]} Y {sample[5]}")
    first("server has hull",lambda s:s[14]!='-')
    first("server has chunk",lambda s:s[10]=='true')
    first("contains",lambda s:s[11]=='true')
    first("aboard",lambda s:s[9]=='true')
    first("drop >0.1",lambda s:float(s[5])<float(table[0][5])-.1)
    ys=[float(s[5]) for s in ends[:100]]
    print('join Y',table[0][5], 'Y range 1-100',min(ys),max(ys))
    print('minimum air & health',min(int(s[12]) for s in ends),min(float(s[13]) for s in ends))
    print('observations',len(ends),'client ticks',sum(s.startswith('arrival ') for s in log))
    for s in log:
        if s.startswith(('quota ','notice ','FAIL ','take ','screen ')):print(s)
    assert not any(s.startswith("FAIL ") for s in log)
    assert all(abs(float(s[5])-float(table[0][5]))<.1 for s in ends[:100])
    assert all(s[9]=='true' and s[11]=='true' for s in ends[3:100])
    quotas=[s.split()[2:6] for s in log if s.startswith("quota ")]
    assert quotas==[["320","true","5","5"],["480","true","5","5"],["320","true","5","6"],
                    ["320","true","6","6"],["480","true","6","6"]]
    goods=[list(map(int,s.split()[3:10])) for s in log if s.startswith("feeds ")]
    assert len(goods)==291 and all(sum(r[:3])+3*sum(r[3:6])+r[6]==29 for r in goods)
    assert [n for n,_ in groupby(r[1] for r in goods)]==[5,6,0,1,2,3,4,5,6]
    assert goods[0]==[7,5,0,0,2,0,11] and goods[-1]==[6,6,0,0,0,0,17]
    assert "take 6 bone_meal" in log

if __name__=="__main__":
    analyse(Path(sys.argv[1]) if len(sys.argv)>1 else Path(__file__).with_name('t20.txt'))
