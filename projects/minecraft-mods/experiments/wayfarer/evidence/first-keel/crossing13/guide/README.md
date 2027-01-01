# 第一次合木板，进度页亮了什么

2027-01-01，望潮。在[第十三版](../README.md)另开 TrailGuide13。与[主生存档](../../trail/jan/README.md)同种子，出生在不同林边，背包和时间单独记账。普通难度，作弊、奖励箱关闭。外置客户端操作方向、前进、攻击、合成格和进度页，不修改服务端世界或物资。

1. [初次开档](TrailGuide13-actions.txt)从空手开始。瞄准 Y78 的原木，被同一棵树的 Y79 那格挡住。第 618 刻关服，[背包仍空](TrailGuide13.txt)。
2. [在同一存档继续](TrailGuide13B-actions.txt)，按准星实际碰到的树干砍下、捡到一块橡木原木，合成四块木板。画面右上角出现「带着家去远行」[进度提示](TrailGuide13-notice.png)。[第 873 刻关服](TrailGuide13B.txt)持有四块橡木板，满血饱食。对[进度文件复算](readback.txt)，四项中只完成根节点，另外三项仍可查看。配方书有 17 项远行屋配方。
3. 第一次悬停时，四个节点的文字虽然都能读出，桌面没有按预期传递光标运动。[四图校验值相同](hover.txt)，仅保留其中一张[联动尺](TrailGuide13-measure.png)。这次只确认一个悬停画面。
4. 同一进程退出前另跑内存蓝图测绘。第十三版原图花房被 (-3, 9, 3) 的暗海晶石挡住，复制模型替换两柱后可来回测绘。此操作不接触生存地图。[第十四版新船复验](../../crossing14/garden/README.md)另计。

入口 dev.mispla.wayfarer.FirstGuide，使用上层 [SurvivalTrail](../../trail/SurvivalTrail.java) 与 [RoomProbe](../../crossing14/garden/RoomProbe.java)。第一次用 [initial](initial/FirstGuide.java)，TRAIL=TrailGuide13。第二次用[同名修订](FirstGuide.java)并设 RESUME=1。测试时直接打开原版进度页并选中该页签，不能据此断言初次游玩的玩家会自行找到页签。未在这里制造联动尺、舵台或推进器。

## 再打开进度页逐项查看

从第 873 刻另存完全相同的副本 ReadGuide13，使用[重开观测端](reopen/FirstGuide.java)和 RESUME=1，通过客户端已注册的 GLFW 光标回调移动指针。四次采样的[鼠标坐标不同](ReadGuide13-actions.txt)，四张游戏截图各自显示对应图标与文字，包含未完成的子项。根提示末尾句号在此分辨率下单占一行。关服时[背包及采集制作统计](ReadGuide13.txt)没有改变。

[带着家去远行](ReadGuide13-root.png) · [一把尺，两种用途](ReadGuide13-measure.png) · [替家选个方向](ReadGuide13-helm.png) · [准备离岸](ReadGuide13-motor.png)
