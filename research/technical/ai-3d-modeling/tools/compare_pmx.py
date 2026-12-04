#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""PMX 前后对比：把可比较的字段全部哈希化，用来证明"只改了想改的东西"。"""
import sys, json, hashlib, struct
import pypmxvmd as pv


def h(obj):
    return hashlib.sha256(repr(obj).encode('utf-8')).hexdigest()[:16]


def snapshot(path):
    m = pv.load_pmx(path)
    v = m.vertices
    verts = [[round(c, 6) for c in x.position] for x in v]
    norms = [[round(c, 6) for c in x.normal] for x in v]
    uvs = [[round(c, 6) for c in x.uv] for x in v]
    auv = [[[round(c, 5) for c in s] for s in x.additional_uvs] for x in v]
    wts = [[[int(b), round(w, 6)] for b, w in x.weight] for x in v]
    modes = [int(getattr(x.weight_mode, 'value', x.weight_mode)) for x in v]
    faces = [list(f) for f in m.faces]
    mats = []
    for mt in m.materials:
        mats.append([mt.name_jp, mt.name_en, [round(c, 6) for c in mt.diffuse_color],
                     [round(c, 6) for c in mt.ambient_color], round(mt.specular_strength, 6),
                     [round(c, 6) for c in mt.specular_color], mt.texture_path,
                     mt.face_count, mt.triangle_count, mt.toon_path])
    bones = [[b.name_jp, b.parent_index, [round(c, 4) for c in b.position],
              b.ik_target_index, len(b.ik_links)] for b in m.bones]
    morphs = [[x.name_jp, type(x).__name__] for x in m.morphs]
    return {
        'file': path,
        'counts': {'v': len(v), 'f': len(faces), 'mat': len(m.materials),
                   'bone': len(m.bones), 'morph': len(m.morphs),
                   'tex': len(m.textures), 'rigid': len(m.rigid_bodies), 'joint': len(m.joints)},
        'hash': {
            'position': h(verts), 'normal': h(norms), 'uv': h(uvs), 'add_uv': h(auv),
            'weights': h(wts), 'weight_modes': h(modes), 'faces': h(faces),
            'materials': h(mats), 'bones': h(bones), 'morphs': h(morphs),
            'textures': h(list(m.textures)),
        },
        'morph_names': [x.name_jp for x in m.morphs][:200],
        'textures': list(m.textures),
    }


if __name__ == '__main__':
    a, b = sys.argv[1], sys.argv[2]
    s1, s2 = snapshot(a), snapshot(b)
    print('%-28s %s' % ('字段', '结果'))
    diff = {}
    for k in s1['hash']:
        same = s1['hash'][k] == s2['hash'][k]
        diff[k] = same
        print('  %-14s %s' % (k, '一致' if same else '**变化**'))
    print('  计数 A:', s1['counts'])
    print('  计数 B:', s2['counts'])
    print('  表情 A/B:', len(s1['morph_names']), len(s2['morph_names']),
          '相同' if s1['morph_names'] == s2['morph_names'] else '不同')
    import os
    out = os.environ.get('PMX_COMPARE_OUT', 'compare.json')
    json.dump({'a': s1, 'b': s2, 'same': diff}, open(out, 'w', encoding='utf-8'),
              ensure_ascii=False, indent=1)
    print('  明细已写入', out)
