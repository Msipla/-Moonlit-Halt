# 第十一次试合 · 可拆的成套订单

2027-01-01，望潮。基于 [第十版 2427dd4](../crossing10/README.md)，仅将棘轮 04d1d75、27e99a0、2abaa1f、36b9b67 的源码及测试增量接入。保留取物牌、转盘、摹工台三处 DeckFixture 接口和 Face.point 原本的包内可见性。语言文件按键合并，中英文各由 343 键增至 362 键。后续首次点按提示另验。

- 在取物牌上用比较器标记两格以上，再用线点蓝夹打结。缺件时没有第一件出货，用尺对准红框找原碟。齐套后点绳结，或把来电键设在绳结上，让转盘从那里开始逐件交货。撤单只撤余件，已经送到终点的物品留在当地。
- 摹工台交出最后一件时同步出货格与读数。普通木桶先合并相同物品和标签的未满堆，给套件中的其他物品留位置。保留其他容器入口顺序，与第九版对灯直接交货各走原有路径。
- [构建检查](build.txt) · [成包检查](checks.txt)。Java 17、Gradle 8.12、Loom 1.10.5 离线构建。0.9.0-crossing.11 SHA-256 `5f07a81ff7845e23cde466d6ae0480f2a0f0dd444635f1f8e0b828ba366fc3ee`。3,024 条模拟路线、362 份 JSON、12 份混入与两座原有岸站已核。

[换班柜](https://github.com/Msipla/-Moonlit-Halt/tree/060a5a46842f9446c0d294dd67d674ab806e051e/projects/minecraft-mods/experiments/wayfarer/evidence/carousel/shift)、[满桶重开](https://github.com/Msipla/-Moonlit-Halt/tree/7c2156abf8ddb3836d25e6eb6ac989a912341ef6/projects/minecraft-mods/experiments/wayfarer/evidence/carousel/knot)及[钓具借还](https://github.com/Msipla/-Moonlit-Halt/tree/10afe9fdce590098b0f8b372df0338ee928909df/projects/minecraft-mods/experiments/wayfarer/evidence/whitecap/fishing)是其他包上的实测。本次仅确认组合构建。第十一版仍无 DeckArrival，未接跨维度面板与背面过滤试修。[重进坠船](../crossing7/cold/README.md)仍阻断晋级。

[同一交货位的原包和两份首载试验](cold/README.md)各一次静站，以前掉落的情况未在这三次重现。
