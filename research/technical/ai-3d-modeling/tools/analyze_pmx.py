#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""官方鸣潮 PMX 模型结构体检：材质 / 网格连通性 / 身体完整性 / 服装独立性 / 骨骼 / 权重
读取层复用 PyPMXVMD（load_pmx），分析层自行计算，不修改任何原始文件。
"""
import sys, os, json, time, argparse
from collections import defaultdict
import pypmxvmd as pv

SKIN_KW = ['肌', '皮肤', 'skin', 'body', '体_', '素体', 'face', '颜']
CLOTH_KW = ['裙', '衣', '服', '裤', '袜', '鞋', '披', '带', '饰', 'clot', 'dress', 'skirt',
            'shoe', 'sock', 'sleeve', 'coat', 'metal', 'jew', 'belt', 'glove', 'hat',
            'lace', 'leisi', '花边', '绑', '蝴蝶结', '帽子', '夹子', '发卡', '发带', '耳',
            'ring', 'belt', 'pants', 'dressin', 'dresstail', 'sleevein', 'headbow']
HAIR_KW = ['发', '髮', 'hair', 'bangs']
FACE_KW = ['颜', 'face', '目', 'eye', '眉', '睫', '口', '齿', '舌', 'nose', 'mouth',
           'eyebrow', 'eyelash', 'eyewhite', 'cheek', 'she', 'mei', 'kou', 'jie', 'bai', 'hi']


def classify(mat):
    n = (mat.name_jp or '').lower()
    t = (mat.texture_path or '').lower()
    blob = n + '|' + t
    # 皮肤优先（含 skin 贴图的即使名字带 up/down 也算皮肤）
    if any(k in blob for k in ['肌', '皮肤', '_skin', 'skin_', 'up_skin', 'down_skin']):
        return 'skin'
    if any(k in n for k in FACE_KW) and not any(k in n for k in ['带', '饰']):
        return 'face'
    if any(k in n for k in HAIR_KW):
        return 'hair'
    if any(k in n for k in CLOTH_KW):
        return 'cloth'
    if n in ('体', '体2', 'body'):
        return 'body_shell'   # 待连通性判定：可能是内衣/紧身衣
    return 'other'


class DSU:
    def __init__(self, n):
        self.p = list(range(n))

    def find(self, x):
        p = self.p
        while p[x] != x:
            p[x] = p[p[x]]
            x = p[x]
        return x

    def union(self, a, b):
        ra, rb = self.find(a), self.find(b)
        if ra != rb:
            self.p[rb] = ra


def analyze(path):
    t0 = time.time()
    m = pv.load_pmx(path)
    verts, faces, mats, bones, morphs = m.vertices, m.faces, m.materials, m.bones, m.morphs

    # --- 面 -> 材质区间 ---
    off, ranges = 0, []
    for i, mt in enumerate(mats):
        n = mt.face_count
        ranges.append((i, off, off + n))
        off += n
    tri_total = len(faces)
    idx_ok = (off == tri_total * 3)

    # --- 材质统计 ---
    mat_info = []
    for i, mt in enumerate(mats):
        mat_info.append({
            'idx': i, 'name': mt.name_jp, 'cls': classify(mt),
            'tris': mt.triangle_count, 'tex': mt.texture_path,
            'two_sided': bool(getattr(mt.flags, 'both_sides', False)),
        })
    cls_tris = defaultdict(int)
    for x in mat_info:
        cls_tris[x['cls']] += x['tris']

    # --- 顶点分类（按首次出现的材质）---
    vert_cls = {}
    for i, a, b in ranges:
        c = mat_info[i]['cls']
        for k in range(a, min(b, tri_total * 3)):
            v = faces[k // 3][k % 3]
            if v not in vert_cls or vert_cls[v] == 'other':
                vert_cls[v] = c

    # --- 连通性 ---
    dsu = DSU(len(verts))
    edge_cnt = defaultdict(int)
    for tri in faces:
        a, b, c = tri[0], tri[1], tri[2]
        dsu.union(a, b); dsu.union(b, c)
        for e in ((a, b), (b, c), (c, a)):
            edge_cnt[(e[0], e[1]) if e[0] < e[1] else (e[1], e[0])] += 1
    comps = defaultdict(lambda: {'tris': 0, 'mats': set(), 'cls': defaultdict(int)})
    for i, a, b in ranges:
        for k in range(a, min(b, tri_total * 3), 3):
            tri = faces[k // 3]
            r = dsu.find(tri[0])
            comps[r]['tris'] += 1
            comps[r]['mats'].add(mat_info[i]['name'])
            comps[r]['cls'][mat_info[i]['cls']] += 1
    comp_list = sorted(
        [{'root': r, 'tris': v['tris'], 'mats': sorted(v['mats']),
          'cls': dict(v['cls'])} for r, v in comps.items()],
        key=lambda x: -x['tris'])

    # --- 边界边（开口/破面）---
    boundary = sum(1 for v in edge_cnt.values() if v == 1)
    nonmani = sum(1 for v in edge_cnt.values() if v > 2)
    bverts = set()
    for (a, b), c in edge_cnt.items():
        if c == 1:
            bverts.add(a); bverts.add(b)
    bcls = defaultdict(int)
    for v in bverts:
        bcls[vert_cls.get(v, 'unknown')] += 1

    # --- 高度分带（判断身体是否被服装裁掉）---
    ys = [v.position[1] for v in verts]
    ymin, ymax = min(ys), max(ys)
    h = max(ymax - ymin, 1e-6)
    BANDS = 10
    band = defaultdict(lambda: defaultdict(int))
    for i, a, b in ranges:
        c = mat_info[i]['cls']
        for k in range(a, min(b, tri_total * 3), 3):
            tri = faces[k // 3]
            y = (verts[tri[0]].position[1] + verts[tri[1]].position[1] + verts[tri[2]].position[1]) / 3
            bi = min(BANDS - 1, max(0, int((y - ymin) / h * BANDS)))
            band[bi][c] += 1

    # --- 权重 ---
    wmode = defaultdict(int)
    zero_w, infl_hist = 0, defaultdict(int)
    max_infl = 0
    for v in verts:
        wmode[str(getattr(v.weight_mode, 'name', v.weight_mode))] += 1
        ws = [w for _, w in v.weight]
        nz = sum(1 for w in ws if w > 0)
        infl_hist[nz] += 1
        max_infl = max(max_infl, nz)
        if nz == 0:
            zero_w += 1
    total_v = len(verts)
    sum_infl = sum(k * n for k, n in infl_hist.items())

    # --- 骨骼 ---
    bnames = [b.name_jp for b in bones]
    def has(*kws):
        return [n for n in bnames if any(k.lower() in n.lower() for k in kws)]
    std = ['センター', '上半身', '下半身', '頭', '左腕', '右腕', '左足', '右足', '首']
    std_missing = [s for s in std if s not in bnames]
    cloth_bones = has('裙', 'スカート', 'skirt', '胸', 'bust', '衣', 'coat', 'dress', '带', '披')
    ik = sum(1 for b in bones if b.ik_target_index is not None)

    return {
        'file': path,
        'bytes': os.path.getsize(path),
        'name': getattr(m.header, 'name_jp', '') if hasattr(m.header, 'name_jp') else '',
        'comment': (getattr(m.header, 'comment', '') or '')[:200],
        'counts': {'vertices': total_v, 'triangles': tri_total, 'materials': len(mats),
                   'textures': len(m.textures), 'bones': len(bones), 'morphs': len(morphs)},
        'index_ranges_consistent': idx_ok,
        'bbox': {'ymin': round(ymin, 3), 'ymax': round(ymax, 3), 'height': round(h, 3)},
        'cls_tris': dict(cls_tris),
        'materials': mat_info,
        'components': {'count': len(comp_list), 'top': comp_list[:8]},
        'boundary': {'edges': boundary, 'nonmanifold_edges': nonmani,
                     'boundary_verts_by_cls': dict(bcls)},
        'y_bands': {str(k): dict(v) for k, v in sorted(band.items())},
        'weights': {'modes': dict(wmode), 'zero_weight_vertices': zero_w,
                    'avg_influences': round(sum_infl / total_v, 3) if total_v else 0,
                    'max_influences': max_infl, 'hist': dict(sorted(infl_hist.items()))},
        'bones': {'count': len(bones), 'ik_chains': ik,
                  'standard_missing': std_missing,
                  'cloth_related_sample': cloth_bones[:25],
                  'cloth_related_count': len(cloth_bones)},
        'elapsed_s': round(time.time() - t0, 2),
    }


if __name__ == '__main__':
    ap = argparse.ArgumentParser()
    ap.add_argument('pmx', nargs='+')
    ap.add_argument('-o', '--out', default='report/analysis')
    a = ap.parse_args()
    os.makedirs(a.out, exist_ok=True)
    res = []
    for p in a.pmx:
        r = analyze(p)
        res.append(r)
        fn = os.path.join(a.out, os.path.splitext(os.path.basename(p))[0] + '.json')
        json.dump(r, open(fn, 'w', encoding='utf-8'), ensure_ascii=False, indent=1)
        print('OK %-40s v=%d tri=%d mat=%d bone=%d comp=%d bnd=%d %.1fs' % (
            os.path.basename(p), r['counts']['vertices'], r['counts']['triangles'],
            r['counts']['materials'], r['counts']['bones'], r['components']['count'],
            r['boundary']['edges'], r['elapsed_s']))
    json.dump(res, open(os.path.join(a.out, '_summary.json'), 'w', encoding='utf-8'),
              ensure_ascii=False, indent=1)
