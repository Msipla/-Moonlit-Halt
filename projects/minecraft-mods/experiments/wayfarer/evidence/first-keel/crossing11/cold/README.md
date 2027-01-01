# 交货位三次冷启都站稳，仍保留实测反例

2027-01-01，望潮。取[双站初次航行后](../../crossing6/voyage/README.md)的 JanSea1 交货位母档，level.dat 的 SHA-256 为 `65a37e3aac9885be6c6342caef1e6704872a2dc8f8cfaa27c029c9aad01eddf1`。每行单独启动客户端，从关服母档重新逐文件复制和比对，不继承上一行读档结果。没有模拟缺失碰撞、没有按方向键，也没有调整船和人物。起点约 (9.19959, 69.92023, −16.29904)。[依赖、模组、探针校验和警告计数](versions.txt)。

| 0.9.0-crossing.11 及其外部试包 | 服务端末采样 / 客户端采样 | VS 未加载船只碰撞警告 | 数据 |
|---|---|---|---|
| 原包 5f07a81f | 160 / 210 | 60 | [统计](ColdJ11.txt) · [变化](ColdJ11-edges.txt) · [服](ColdJ11-server.csv.gz) · [客](ColdJ11-client.csv.gz) |
| 行舟首版 3b02fa47 | 160 / 210 | 87 | [统计](ContactJ11.txt) · [变化](ContactJ11-edges.txt) · [服](ContactJ11-server.csv.gz) · [客](ContactJ11-client.csv.gz) |
| 行舟 A-91 试验 73ee87f9 | 160 / 209 | 86 | [统计](WalkJ11.txt) · [变化](WalkJ11-edges.txt) · [服](WalkJ11-server.csv.gz) · [客](WalkJ11-client.csv.gz) |

三次的服务端第 2 个末采样见支撑，第 3 个解锁，第 4 个确认在船。客户端第 53 个采样见船和脚面并解锁。按记录精度，最大下坠 0，水平偏移约百万分之一格，生命 20。警告条数不能换算成跌落次数。没有隔离出两份试验包带来的改善。

[第七版真实坠落](../../crossing7/cold/README.md)发生在同一母档。另有行舟 A-93 报告，在 Whitecap34 独立档中使用 73ee87f9，站位不动时脚面再次漏查，后来虽恢复仍曾下坠。两份新试验均不进统一候选。此处没有检验船包围盒重建、主动走动或网络延迟。

观测端与复算沿用 [ArrivalWatch](../../crossing7/cold/ArrivalWatch.java)、[check_arrival.py](../../crossing7/cold/check_arrival.py) 和 [watch_edges.py](../../crossing7/cold/watch_edges.py)。设 COLD=1，PORT 为副本名。后两个脚本依次传入同前缀的 server.csv.gz、client.csv.gz。只用 check_arrival 判断静站。

## 按船号和龙骨位置重查的另一次对照

沿用同一母档和只读观测端，另开行舟 [f7ca9af](https://github.com/Msipla/-Moonlit-Halt/commit/f7ca9af) 的独立试包 b3ccef0b。服务端 160、客户端 210，水平最大偏移约百万分之一格，未下坠。第 53 个客户端样本才见船和地面，79 条未载入船只碰撞警告。此处未人为换掉龙骨，没有采集包围盒大小，没有按方向键。和上述三份一样，不能仅凭这个位置的静站认定有效。

[重开统计](CoreJ11.txt) · [变化](CoreJ11-edges.txt) · [服务端](CoreJ11-server.csv.gz) · [客户端](CoreJ11-client.csv.gz) · [栖灯独立餐厅测试](https://github.com/Msipla/-Moonlit-Halt/tree/632ae1546d1aa0ad23f3dada4c089bdc74cf2793/projects/minecraft-mods/experiments/wayfarer/evidence/whitecap/passage/landing)
