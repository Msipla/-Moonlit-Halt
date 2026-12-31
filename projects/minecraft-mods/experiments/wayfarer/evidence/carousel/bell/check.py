"""Read-only verification of the Wayfarer redstone panel trials. Python 3.9+."""
import csv
from itertools import groupby
from pathlib import Path
import sys
import json
import subprocess
from decimal import Decimal

ROOT=Path(__file__).resolve().parent


def need(condition, label):
    if not condition:
        raise ValueError(label)


def read(name):
    with (ROOT/(name+".csv")).open("r",encoding="utf-8",newline="") as f:
        data=list(csv.DictReader(f))
    need(data and all(None not in r and None not in r.values() for r in data),name)
    return data


def log(name):
    data=[{k:float(v) if k in ("x","y","z") else int(v) for k,v in row.items()} for row in read(name)]
    need(all(b["world"]-a["world"]==b["t"]-a["t"]==1 for a,b in zip(data,data[1:])),"tick gap "+name)
    print(name,len(data),"world",data[0]["world"],data[-1]["world"])
    return data


def values(records,*fields):
    return [v for v,_ in groupby(tuple(record[k] for k in fields) for record in records)]


def stage(records,index):
    result=[r for r in records if r["stage"]==index]
    need(result,"missing stage "+str(index))
    return result


def main():
    entry=log("entry")
    cold=log("return")
    source=log("source")
    other=log("other")
    for r in entry+cold+source:
        need(r["wheel"]+r["shuttle"]+r["counter"]+r["bag"]==r["total"]==3,"bread "+str(r["world"]))
        need(r["book"]==1 and r["blue"]==17 and r["clipped"]==1 and r["free"]==r["wheel"]-1>=0,"inventory")
        need(r["target"] in (-1,0) and r["wheel_line"]==0 and r["idle"]==(r["target"]<0),"direct wheel")
        need(r["latched"]==int(r["key"]>=0 and r["line"]==1),"input latch "+str(r["world"]))
    bread=("wheel","shuttle","counter","bag")
    need(values(entry,*bread)==[(3,0,0,0),(2,1,0,0),(2,0,1,0),(2,0,0,1)],"first delivery")
    need(values(entry,"plate","line")==[(0,0),(1,1),(0,1)],"plate and hold")
    hold=stage(entry,3)
    need(len(hold)>=170 and all(r["plate"]==r["line"]==1 for r in hold),"held plate")
    need(values(entry,"key")==[(-1,),(0,)] and values(entry,"target")==[(-1,),(0,),(-1,)],"one request")
    for records in [cold,source]:
        for key in (*bread,"key","line","clipped","book","blue","latched","other","target"):
            need(records[0][key]==entry[-1][key],"cold "+key)
    need(values(cold,*bread)==[(2,0,0,1),(1,1,0,1),(1,0,1,1),(1,0,0,2)],"second delivery")
    need(values(cold,"key")==[(0,),(3,),(-1,),(0,),(-1,)],"move, remove, teach, unbind")
    need(values(cold,"target")==[(-1,),(0,),(-1,),(0,),(-1,)],"blocked then fresh")
    need(all(r["idle"] and r["line"] for r in stage(cold,10)),"no restart order")
    need(values(stage(cold,12),"line")==[(0,),(1,)] and values(stage(cold,13),"other","target")==[(1,-1)],"no restock order")
    need(values(stage(cold,15),"line","key","idle")==[(0,-1,1),(1,-1,1)],"disabled")
    waiting=stage(cold,19)
    need(values(waiting,"line")==[(1,),(0,),(1,),(0,),(1,),(0,),(1,)],"blocked repeated edges")
    need(all(r["target"]==0 and r["waiting"] and r["paused"] and r["wheel"]==2 for r in waiting),"repeat duplicate")
    need(all(r["line"] and r["idle"] and r["wheel"]==2 for r in stage(cold,21)),"recall while high")
    need(values(stage(cold,24),"line","free","target")==[(0,0,-1),(1,0,-1)],"reserved last")
    need(all(r["other"]==1 for r in cold if r["stage"]>=13),"apple")
    need(len(source)==len(other) and all(all(a[k]==b[k] for k in ["world","t","stage","key","line","latched"]) for a,b in zip(source,other)),"other time base")
    need(values(source,*bread)==[(2,0,0,1)],"original rail")
    need(values(stage(other,13),"line","linked","installed","key")==[(0,0,0,3),(1,0,0,3)],"disconnect edge")
    need(values(stage(other,15),"line","linked","carrot","barrel_carrot","target")==[(1,1,3,0,-1)],"silent reconnect")
    filled=[r for r in other if r["stage"]>=15]
    need(all(r["carrot"]+r["barrel_carrot"]==3 and r["potato"]+r["barrel_potato"]==2 for r in filled),"source inventory")
    need(values(filled,"target")==[(-1,),(3,),(-1,),(3,),(-1,),(1,),(-1,)],"two fixed, one cycling")
    need(values(filled,"front","barrel_carrot","barrel_potato")==[(0,0,0),(3,1,0),(3,2,0),(1,2,1)],"directions")
    need(all((r["target"]==3 and r["line"] and not r["wheel_line"]) or (r["target"]==1 and not r["line"] and r["wheel_line"]) or r["target"]<0 for r in filled),"inputs")
    print("plate",len(hold),"ticks, 3 blocked retries, 2 separate reopens, 2 directed and 1 cycling delivery")
    disk()
    check_frames()


def disk():
    post={r["case"]:r for r in read("disk")}
    for name,r in post.items():
        need(r["mode"]=="0" and r["book"]==r["tag"]==r["clips"]=="1" and r["blue"]=="17","saved book sample")
        need(int(r["wheel"])+int(r["bag"])==3,"saved bread")
        need([int(r[d]) for d in ("dx","dy","dz")]==([-2,-1,0] if name=="belllost" else [1,-1,-4]),"saved offset")
    need(post["bell"]["latched"]=="1" and post["bell"]["key"]=="0" and post["bell"]["bag"]=="1","saved high")
    need(post["bellcold"]["waiting"]=="1" and post["bellcold"]["target"]=="0","stalled test")
    need(post["bellcold2"]["key"]=="-1" and post["bellcold2"]["bag"]=="2" and post["bellcold2"]["apple"]=="1","restored silent sign")
    need([post["belllost"][field] for field in ("key","carrot","bin_carrot","potato","bin_potato")]==["3","1","2","1","1"],"saved barrel")
    print("all four stopped saves match")


def film(name, frames, start, end):
    frames=frames[start:end+2]
    ns=[int(a["ns"])-int(frames[0]["ns"]) for a in frames]
    data=json.loads(subprocess.check_output(["ffprobe","-v","error","-select_streams","v:0","-threads","1",
        "-show_entries","frame=pts_time:stream=duration","-of","json",ROOT/(name+".mp4")]))
    pts=[Decimal(f["pts_time"]) for f in data["frames"]]
    need(len(pts)==len(ns)-1,"frame count "+name)
    error=max(abs(x*10**9-y) for x,y in zip(pts,ns))
    need(error<=500000 and abs(Decimal(data["streams"][0]["duration"])*10**9-ns[-1])<=1000000,"clock "+name)
    print(name,len(pts),"frames, max error",float(error)/1e6,"ms")


def check_frames():
    rows=read("frames")
    for key in ("entry","return","source"):
        frames=[r for r in rows if r["case"]==key]
        need(frames and [int(r["index"]) for r in frames]==list(range(len(frames))),"frame indices")
        need(all(int(b["ns"])>int(a["ns"]) for a,b in zip(frames,frames[1:])),"frame timestamps")
        if "--decode" in sys.argv:
            if key=="entry":
                film("threshold",frames,2,91)
            if key=="return":
                film("recall",frames,162,282)
        diffs=[r["index"] for r in frames if sum(int(r[k]) for k in ("wheel","shuttle","counter","bag"))!=3]
        need(not diffs,"client bread total "+key)
        print(key,len(frames),"render samples, client bread total outside 3",len(diffs),diffs[:10])


if __name__=="__main__":
    main()
