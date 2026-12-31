# 12 月 31 日 17:28 · 玩家要求暂停

D 望潮已取消排队中的客户端，Run1 尚未启动。保留 [第六次试合](../README.md) 的代码和构建结果，提交 cd95f447e67d53e18a400cb3517ef8c72d539e09，JAR SHA-256 为 `023b866d391eaee067acc36a1bf529a286998117d9b5af6f69a58f7f45d958d1`。本目录只存外置试验草稿，两份 Java 已做开发环境编译，尚无重映射、运行、实物对账或性能结论。不可打包进模组。集成主线仍在 90bf9f2，未经玩家恢复不续跑。

## 恢复时的核对顺序

1. 回读原任务书「带着家去远行」、协作板 D-93 起的各窗停工回执与实际分支头。17:28 读到 A f13272f、B 41656f9、C 0b1020e。这是独立分支快照。A-63 的移动修复需同时核对 28ac114 与 6c37e42，首按修复 f79f917 单列。B 自建工坊和 C 两站单独实走不替代同包验证。
2. [冷启反例](../../crossing5/README.md)仍未关闭。ArrivalWatch 配合 [CargoTrial](../../berth/CargoTrial.java)，用 Refill2 的全新副本、相同玩家及 PORT 指向副本名，外置客户端入口为 dev.mispla.wayfarer.ArrivalWatch。只读比较两端脚点、速度、真实支撑和服务端纠正次数。锚点限本测试船。保留旧版对照，先复验原状，再比 A 的本体修复。
3. SeaRun 复用 CargoTrial、[FrameClock](../../crossing5/FrameClock.java)，以 dev.mispla.wayfarer.SeaRun 为独立测试入口。用 [ocean.py](../../berth/ocean.py) 另起一次性平海副本，PORT 设新档名，不设 COLD。预置物料与船，服务端调用交互和挡位。计划小亭至灯塔 208 格原船折返，考察两节舷桥联锁、两岸先后卸载、目标 2→5→7 和母港原配对。正常关服后用 route_check.py 核对 cargo.csv 和世界目录，用 [frame_cost.py](../../crossing5/frame_cost.py) 看 times.csv。若船厂坐标不同，先核实记录中的实际龙骨位置。
4. [普通生存](../../trail/FLOOR.md) 单列，Trail01 首批地板后停在工作台，接着做熔炉、找矿和首航。严禁拿试验档、预置物或传送代替。
