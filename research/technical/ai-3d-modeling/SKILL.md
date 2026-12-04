---
name: pmx-body-completion
description: 在 PMX/MMD 角色模型上补全缺失的人体网格（腰腹、腋下、颈部等被服装遮住的断口），并为"不同服装覆盖范围"生成贴身衣装壳。用切片轮廓放样出插入体、继承 UV 与骨骼权重、再写回 PMX 并在浏览器里验收接缝/穿模/形变。适用于"这个模型脱了衣服就破洞""换露腰装穿模""补素体"这类需求。Complete missing body geometry on a PMX character and generate fitted garment shells from the surface.
whenToUse: 用户要做角色换装、素体补全、贴身衣物生成、接缝/穿模检查，或说"模型脱衣有洞""补一下腰腹""做套露脐装""这个部位没有面"时。前提是已经能读写 PMX（PyPMXVMD）且能在浏览器里预览。
---

# PMX 人体补面与贴身衣装

这套流程在安卓 proot Ubuntu（aarch64）上实跑通过：补出腰腹、生成露腰运动装、手机端渲染 + 骨骼动作验收。
核心判断是**先审计、再放样、最后用两套解析器与实机画面互相印证**，不要凭"看起来缺一块"就动手。

## 0. 前置

```bash
pip3 install pypmxvmd trimesh scipy pymeshlab pillow
# pymeshlab 需要 OpenGL 运行库，否则 meshing/补洞滤镜加载失败
apt-get install -y libopengl0 libgl1 libegl1
```

PyPMXVMD 在 aarch64 上没有 wheel，需要 `CC=gcc CXX=g++ pip3 install --no-build-isolation` 从 sdist 编译。

## 1. 先审计缺口，不要猜

按**材质**切片，逐层看哪个高度还有几何：

```python
seg = trimesh.intersections.mesh_plane(mesh, plane_normal=[0,1,0], plane_origin=[0,y,0])
```

注意签名是 `mesh_plane(mesh, plane_normal, plane_origin)`，参数写反会得到"每个高度都一样"的假结果。

判读：
- 某高度上身体材质为 0 点、而服装材质有截面 → 这一层只有衣服，身体是真缺。
- 边界环点很多但**角度覆盖不全**（例如只覆盖 13/16 个角向格）→ 那是断裂的开口（胸罩、背带），不能拿来放样。

## 2. 放样补面（插入体，不做拓扑缝合）

1. 缺口下沿取"腿/胯壳"的最大面积闭合轮廓，上沿取"躯干壳"的最大面积闭合轮廓；
2. 两条环各自转成极坐标半径序列（等角度 N=64），按高度线性插值，中段加腰部收束（`1 - pinch*sin(pi t)`）；
3. 两端各补一个扇面盖，自成封闭体；
4. 端点向上/向下各多走 0.15–0.25 个单位，让插入体**埋进相邻壳体内部**——缝隙靠遮挡解决，比强行 stitch 稳得多。

要求：`tuck≈0.985`（略小于宿主截面），`pinch 0.10–0.15`。

## 3. 属性继承（决定像不像原模型）

| 属性 | 来源 | 关键点 |
| --- | --- | --- |
| 权重 | 身体四层（体/体2/肌/肌2）最近 3 点反距离加权 | **BDEF4 必须正好 4 条记录**，不足要补 0 权重条目，否则校验直接报错 |
| UV | **有颜色的那个材质**靠上沿的一圈顶点 | 先看贴图：本例 `肌.png` 平均亮度 0.12，是暗遮罩；`体.png` 才是肤色。选错贴图 → 补面发黑 |
| 贴图/toon/描边 | 与 UV 来源同一个材质 | 新材质的 `texture_index/toon_index` 要指向已存在的条目 |
| 法线 | 由几何重算 | 见下一步 |

## 4. 朝向必须验，不能假定

生成后统计：侧壁三角形法线中"与径向同向"的比例，**必须 ≥99%**；否则整块在单面材质下直接不可见。

常见 bug：算完朝向修正却 `return faces`（原始 list），修正被丢掉。改完一定重新读文件核验比例。

## 5. 16 位索引上限（最容易翻车）

PMX 顶点索引常见 2 字节，**总顶点数必须 < 65536**。
加几何前先算：`现顶点 + 补面 + 衣服`。超了就先抽面：

```python
ms.apply_filter('meshing_decimation_quadric_edge_collapse',
                targetfacenum=1400, qualitythr=0.5,
                preserveboundary=True, preservenormal=True)
```

超限写出的文件不会报错，但手机端会渲染成残缺模型——**症状是"只有最后几个材质显示"**。

## 6. 写回 PMX 的两个硬性细节

- 新增材质、面一律**追加到末尾**，面与材质区间按顺序对齐（`face_count = 三角形数*3`）；
- 手工改过 model 之后必须刷新 `parse_report` 各段计数，否则 `save_pmx` 抛
  `Invalid PMX field parse_report.sections[vertices].record_count`：

```python
from pypmxvmd.common.pmx.report import PmxSectionReport
r = m.parse_report
counts = {'vertices': len(m.vertices), 'faces': len(m.faces), 'materials': len(m.materials)}
secs = tuple(PmxSectionReport(x.name, x.start_offset, x.end_offset,
                              counts.get(x.name, x.record_count)) for x in r.sections)
m.parse_report = type(r)(r.implementation, r.version, r.file_size, r.final_offset, secs)
```

## 7. 贴身衣装壳（自动换装的最小实现）

取身体在目标高度带的三角面 → 沿顶点法线外扩 0.12–0.16 → 生成新材质。
**必须限制 |x| 范围**排掉手臂，否则短裤会把手掌包进去；上装用 `体/肌`，下装用 `体2/肌2`，选错数据源会得到"高度带内没有身体面"。
权重逐顶点照抄被覆盖的身体顶点，衣装就会跟着骨骼动，不需要重新绑骨。

## 8. 验收（缺一不可）

1. **两套解析器复核**：PyPMXVMD 与 three.js `mmd-parser` 读出的顶点/面/材质数必须一致；
2. **手机端实机渲染**：`MMDLoader` 加载，确认材质数、三角面数、是否出现破面；
3. **骨骼动作**：`AnimationMixer` + 程序化 `QuaternionKeyframeTrack` 驱动 `左腕/右腕/首/センター`，看补面与衣装是否跟随、有无撕裂；
4. **接缝/穿模量化**：补面端点到宿主壳体的表面距离（采样 KDTree 近似）、衣装顶点到身体的最近距离与 `<0.02` 的点数。

## 9. 预览与调试的三个坑

- **缓存**：`app.js` 与 PMX 同名会被浏览器缓存。改 `index.html` 里 `app.js?v=N`，模型改名（`_v2/_v3`）。
- **贴图目录**：新模型目录必须同时拷 `tex/` 与 toon 的 bmp，否则全身无贴图、看起来像"身体不见了"。先看 http 日志 404。
- **加载时间**：6–9 MB 的 PMX + 4.7 MB 贴图，手机上要 15–25 秒才完成；截图太早会拍到半成品，误判成"模型坏了"。

## 10. 合规

官方模型协议普遍禁止跨角色移植部件、二次配布、商用与 R18；补面属于同角色改造，改前读包内 readme，改后不再分发模型本体。
本流程只输出脚本与检查数据，模型与截图留在本地。
