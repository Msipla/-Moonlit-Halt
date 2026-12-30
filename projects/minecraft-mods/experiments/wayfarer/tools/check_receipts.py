"""Check every counter handoff, including the nine selected inventory slots."""
import csv
import sys
from pathlib import Path

from check_boarding import delivery, transitions
from check_tidehouse import decode, require


ROOT = Path(__file__).resolve().parents[1] / "evidence/harbor/receipts"


def table(name):
    with (ROOT / f"{name}.csv").open(encoding="utf8") as f:
        return list(csv.DictReader(f))


def replay(server, client):
    held = delivery(server)
    require(len(server) == 930 and len(client) == 411 and held[0]["world"] == "1913", "sample length")
    require(transitions(r["signal"] for r in held) == ["2","1","0"], "quay lights")
    require(sum(r["ground"] == "false" for r in held) == 31, "ground log")
    require(transitions(r["aboard"] for r in held) == ["false","true"], "boarding")
    require(transitions(r["docked"] for r in held) == ["true","false","true"], "stop")
    require(held[-1]["stowed"] == "true" and held[-1]["signal"] == "0", "bridge")
    order = []
    for i,r in enumerate(client):
        require(int(r["frame"]) == i and (not i or float(client[i-1]["ms"]) < float(r["ms"])), r)
        stacks = [r[k] for k in ("shuttle","counter","hand")]
        require(set(stacks) <= {"empty","written_book"} and stacks.count("written_book") <= 1, r)
        order.append(stacks.index("written_book") if "written_book" in stacks else -1)
    require(transitions(order) == [-1,0,1,2], "gap or repeated delivery")
    i = order.index(2)
    print(f"{len(server)} ticks, {len(client)} frames, handoff {i-1} -> {i}, "
          f"{float(client[i]['ms'])-float(client[i-1]['ms']):.3f} ms")


def hotbar(rows, frames):
    require([int(r["frame"]) for r in frames] == list(range(1,len(frames)+1)), "missing frame")
    require(all(int(b["ns"])>int(a["ns"]) for a,b in zip(frames,frames[1:])), "frame times")
    slots = [8,4,2,6,0,7,1,5,3]
    for table in (frames,rows):
        require(transitions(int(r["round"]) for r in table) == list(range(1,10)), "skipped slot")
    for k,slot in enumerate(slots,1):
        cycle = [r for r in rows if int(r["round"]) == k]
        require(all(int(r["counter"])+int(r["books"]) == k+1 for r in cycle), "copies")
        require(transitions(r["counter"] for r in cycle) == ["1","0"], "round order")
        require(all(int(r["selected"]) == slot for r in cycle if r["counter"] == "0"), "server slot")
        require(all(int(b["world"]) == int(a["world"])+1 for a,b in zip(cycle,cycle[1:])), "tick gap")
        gaze = [r for r in frames if int(r["round"]) == k]
        require(all(int(r["selected"]) == slot for r in gaze), "slot selection")
        require(all(int(r["books"]) == k+int(r["hand"]) for r in gaze), "client inventory")
        states = [(int(r["counter"]),int(r["hand"])) for r in gaze]
        require(transitions(states) in ([(0,0),(1,0),(0,1)],[(1,0),(0,1)]), f"gap or duplicate slot {slot}")
        i = states.index((0,1))
        require(gaze[i-1]["presented"] == "1", "took before tray ready")
        print(f"Slot {slot}: frames {gaze[i-1]['frame']} -> {gaze[i]['frame']}, "
              f"{(int(gaze[i]['ns'])-int(gaze[i-1]['ns']))*1e-6:.3f} ms")


def check():
    log = (ROOT / "play.txt").read_text(encoding="utf8").splitlines()
    require(not [s for s in log if s.startswith("FAIL")], "probe failure")
    uses = [r for r in log if r.startswith("click ")]
    require(len(uses) == 11 and all(r.endswith(" SUCCESS") for r in uses), "interaction")
    require(len(table("counts")) == 433 and len(table("slots")) == 327, "missing rounds")
    for tag in ["earlier supper aboard","signed pages intact","still holding original","client ten books"]:
        require("OK "+tag in log, tag)
    for i in range(1,10):
        for marker in ["client pages", "server title and pages", "client match"]:
            require(f"OK {marker} {i}" in log, marker)
    client = table("client")
    replay(table("server"),client)
    hotbar(table("counts"), table("slots"))
    if "--decode" in sys.argv:
        book = [float(r["ms"]) for r in client if int(r["step"]) <= 370]
        decode(ROOT,"take",book)


if __name__ == "__main__":
    check()
