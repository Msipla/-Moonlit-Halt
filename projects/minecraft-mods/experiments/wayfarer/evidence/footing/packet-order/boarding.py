"""Follow both clocks through a cold start at the Whitecap helm."""
import argparse
from check import ROOT, require, rows


def report(folder, strict):
    failed=[]
    route=(folder/"route.txt").read_text().splitlines()
    print(folder.name)
    for side in ("client","server"):
        a=rows(folder,side)
        def y(r):
            return float(r["y"])
        require(len(a)>=10 and all(int(b["ns"])>int(x["ns"]) for x,b in zip(a,a[1:])), "clock")
        start=y(a[0])
        require(abs(start-69.9206383868)<.001, "wrong saved berth")
        release=next((i for i,r in enumerate(a) if r["unloaded"]=="false" and r["solid"]=="true"),None)
        require(release is not None and release>0, "no observed wait and release")
        supporting=a[release]
        previous=a[release-1]
        require(supporting["block"]=="block.wayfarer.teak_floor" and supporting["ship"]=="3",
                "different floor")
        delta=y(supporting)-y(previous)
        changes=[round(y(r)-start,8) for r in a]
        low=min(changes)
        print(f'  {side} n={len(a)} solid at {supporting["ticks"]}, preceding vy={float(previous["vy"]):.6f}, '
              f'first dy={delta:.6f}, low={low:.6f}, high={max(changes):.6f}, end={changes[-1]:.6f}')
        if side=="client" and folder.name in ("release","drift"):
            action="remove " if folder.name=="release" else "held "
            events=[line.split("CHECK/ "+action)[-1].split() for line in route if "CHECK/ "+action in line]
            require(len(events)==(1 if folder.name=="release" else 25), "intervention count")
            require(events[-1][0]==previous["ticks"] and events[-1][1]==previous["vy"],
                    "wrong release step or velocity")
        if strict:
            good=len(a)>=150 and all(abs(v)<=.1 for v in changes)
            good=good and all(float(r["hp"])==20 for r in a)
            good=good and all(r["ground"]==r["contains"]==r["owner" if side=="server" else "pilot"]=="true"
                              for r in a[-30:])
            if not good:
                failed.append(side)
    require(not failed, "cold start outside tolerance on "+str(failed))


if __name__=="__main__":
    cli=argparse.ArgumentParser(description=__doc__)
    cli.add_argument("runs",nargs="+")
    cli.add_argument("--strict",action="store_true")
    opt=cli.parse_args()
    for name in opt.runs:
        report(ROOT/"whitecap"/name,opt.strict)
