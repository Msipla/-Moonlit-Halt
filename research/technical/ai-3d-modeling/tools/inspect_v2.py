#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""第二层体检：逐材质边界/连通体混杂/裙骨/素体覆盖度"""
import sys, json, os
from collections import defaultdict
import pypmxvmd as pv

def run(path):
    m = pv.load_pmx(path)
    verts, faces, mats = m.vertices, m.faces, m.materials
    nv = len(verts)

    off = 0
    mat_tris = []            # 每个材质的三角形索引列表
    for mt in mats:
        n = mt.face_count // 3
        mat_tris.append(range(off, off + n))
        off += n

    # 并查集
    p = list(range(nv))
    def find(x):
        while p[x] != x:
            p[x] = p[p[x]]; x = p[x]
        return x
    for tri in faces:
        a, b, c = tri[0], tri[1], tri[2]
        ra, rb, rc = find(a), find(b), find(c)
        if rb != ra: p[rb] = ra
        ra = find(a); rc = find(c)
        if rc != ra: p[rc] = ra

    # 边界边
    ec = defaultdict(int)
    for tri in faces:
        a, b, c = tri[0], tri[1], tri[2]
        for x, y in ((a, b), (b, c), (c, a)):
            ec[(x, y) if x < y else (y, x)] += 1

    # 每材质：tri 数、边界边数、y 范围、连通体数
    mat_bnd = defaultdict(int)      # 材质名 -> 边界边数
    mat_ymin = {}
    mat_ymax = {}
    for mi, mt in enumerate(mats):
        ys = []
        bnd = 0
        for fi in mat_tris[mi]:
            tri = faces[fi]
            for x, y in ((tri[0], tri[1]), (tri[1], tri[2]), (tri[2], tri[0])):
                if ec[(x, y) if x < y else (y, x)] == 1:
                    bnd += 1
            ys.extend(verts[v].position[1] for v in tri)
        mat_bnd[mt.name_jp] = bnd
        mat_ymin[mt.name_jp] = round(min(ys), 2) if ys else None
        mat_ymax[mt.name_jp] = round(max(ys), 2) if ys else None

    # 连通体 -> 材质集合
    comp_mats = defaultdict(set)
    comp_tris = defaultdict(int)
    for mi, (mt, rng) in enumerate(zip(mats, mat_tris)):
        for fi in rng:
            comp_mats[find(faces[fi][0])].add(mt.name_jp)
        comp_tris[find(faces[rng[0]][0])] += (rng[-1] - rng[0] + 1)

    bnames = [b.name_jp for b in m.bones]
    skirt = [n for n in bnames if any(k in n for k in ('裙', 'スカート', 'skirt', 'Skirt'))]
    dress = [n for n in bnames if 'Dress' in n or 'dress' in n]
    bust = [n for n in bnames if '胸' in n or 'bust' in n.lower()]
    hair = [n for n in bnames if '髪' in n or '发' in n]

    return {
        'file': path,
        'materials': [{'name': mt.name_jp, 'tris': mt.triangle_count,
                       'boundary_edges': mat_bnd[mt.name_jp],
                       'bnd_ratio': round(mat_bnd[mt.name_jp] / max(mt.triangle_count * 3, 1), 3),
                       'y': [mat_ymin[mt.name_jp], mat_ymax[mt.name_jp]],
                       'tex': mt.texture_path} for mt in mats],
        'components': len(comp_mats),
        'skirt_bones': {'count': len(skirt), 'sample': skirt[:8]},
        'dress_bones': {'count': len(dress), 'sample': dress[:8]},
        'bust_bones': {'count': len(bust), 'sample': bust[:6]},
        'hair_bones': len(hair),
    }

if __name__ == '__main__':
    out = 'report/analysis2'
    os.makedirs(out, exist_ok=True)
    for path in sys.argv[1:]:
        r = run(path)
        fn = os.path.join(out, os.path.splitext(os.path.basename(path))[0] + '.json')
        json.dump(r, open(fn, 'w', encoding='utf-8'), ensure_ascii=False, indent=1)
        print('==', os.path.basename(path), 'comps', r['components'],
              'skirt', r['skirt_bones']['count'], 'dress', r['dress_bones']['count'],
              'bust', r['bust_bones']['count'])
        for mt in sorted(r['materials'], key=lambda x: -x['tris'])[:8]:
            print('   %-10s tris=%-6d bnd=%-5d ratio=%-5.2f y=%s' % (
                mt['name'], mt['tris'], mt['boundary_edges'], mt['bnd_ratio'], mt['y']))
