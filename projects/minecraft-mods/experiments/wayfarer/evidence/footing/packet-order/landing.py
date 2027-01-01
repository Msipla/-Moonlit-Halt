"""A queued point awaiting its paired walk and an actual missing queue are different."""
from stairs import BASE, load, check, math, vec, data, require


def replay(name, build, probe, pending, miss, count):
    folder,e,sea,desk,outside=load(name,build,probe)
    require(all(r[9]=="true" for r in sea) and
            data(e,"OK")[-1]==["at","rest","抵达","·","自动制动"] and
            not any("驾驶员离开基地" in r for r in desk) and
            math.dist([float(sea[-1][i]) for i in (2,4)],[-79.5,-119.5])<.42,"incomplete trip")
    server=check.rows(folder,"server")
    ticks=[r for r in server if r["event"]=="server_end"]
    require([r["world"] for r in ticks]==[s[0] for s in sea] and
            all(r["same"]=="true" and float(r["health"])==20 for r in ticks),"contact")
    frames=[r for r in check.rows(folder,"client") if r["event"]=="render"]
    require(all(r["first_person"]=="true" for r in frames),"camera")
    errors,_,queued=check.pairs(server,ticks)
    trace=[r for r in server if r["event"] in ("ship_in","ship_out","walk_in","walk_out")]
    applied=[]
    crossed=[]
    direct=[]
    for first,sent,walk,out in zip(*(trace[i::4] for i in range(4)),strict=True):
        local=vec(first,"packet_ship_local_")
        gap=math.dist(local,vec(out,"local_"))
        require(local==vec(sent,"packet_ship_local_"),"packet")
        if not math.isfinite(float(sent["queued_x"])):
            direct.append((sent["world"],round(gap,6)))
            require(first["handled"]=="true" and first["age"]=="6","direct")
            continue
        applied.append(gap)
        if first["world"]!=walk["world"]:
            held,=[t for t in ticks if t["world"]==walk["world"]]
            require(int(sent["elapsed_ns"])<int(held["elapsed_ns"])<int(walk["elapsed_ns"])
                    and vec(held,"queued_")==vec(sent,"queued_")
                    and (vec(sent,"queued_")!=vec(walk,"queued_"))==(held["moving"]=="true")
                    and math.dist(vec(held,"contact_"),local)<1e-6,
                    "not a pending point")
            crossed.append((first["world"],held["world"]))
    end=[(t["world"],math.dist(vec(t,"local_"),vec(t,"contact_"))) for t in ticks]
    require(crossed==pending and direct==miss and max(applied)<1e-6 and
            all(gap<1e-6 or t in {b for a,b in crossed} for t,gap in end),"order or displacement")
    require(len(errors)==count and queued==len(applied)==count-len(direct),"pairs")
    holes=[]
    for r in ticks:
        x,y,z=vec(r,"local_")
        if 5.26<x<5.74 and ((4.65<y<5 and 21.26<z<21.50) or (3.65<y<4 and 22.26<z<22.74)):
            require(r["ground"]=="false","unexpected floor")
            holes.append((r["world"],r["age"]))
    print(name,"paired",queued,"max",max(applied),"direct",direct,"crossed",crossed,
          "peak end",max(gap for _,gap in end),"gaps",holes)
    print("tick",check.server_times(server),"render",check.gaps(frames,"elapsed_ns"))
    return e,server,holes


def shadow(e,server,limit,expected):
    # Compare the same real passenger to stored points. This never moves them.
    ticks={r["world"]:r for r in server if r["event"]=="server_end"}
    edge=data(e,"edge")
    require(edge and all(r[3]=="true" and "true" in r[1:3] for r in edge),"lost crew")
    points={}
    for t,y,z,distance,ok in data(e,"stored"):
        active=float(distance)<=1 and int(ticks[t]["age"])<=limit
        if active:
            points.setdefault((y,z),[]).append(ok)
        else:
            require(ok=="false","stale contact")
    cases=(("3.7664","22.3757","true"),("4.9216","21.32804","true"),
           ("4.9216","21.72804","false"),("4.0164","22.3757","false"))
    for (y,z,value),n in zip(cases,expected,strict=True):
        require(points.get((y,z),[])==[value]*n,"different sample count or support")
    print("stored tests",[(k,len(v)) for k,v in points.items()])


def first():
    _,_,holes=replay("stepSame24","c407b738","4555fb57",[("14638","14639")],[],1731)
    require(holes==[("15897","1"),("15898","2"),("15899","3"),("15904","2")],"same route")
    e,server,holes=replay("edge24","c407b738","1724a317",[("15143","15144")],
                          [("15896",1.081162)],1738)
    shadow(e,server,4,(5,5,8,5))
    require(holes==[("15894","3"),("15895","4"),("15900","3")] and
            [s[0] for s in data(e,"edge") if s[1]=="false"]==[t for t,_ in holes],"stair case")
    events=[(r["world"],r["event"],r["age"],r["handled"]) for r in server
            if r["world"] in ("15895","15896") and r["event"] in ("ship_in","walk_out","server_end")]
    require(events[:5]==[("15895","server_end","4","false"),("15895","ship_in","5","false"),
            ("15895","walk_out","5","true"),("15896","server_end","5","true"),
            ("15896","ship_in","6","true")],"age boundary")


def descent():
    e,server,holes=replay("descent24","7a9ac6ab","1724a317",[],[],1734)
    require(not holes and all(r[1]=="true" for r in data(e,"edge")),"different route")
    shadow(e,server,6,(3,3,0,0))
    _,_,holes=replay("lower24","7a9ac6ab","4555fb57",[("15237","15238")],[],1750)
    require(holes==[("15898","2"),("15903","1"),("15904","2")],"actual stairs")
    e,server,holes=replay("upper24","7a9ac6ab","1724a317",[],[],1734)
    require(holes==[("15894","2"),("15895","3"),("15900","1"),("15901","2")] and
            [s[0] for s in data(e,"edge") if s[1]=="false"]==[t for t,_ in holes],"actual edge")
    shadow(e,server,6,(7,8,8,8))


if __name__=="__main__":
    first()
    descent()
