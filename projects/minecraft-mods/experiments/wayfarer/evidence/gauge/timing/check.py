"""Compare like-for-like windows. Never count time between resets as a long frame."""
import csv
from itertools import groupby
from pathlib import Path
from statistics import median

ROOT = Path(__file__).resolve().parent


def seq(values):
    return [k for k,_ in groupby(values)]


def require(ok, reason):
    if not ok:
        raise ValueError(reason)


def sample(index, frames):
    captured = index in (1,2)
    require(seq(r['level'] for r in frames)==['0','1','8','15','0'], "missing page")
    require(seq(r['screen'] for r in frames)==
            ["-","class_476","-","class_3935","-","class_3935","-"], "wrong route")
    gaps = []
    delays = []
    long = []
    prev = None
    for frame in frames:
        row = {k:int(v) for k,v in frame.items() if k!="screen"}
        require(row["lap"]==index and 181<=row["step"]<=640, row)
        require(all(row[k]>=0 for k in ("elapsed_ns","gc_ms","before_ns","read_ns","write_ns")),row)
        cost = row["read_ns"] + row["write_ns"]
        require((cost>0)==captured, row)
        delays.append(cost/1e6)
        if prev is not None:
            gap = row["elapsed_ns"]-prev["elapsed_ns"]
            require(0<gap and prev["before_ns"]+prev["read_ns"]+prev["write_ns"]<=gap,row)
            require(row["step"]>=prev["step"] and row["gc_ms"]>=prev["gc_ms"],row)
            gaps.append(gap/1e6)
            if gap>250000000:
                long.append((prev["step"],row["step"],gap/1e6,prev["read_ns"]/1e6,
                             prev["write_ns"]/1e6,row["gc_ms"]-prev["gc_ms"]))
        prev = row
    print(f"{index} capture={captured} frames={len(frames)} median={median(gaps):.3f} "
          f"max={max(gaps):.3f} >100={sum(x>100 for x in gaps)} >250={len(long)} "
          f"median(read+write)={median(delays):.3f}")
    for a,b,gap,read,write,gc in long:
        print(f"  {a}..{b} {gap:.3f} ms, read {read:.3f}, write {write:.3f}, GC delta {gc}")
    return len(long)


if __name__=="__main__":
    with (ROOT/"watch.csv").open(encoding="utf8") as stream:
        rows=list(csv.DictReader(stream))
    log=(ROOT/"play.txt").read_text(encoding="utf8").splitlines()
    require(not any(x.startswith("FAIL") for x in log),"failed client or server action")
    require(seq(r["lap"] for r in rows)==list("0123"),"not ABBA")
    count=0
    for lap,n in enumerate([440,326,339,388]):
        require(log[lap*19]==f"LAP {lap}" and
                log[lap*19+1:lap*19+19]==log[1:19] and
                log[lap*19+18]=="OK one book one supper empty barrel","route changed")
        frames=[r for r in rows if int(r["lap"])==lap]
        require(len(frames)==n, "missing frame")
        count+=sample(lap,frames)
    require(len(log)==76 and count==13,"record changed")
    print("Evidence reproduced. Long gaps remain in both configurations.")
