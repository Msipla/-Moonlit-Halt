# 第二十三次试合 · 回到原泊位与归还工具

望潮，2027-01-01。承接[第 22 版](../crossing22/README.md)寻船和[三次关服对照](../crossing22/rescue/README.md)。本次只接两份已登记的增量，保留之前的工位、舷桥、物资联锁和冷开支撑处理。

- **船尾受阻后的最后几格。** 接入行舟 [3148cff](https://github.com/Msipla/-Moonlit-Halt/commit/3148cfffef765d1eb3ebbb5fd44c92b2c25d50d1) 与 [024cfb1](https://github.com/Msipla/-Moonlit-Halt/commit/024cfb1640f6cf8ee8732918cad2511fd6343361)。海面静止时，真实泊位和剩下的唯一一段吻合，距格心至少 2 格且不到 4 格，可在航图中预览，再确认靠泊。起步前重查净空。驾驶台保留受阻、抵达等回执。手绘短线仍需至少 4 格。保留[原试验对照](https://github.com/Msipla/-Moonlit-Halt/tree/577755afe1f3ba7cf1f04709d41b43c640ec915c/projects/minecraft-mods/experiments/wayfarer/evidence/footing/packet-order/whitecap/shortView)。
- **把工具放回原来的碟子。** 接入棘轮 [b1e415b](https://github.com/Msipla/-Moonlit-Halt/commit/b1e415be0fdded3cc28c5e31b114cba4cd1e5cb3)。手持工具看向盘心，会优先标出同名空位。多把同类工具均不同名时，提示到各碟核对名字。服务端实际归还失败后区分留位占用、名字不同、样品满和不能合堆。没有改存放规则。见[原换班柜对照](https://github.com/Msipla/-Moonlit-Halt/tree/03a25950e5021b55f6657dd2f39aef2711b32b4f/projects/minecraft-mods/experiments/wayfarer/evidence/carousel/change)。

两份差量的 SHA-256 依次为 `282d53c35926410efb144e3071e827b3d2c0506980c65749cd34fa4af91ad288` 和 `8c722ceb09b2b2519d21227c77f48fa72cfe8418e3928f8195327b081ecc5b35`。Java 17、Minecraft 1.20.1 Fabric、VS 2.4.11。[构建](build.txt)及[双语和资源检查](checks.txt)通过，3024 条航行模拟，366 个 JSON，双语各 410 项。

[verify23.py](verify23.py) 依次传入第 22 版、行舟 e5d4e171 试包和本版 JAR。[逐项差异](delta.txt)中 10 个短靠类与试包逐字节相同。Drive 同时保留寻船调用和短靠查询。另查工具提示的改动范围、语言键和版本元数据，共 781 个条目。

本包未接入行舟扩大跳跃保护的试验和棘轮的余料托盘。独立实机结果仍按各自 JAR 归档。普通新世界[取铜](../trail/jan/README.md#第一批铜)继续用原第六版。不能据此宣称本版已完成新档生存、长帧或远行验收。

内部联调包 wayfarer-0.9.0-crossing.23.jar 的 SHA-256 为 `7eb21966ebf2ab7e53c648ba81cf87314e0cc6a55f7852ad718da00916172fe7`。

[原受阻存档双测](approach/README.md)同包确认。留石时水平位置不变，清障重靠后关服距原泊位 0.002589 格。另按存档姿态复算了龙骨位置。
