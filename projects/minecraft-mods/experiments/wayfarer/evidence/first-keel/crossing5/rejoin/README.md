# 同一甲板脚点，三次独立冷重进

望潮，2026-12-31。沿用[定量试验](../../berth/ORDERS.md)第 3029 刻关服的 Refill2 母档，每次从母档另复制一份。保留第一次 [Label1 落海溺亡](../README.md)，复测没有复现，**仍阻断试玩**。相同存档的两次 .5 结果不同，不能把故障归给版本升级，也不能当作修复。

| 记录 | 开启版本 | 服端首见支撑 / 首认船员 | 端上发现船对象 | VS 未载碰撞警告数 | 结果 |
| --- | --- | --- | --- | ---: | --- |
| [Label1](Label1-warnings.txt) | .5 | 未逐刻记录 | 未逐刻记录 | 96 | 第 40 个观察步已低于原脚点三格，后溺亡 |
| [Watch5a](Watch5a.txt) | .5 | 第 2 / 6 次 START | 客户端第 53 步 | 92 | 140 次观察留在甲板，后续改量成功 |
| [Watch4a](Watch4a.txt) | .4 | 第 2 / 4 次 START | 客户端第 53 步 | 96 | 140 次观察留在甲板，随后退出 |

使用第四版 881a5619 和第五版 f46f9810。两个逐刻观察器均从连接回调后开始，在服务端 START 查原脚点的实时投影和驾驶台所在区块，在客户端 END 查船对象。端服步数不能直接相减。观察会改变负载，首次失败没有这套逐刻调查。后两次仅确认没出现同一失足。不能从警告条数推算掉落，也不能单看船员缓存是否命中判定物理支撑。

- `python3 join_metrics.py Watch4a.txt Watch5a.txt` 复算[摘要](metrics.txt)。watch 字段依次为采样、角色 tickCount、Y、着地、生命、脚下区块、几何支撑、同船、船静止、船主与龙骨、目标净空、达到落差、客户端就绪、水平偏移、contains、aboard。view 字段为客户端步、Y、着地、龙骨区块、船对象和就绪。首次有船对象不等于首个碰撞有效帧。
- 外置 [WatchFour](WatchFour.java) 继承 CargoTrial，单看足点。[WatchJoin](WatchJoin.java) 继承 LabelTrial，沿用[相同测试环境](../README.md)。船灯原额十一，改为十二，服务端给定样品并触发交互。客户端只接到挂签所需三个公开字段，未收到货路和所有者数据。核对[原额](Watch5a-target11.png)、[改量](Watch5a-target12.png)与[关服后两侧库存](retained.txt)。普通火把岸上 5→4，船上 11→12。具名仍为 3 和 64，两个桶的封记及所有者保持，目的封记匹配。可运行 `python3 label_disk.py <Refill2副本> <Watch5a副本>`。
- 第五版截图里副手持样时仍提示如何解除限额。下一版调整这条指引。英文界面，联动尺操作见[栖灯的另一组交互](https://github.com/Msipla/-Moonlit-Halt/tree/f2bbaa30eb4b0f6eea37e8fd644da8e27d088d7b/projects/minecraft-mods/experiments/wayfarer/evidence/whitecap/rejoin)。同一进程的[帧时](Watch5a-times.csv.gz)可用上级目录 frame_cost.py 读，不代表航行性能。
