#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""贴身衣装壳生成：从身体表面按高度带提取三角面，沿法线外扩成布料壳，作为新材质追加。

用于"露腰运动装"这类贴身衣物验收：不新增骨架、不改身体，
权重直接从被覆盖的身体顶点复制，保证随骨骼形变。
"""
import argparse, json, sys
import numpy as np
import pypmxvmd as pv
from scipy.spatial import cKDTree

PV = pv.common.models.pmx.PmxVertex
PM = pv.common.models.pmx.PmxMaterial
MF = pv.common.models.pmx.MaterialFlags


def mat_ranges(model):
    rng, o = {}, 0
    for mt in model.materials:
        n = mt.face_count // 3
        rng[mt.name_jp] = (o, o + n); o += n
    return rng


def face_normals(V, F):
    tri = V[F]
    n = np.cross(tri[:, 1] - tri[:, 0], tri[:, 2] - tri[:, 0])
    ln = np.linalg.norm(n, axis=1, keepdims=True); ln[ln == 0] = 1
    return n / ln


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument('--src', required=True)
    ap.add_argument('--out', required=True)
    ap.add_argument('--y0', type=float, required=True)
    ap.add_argument('--y1', type=float, required=True)
    ap.add_argument('--offset', type=float, default=0.28, help='沿法线外扩距离')
    ap.add_argument('--name', default='运动装')
    ap.add_argument('--color', default='0.16,0.18,0.22,1.0')
    ap.add_argument('--body-mats', default='体,肌')
    ap.add_argument('--decimate', type=int, default=1600, help='抽面目标三角形数（0=不抽）')
    ap.add_argument('--toon-from', default='裙', help='复制 toon/描边参数的参考材质')
    ap.add_argument('--xmax', type=float, default=2.3, help='只取 |x| 小于该值的躯干面（排除手臂）')
    ap.add_argument('--report', default='')
    a = ap.parse_args()

    m = pv.load_pmx(a.src)
    rng = mat_ranges(m)
    names = [n for n in a.body_mats.split(',') if n in rng]
    V = np.array([v.position for v in m.vertices])

    # 收集高度带内的身体三角形（顶点索引保持原模型索引，便于复制权重）
    picked = []
    for name in names:
        s, e = rng[name]
        for fi in range(s, e):
            tri = m.faces[fi]
            triV = V[tri]
            y = triV[:, 1].mean()
            if a.y0 <= y <= a.y1 and np.abs(triV[:, 0]).max() <= a.xmax:
                picked.append(fi)
    if not picked:
        sys.exit('高度带内没有身体面')
    F = np.array([m.faces[fi] for fi in picked], int)

    # 抽面：PMX 顶点索引是 16 位，整模顶点数必须 < 65536，且手机端也不该背 19k 面的衣服
    if a.decimate and len(F) > a.decimate:
        import trimesh, pymeshlab, tempfile, os
        used0 = np.unique(F)
        rmap = {int(v): i for i, v in enumerate(used0)}
        sub = trimesh.Trimesh(V[used0], np.array([[rmap[v] for v in tri] for tri in F]), process=False)
        with tempfile.TemporaryDirectory() as td:
            src_obj = os.path.join(td, 'g.obj'); sub.export(src_obj)
            ms = pymeshlab.MeshSet(); ms.load_new_mesh(src_obj)
            ms.apply_filter('meshing_decimation_quadric_edge_collapse',
                            targetfacenum=a.decimate, qualitythr=0.5,
                            preserveboundary=True, preservenormal=True)
            out_obj = os.path.join(td, 'd.obj'); ms.save_current_mesh(out_obj)
            dec = trimesh.load(out_obj, force='mesh', process=False)
        remap = np.array(used0)  # 抽面后顶点映射回原模型索引
        Vg = np.asarray(dec.vertices, float)
        # 每个抽面后顶点找最近的原模型顶点，用于继承索引（权重/UV）
        tree0 = cKDTree(V[used0])
        _, nearest = tree0.query(Vg, k=1)
        ids = remap[nearest]
        F = np.array([[ids[v] for v in tri] for tri in dec.faces], int)
        print('抽面: %d -> %d 三角形, 顶点 %d' % (len(picked), len(F), len(ids)))
    fn = face_normals(V, F)

    # 顶点法线（按面法线累加）
    vn = {}
    for k, tri in enumerate(F):
        for v in tri:
            vn[v] = vn.get(v, np.zeros(3)) + fn[k]
    for v in vn:
        l = np.linalg.norm(vn[v]); vn[v] = vn[v] / (l if l > 0 else 1)

    used = sorted(vn)
    remap = {v: i for i, v in enumerate(used)}
    newV, newUV, newW = [], [], []
    base = len(m.vertices)
    for v in used:
        ov = m.vertices[v]
        p = np.array(ov.position) + vn[v] * a.offset
        newV.append(p.tolist())
        newUV.append(list(ov.uv))
        # 权重照抄身体顶点
        newW.append((ov.weight_mode, [[int(b), float(w)] for b, w in ov.weight],
                     [list(x) for x in ov.additional_uvs], ov.edge_scale))
    newN = np.array([vn[v] for v in used])
    newF = np.array([[remap[v] + base for v in tri] for tri in F], int)

    for i in range(len(newV)):
        wm, wl, auv, es = newW[i]
        m.vertices.append(PV(position=newV[i], normal=newN[i].tolist(), uv=newUV[i],
                             additional_uvs=auv, weight_mode=wm, weight=wl, edge_scale=es))
    off = sum(len(m.faces) for _ in ())
    m.faces.extend([[int(x) for x in tri] for tri in newF])

    flags = MF(); flags.double_sided = True; flags.ground_shadow = True
    col = [float(x) for x in a.color.split(',')]
    ref = m.materials[[x.name_jp for x in m.materials].index(a.toon_from)] if a.toon_from in rng else None
    mat = PM(name_jp=a.name, name_en='sport_shell', diffuse_color=col,
             ambient_color=[0.5, 0.5, 0.55], specular_color=[0.0, 0.0, 0.0],
             specular_strength=0.0,
             edge_color=list(ref.edge_color) if ref else [0.1, 0.1, 0.12, 1.0],
             edge_size=ref.edge_size if ref else 0.6,
             texture_index=-1, texture_path='',
             toon_path=ref.toon_path if ref else '', toon_texture_index=ref.toon_texture_index if ref else -1,
             toon_sharing=ref.toon_sharing if ref else pv.common.pmx.types.ToonSharing.SEPARATE,
             flags=flags, face_count=len(newF) * 3)
    m.materials.append(mat)

    from pypmxvmd.common.pmx.report import PmxSectionReport
    r = m.parse_report
    counts = {'vertices': len(m.vertices), 'faces': len(m.faces), 'materials': len(m.materials),
              'bones': len(m.bones), 'morphs': len(m.morphs), 'textures': len(m.textures)}
    secs = tuple(PmxSectionReport(x.name, x.start_offset, x.end_offset,
                                  counts.get(x.name, x.record_count)) for x in r.sections)
    m.parse_report = type(r)(r.implementation, r.version, r.file_size, r.final_offset, secs)
    pv.save_pmx(m, a.out)

    info = {'src': a.src, 'out': a.out, 'band': [a.y0, a.y1], 'offset': a.offset,
            'source_faces': len(F), 'new_vertices': len(newV), 'new_triangles': len(newF),
            'material': a.name, 'color': col}
    print(json.dumps(info, ensure_ascii=False))
    if a.report:
        json.dump(info, open(a.report, 'w', encoding='utf-8'), ensure_ascii=False, indent=1)


if __name__ == '__main__':
    main()
