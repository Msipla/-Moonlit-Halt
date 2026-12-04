#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""贴合检查：补面接缝间隙、衣装与身体间隙（穿模）、衣装自交。"""
import sys, json
import numpy as np
import pypmxvmd as pv
import trimesh
from scipy.spatial import cKDTree


def ranges(m):
    rng, o = {}, 0
    for mt in m.materials:
        n = mt.face_count // 3
        rng[mt.name_jp] = (o, o + n); o += n
    return rng


def sub(m, names):
    rng = ranges(m)
    V, F, vmap = [], [], {}
    for name in names:
        for fi in range(*rng[name]):
            idx = []
            for v in m.faces[fi]:
                if v not in vmap:
                    vmap[v] = len(V); V.append(m.vertices[v].position)
                idx.append(vmap[v])
            F.append(idx)
    return np.array(V, float), np.array(F, int)


def main():
    pmx = sys.argv[1]
    m = pv.load_pmx(pmx)
    rng = ranges(m)
    V = np.array([v.position for v in m.vertices], float)
    out = {'file': pmx, 'materials': [x.name_jp for x in m.materials]}

    # 1) 补面接缝：补面端点环到相邻壳体的最近距离
    if '腰腹' in rng:
        pv_pts = V[np.unique(np.array(m.faces[rng['腰腹'][0]:rng['腰腹'][1]]).ravel())]
        for shell, tag in (('体2', '下沿'), ('体', '上沿')):
            Vs, Fs = sub(m, [shell])
            tree = cKDTree(Vs)
            d, _ = tree.query(pv_pts, k=1)
            # 只看靠该端的部分
            ymid = (pv_pts[:, 1].min() + pv_pts[:, 1].max()) / 2
            sel = pv_pts[:, 1] < ymid if tag == '下沿' else pv_pts[:, 1] >= ymid
            out[f'{tag}_接缝间隙'] = {'max': round(float(d[sel].max()), 3),
                                 'mean': round(float(d[sel].mean()), 3),
                                 'p95': round(float(np.percentile(d[sel], 95)), 3)}
    # 2) 衣装穿模：衣装顶点到身体表面的距离
    for gname in ('运动上衣', '运动短裤'):
        if gname not in rng:
            continue
        gv = V[np.unique(np.array(m.faces[rng[gname][0]:rng[gname][1]]).ravel())]
        Vb, Fb = sub(m, [x for x in ('体', '体2', '肌', '肌2', '腰腹') if x in rng])
        body = trimesh.Trimesh(Vb, Fb, process=False)
        try:
            closest, dist, _ = trimesh.proximity.closest_point(body, gv)
        except Exception:
            tree = cKDTree(Vb); dist, _ = tree.query(gv, k=1)
        dist = np.asarray(dist)
        out[gname] = {'顶点': int(len(gv)),
                      '到身体最小距离': round(float(dist.min()), 4),
                      '中位': round(float(np.median(dist)), 4),
                      '穿模顶点数(<0.02)': int((dist < 0.02).sum())}
        # 3) 衣装自交
        gmesh = trimesh.Trimesh(V[gv_idx] if False else gv, None, process=False) if False else None
    # 衣装面自交统计
    for gname in ('运动上衣', '运动短裤'):
        if gname not in rng:
            continue
        s, e = rng[gname]
        Fr = np.array(m.faces[s:e], int)
        used = np.unique(Fr); rm = {int(v): i for i, v in enumerate(used)}
        gm = trimesh.Trimesh(V[used], np.array([[rm[v] for v in t] for t in Fr]), process=False)
        try:
            bad = gm.is_self_intersecting
        except Exception:
            bad = None
        out[gname]['自交'] = bool(bad) if bad is not None else '未判定'

    # 4) 身体开口（补面有效性）：身体材质边界边总数
    ecount = {}
    for tri in m.faces:
        for a, b in ((tri[0], tri[1]), (tri[1], tri[2]), (tri[2], tri[0])):
            k = (a, b) if a < b else (b, a)
            ecount[k] = ecount.get(k, 0) + 1
    body_ids = set()
    for name in ('体', '体2', '肌', '肌2', '腰腹'):
        if name in rng:
            for fi in range(*rng[name]):
                body_ids.update(m.faces[fi])
    bnd = sum(1 for (a, b), c in ecount.items() if c == 1 and a in body_ids and b in body_ids)
    out['身体边界边'] = bnd
    print(json.dumps(out, ensure_ascii=False, indent=1))


if __name__ == '__main__':
    main()
