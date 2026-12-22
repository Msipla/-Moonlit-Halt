"""python reconcile.py A.csv B.csv result.csv"""
import csv,re,sys
from collections import defaultdict,Counter
def read(path):
    data=defaultdict(list)
    with open(path,encoding='utf-8-sig',newline='') as f:
        rows=csv.reader(f,strict=True)
        if next(rows,None)!=['编号','金额']: raise ValueError('表头应为编号,金额')
        for i,row in enumerate(rows,2):
            if i>3001 or rows.line_num!=i or len(row)!=2: raise ValueError(f'行数或列数异常 {i}')
            key,value=row
            if not re.fullmatch(r'(?:[A-Za-z0-9][A-Za-z0-9_-]{0,63})?',key) or not re.fullmatch(r'-?[0-9]{1,10}(?:\.[0-9]{1,2})?',value):
                raise ValueError(f'编号或金额异常 {i}')
            whole,_,part=value.lstrip('-').partition('.')
            cents=(int(whole)*100+int(part.ljust(2,'0')))*(-1 if value.startswith('-') else 1)
            data[key].append((i,cents))
    if not data: raise ValueError('空表')
    return data
def run(left,right,out):
    a,b=read(left),read(right)
    summary=Counter()
    with open(out,'x',encoding='utf-8-sig',newline='') as f:
        w=csv.writer(f)
        w.writerow(['结果','编号','甲行','甲分','乙行','乙分','乙减甲分'])
        for k in sorted(a.keys()|b.keys()):
            x,y=a[k],b[k]
            if not k or max(len(x),len(y))>1:
                status='重复关联' if k else '空键'
                for src,other in [(x,False),(y,True)]:
                    for item in src:
                        w.writerow([status,k,*((['','']+list(item)) if other else (list(item)+['',''])),''])
                        summary[status]+=1
                continue
            i,u=x[0] if x else ('','')
            j,v=y[0] if y else ('','')
            status='仅乙' if not x else '仅甲' if not y else '一致' if u==v else '金额不同'
            summary[status]+=1
            w.writerow([status,k,i,u,j,v,v-u if x and y else ''])
    print(dict(summary))
if __name__=='__main__': run(*sys.argv[1:])
