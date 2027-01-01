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

## 转弯照明和第一批铁

沿用同一 JanTrail1 和 0.9.0-crossing.6。三次均从上一次正常退出的位置继续，没读地下方块分布来找矿。初始工具继承见上层 SurvivalTrail、FirstTools、FirstStairs 及 [Quarry](mine/Quarry.java)，开启 RESUME=1。三次[配方书](iron/unlocks.txt)核对不变。以下记录区分野外粗铁和用于合成的铁锭。

1. 沿东侧老台阶走到 Y70，打算在转角挂火把，准星没有找到合适墙面。[第一次尝试](iron/JanSouth1-actions.txt)保留全部火把，第 3698 刻[关服](iron/JanSouth1.txt)。复验在 SouthCut 的单独副本应用 [initial.patch](iron/initial.patch)。
2. [SouthCut](iron/SouthCut.java) 在北侧旧道的地板放一支火把，转向南开六级台阶，石镐新采 18 块石头，向前看见铁矿时暂停。[输入](iron/JanSouth2-actions.txt)及第 4192 刻[关服背包](iron/JanSouth2.txt)核对共 30 块圆石，扣掉石镐和熔炉，还余 19。
3. [FirstVein](iron/FirstVein.java) 依赖第二次的 SouthCut。在西墙插一支火把，石镐够到正前方上下相邻的两块铁矿。第 4318 刻刚打掉第二块时仍只捡到一份，第 4352 刻已捡齐。第 4378 刻读盘确认两份粗铁、两支火把和四块柚木地板，生命和饱食度均为 20。[矿面](iron/JanTrail1-iron.png) · [两份粗铁](iron/JanTrail1-mine189.png) · [操作](iron/JanIron1-actions.txt) · [存档](iron/JanIron1.txt)。

## 往南再下九级，露出煤层

从第 4378 刻接着向南，在现有墙灯下继续开阶，下一段消耗一支火把。抵达 Y55 时西侧露出煤矿，暂停前未开采。[关服](coal/JanDeep1.txt)世界时刻 5045，累计采石 55，圆石余 44，粗铁 2，火把 1，地板 4，满血饱食。[逐步输入](coal/JanDeep1-actions.txt) · [暂停时的南墙，煤在左侧视野外](coal/JanTrail1-mine666.png) · [配方书](coal/unlocks.txt)。复验沿用第二次下矿脚本，对 SouthCut 单独应用 [deeper.patch](coal/deeper.patch)，将上次照亮的台阶计入，设 CUT=20。

## 四块煤与缺掉的一阶

在原生存档继续，使用原来的石镐。脚本随视线检查露出的煤面，沿旧路走到转角。没有重置存档。[台阶读盘](coal/stair.txt)仅看已走过的转角和脚下，使用 [door_disk.py](../../crossing14/garden/door_disk.py) 的 state 读取关服副本。这里记录了脚本两次误判，核对总量用游戏保存的开采、拾取与背包。

- [第一次回程](coal/JanBars1-actions.txt)只记了三次目标消失，实际矿道第 14 阶原来也是煤，持续挖掘时脚下少了一阶。第 5592 刻[原版统计](coal/JanBars1.txt)采煤矿四次，拾取四块煤，背包四块。遇到[两格高差](coal/JanTrail1-mine542.png)，人没有跳上去。对照端为 [CoalReturn](coal/CoalReturn.java)。
- [第二次回程](coal/JanBars2-actions.txt)后退，对准第 13 阶朝南的一面，用一份圆石[补回台阶](coal/JanTrail1-repair.png)，余 43 份。走上 Y70，转向时人物还压在北侧两格高的支路口，[跳起碰头](coal/JanTrail1-mine422.png)。第 6019 刻[正常保存](coal/JanBars2.txt)两份粗铁和四块煤仍在。[输入修订](coal/repair.patch) · [配方书](coal/coal-known.txt)。

以上阶段和下次复验都用同一个 JanTrail1。入口 dev.mispla.wayfarer.CoalReturn，继承原版 SouthCut 和上文的前置脚本，TRAIL=JanTrail1、RESUME=1。第一次使用原文件，第二次在外置端副本应用 repair.patch，第三次在第二次的基础上再应用 turn.patch。

## 带煤回家，炼出两锭铁

[第三次回程](coal/JanBars3-actions.txt)从上次碰头的转角继续。往南轻点一下，从 Z−263.79 移到 −263.58，离开低顶后向西跳上原来的石阶和土阶。工作台南边仍是自己安放的熔炉，坐标 (−53,78,−263)。第 6179 刻放入两份粗铁和一块煤。第 6580 刻[熔炉中出现两锭铁](coal/JanTrail1-bars.png)，实际取出后出现[原版进度提示](coal/JanTrail1-mine632.png)。第 6658 刻[正常保存](coal/JanBars3.txt)，满血饱食，持有铁锭 2、煤 3、圆石 43、火把 1、木棍 1、白桦木板 2 和拼花柚木地板 4。[客户端输入](coal/turn.patch) · [模组配方仍为 18 项](coal/bar-known.txt)。

无赠送零件，尚未完成生存装配。沿用[配方成本](../first_route.py)，只算联动尺、铁块、舵台和一台巡航推进器，还要再备 16 锭铁、3 锭铜、10 份红石粉和一块玻璃。制作铁镐等工具须另计。

## 原路下矿，先看清下一阶

沿用这份普通世界和第六版包。[BelowCoal](deeper/BelowCoal.java) 继承 [SouthCut](iron/SouthCut.java) 及其前置类，设置 STAIR=15、CUT=34、RESUME=1。先用一块煤和最后一根木棍合出四支火把。在第 6908 刻回到从前采煤的第 15 阶，向南继续下挖，顺路取得四块煤，留一支火把在第 21 阶。第 26 阶脚下 Y44，下一阶没有确认落脚面，停止前进。这里尚不能判断是洞穴还是准星没对上。

[关服时刻 7810](deeper/JanReturn1.txt)，生命、饱食均为 20。铁锭仍为 2，煤 6，火把 4，圆石 74，石镐已耗 93 点耐久。[操作](deeper/JanReturn1-actions.txt) · [末帧](deeper/JanTrail1-mine874.png) · [开采前后配方书](deeper/open-book.txt)。未寻找或读取未暴露矿层。

## 水面下有多深

在同一档第 26 阶点上墙灯。[照亮后的画面](deeper/JanTrail1-mine40.png)能看见水。准星瞄向下一阶预期的上表面，4.4 格范围没有命中实体方块。脚本不采集未暴露水下地形，也不猜水深。人停在原阶，没有下水。第 7921 刻[正常保存](deeper/JanReturn2.txt)，满血饱食，余三支火把。沿用 BelowCoal，给原 SouthCut 应用[准星复查](deeper/check.patch)，STAIR=26，CUT=38。[输入](deeper/JanReturn2-actions.txt) · [配方书](deeper/drop-book.txt)。

## 回到第一张工作台

[沿刚才的矿道折返](deeper/JanCamp1-actions.txt)，经过修好的台阶，在岔路口朝南挪半步让开低顶。两块白桦木板合四根木棍。回到原工作台，三块圆石和两根木棍换第二把石镐，一根木棍和一块煤补四支火把。第 8434 刻背包两把石镐，七支火把。[地表画面](deeper/JanTrail1-mine541.png) · [关服 8463](deeper/JanCamp1.txt)，生命、饱食都是 20，余两锭铁、五块煤、一根木棍。旧镐槽 6 已耗 93，新镐槽 35 未使用。[配方书](deeper/camp-book.txt)未变。外置端替换为 [StairHome](deeper/StairHome.java)，前置类仍为上一节的版本。

## 从水面上方绕行

同一档沿台阶下到第 25 阶，往西挖。第一次[脚卡在转角](west/JanTrail1-mine91.png)，停在 Z−238.215，第 8920 刻保存。[第二次](west/JanWest2-actions.txt)朝北点一下，Z−238.426 后转过去。水平走十格再下三阶，挖开西面石壁时[水流进了矿道](west/JanTrail1-mine738.png)，立即停镐。未探测水后地形。

[第 9730 刻保存](west/JanWest2.txt)在 (−56.3,42,−238.43)，空气 300，生命和饱食各 20，铁锭 2、煤 5、火把 5、圆石 102、拼花柚木地板 4。新石镐已耗 31，旧镐已耗 93。还需退出水流、另找干燥矿面。[第一次输入](west/JanWest1-actions.txt) · [第一次关服](west/JanWest1.txt) · [配方书](west/book.txt)。外置客户端沿用上文前置，替换 [SouthCut](west/SouthCut.java) 和 [BelowCoal](west/BelowCoal.java)，STAIR=25、CUT=49、RESUME=1，第二次加[转角补丁](west/turn.patch)。

## 退出水流，向北开第二条台阶

第六版原生存档续。重开第一次[撤退采样](north/JanNorth1-actions.txt)仍在水里，空气 300。沿来路向东跳上三阶，第二次采样已离水，第 9790 刻在 (−50.46,45,−238.43) 转向北。向下 21 阶，开采 63 格，沿路点亮三支火把。这一段没有采到新矿，未做水下勘探。

[第 11321 刻关服](north/JanNorth1.txt)，[末帧](north/JanTrail1-mine1503.png)在 (−50.42,24,−259.70)。生命、饱食均 20，空气 300。背包两锭铁、五块煤、两支火把、一根木棍、130 块圆石、20 块闪长岩、15 块花岗岩和四块拼花柚木地板。石镐槽 1 已耗 94，槽 6 已耗 93。离岸仍缺铁、铜、红石、玻璃和木板。[配方书](north/book.txt)。沿用西支 SouthCut 加[方向修改](north/north.patch)，入口换成 [AboveWater](north/AboveWater.java)，STAIR=25、CUT=46、RESUME=1。

## 第一批铜

第六版同一世界，普通难度，仍无命令与奖励箱。用最后一根木棍和一块煤合成四支火把，在 (−51,22,−263) 补一支。沿北支[再下五阶](north/JanOre1-actions.txt)，准星从干燥台阶打到西侧露出的铜矿。[第 11756 刻](north/JanOre1.txt)关服。

[再进游戏](north/JanCopper1-actions.txt)，对准[第一块的东面](north/JanTrail1-copper0.png)敲下，向西走半步，捡到两份粗铜。再对准[第二块的顶面](north/JanTrail1-copper1.png)取到三份。未挖掉脚下台阶。[第 11958 刻关服](north/JanCopper1.txt)在 (−50.64,19,−264.70)，两把石镐各已耗 102。生命、饱食各 20，空气 300。背包有粗铜 5、铁锭 2、煤 4、火把 5、圆石 137 和拼花柚木地板 4。画面出现新配方通知，[本模组配方书](north/copper-book.txt)仍为 18 条。粗铜尚未烧成铜锭，尚未制尺。

沿用此前北支 SouthCut 加[续挖补丁](north/vein.patch)。先以它为入口，STAIR=46，再以 [Copper](north/Copper.java) 为入口，STAIR=51。两次 CUT=66、RESUME=1。第一块坐标来自前一次瞄准记录，此后只检查准星能打到的相邻矿面。

## 第一把联动尺

[沿北支原路返程](rule/JanRule1-actions.txt)。离开 Y19，先向南回到 Y45 的干燥岔路，向东走七格接原矿道，再向北、西两次爬升，回到原来的工作台和熔炉。第 12704 刻投入五份粗铜和一块煤。[炉里五锭铜](rule/JanTrail1-copperBars.png)取出之前，配方书查不到联动尺。取出后已解锁。[原版背包四格配方](rule/JanTrail1-ruleBook.png)右上铜、左下铁，取出一把[联动尺](rule/JanTrail1-mine1885.png)。

[第 13839 刻关服](rule/JanRule1.txt)，约合 11 分 32 秒游戏时间，包含前面走错和折返的时间，不含加载，不能当作新手实际用时。生命、饱食各 20。背包剩一锭铁、四锭铜、三块煤和五支火把。核过[两份关服档的增减与累计合成](rule/metal.txt)，尺在选中的第二个快捷栏。对照[配方书](rule/book.txt)从 18 条增到 38 条，包括转盘、递送和摹工等部件。尚未解锁舵台，仍缺铁、红石、玻璃和木板。未造船离岸。

[外置端 PackHome](rule/PackHome.java)沿用取铜前置类，SouthCut 再加[低层补丁](rule/low.patch)，本段只用其选物、位置和瞄准方法。STAIR=51、CUT=66、RESUME=1。[输入摘要](rule/inputs.txt)。在游戏确认已有配方后，调用与点击已知配方相同的客户端请求填格，按普通操作取出。脚本事先知道配方标识，未验证新人能否自行找到。用 [metal.py](rule/metal.py) 依次读 JanCopperBag 和 JanRulerMade 两份关服目录。
