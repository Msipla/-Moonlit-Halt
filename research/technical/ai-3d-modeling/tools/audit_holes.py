#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""开口审计：把指定材质（默认身体相关）的边界边聚成环，报告每个洞的位置与尺寸。"""
import sys, json, math
from collections import defaultdict
import pypmxvmd as pv

BODY = ('体', '体2', '肌', '肌2', 'UP_Skin', 'Down_Skin', 'Up_Skin')


def loops_of(edges):
    """边界边集合 -> 闭合环列表（顶点序列）"""
    adj = defaultdict(list)
    for a, b in edges:
        adj[a].append(b); adj[b].append(a)
    seen = set(); loops = []
    for start in list(adj):
        if start in seen:
            continue
        loop = [start]; seen.add(start); cur = start; prev = None
        while True:
            nxt = [n for n in adj[cur] if n != prev and n not in seen] or \
                  [n for n in adj[cur] if n == loop[0]]
            if not nxt:
                break
            prev, cur = cur, nxt[0]
            if cur == loop[0]:
                break
            seen.add(cur); loop.append(cur)
            if len(loop) > 200000:
                break
        if len(loop) >= 3:
            loops.append(loop)
    return loops


def audit(path, mats=None):
    m = pv.load_pmx(path)
    names = [mt.name_jp for mt in m.materials]
    targets = set(mats) if mats else {n for n in names if n in BODY or 'skin' in n.lower()}
    off = 0; ranges = {}
    for mt in m.materials:
        n = mt.face_count // 3
        ranges[mt.name_jp] = (off, off + n); off += n

    edges = defaultdict(int)
    for tri in m.faces:
        for x, y in ((tri[0], tri[1]), (tri[1], tri[2]), (tri[2], tri[0])):
            edges[(x, y) if x < y else (y, x)] += 1

    out = {}
    for name in sorted(targets):
        if name not in ranges:
            continue
        a, b = ranges[name]
        used = set()
        for fi in range(a, b):
            used.update(m.faces[fi])
        bedges = [e for e in edges if edges[e] == 1 and e[0] in used and e[1] in used]
        loops = loops_of(bedges)
        info = []
        for lp in loops:
            pts = [m.vertices[i].position for i in lp]
            ys = [p[1] for p in pts]
            xs = [p[0] for p in pts]; zs = [p[2] for p in pts]
            # 近似周长
            per = sum(math.dist(pts[i], pts[(i + 1) % len(pts)]) for i in range(len(pts)))
            info.append({'verts': len(lp), 'perimeter': round(per, 2),
                         'y': [round(min(ys), 2), round(max(ys), 2)],
                         'x': [round(min(xs), 2), round(max(xs), 2)],
                         'z': [round(min(zs), 2), round(max(zs), 2)],
                         'label': classify(min(ys), max(ys))})
        info.sort(key=lambda d: -d['perimeter'])
        out[name] = {'tris': b - a, 'boundary_edges': len(bedges), 'loops': info[:12],
                     'loop_count': len(info)}
    return out


def classify(y0, y1):
    """按高度粗略标注部位（模型高约 20 单位，脚=0，头=20）"""
    c = (y0 + y1) / 2
    if c < 3: return '脚/踝'
    if c < 5: return '小腿'
    if c < 8: return '膝/大腿'
    if c < 11: return '胯/大腿根'
    if c < 13: return '腰/腹'
    if c < 15.5: return '胸/肋'
    if c < 17.5: return '肩/颈'
    if c < 19.5: return '头'
    return '头顶'


if __name__ == '__main__':
    path = sys.argv[1]
    mats = sys.argv[2:] or None
    r = audit(path, mats)
    for name, d in r.items():
        print('== %s  (%d 面, 边界边 %d, 环 %d)' % (name, d['tris'], d['boundary_edges'], d['loop_count']))
        for lp in d['loops']:
            print('    %-8s 顶点 %-5d 周长 %-7.2f Y %s  X %s  Z %s' % (
                lp['label'], lp['verts'], lp['perimeter'], lp['y'], lp['x'], lp['z']))
    print(json.dumps(r, ensure_ascii=False, indent=1)[:200])
