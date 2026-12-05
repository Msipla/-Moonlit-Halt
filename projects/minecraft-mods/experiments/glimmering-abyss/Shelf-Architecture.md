# 岩台灯火 · 建筑资产说明

本实验沿用岩台群系、洞穴噪声、滴水石及环境着色。新建世界选择 **微光深渊（岩台灯火实验）**。专服预设为 `glimmeringabyss:shelf_abyss_architecture`。第十节的聚落实验、岩台纯自然和首轮纯自然仍可选。

## 交付资产

| 成品 | 来源 | 适配 |
| --- | --- | --- |
| 尖顶住宅 `shelf_gothic_residence.nbt` | 项目自身 layout 103 东侧住宅，第十节模板 `shelf_east_residence.nbt` | 保留楼板、家具和门轴，从立面突出的双凸窗加横向尖顶，增加独立砖烟囱、入口和炉龛，暖光集中在窗面及入口。 |
| 灯火织造工坊 `shelf_lantern_workshop.nbt` | Building Guide 的 [Simple House](https://buildingguide.app/tutorials/simple-house)，Sponge v3 下载件，原始 DataVersion 4556。作者页未另列个人建造者，署名 Building Guide。 | 裁去选区空气与街道踏步，保留主体和平行屋脊，用深色木与深板岩改色，加入暖窗、门廊、烟囱和可使用的织机、木桶、工作台。成品为 1.20.1 原生结构。 |

[Building Guide 资产条款](https://buildingguide.app/terms)允许修改蓝图建成的结构并随较大作品分发。本项目按此许可分发适配后的工坊 NBT，原始 `.schem` 不随包提供。复现时下载[原始 Simple House 蓝图](https://buildingguide.app/schematics/simple-house.schem)，SHA‑256 为 `af84bac1c839ffdfd2c09fa772b524c9e28c0ba60f613edde466c23bbf39a719`。用现有 NBT 工具链 `nbtlib` 读取，经有限的定向修改后保存原版 StructureTemplate。它不需要 WorldEdit、Building Guide、附加模组或资源包即可运行。

```bash
python tools/author_shelf_architecture.py /path/to/simple-house.schem
./gradlew build
```

## 其他样本

| 候选 | 核对结果 |
| --- | --- |
| [Towns and Towers 1.12](https://modrinth.com/mod/towns-and-towers/version/7ZwnSrVW) | Tudor 小住宅与工坊的原版 NBT 可读，尺寸适合。网页和 JAR 的 Mod 元数据给出 CC BY-NC-SA，JAR 内 `LICENSE` 则给出 CC BY-NC-ND 和不得改动的说明。许可冲突，模板未采用。 |
| [ChoiceTheorem’s Overhauled Village](https://modrinth.com/mod/ct-overhaul-village) | CC BY-NC-ND 4.0，成品不包含其改编资产。 |
| [Haunted Victorian House](https://www.mc-planner.com/schematics/haunted-house) | MC Planner 提供 1.20.1 文件及私人修改许可，明确限制重新上传。33×24×29 也超出所需规模。 |
| [Victorian Town Building](https://www.planetminecraft.com/project/victorian-town-building/) | Frit 允许修改并纳入较大项目。提供方的下载端点在本环境返回 403，未取得文件。 |
| [Fantasy Victorian Style House #2](https://www.minecraftforum.net/forums/mapping-and-modding-java-edition/maps/3195372-fantasy-victorian-style-house-2-map-schematic) | Lindolas 的 1.20.1 已布置住宅，作者页可下载和取景，未找到清楚的再分发授权。 |
