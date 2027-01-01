"""Check each transfer from a single queued VS position through the first 160 ticks."""
import argparse
import math
import json
from check import ROOT, rows, require


def point(r,keys="xyz"):
    return tuple(float(r[k]) for k in keys)


def report(name,fresh):
    folder=ROOT/"whitecap"/name
    route=(folder/"route.txt").read_text().splitlines()
    records=rows(folder,"trace")
    client=rows(folder,"client")
    berth=json.loads((ROOT/"whitecap/seven/berth.json").read_text())
    require(berth["sha256"]+"  saves/Whitecap/level.dat" in route,"source save")
    for a in [records,client]:
        require(all(int(y["ns"])>int(x["ns"]) for x,y in zip(a,a[1:])),"trace clock")
    require(sum(r.startswith("extra before confirm ") for r in route)==1,"extra pair")
    [origin]=[r.split()[1] for r in route if r.startswith("depart ")]
    [queued]=[i for i,r in enumerate(records) if r["event"]=="queued"]
    [arrived]=[i for i,r in enumerate(records) if r["event"]=="transferred"]
    require(queued<arrived,"order")
    q=records[queued]
    require(int(origin)==berth["ship"] and math.dist(point(q),berth["position"])<.1,"departure")
    require(any(r["event"]=="ship_out" and float(r["a"])==float(origin) and r["queue"]==q["queue"]
                for r in records[:queued]),"wrong outgoing ship")
    dest=records[arrived]
    require(math.isnan(float(dest["queue"])),"queue still present")
    nether=dest["level"]=="minecraft:the_nether"
    require(q["level"]=="minecraft:overworld" and (nether or dest["level"]==q["level"]),"levels")
    goal=point(dest,"abc")
    require(float(q["queue"])==float(q["a"]) and math.dist(point(q,"abc"),goal)>16,"no outgoing point")
    after=records[arrived+1:]
    ticks=[r for r in after if r["event"]=="sample"]
    require(len(ticks)==160 and all(int(b["tick"])-int(a["tick"])==1 for a,b in zip(ticks,ticks[1:])),"incomplete ticks")
    moves=[r for r in after if r["event"]=="walk_in" and math.dist(point(r,"abc"),point(q))<1]
    require(len(moves)>=2 and all(math.isnan(float(r["queue"])) for r in moves),
            "missing old moves or queue restored")
    require(not any(r["event"]=="ship_out" and float(r["a"])==float(origin) for r in after),
            "outgoing ship handler ran after transfer")
    require(all(r["level"]==dest["level"] and float(r["hp"])==20 for r in after),"level or damage")
    require(all(r["ground"]=="true" for r in ticks[-30:]),"ground")
    [to]={int(float(r["a"])) for r in ticks[-30:]}
    require(to!=int(origin) and (to==-1 if nether else to>=0),"wrong hull")
    require(all(float(r["b"])==(0 if nether else 1) for r in ticks[-30:]),"owner")
    require(len(client)>=100 and all(float(r["hp"])==20 for r in client),"client")
    require(all(r["ground"]=="true" and r["level"]==dest["level"] and math.dist(point(r),goal)<.1
                and (int(r["status"])==0 if nether else
                     int(r["status"])>0 and r["pilot"]=="true" and r["last"]==str(to))
                for r in client[-30:]),"client arrival")
    if nether:
        require(client[0]["level"]==q["level"] and client[0]["last"]==origin
                and int(client[0]["status"])>0 and client[0]["pilot"]=="true","no live helm before switch")
        landed=[r for r in client if r["level"]==dest["level"]]
        live=sum(int(r["status"])>0 for r in landed)
        flagged=sum(r["pilot"]=="true" for r in landed)
        print(name,len(landed),"destination samples",live,"active status",flagged,"pilot flag")
        if fresh:
            require(live==flagged==0,"previous helm in the new dimension")
    first=next(i for i,r in enumerate(records) if i>queued and r["event"]=="set_in" and math.dist(point(r,"abc"),goal)<.1)
    writes=[math.dist(point(r,"abc"),goal) for r in records[first:] if r["event"]=="set_in"]
    require(sum(r["event"]=="set_out" for r in records[first:])==len(writes),"missing write result")
    worst=max(math.dist(point(r),goal) for r in records[first+1:])
    print(name,origin,"to",dest["level"],to,len(moves),"old moves",len(writes),"writes",
          "max distance",round(max(writes),5),round(worst,5))
    require(max(writes)<=.1 and worst<=.1,"old position applied")


if __name__=="__main__":
    cli=argparse.ArgumentParser(description=__doc__)
    cli.add_argument("runs",nargs="+")
    cli.add_argument("--fresh",action="store_true", help="also reject stale helm state on entry")
    opt=cli.parse_args()
    for name in opt.runs:
        report(name,opt.fresh)
