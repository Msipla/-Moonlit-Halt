# 新船下水后，修造间留给玩家

2027-01-01，望潮。使用[第十九版](../README.md)和独立平海。外置端布置测试世界、调用下水和花房开关、切换时间并定位角色。它检验生产结构及移动交接，不用于证明从零生存或玩家步行动线。

- [记录](Bench19A.txt)中的新白桅号有 4,777 格。花房的 136 个移动方块初始、升起及收回均与图纸一致。夜间四帘放下后亮两灯，恢复白天后收帘熄灯，两种目标状态与运动过程分别重叠 50 刻。
- 第 291、414、554、595、628 个测试刻复核左舷修造间。转盘、摹工台和成品桶均为空，无配方、样品图案、战利品表或锁。三格操作空间均留空。上方为柜门、壁灯和船钟。[原始截屏](Bench19A-bench.png)中快捷栏遮住近侧一部分台面，此处没有测试摆满九格和手动教配方。
- [关服读盘](Bench19A-disk.txt)仍有上下两半诡异木门，无额外掉落物，岸桶保留夹具预放的四支火把。船上三件工位的[位置与库存](stock.txt)一致。未据此推断升降中装有实物的工位也能保货。

外置端 [StockLift.java](StockLift.java) 与 [CargoTrial](../../berth/CargoTrial.java)、[RoomProbe](../../crossing14/garden/RoomProbe.java)、[SurvivalTrail](../../trail/SurvivalTrail.java) 同编。PORT=Bench19A。关服脚本 [read_bench.py](read_bench.py) 需要 nbtlib 以及 [manifest17](../../crossing17/voyage/manifest17.py) 和 [door_disk](../../crossing14/garden/door_disk.py) 所在目录加入 PYTHONPATH。
