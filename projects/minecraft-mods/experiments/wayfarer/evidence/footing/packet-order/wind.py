"""Check six paired cameras. The control returns false from the culling test."""
from check import ROOT, require


def report(folder):
    lines=(folder/"route.txt").read_text().splitlines()
    require(not any(x.startswith("FAIL") for x in lines),"camera not ready")
    samples={}
    for x in lines:
        if not x.startswith("mesh,"):continue
        _,v,i,boxes,quads,vertices,rejected,bad,bypass=x.split(",")
        key=(int(v),int(i))
        require(key not in samples and (bypass=="true")== (int(i)%2==0),"bad frame")
        require(int(bad)==0,"incorrect winding")
        samples[key]=tuple(map(int,[boxes,quads,vertices,rejected]))
    require(set(samples)=={(v,i) for v in range(6) for i in range(8,14)},"missing samples")
    rejected=0
    for v in range(6):
        totals=[0,0]
        for i in range(8,14,2):
            on=samples[v,i+1]
            off=samples[v,i]
            require(off[0]>0 and off[:2]==on[:2] and off[3]==0 and off[2]==4*off[1],"different geometry")
            require(0<on[2]<=off[2] and on[3]>=(off[2]-on[2])//2,"vertex count")
            rejected+=on[3]
            totals[0]+=off[2]
            totals[1]+=on[2]
        print(v,*totals,round(100-100*totals[1]/totals[0],2),"% fewer submitted vertices")
    require(rejected>0,"no back faces observed")
    print("back-facing triangles checked",rejected)


if __name__=="__main__":
    report(ROOT/"whitecap/wind")
