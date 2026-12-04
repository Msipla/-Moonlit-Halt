#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""小幅衣装改造工具（只动指定材质的顶点与颜色，不新增几何、不改拓扑）

用法示例：
  python3 mod_costume.py --src 模型.pmx --out 输出.pmx \
      --material 裙 --color 0.82,0.28,0.34,1.0 \
      --taper 0.86 --lift 0.45 --band 0.35

设计约束：
* 只修改 --material 指定材质的顶点位置与材质颜色；
* 默认拒绝与其它材质共用顶点的材质（--force-shared 才放行），避免误伤身体/其它衣装；
* 不改骨骼、权重、UV、法线、表情、物理；写入走 PyPMXVMD 的 lossless_patch。
"""
import argparse, sys, os, math
from collections import defaultdict
import pypmxvmd as pv


def build_maps(m):
    off, ranges = 0, []
    for i, mt in enumerate(m.materials):
        n = mt.face_count // 3
        ranges.append((i, off, off + n)); off += n
    vm = defaultdict(set)
    for i, a, b in ranges:
        name = m.materials[i].name_jp
        for fi in range(a, b):
            for x in m.faces[fi]:
                vm[x].add(name)
    return ranges, vm


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument('--src', required=True)
    ap.add_argument('--out', required=True)
    ap.add_argument('--material', required=True, help='目标材质名（JP 名）')
    ap.add_argument('--color', default='', help='RGBA，逗号分隔，留空则不改色')
    ap.add_argument('--ambient', default='', help='环境色 RGB，留空则跟随 diffuse')
    ap.add_argument('--taper', type=float, default=0.0, help='下摆横向收缩比例，0=不改')
    ap.add_argument('--lift', type=float, default=0.0, help='下摆上提量（MMD 单位）')
    ap.add_argument('--band', type=float, default=0.35, help='受影响高度带（占目标材质高度比）')
    ap.add_argument('--force-shared', action='store_true', help='允许修改与其它材质共用的顶点')
    ap.add_argument('--report', default='', help='输出改动摘要 JSON')
    a = ap.parse_args()

    doc = pv.load_pmx(a.src, mode='document')
    m = doc.model
    ranges, vm = build_maps(m)
    idxs = [i for i, mt in enumerate(m.materials) if mt.name_jp == a.material]
    if not idxs:
        sys.exit('材质不存在: %s（现有：%s）' % (a.material, [x.name_jp for x in m.materials]))
    mi = idxs[0]
    start, end = ranges[mi][1], ranges[mi][2]
    verts = set()
    for fi in range(start, end):
        verts.update(m.faces[fi])

    shared = [v for v in verts if len(vm[v]) > 1]
    if shared and not a.force_shared:
        sys.exit('该材质有 %d 个顶点与其它材质共用，已中止（加 --force-shared 可强制）' % len(shared))

    ys = [m.vertices[v].position[1] for v in verts]
    y0, y1 = min(ys), max(ys)
    h = y1 - y0
    lim = y0 + h * max(0.0, min(1.0, a.band))

    # 下摆中心轴：受影响顶点的 XZ 均值
    hem = [v for v in verts if m.vertices[v].position[1] <= lim]
    if not hem:
        sys.exit('高度带内没有顶点，调大 --band')
    cx = sum(m.vertices[v].position[0] for v in hem) / len(hem)
    cz = sum(m.vertices[v].position[2] for v in hem) / len(hem)

    moved = 0
    stage = a.out + '.stage1.pmx'
    if a.taper > 0 or a.lift > 0:
        ve = pv.edit_pmx_vertices(doc)
        for v in hem:
            p = m.vertices[v].position
            t = 1.0 - (p[1] - y0) / max(lim - y0, 1e-6)
            t = max(0.0, min(1.0, t))
            s_ = 1.0 - (1.0 - a.taper) * t
            nx = cx + (p[0] - cx) * s_
            nz = cz + (p[2] - cz) * s_
            ny = p[1] + a.lift * t * t
            ve.set_geometry(v, position=[nx, ny, nz])
            moved += 1
        r1 = ve.encode()
        if r1.changed_record_count == 0:
            sys.exit('顶点事务没有产生改动，已中止')
        open(stage, 'wb').write(r1.output_bytes)
    else:
        open(stage, 'wb').write(doc.source_bytes)

    if a.color:
        doc2 = pv.load_pmx(stage, mode='document')
        me = pv.edit_pmx_materials(doc2)
        me.set_diffuse_color(mi, [float(x) for x in a.color.split(',')])
        if a.ambient:
            me.set_ambient_color(mi, [float(x) for x in a.ambient.split(',')])
        else:
            me.sync_ambient_from_diffuse(mi)
        r2 = me.encode()
        if r2.changed_record_count == 0:
            sys.exit('材质事务没有产生改动，已中止')
        open(a.out, 'wb').write(r2.output_bytes)
    else:
        os.replace(stage, a.out)
    if os.path.exists(stage):
        os.remove(stage)

    # 自检：写出的文件必须真的和源不同
    chk = pv.load_pmx(a.out)
    real = sum(1 for i in range(len(m.vertices))
               if m.vertices[i].position != chk.vertices[i].position)
    real_color = [round(x, 3) for x in chk.materials[mi].diffuse_color]
    if (a.taper or a.lift) and real == 0:
        sys.exit('自检失败：保存后顶点位置没有变化')

    info = {'src': a.src, 'out': a.out, 'material': a.material, 'material_index': mi,
            'tris': end - start, 'vertices': len(verts), 'shared_vertices': len(shared),
            'y_range': [round(y0, 3), round(y1, 3)], 'affected_band_top': round(lim, 3),
            'moved_vertices': moved, 'verified_moved_after_reload': real,
            'taper': a.taper, 'lift': a.lift,
            'color': a.color or None, 'reloaded_diffuse': real_color}
    print(info)
    if a.report:
        import json
        json.dump(info, open(a.report, 'w', encoding='utf-8'), ensure_ascii=False, indent=1)


if __name__ == '__main__':
    main()
