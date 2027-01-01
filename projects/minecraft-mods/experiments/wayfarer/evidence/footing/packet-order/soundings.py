"""Keep survey calls separate from rendering and from the synthetic tall-hull case."""
import check
from quayside import data, require, sequence
from turning import voyage
from underway import arcs


def trial(name, build):
    e, sea, bend, (ticks, steps, frames, pairs, moving) = voyage(name,build,"26443863")
    require(pairs>1200 and moving>950 and not data(e,"FAIL"),"interrupted")
    jump, = data(e,"leap")
    require(jump[1:]==["away","true","true"],"jump")
    arcs([jump],ticks,steps,frames)
    pivot = [float(b[1]) for s,b in zip(sea,bend) if 0<=int(s[1])-int(jump[0])<12]
    require(330<pivot[0]<345 and pivot[0]-pivot[-1]>16 and all(x>y for x,y in zip(pivot,pivot[1:])), "straight jump")
    desk = data(e,"desk")
    take, = data(e,"take")
    brake, = data(e,"brake")
    manual = [r for r in desk if int(take[0])+5<=int(r[0])<=int(brake[0])]
    require(sequence(desk,2)==["0","1","2","0"] and take[2]=="1" and
            1.6<float(take[1])<2 and int(brake[0])==int(take[0])+13 and
            len(manual)==9 and all(r[1:4]==["true","0","0"] and "已收至空挡" in r for r in manual)
            and 254<float(brake[3])<256 and float(brake[2])>0 and
            any(int(r[0])>int(brake[0]) and r[1]=="true" and "已制动" in r for r in desk)
            and data(e,"OK")[-1]==["braked","已制动"],"helm")
    segment = [r for r in desk if r[2]=="1"]
    print(name,"starting gear",sequence(segment,3),"manual",take[0],"brake",brake[0])
    survey = [list(map(int,r)) for r in data(e,"survey")]
    require(all(a[0]<b[0] for a,b in zip(survey,survey[1:])) and
            all(0<cols<=reads and ns>=0 for t,cols,reads,ns in survey),"survey")
    results = []
    for turning in (False,True):
        rows = [r for r in survey if bool(r[3])==turning]
        results.append((len(rows),sum(r[1] for r in rows),sum(r[2] for r in rows)))
        if turning:
            print("sweptTurn",check.stats([r[3]/1e6 for r in rows]))
    print("forward only, with turn",results)
    return results,segment


if __name__=="__main__":
    base, old = trial("clearBefore","7eb21966")
    test, new = trial("clearAfter","c2199102")
    require(base==[(223,20786,20786),(18,28868,28958)] and
            test==[(223,20805,20805),(17,27390,27390)],"calls")
    require(sequence(old,3)==["-2","-1","0"] and
            [r[0] for r in new if int(r[3])>0]==["571","572","573"], "initial reading")
    _, helm = trial("hand23","8e905638")
    require(sequence(helm,3)==["0","-2","-1","0"] and
            [r[0] for r in helm[:3]]==["573","574","575"] and
            all(r[3]=="0" and r[5]=="NaN" and float(r[6])==0 for r in helm[:2]) and
            helm[2][3]=="-2" and float(helm[2][6])>0, "premature thrust indication")
