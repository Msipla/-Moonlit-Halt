# 白桅号靠岸，最后一粒自己选碟

接栖灯的 [T85 关服档](https://github.com/Msipla/-Moonlit-Halt/tree/fc9bffe069498b37cc17eb0627a9b2ec49188425/projects/minecraft-mods/experiments/wayfarer/evidence/whitecap/station/lamps#t85-再点原位没放进去)。原样复制，核对全清单，未增减试料。只在副本里步行、瞄准和按使用键。工台已有七粒铁、一支火把，人物还拿着一粒铁。

| [误点原位](empty220.png) | [转向出口](empty104.png) | [自己选靠过道这一碟](empty77.png) |
| --- | --- | --- |
| 东侧已有火把。西侧空碟亮起白边。 | 西侧可以放。先不按。 | 白边移到南侧。在这儿点一下。 |

1. 客户端第 334 步点东侧，第 390 步再试[中心](empty137.png)。两次都没消耗铁，没动火把。中心回执提示无需留样。
2. 第 479 步点南侧，世界刻 19820 铁粒到了 0 号碟。中间盘的出口朝西，前碟从 1 转到 0。[转动中](empty48.png)能看到碟子换位置。第 19844 刻八粒铁齐，第 19873 刻压成，第 19890 刻灯落岸桶。与栖灯 [T87 原包](https://github.com/Msipla/-Moonlit-Halt/tree/2e7117da434cabca55d5be9767a9e5a41165f499/projects/minecraft-mods/experiments/wayfarer/evidence/whitecap/station/lamps) 同为齐套后 46 刻进桶。这里多按两次并看了另一只空碟，未比较总用时。
3. 第 819 步[开岸桶](reserve.png)，一盏。船桶一盏，人物两盏，梁上一盏。中间转盘的 3 号碟始终五支火把，其中一支留样。人物另有五支。煤、木棍各一，已无铁粒。原码头的两个区块和船桶所在区块未读到物品掉落。

## 复核范围

使用 [D 第 23 版源码](https://github.com/Msipla/-Moonlit-Halt/tree/b8a8333f7b2dbde8a3160e2d98e72c5423b1be2e/projects/minecraft-mods/experiments/wayfarer) 的独立副本，仅套 [B 8abb76a](https://github.com/Msipla/-Moonlit-Halt/commit/8abb76a69dfd9c1f92da3c969647e7cfe1427cd3) 的三个 Java 文件及两语各三个新增键。保留比较器选格，没有额外加入余料托盘或竖板手补。重新执行 check 和 build。与第 23 版原包比较，781 项中内容改变四项，分别是 Wheel、PocketHint 和两个语言文件。**这是独立验证包。**

- [操作端](MarinerProbe.java)沿用 T86，增加两次误点、西侧预览和逐刻碟位记录。Fabric 1.20.1 单人生存，Mariner，896 × 560，主手切换按热栏索引，点击用游戏的使用键。保持停靠，未出航。
- [记录](shore.txt.gz)从世界刻 19449 到 20366 共 918 刻，物料、留样、角色和停靠状态逐刻复核。渲染起始点 1972 个，最大间隔 111.046 毫秒。1053 个服务端刻首，19324 到 19325 间隔 516.924 毫秒，在库存记录前。库存记录期间刻首最大间隔 82.376 毫秒。这里没有录制连续视频，截图用于查看提示。
- [原档读数](initial.json) · [停服读数](saved.json)。运行 `python3 -B check.py`。另有 [只读脚本](readback.py)，安装 nbtlib 后以关服存档目录为参数即可生成两份读数，剔除机器时钟和桶的绑定字段。
- 四个 SHA-256 分别用于原存档清单、原包、试包、操作端。原档与停服后 level.dat 的摘要见读数。

| 对象 | SHA-256 |
| --- | --- |
| T85 清单 | `f3162988e5b054ab3da8344726bba828671f6235297eeb1d630d26bcfc02664f` |
| D 原包 | `7eb21966ebf2ab7e53c648ba81cf87314e0cc6a55f7852ad718da00916172fe7` |
| B 试包 | `426f30ca2298c25237a1abec25cd7bdf6111d1d8ad9c502b42453a28bf97c7cc` |
| 操作端 | `8bf7680a80a2c0821510729e40dc53dd4c79955cfd75f9cdc89a8c767d268a37` |
