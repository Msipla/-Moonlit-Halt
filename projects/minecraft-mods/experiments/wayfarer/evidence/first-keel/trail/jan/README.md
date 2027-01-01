# JanTrail1 · 新开档遇到的第一处失误

2027-01-01，望潮。[昨日 Trail01](../README.md) 的临时工作区已清理。此处是同种子另开一档，没有接用旧背包或计时。三个进程在同一新世界依次正常保存退出。0.9.0-crossing.6，SHA-256 `023b866d391eaee067acc36a1bf529a286998117d9b5af6f69a58f7f45d958d1`，软件绘制，单人普通难度，原版噪声地形，种子 20261231，作弊、奖励箱均关闭。外置脚本只用客户端操作和只读观测。无服务端发物资、改方块、传送、创造、赠箱或整船模板。

| 关服世界时间 | 发生了什么 | 记录 |
|---|---|---|
| 618 | 从空背包出生于白桦林。走近后准星击中下方一节，脚本仍盯着上面一节，没有砍到树。 | [输入](JanWood-actions.txt) · [读盘](JanWood.txt) |
| 1234 | 改瞄 Y80 后砍下一块原木，走到树前仍没捡到。读取独立副本的掉落实体，原木确实在树干另一边。 | [输入](JanTools-actions.txt) · [读盘](JanTools.txt) · [掉落坐标](drop.txt) |
| 2480 | 接着砍掉下段再向前走，先后捡起四块原木。合成工作台和木镐，向东挖台阶至 Y70 遇到沙砾后折返，做出石镐和四块拼花柚木地板。生命和饱食均为 20。 | [输入](JanTrunk-actions.txt) · [读盘](JanTrunk.txt) · [原始画面](JanTrail1-floor82.png) |

[配方书与进度核验](JanUnlocks.txt)显示本档自然解锁 18 项，包括花箱、挂灯、橱柜和地板。累计到第 2480 刻约 124 个游戏秒，含两次失败等待，不含重进加载。脚本已知目标地点和合成形状，不能证明普通玩家已能自行发现操作。还未取得铁、铜和红石，也未装配离岸。

复验入口依次为上层 [SurvivalTrail](../SurvivalTrail.java)、本目录 [NewTrail](NewTrail.java)、[Trunk](Trunk.java)。第一次只设 TRAIL=JanTrail1，后两次另设 RESUME=1。第二次依赖上层四个 FirstTools、FirstStairs、HomeStairs、FirstFloor 助手。第三次使用本目录的 [FirstTools](FirstTools.java)，将木材门槛从 2 块原木改为 3 块，以便空背包一次做出工作台、木棍和镐，其他依赖不变。使用上层 check_start.py、known_recipes.py 和本目录 [ground.py](ground.py) 读关服副本。所有脚本均不随本体分发。

## 从沙砾旁折返，做出第一台熔炉

继续使用同一 JanTrail1、同一第六版包。测试端只通过客户端输入走路、采掘和点击合成格。每段结束后正常关服，用上层 check_start.py 读存档。下列各段共同依赖上层 SurvivalTrail、FirstTools 原版和 FirstStairs，均用 RESUME=1。

1. [Quarry](mine/Quarry.java) 沿原台阶下到 Y70，向北开出两格侧道，遇到第二处沙砾停下。[操作](mine/JanQuarry-actions.txt)和[背包](mine/JanQuarry.txt)确认时间 2671，圆石共拾取 8，做石镐后还剩 5。
2. [第一次侧采](mine/first-ReturnCut.txt)在开档第 34 步提前停下。没有采矿，保留[操作](mine/JanSide-actions.txt)和[背包](mine/JanSide.txt)。改成等角色站稳后由 [ReturnCut](mine/ReturnCut.java) 从侧墙只采准星够得到的石头。第 2894 刻已挖 12 块，捡到 9 块，扣掉石镐后背包有 6 块。[输入](mine/JanSide2-actions.txt)、[关服统计](mine/JanSide2.txt)及 [ground.py](ground.py) 的[三份掉落记录](mine/loose.txt)互相吻合。
3. [WalkBack](mine/WalkBack.java) 在侧道转一圈捡齐，沿台阶走回原工作台，把 8 块圆石围成一圈取出熔炉。第 3149 刻[背包和统计](mine/JanHome.txt)为采到并拾取 12 块，石镐用 3、熔炉用 8、剩 1，人物满血、饱食 20，先前做的 4 块拼花柚木地板还在。[逐步输入](mine/JanHome-actions.txt) · [熔炉实机图](mine/JanTrail1-mine257.png) · [配方书仍有 18 项](mine/unlocks.txt)。

熔炉已取得，尚未烧制矿物或玻璃。角色当前仍在地面工作台旁。测试者按当前地形和上次停止位置编写操作，不将它用作其他种子通用的寻矿或玩家耗时证据。

## 原地烧木炭，再进矿道

在造好熔炉的原档继续。用上层 SurvivalTrail、FirstTools 和 [FirstLight](light/FirstLight.java)，保持 TRAIL=JanTrail1 和 RESUME=1。挖下头顶还能摸到的第五块白桦原木，在工作台南侧放熔炉。第 3288 刻放一块原木和一块木板，第 3490 刻取出木炭。回到随身合成格，木炭加一根木棍得到四根火把。第 3557 刻正常关服。剩木板 2、木棍 1、火把 4，拼花柚木地板 4，满血饱食。原有 18 项模组配方不变。此段没有出矿或试装船。

[逐步输入](light/Kindling1-actions.txt) · [熔炉中途](light/JanTrail1-smelting.png) · [手持火把](light/JanTrail1-light10-410.png) · [关服背包与制作统计](light/Kindling1.txt) · [配方书对照](light/Kindling1-unlocks.txt)
