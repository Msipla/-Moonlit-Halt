#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""腰腹补面：在缺失高度带放样一段躯干筒，缝合进 PMX。

思路（不改原网格、不重拓扑）：
1. 在缺口下沿（腿/胯壳顶部）与上沿（胸壳底部）各切一条闭合截面环；
2. 用极坐标把两条环归一成同样的 N 个角度采样，按高度插值出中间环，并加腰部收束；
3. 两端各加一个盖，使插入体自封闭；
4. 属性继承：UV 与权重取最近的身体顶点（KDTree 反距离加权，最多 4 骨）；
5. 作为新材质追加到 PMX 末尾（面也追加在面数组末尾），不影响既有材质区间。

输出的新文件不覆盖原件。
"""
import argparse, sys, json, math
import numpy as np
import pypmxvmd as pv
PV = pv.common.models.pmx.PmxVertex
PM = pv.common.models.pmx.PmxMaterial
MF = pv.common.models.pmx.MaterialFlags
from scipy.spatial import cKDTree
from trimesh.intersections import mesh_plane

UP, NORM = np.array([0, 1.0, 0]), np.array([0, 1.0, 0])


def mat_ranges(model):
    rng, o = {}, 0
    for mt in model.materials:
        n = mt.face_count // 3
        rng[mt.name_jp] = (o, o + n)
        o += n
    return rng


def submesh(model, names):
    rng = mat_ranges(model)
    V, F, vmap = [], [], {}
    for name in names:
        a, b = rng[name]
        for fi in range(a, b):
            tri = model.faces[fi]
            idx = []
            for v in tri:
                if v not in vmap:
                    vmap[v] = len(V); V.append(model.vertices[v].position)
                idx.append(vmap[v])
            F.append(idx)
    return np.array(V, float), np.array(F, int)


def _chain_loops(segs):
    """把线段链成闭环，返回点序列列表"""
    key = lambda p: (round(p[0], 4), round(p[1], 4), round(p[2], 4))
    adj = {}
    for a, b in segs:
        ka, kb = key(a), key(b)
        adj.setdefault(ka, []).append(kb)
        adj.setdefault(kb, []).append(ka)
    seen, loops = set(), []
    for s in list(adj):
        if s in seen:
            continue
        loop = [s]; seen.add(s); cur = s; prev = None
        while True:
            nxt = [n for n in adj[cur] if n != prev]
            if not nxt:
                break
            prev, cur = cur, nxt[0]
            if cur == loop[0]:
                break
            if cur in seen:
                break
            seen.add(cur); loop.append(cur)
        if len(loop) >= 8:
            loops.append(loop)
    return [np.array(l, float) for l in loops]


def _area_xz(pts):
    x, z = pts[:, 0], pts[:, 2]
    return 0.5 * abs(np.dot(x, np.roll(z, -1)) - np.dot(z, np.roll(x, -1)))


def slice_ring(V, F, y, xlim=2.6, min_pts=24, min_area=0.4):
    """在 y 高度切出最大的那条闭合轮廓（外表面），按角度排序"""
    import trimesh
    mesh = trimesh.Trimesh(V, F, process=False)
    seg = mesh_plane(mesh, NORM, np.array([0, y, 0]))
    if len(seg) == 0:
        return None, None
    loops = _chain_loops(seg)
    cand = []
    for lp in loops:
        core = lp[np.abs(lp[:, 0]) < xlim]
        if len(core) < min_pts:
            continue
        a = _area_xz(core)
        if a < min_area:
            continue
        cand.append((a, core))
    if not cand:
        return None, None
    cand.sort(key=lambda t: -t[0])
    pts = cand[0][1]
    c = pts.mean(0)
    ang = np.arctan2(pts[:, 2] - c[2], pts[:, 0] - c[0])
    return pts[np.argsort(ang)], c


def ring_profile(pts, c, n):
    """把环采样成 n 个等角度半径"""
    ang = np.arctan2(pts[:, 2] - c[2], pts[:, 0] - c[0])
    rad = np.hypot(pts[:, 0] - c[0], pts[:, 2] - c[2])
    order = np.argsort(ang)
    a, r = ang[order], rad[order]
    a = np.concatenate([a, a[:1] + 2 * np.pi])
    r = np.concatenate([r, r[:1]])
    grid = np.linspace(-np.pi, np.pi, n, endpoint=False)
    return np.interp(grid, a, r), grid


def build_tube(low, high, n=64, rings=10, pinch=0.10, tuck=0.985,
               y_start=None, y_end=None):
    (p_lo, c_lo), (p_hi, c_hi) = low, high
    r_lo, th = ring_profile(p_lo, c_lo, n)
    r_hi, _ = ring_profile(p_hi, c_hi, n)
    y0 = p_lo[:, 1].mean() if y_start is None else y_start
    y1 = p_hi[:, 1].mean() if y_end is None else y_end
    ys = np.linspace(y0, y1, rings)
    verts, layers = [], []
    for i, y in enumerate(ys):
        t = i / (rings - 1)
        tt = min(1.0, max(0.0, t))
        r = (r_lo * (1 - tt) + r_hi * tt) * (1.0 - pinch * math.sin(math.pi * tt)) * tuck
        c = c_lo * (1 - tt) + c_hi * tt
        ring = np.stack([c[0] + r * np.cos(th), np.full(n, y), c[2] + r * np.sin(th)], axis=1)
        layers.append(list(range(len(verts), len(verts) + n)))
        verts.extend(ring.tolist())
    faces, caps = [], []
    for i in range(rings - 1):
        a, b = layers[i], layers[i + 1]
        for k in range(n):
            k2 = (k + 1) % n
            faces.append([a[k], a[k2], b[k2]])
            faces.append([a[k], b[k2], b[k]])
    # 两端封面（藏在相邻壳体内，只为自封闭）
    for layer, flip in ((layers[0], True), (layers[-1], False)):
        ctr = np.mean([verts[i] for i in layer], axis=0)
        ci = len(verts); verts.append(ctr.tolist())
        for k in range(n):
            k2 = (k + 1) % n
            tri = [layer[k2], layer[k], ci] if flip else [layer[k], layer[k2], ci]
            faces.append(tri); caps.append(len(faces) - 1)
    # 统一朝向：侧壁朝外（径向），盖子朝下/朝上
    V = np.array(verts, float); F = np.array(faces, int)
    tri = V[F]
    nrm = np.cross(tri[:, 1] - tri[:, 0], tri[:, 2] - tri[:, 0])
    cen = tri.mean(1)
    axis_xz = np.array([V[:, 0].mean(), V[:, 2].mean()])
    rad = cen - np.array([axis_xz[0], 0.0, axis_xz[1]]) - np.stack([np.zeros(len(cen)), cen[:, 1], np.zeros(len(cen))], 1)
    rad = np.stack([cen[:, 0] - axis_xz[0], np.zeros(len(cen)), cen[:, 2] - axis_xz[1]], 1)
    ln = np.linalg.norm(rad, axis=1); ln[ln == 0] = 1
    rad /= ln[:, None]
    capset = set(caps)
    for fi in range(len(F)):
        if fi in capset:
            want_down = cen[fi, 1] < (V[:, 1].mean())
            ok = (nrm[fi, 1] < 0) == want_down
        else:
            ok = float(np.dot(nrm[fi], rad[fi])) >= 0
        if not ok:
            F[fi] = [F[fi, 0], F[fi, 2], F[fi, 1]]
    return V, F


def vertex_normals(V, F):
    n = np.zeros_like(V)
    tri = V[F]
    fn = np.cross(tri[:, 1] - tri[:, 0], tri[:, 2] - tri[:, 0])
    for i in range(3):
        np.add.at(n, F[:, i], fn)
    ln = np.linalg.norm(n, axis=1, keepdims=True)
    ln[ln == 0] = 1
    return n / ln


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument('--src', required=True)
    ap.add_argument('--out', required=True)
    ap.add_argument('--lower-mat', default='体2', help='下沿所属材质')
    ap.add_argument('--upper-mat', default='体', help='上沿所属材质')
    ap.add_argument('--lower-y', type=float, default=None)
    ap.add_argument('--upper-y', type=float, default=None)
    ap.add_argument('--rings', type=int, default=10)
    ap.add_argument('--pinch', type=float, default=0.10)
    ap.add_argument('--samples', type=int, default=64)
    ap.add_argument('--name', default='腰腹')
    ap.add_argument('--skin-mat', default='体', help='用于复制贴图/描边与 UV 的参考材质')
    ap.add_argument('--uv-band', type=float, default=0.9, help='UV 取样带高度（自选择上沿向上）')
    ap.add_argument('--overlap-lo', type=float, default=0.15, help='下沿向下重叠量')
    ap.add_argument('--overlap-hi', type=float, default=0.25, help='上沿向上重叠量')
    ap.add_argument('--report', default='')
    a = ap.parse_args()

    m = pv.load_pmx(a.src)
    rng = mat_ranges(m)

    # 自动找上下沿：在下壳材质里往上扫，找最后一个有截面的高度；上壳材质往下扫
    Vl, Fl = submesh(m, [a.lower_mat])
    Vu, Fu = submesh(m, [a.upper_mat, a.skin_mat])
    lo_y = a.lower_y
    if lo_y is None:
        cand = [y for y in np.arange(9.0, 16.5, 0.1) if slice_ring(Vl, Fl, y)[0] is not None]
        lo_y = float(max(cand)); print('下沿自动定位 y=%.2f' % lo_y)
    hi_y = a.upper_y
    if hi_y is None:
        cand = [y for y in np.arange(16.5, 9.0, -0.1) if slice_ring(Vu, Fu, y)[0] is not None]
        hi_y = float(min(cand)); print('上沿自动定位 y=%.2f' % hi_y)
    if hi_y <= lo_y + 0.3:
        sys.exit('上下沿高度异常：%.2f / %.2f' % (lo_y, hi_y))

    lo_ring = slice_ring(Vl, Fl, lo_y)
    hi_ring = slice_ring(Vu, Fu, hi_y)
    if lo_ring[0] is None or hi_ring[0] is None:
        sys.exit('切片失败：下沿 %d 点 / 上沿 %d 点' % (
            0 if lo_ring[0] is None else len(lo_ring[0]),
            0 if hi_ring[0] is None else len(hi_ring[0])))
    print('下沿环 %d 点 中心(%.2f,%.2f) | 上沿环 %d 点 中心(%.2f,%.2f)' % (
        len(lo_ring[0]), lo_ring[1][0], lo_ring[1][2],
        len(hi_ring[0]), hi_ring[1][0], hi_ring[1][2]))

    V, F = build_tube(lo_ring, hi_ring, a.samples, a.rings, a.pinch,
                      y_start=lo_y - a.overlap_lo, y_end=hi_y + a.overlap_hi)
    N = vertex_normals(V, F)

    # 权重继承源：身体四层
    src_names = [n for n in ('体', '体2', '肌', '肌2') if n in rng]
    Vs, Fs = submesh(m, src_names)
    tree = cKDTree(Vs)
    dist, idx = tree.query(V, k=3)

    # UV 继承源：参考材质靠上沿的一圈顶点（颜色一致、不易采到暗部）
    uv_rng = rng[a.skin_mat]
    uv_ids = []
    for fi in range(uv_rng[0], uv_rng[1]):
        for v in m.faces[fi]:
            pv_pos = m.vertices[v].position
            if abs(pv_pos[1] - hi_y) <= a.uv_band:
                uv_ids.append(v)
    uv_ids = sorted(set(uv_ids))
    if not uv_ids:
        sys.exit('UV 取样带内没有参考顶点，调大 --uv-band')
    uv_pos = np.array([m.vertices[v].position for v in uv_ids])
    uv_tree = cKDTree(uv_pos[:, [0, 2]])
    _, uv_hit = uv_tree.query(V[:, [0, 2]], k=1)
    uv_src = [uv_ids[i] for i in uv_hit]
    print('UV 取样顶点 %d 个（%s, y=%.2f±%.2f）' % (len(uv_ids), a.skin_mat, hi_y, a.uv_band))

    skin_i = rng.get(a.skin_mat, rng[list(rng)[0]])
    skin_mat = m.materials[[mt.name_jp for mt in m.materials].index(a.skin_mat)]
    base = len(m.vertices)
    new_verts = []
    for i in range(len(V)):
        nb = []
        wsum = 0.0
        for j in range(3):
            w = 1.0 / max(dist[i, j], 1e-4)
            nb.append((idx[i, j], w)); wsum += w
        bone_acc = {}
        for vi, w in nb:
            sv = m.vertices[vi]
            for bidx, bw in sv.weight:
                bone_acc[bidx] = bone_acc.get(bidx, 0.0) + bw * (w / wsum)
        top = sorted(bone_acc.items(), key=lambda kv: -kv[1])[:4]
        tot = sum(w for _, w in top) or 1.0
        top = [(int(b), float(w / tot)) for b, w in top]
        if len(top) == 1:
            wm, wl = pv.common.pmx.types.WeightMode.BDEF1, [[top[0][0], 1.0]]
        elif len(top) == 2:
            wm, wl = pv.common.pmx.types.WeightMode.BDEF2, [[b, w] for b, w in top]
        else:
            while len(top) < 4:            # BDEF4 必须正好 4 条权重记录
                top.append((top[0][0], 0.0))
            wm, wl = pv.common.pmx.types.WeightMode.BDEF4, [[b, w] for b, w in top]
        near = m.vertices[idx[i, 0]]
        usrc = m.vertices[uv_src[i]]
        v = PV(position=V[i].tolist(), normal=N[i].tolist(),
                         uv=list(usrc.uv), additional_uvs=[list(x) for x in usrc.additional_uvs],
                         weight_mode=wm, weight=wl, edge_scale=near.edge_scale)
        new_verts.append(v)

    # 追加顶点 / 面 / 材质
    m.vertices.extend(new_verts)
    faces = [[int(x) + base for x in tri] for tri in F]
    m.faces.extend(faces)

    flags = MF()
    flags.double_sided = True
    flags.ground_shadow = True
    flags.self_shadow_map = True
    mat = PM(
        name_jp=a.name, name_en='waist_patch',
        diffuse_color=list(skin_mat.diffuse_color),
        ambient_color=list(skin_mat.ambient_color),
        specular_color=list(skin_mat.specular_color),
        specular_strength=skin_mat.specular_strength,
        edge_color=list(skin_mat.edge_color), edge_size=skin_mat.edge_size,
        texture_path=skin_mat.texture_path, texture_index=skin_mat.texture_index,
        toon_path=skin_mat.toon_path, toon_sharing=skin_mat.toon_sharing,
        toon_texture_index=skin_mat.toon_texture_index,
        sphere_mode=skin_mat.sphere_mode, sphere_texture_index=skin_mat.sphere_texture_index,
        flags=flags, face_count=len(faces) * 3)
    m.materials.append(mat)

    # 刷新解析报告的计数，否则校验会认为记录数与实际不符
    from pypmxvmd.common.pmx.report import PmxSectionReport
    r = m.parse_report
    counts = {'vertices': len(m.vertices), 'faces': len(m.faces), 'materials': len(m.materials),
              'bones': len(m.bones), 'morphs': len(m.morphs), 'textures': len(m.textures)}
    secs = tuple(PmxSectionReport(x.name, x.start_offset, x.end_offset,
                                  counts.get(x.name, x.record_count)) for x in r.sections)
    m.parse_report = type(r)(r.implementation, r.version, r.file_size, r.final_offset, secs)
    pv.save_pmx(m, a.out)
    info = {'src': a.src, 'out': a.out, 'lower_y': lo_y, 'upper_y': hi_y,
            'new_vertices': len(new_verts), 'new_triangles': len(faces),
            'samples': a.samples, 'rings': a.rings, 'pinch': a.pinch,
            'y_range': [round(float(V[:, 1].min()), 3), round(float(V[:, 1].max()), 3)],
            'radius_x': [round(float(V[:, 0].min()), 3), round(float(V[:, 0].max()), 3)],
            'radius_z': [round(float(V[:, 2].min()), 3), round(float(V[:, 2].max()), 3)],
            'material': a.name}
    print(json.dumps(info, ensure_ascii=False))
    if a.report:
        json.dump(info, open(a.report, 'w', encoding='utf-8'), ensure_ascii=False, indent=1)


if __name__ == '__main__':
    main()
