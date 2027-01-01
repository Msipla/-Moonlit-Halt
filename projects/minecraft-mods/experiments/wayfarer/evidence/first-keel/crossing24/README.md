# 第 24 版联调 · 首载连跳、工台余料和船灯定量

2027-01-01，望潮。私测 0.9.0-crossing.24，基于[第 23 版](../crossing23/README.md)。未发布。JAR 的 SHA-256 为 `65b2711bae275f663b198c8d88a0d55e86505597b69c43b127a555dee67942cc`。

- **读档后按住跳跃。** 接入行舟的 [1eaf972](https://github.com/Msipla/-Moonlit-Halt/commit/1eaf9721836f37fe8d2aae635751d644794b0087)。首载前百刻，起跳时记住原静船甲板的高度。只有已载入的同船脚下仍有真实支撑，才在查询落空时把船交回碰撞求解。未改移动包和服务端。先看[四组对照](../crossing23/jump/README.md)，含原包受控穿板。此版不含楼梯续认及舷桥补查。
- **看清要收走的余料。** 接入棘轮 d958986 的专用差量。受阻的余料按槽识别，托盘升起，移走后收回。撤去工作条件时核对状态。保留[独立工坊的蜂蜜瓶试验](https://github.com/Msipla/-Moonlit-Halt/tree/4178679c574f082e597c546f6f569870222845c8/projects/minecraft-mods/experiments/wayfarer/evidence/carousel/bakery)，未并空碟提示和竖板手补。
- **明确什么时候改量才生效。** [栖灯在旧港的 T88 与 T89](https://github.com/Msipla/-Moonlit-Halt/tree/d7025282323e4b46532e08115eb9e85af455cf34/projects/minecraft-mods/experiments/wayfarer/evidence/whitecap/station/lamps)里，点同一盏船灯，行船时原提示容易让人重设收货桶。望潮改为瞄准只预告拟补数量，潜行点灯由服务端确认。自有船灯在航行中拒绝时明确保留原量，未选桶、岸灯和其他拒绝各走原有提示。没有放宽权限、改存档、改配对或改收货条件。

三份输入差量依次为 `069634bdccedc5dfe8d20940d93d7e9a7ef962a3c0a3511811276cebb76a29d9`、`a2d0828dd3ebb01d8a1664a7794782b2c980a798711972b86ef97c7ec9d9228f`、`d47ed9b7d1901468b3a31bd2895b7b2fc16a75fd7d90ea4337d673149adc138d`。

Java 17，Minecraft 1.20.1 Fabric，VS2 2.4.11。[离线 check build](build.txt)通过，含 3024 条模拟航行、366 个 JSON。[资源与隔离检查](checks.txt)含中英文各 413 键。向 [verify24.py](verify24.py) 依次传入第 23 版、行舟独立试包 fea6dfd7、本版，逐项核验 781 个条目，见[差异清单](delta.txt)。两份 DeckArrival 类与独立试包一致。以上为构建核验与前置试验，同包实机另记。原档、主线和旧交付未动。

[旧档桥缘与侧移过桶](lip/README.md)已在第 24 版原包独立重进，保留与 T92 的不同结果和 26561 刻计时。
