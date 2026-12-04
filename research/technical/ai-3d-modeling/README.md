# AI 3D 模型管线：PMX 解析 / 结构体检 / 小幅编辑 / 手机端预览

面向"安卓端能不能真的改一个 MMD 角色模型并跑起来"这一问题的最小工具集与实测记录。
**本目录不含任何角色模型、贴图或改后模型**，只保留脚本、预览工具与结论。

## 目录

| 路径 | 作用 |
| --- | --- |
| `tools/analyze_pmx.py` | 结构体检：材质分类、连通体、边界边、权重分布、按高度带的皮肤/服装覆盖 |
| `tools/inspect_v2.py` | 逐材质边界率、裙骨/礼服骨统计、皮肤与服装是否共享连通体 |
| `tools/compare_pmx.py` | 改前/改后逐字段哈希比对，证明"只改了想改的东西" |
| `tools/mod_costume.py` | 小幅衣装编辑：指定材质的改色 + 下摆锥形收窄/上提，带写入自检 |
| `tools/audit_holes.py` | 缺口审计：按材质切高度，列出每层是否有截面 |
| `tools/body_patch.py` | 腰腹补面：切片轮廓放样成插入体，继承 UV/权重后写回 PMX |
| `tools/garment_shell.py` | 贴身衣装壳：按高度带从身体表面外扩生成布料并复制权重 |
| `tools/check_fit.py` | 接缝/穿模量化检查 |
| `web/` | three.js + MMDLoader 手机端预览，支持旋转/缩放/材质开关/骨骼动作自检 |
| `SKILL.md` | 可复用流程：PMX 人体补面与自动换装（含 16 位索引、朝向、UV 选材等实测坑） |
| `REPORT.md` | 实测数据、闭环过程与已知限制 |

## 环境与依赖（实测版本）

| 组件 | 版本 | 来源 |
| --- | --- | --- |
| 运行环境 | Android 16 kernel / Ubuntu 24.04 proot（aarch64，免 Root） | 设备自带 |
| Python | 3.12.15 | 系统 |
| **PyPMXVMD** | **2.9.0** | PyPI `pypmxvmd`，MIT；上游 <https://github.com/pypmxvmd/pypmxvmd> |
| three.js | 0.169.0 | npm `three`，MIT（MMDLoader / mmd-parser / OrbitControls） |
| Node | v24.22.1 | 仅用于浏览器端解析器交叉校验 |
| 编译链 | gcc（Cython 扩展需要） | apt |

### 在本机编译 PyPMXVMD（关键坑）

PyPI 只发布 Windows wheel 与 sdist，aarch64 必须从源码编译；构建隔离会失败，且 Python 的
`CC` 默认指向不存在的 clang。可用组合：

```bash
pip3 install "cython>=3.0.11" "setuptools>=75.3.2,<76" wheel
pip3 download pypmxvmd==2.9.0 --no-binary :all: --no-deps -d /tmp/pmxsrc
# 若 PyPI 直连不稳，可把 -i 指向镜像
cd /tmp/pmxsrc && tar xzf pypmxvmd-2.9.0.tar.gz
CC=gcc CXX=g++ pip3 install --no-build-isolation ./pypmxvmd-2.9.0
```

装好后 `import pypmxvmd` 可用，产物是 `pypmxvmd-2.9.0-cp312-cp312-linux_aarch64.whl`。

## 复现步骤

```bash
# 1) 自行从官方配布渠道取得模型（本仓库不提供），解包到任意目录
# 2) 结构体检
python3 tools/analyze_pmx.py path/to/角色.pmx -o out/analysis
python3 tools/inspect_v2.py path/to/角色.pmx
# 3) 小幅改衣装（先复制一份模型目录，改副本）
python3 tools/mod_costume.py --src path/to/角色.pmx --out work/角色_mod/角色_ver2.pmx \
    --material 裙 --color 0.86,0.28,0.34,1.0 --taper 0.80 --lift 0.90 --band 0.40
# 4) 证明只改了该改的
python3 tools/compare_pmx.py path/to/角色.pmx work/角色_mod/角色_ver2.pmx
# 5) 手机预览
cd web && ./setup-assets.sh
mkdir -p models && ln -s /path/to/unpacked models/unpacked   # 或直接放模型目录
python3 -m http.server 8899
# 手机浏览器： http://127.0.0.1:8899/?m=kanteleila&hide=cloth&clean=1
# 参数：m=模型id / hide=cloth 隐藏服装看素体 / pose=1 骨骼动作自检 / clean=1 隐藏界面
```

预览的模型清单在 `web/app.js` 顶部 `MODELS` 数组里，改路径即可接自己的模型。

## 结论摘要

- 安卓端（proot Ubuntu + gcc）能完成 **PMX 解析 → 结构体检 → 顶点/材质写入 → 另存 → 重解析 → 浏览器渲染 → 骨骼驱动** 的完整闭环。
- 官方角色模型的服装与身体在**材质槽和连通体两个层面都是分离的**（皮肤与服装共享连通体数为 0），"关掉服装材质看素体"在数据结构上成立。
- 真正决定能否换装的是**素体完整度**：实测四个模型里只有两个的身体是完整闭合体块，另两个下肢或躯干根本没有建面。
- 库里最容易踩的坑：`encode()` 只返回字节、不回写文档，直接 `save_pmx(doc)` 会**静默保存空改动**。

详见 `REPORT.md`。

## 边界与合规

- 官方模型的使用协议普遍禁止：**跨角色移植部件 / 拆件改造其他模型 / 二次配布 / 商用 / R18 与政治宗教用途**。
  本目录的所有示例都限定在"同角色内改色、适度改衣装"，不涉及跨角色换装。
- 仓库只提交脚本与文档；模型、贴图、改后模型、渲染截图一律不入库（见 `.gitignore`）。
- 预览仅在本地回环地址提供服务，不对外部署。

## 已知限制

- 逐顶点 `set_geometry` 是 Python 循环，55k 顶点模型单次改造约 75 秒；更大模型需要批量化或改用库的事务 API。
- `lossless_patch` 的保真度只在 **PMX 2.0 + 扩展 UV×3** 这类文件上验证过；PMX 2.1 的 Flip/Impulse 语义库不支持烘焙。
- 改了顶点位置但没动布料物理，裙摆仍用原模型的刚体/关节。
- 浏览器首次加载大贴图前材质会偏暗，截图验收必须等贴图就绪。

## 阶段三补充（补素体 + 贴身衣装）

- 缺口审计结论：目标模型的腰腹 y≈13.0–14.6 只有裙子、身体无几何；上沿真正闭合的环在 y=15.5。
- 补面方式为**插入体**（放样 1,026 顶点 / 2,048 面），不做拓扑缝合；原壳体开口仍在，接缝靠重叠遮挡。
- 贴身衣装用"身体面沿法线外扩 + 权重照抄"生成；必须先算顶点总数，PMX 2 字节索引上限 65,535 会静默写出坏文件。
- 已知限制：接缝为遮挡非融合、衣装硬切边无收边、只验证了露腰一种覆盖组合。

## 后续方向

1. 用 `doc.transaction()` / 批量接口替换逐顶点循环，把改造成本压到秒级。
2. 把 `compare_pmx.py` 扩成回归测试：材质、骨骼、表情、物理分段断言，接入 CI 式自检。
3. 尝试"同角色新衣装网格替换"（新网格 + 独立材质 + 复用既有裙骨），仍不跨角色取件。
4. 补充 iOS Safari 与低端 Android 机型的 WebGL 兼容性实测。
