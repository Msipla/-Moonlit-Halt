"""Catch obsolete writes even when the next packet repairs the same server tick."""
import argparse
import math
from check import ROOT, rows, require


def report(name,strict):
    folder=ROOT/"whitecap"/name
    route=(folder/"route.txt").read_text().splitlines()
    markers=[l.split() for l in route if l.startswith("go ashore ")]
    require(len(markers)==1 and "spruce_planks" in markers[0][-1], "missing pier")
    start=markers[0][2]
    ashore=[l.split(",") for l in route if l.startswith("ashore,")]
    require(len(ashore)>=100 and ashore[0][1]==start and all(
        int(a[1])+1==int(b[1]) for a,b in zip(ashore,ashore[1:])), "shore coverage")
    require(all(a[-1]=="true" for a in ashore) and all(a[-2]=="true" for a in ashore[-20:]),
            "on board or not grounded at pier")
    s=rows(folder,"server")
    # Read the queue at the tick-end callback before the teleport HEAD hook
    # can retire it. Then inspect every write beginning with the arrival itself.
    i=next(i for i,r in enumerate(s) if r["world"]==start and r["event"]=="set_in"
           and float(r["target_z"])==3.5)
    before=s[i-1]
    require(before["world"]==start and before["event"]=="server_end" and
            float(before["queued_z"])<-10, "missing outgoing position")
    after=s[i+1:]
    require(after[0]["event"]=="set_out" and float(after[0]["z"])==3.5, "teleport not applied")
    end=[r for r in after if r["event"]=="server_end"]
    require([r["world"] for r in end]==[r[1] for r in ashore[1:]],"tick-end coverage")
    require(any(r["event"]=="walk_out" for r in after), "no subsequent move")
    if name.endswith("burst"):
        require(sum(r.startswith("extra before confirm ") for r in route)==1,"no additional pair sent")
        delayed=[r for r in after if r["event"]=="walk_in" and float(r["packet_walk_world_z"])<-10]
        require(len(delayed)>=2,"did not receive the two pre-confirmation moves")
        print("  moves with previous world Z",len(delayed))
    require(all(float(r["health"])==20 for r in after),"injury")
    def distance(r):
        return math.dist((.5,69,3.5),[float(r[a]) for a in "xyz"])
    far=[r for r in after if r["event"]=="set_in" and abs(float(r["target_z"])-3.5)>2]
    print(name,"samples",len(ashore),"old Z",round(float(before["queued_z"]),4),
          "max distance (tick end / all)",round(max(map(distance,end)),4),
          round(max(map(distance,after)),4),"remote writes",len(far))
    if strict:
        require(not far and all(distance(r)<=2 for r in after), "stale ship position applied")


if __name__=="__main__":
    cli=argparse.ArgumentParser(description=__doc__)
    cli.add_argument("runs",nargs="+")
    cli.add_argument("--strict",action="store_true")
    opt=cli.parse_args()
    for name in opt.runs:
        report(name,opt.strict)
