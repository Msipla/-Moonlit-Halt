"""Check obstruction runs on the same disposable berth."""
from quayside import ROOT, data, events, json, math, require, sequence, stats


def stern(version):
    folder = ROOT / "whitecap" / ("wall" + version)
    old = version == "17"
    route = (folder / "route.txt").read_text().splitlines()
    sha = {"17":"c08c21bf", "19":"6a0cede3", "21":"a9948887"}[version]
    require(route[1].startswith(sha) and route[2].startswith("919f4ab9")
            and route[4].startswith("54ffe5c0") and "All dimensions are saved" in route[-1], "run")
    e = events(folder / "journal.txt.gz")
    require(not data(e, "FAIL") and ["docked", "intact"] in data(e, "OK"), "did not lock")
    require([r[1] for r in data(e, "arrive")] ==
            "dining galley aisle door depart return landing".split(), "different route")
    fixture, = data(e, "fixture")
    require(fixture[0] == "109" and abs(float(fixture[1])+float(fixture[2])-.06) < 1e-7,
            "wrong stern offset")
    require(len(data(e, "arrival")) == 105 and len(data(e, "entry")) == 125 and
            all(abs(float(r[2][:-1])-69.97775531) < .01 for r in data(e, "arrival")+data(e, "entry")),
            "wrong deck")
    s, tip = data(e, "sea"), data(e, "tip")
    require(len(s) == len(tip) > 1000 and all(a[0] == b[0] for a,b in zip(s,tip)), "sample count")
    require(all(int(b[0]) == int(a[0])+1 for a,b in zip(s,s[1:])), "server gap")
    require(sequence(s, 11) == ["false","true","false","true","false"] and
            sequence(s, 12) == ["true","false","true","false","true"], "sailing phases")
    require(all(r[9] == "true" and float(r[10]) == 20 and float(r[19]) > 69.9
                and r[15:18] == ["1"]*3 for r in s), "passenger or cargo")
    spar, = data(e, "spar")
    require(spar[1] == "true" and float(spar[3]) < -1 and
            any(r[0] == spar[0] and float(r[4]) < -38 and r[11] == "true" for r in s),
            "obstacle placed before departure")
    require(all((r[5] == "true") == (int(r[0]) >= int(spar[0])) for r in tip), "stone")
    require(abs(float(tip[0][3])-.06) < .00001 and float(s[-1][5]) == 0, "pose")
    def xz(r):
        return float(r[2]), float(r[4])
    dx = math.dist(xz(s[0]), xz(s[-1]))
    margin = -max(float(t[4]) for t in tip if t[5] == "true")
    hit = [r for r in tip if r[5] == "true" and [math.floor(float(v)) for v in r[1:4]] == [0,82,0]]
    messages = [" ".join(r[3:]) for r in data(e,"stop")]
    require(len(messages) == 3 and all(m.startswith("抵达" if old else "船尾受阻") for m in messages),
            "wrong message")
    if old:
        require(hit and hit[-1] == tip[-1] and dx < .02, "did not reach final cell")
    else:
        require(not hit and margin > 2.7 and 3 < dx < 4, "did not stop short")
    saved = json.loads((folder / "after.json").read_text())
    require(saved["hp"] == 20 and saved["ship"] == 3 and saved["ground"] and
            math.dist(saved["position"], list(map(float, s[-1][18:21]))) < .001, "saved feet")
    if version == "21":
        starts = {int(t):int(ns) for t, ns in data(e, "start")}
        first = int(data(e, "frame")[0][1])
        print("slow START intervals (world, ms from first recorded render)",
              [(t, round((ns-first)/1e6), round((starts[t+1]-first)/1e6))
               for t, ns in starts.items() if starts.get(t+1,ns)-ns > 250_000_000])
        a,b = (starts[int(r[0])] for r in (s[0],s[-1]))
        stats([r for r in e if r[0] in ("start","frame") and a <= int(r[2]) <= b])
        voyage = json.loads((folder / "voyage.json").read_text())
        require(voyage["level"] == saved["sha256"] and voyage["obstacle"] == "stone" and
                voyage["keel"] == "keel" and voyage["home"] == [[0,-47],[0,-31]] and
                voyage["draft"] == [[0,-31]] and math.dist(voyage["berth"][:2], xz(s[0])) < .001 and
                math.dist([voyage["position"][a] for a in "xz"], xz(s[-1])) < .001, "saved return")
    print(version, len(s), "cruise", sum(r[11] == "true" for r in s), "to berth", round(dx,6),
          "margin", round(margin,6), "tip Z", round(float(tip[-1][3]),6), messages[0])


if __name__ == "__main__":
    stern("17")
    stern("19")
    stern("21")
