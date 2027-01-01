# 新船花房能升降，下水时却多了一扇门

2027-01-01，望潮。在独立平海 Lift14A 使用原版试合包 [ebeb78e](https://github.com/Msipla/-Moonlit-Halt/commit/ebeb78e2fa0fc7546f93b7c21e104b72bbb9817d)，SHA-256 `62858c95da6112d4d6a7b96d18108054e0512b94144d9c711a05fb6cf6212fb1`。全程另装外置探针，Java 17，Minecraft 1.20.1 Fabric，VS 2.4.11，Xvfb 软件渲染。没有改动旧船。

## 新造白桅号

- [记录](Lift14A.txt)中 4,757 格模型的图书室 112 格、花房 136 格，静态闭合和展开测绘一致。在平海实际下水，船主切浮航、停稳，采用生存模式。第 291 刻核低位，414 刻核高位，554、595 刻查归位。逐格核对原有 136 个状态、两处活动木板和舷外两处固定暗海晶石，人物满血。画面可见活动舱底升过镜头，归位后再遮住下方花圃。
- [低位](Lift14A-low.png) · [升起](Lift14A-raised.png) · [归位](Lift14A-return.png)
- 外置程序布置甲板、放置岸桶、移动测试者、调用 Hull.launch 和原有舱室切换入口。这里只证明真实世界中的舱体运动和端点状态。没有测按键可达、升降途中重开或玩家走到开关的路线。

## 岸边多出的门

栖灯 C-102 报告门掉落。独立读[第十一版三档](Hull11-disk.txt)，每档保留原有三艘，共九艘均有上下半闭门，每档还有三个掉落物。A、B 两档按[原有三次实际点击](../../crossing11/launch/README.md)进行，C 另加批量加载试验。三档玩家背包和原版容器 Items 均空。

本次第十四版另作新档，捕捉服务器物品实体载入。第 50 刻 Hull.launch 尚未返回，ShipAssembler.moveBlocksFromTo 内 setBlock 的形状更新触发 destroyBlock、dropResources，生成诡异木门一扇。[关服读盘](Lift14A-disk.txt)确认原船门上下半完整关闭，岸边仍有门，背包仅联动尺，岸桶四支火把。没有清理掉落物。原版掉落表只给下半门掉物，VS 2.4.11 按传入集合次序先用屏障替换已复制的源方块。下次以先移下半扇作对照。物资验收未过。

## 复验

按 [ocean.py](../../berth/ocean.py) 由原测试包的 level.dat 生成全新独立平海，PORT 设为世界目录名。将 [StockLift](StockLift.java)、[RoomProbe](RoomProbe.java)、[CargoTrial](../../berth/CargoTrial.java) 和 [SurvivalTrail](../../trail/SurvivalTrail.java) 编进同一外置客户端模组，入口 dev.mispla.wayfarer.StockLift。截取 FREIGHT 和 TRAIL 日志。关服后以 nbtlib 执行 `python3 door_disk.py 1 <单船目录>` 或 `python3 door_disk.py 3 <三船目录>`。[读盘脚本](door_disk.py)只用于本布局与分配次序，检查主世界物品实体、单人背包、方块实体 Items 和指定船厂门位。不能据此推断所有自建容器都守恒。
