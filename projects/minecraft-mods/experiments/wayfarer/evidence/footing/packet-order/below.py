"""Read only the part of spar19 before any berth setup."""
from quayside import ROOT, data, events, require
import json


def check():
    path = ROOT / "whitecap/below"
    tags = (path / "route.txt").read_text()
    require("6a0cede381265ac7ea859fac897009e8ed5b857965e7a3d47ab6c56a78e46ffa" in tags and
            "54ffe5c0e8f2ff4e0b0fc8f95e65ce11ab766baa848f4ba0cb5f991641891568" in tags, "jar or level")
    log = events(path / "journal.txt.gz")
    cutoff, = [i for i, e in enumerate(log) if e[0] == "fixture"]
    before = log[:cutoff]
    require(not any(data(before, k) for k in ("arrive", "RMB", "nav", "press", "spar")), "setup")
    server, client = [data(before, tag) for tag in ("entry", "arrival")]
    require(len(server) == 125 and len(client) == 105, "sample count")
    def y(row):
        return float(row[2].rstrip(","))
    for a in (server, client):
        require([int(r[0]) for r in a] == list(range(1, len(a)+1)), "ticks")
    high = y(server[0])
    low = y(server[3])
    print("server 1-3", high, "server 4-125 and observed client 1-105", low, "drop", high-low)
    require(abs(high-low-1.046875) < 1e-7 and all(y(r) == high for r in server[:3]), "wrong initial pose")
    require(all(abs(y(r)-low) < .00001 and r[4] == "true" for r in server[3:]+client), "different height")
    require(all(r[5] == "true" for r in server[3:]), "not aboard")
    require(not data(log, "spar") and data(log, "done") == [["805", "0"]], "unplanned voyage")
    out = json.loads((path / "after.json").read_text())
    print("after failed setup", out["hp"], out["ship"], out["position"])


if __name__ == "__main__":
    check()
