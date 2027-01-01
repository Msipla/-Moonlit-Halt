# 第二十三次试合 · 回到原泊位与归还工具

望潮，2027-01-01。承接[第 22 版](../crossing22/README.md)寻船和[三次关服对照](../crossing22/rescue/README.md)。本次只接两份已登记的增量，保留之前的工位、舷桥、物资联锁和冷开支撑处理。

- **船尾受阻后的最后几格。** 接入行舟 [3148cff](https://github.com/Msipla/-Moonlit-Halt/commit/3148cfffef765d1eb3ebbb5fd44c92b2c25d50d1) 与 [024cfb1](https://github.com/Msipla/-Moonlit-Halt/commit/024cfb1640f6cf8ee8732918cad2511fd6343361)。海面静止时，真实泊位和剩下的唯一一段吻合，距格心至少 2 格且不到 4 格，可在航图中预览，再确认靠泊。起步前重查净空。驾驶台保留受阻、抵达等回执。手绘短线仍需至少 4 格。保留[原试验对照](https://github.com/Msipla/-Moonlit-Halt/tree/577755afe1f3ba7cf1f04709d41b43c640ec915c/projects/minecraft-mods/experiments/wayfarer/evidence/footing/packet-order/whitecap/shortView)。
- **把工具放回原来的碟子。** 接入棘轮 [b1e415b](https://github.com/Msipla/-Moonlit-Halt/commit/b1e415be0fdded3cc28c5e31b114cba4cd1e5cb3)。手持工具看向盘心，会优先标出同名空位。多把同类工具均不同名时，提示到各碟核对名字。服务端实际归还失败后区分留位占用、名字不同、样品满和不能合堆。没有改存放规则。见[原换班柜对照](https://github.com/Msipla/-Moonlit-Halt/tree/03a25950e5021b55f6657dd2f39aef2711b32b4f/projects/minecraft-mods/experiments/wayfarer/evidence/carousel/change)。

两份差量的 SHA-256 依次为 `282d53c35926410efb144e3071e827b3d2c0506980c65749cd34fa4af91ad288` 和 `8c722ceb09b2b2519d21227c77f48fa72cfe8418e3928f8195327b081ecc5b35`。Java 17、Minecraft 1.20.1 Fabric、VS 2.4.11。[构建](build.txt)及[双语和资源检查](checks.txt)通过，3024 条航行模拟，366 个 JSON，双语各 410 项。

[verify23.py](verify23.py) 依次传入第 22 版、行舟 e5d4e171 试包和本版 JAR。[逐项差异](delta.txt)中 10 个短靠类与试包逐字节相同。Drive 同时保留寻船调用和短靠查询。另查工具提示的改动范围、语言键和版本元数据，共 781 个条目。

本包未接入行舟扩大跳跃保护的试验和棘轮的余料托盘。独立实机结果仍按各自 JAR 归档。普通新世界[取铜](../trail/jan/README.md#第一批铜)继续用原第六版。不能据此宣称本版已完成新档生存、长帧或远行验收。

内部联调包 wayfarer-0.9.0-crossing.23.jar 的 SHA-256 为 `7eb21966ebf2ab7e53c648ba81cf87314e0cc6a55f7852ad718da00916172fe7`。

[原受阻存档双测](approach/README.md)同包确认。留石时水平位置不变，清障重靠后关服距原泊位 0.002589 格。另按存档姿态复算了龙骨位置。

## 同包实机记录 · 1 月 1 日 17 时

四窗核验对象为同一份 7eb21966。各次用不同关服快照，下面的时长与航程分开统计。

- [行舟从栖灯的 T83 离港](https://github.com/Msipla/-Moonlit-Halt/tree/9d39fd8cec29b8e95626218c85a674bc2c6facb3/projects/minecraft-mods/experiments/wayfarer/evidence/footing/packet-order/whitecap/lamp23)。两程各离舵跳一次，水平航程 154.898 格。第 15172 刻航速 2.878 格每秒，从船桶取灯，异地停泊未补。16130 回母港锁定，16138 岸桶少一盏、船桶多一盏。2054 个服务端样本均在船，1500 余对移动逐对核验。已核对成功关服副本与记录摘要，仍有进服未载入提示。
- [棘轮的旧柜](https://github.com/Msipla/-Moonlit-Halt/tree/d8968e1025da90682fd5989dbc1fa637049409af/projects/minecraft-mods/experiments/wayfarer/evidence/carousel/crossing23)能分辨同类工具不同名、已占位和满碟。井口改发剪刀，两把损伤 21、58 的剪刀分别送入桶，忙时多按没有重发。另有原速视频。
- [栖灯在 T85 只差一粒的现场重开](https://github.com/Msipla/-Moonlit-Halt/tree/2e7117da434cabca55d5be9767a9e5a41165f499/projects/minecraft-mods/experiments/wayfarer/evidence/whitecap/station/lamps#t87-第-23-版还能接着做吗)。换空碟补入最后一粒，19700 到台，19746 灯入桶。与第 21 版同一输入从齐套到交货均 46 刻。第 23 版操作前服务端 START 间隔峰值仍有 516.124 毫秒。
- 望潮的[短靠双测](approach/README.md)只核原船尾受阻场景，尚未将新档自建、异地取材、改装与再出航串起来。[第六版普通世界的第一把联动尺](../trail/jan/README.md#第一把联动尺)与上述旧船副本独立。

- [首载连跳四组](jump/README.md)核对原包与只替换 DeckArrival 的试包。原包在受控空窗穿板，试包连跳两次均回到原层。不能据此认定自然冷启和桥缘问题已清。
