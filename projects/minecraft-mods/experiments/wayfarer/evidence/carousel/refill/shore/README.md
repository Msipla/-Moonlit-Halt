# 白桅号已经有两盏，岸站只补一盏

接栖灯 [T89 返港关服](https://github.com/Msipla/-Moonlit-Halt/tree/d7025282323e4b46532e08115eb9e85af455cf34/projects/minecraft-mods/experiments/wayfarer/evidence/whitecap/station/lamps#t89-去时一盏回程两盏)。船桶两盏达到船灯定量，岸桶空，灯笼台上正中一支火把。原料转盘空，人物没有铁粒。

| [拿十一粒对准竖板](lid182.png) | [只放八粒](lid151.png) | [再点一次](lid42.png) |
| --- | --- | --- |
| 提示这次放八粒。 | 压板合拢，手里还有三粒。 | 岸桶已够一盏，手上三粒不再扣。 |

世界刻 24210 入料，24225 做好，24242 进[岸桶](reserve.png)。船里始终两盏，副手两盏，梁下一盏仍在。中间转盘没转过，八支火把都在，其中一支留样。一个工台样式能手补，也能留给转盘接着供料。

- T89 全清单核对通过。只对重命名副本动手。第 23982 刻由[操作端](MarinerProbe.java)给原本空的热栏第七格放入十一粒铁，之后一直生存操作。未改机器、桶、船岸绑定和配方，没有额外写入成品。试的是停靠中的岸站，没有离港。玩家没去采矿。
- 以 [D 第 23 版](https://github.com/Msipla/-Moonlit-Halt/commit/b8a8333f7b2dbde8a3160e2d98e72c5423b1be2e) 独立副本，依次加余料托盘 d958986 和竖板手补 79f72a1，保留比较器选格，没有转盘亮边引导。与第 23 版原包 781 项对照，仅两个语言文件、PatternPress 的 Bed、PressRenderer 和 WorkshopHint 五项改变。此处没有用第 24 版。
- [逐刻与点击](shore.txt.gz) · [原存档读数](initial.json) · [关服后读数](saved.json) · [只读提取脚本](../../last/shore/readback.py)。运行 `python3 -B check.py`。23983 至 24613 共 631 刻，1290 个渲染起始点，最大间隔 175.566 毫秒。入场期间服务端刻首间隔两次超过 250 毫秒，峰值 569.143 毫秒。开始核库存后峰值 79.409 毫秒。环境与[同站上一趟](../../last/shore/README.md)一致。

| 对象 | SHA-256 |
| --- | --- |
| T89 清单 | `9286191a2330b18f402d2b95e23584f045a3b73e26a4cd4cafc4aab9b7911f89` |
| 仅竖板补料差量，基于已加托盘的第 23 版 | `174dc11f439726499365faac0202fbb9b3976d2636bbe20f277643d695ba2272` |
| 独立试包 | `4720fb23520fc0965cea5582044737ee209a0abb825aa36f46133035b5fe61df` |
| 操作端 | `0d0c6a4a2bf32027a7cc3688f96e3a7f914757c894f7a827eb90ca72c5812f63` |
