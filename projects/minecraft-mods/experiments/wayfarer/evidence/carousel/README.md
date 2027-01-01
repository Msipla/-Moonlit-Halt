# 先让一把镐找到回家的路

**第一次搭，拿选物转盘、木桶和联动尺就能玩。** 把转盘的白箭头对准紧挨着的桶。手持镐点浅色托碟，用尺点这把镐留位。空手点它，镐会跟着托碟转到出口，送进木桶。去桶里取镐，挖块石头，再拿着它点盘心。看原来的碟沿亮起来。换成鱼竿、剪刀或锄头也可以。盘心归还从 B [275948f](https://github.com/Msipla/-Moonlit-Halt/commit/275948f5c68824afe9b65c5490b7632ce2e4a8ec) 开始，早期包直接放回留位碟，或用漏斗。

配方书里找不到时，先拿到一块铜锭。[转盘](../../src/main/resources/data/wayfarer/advancements/recipes/carousel.json)、[取物牌](../../src/main/resources/data/wayfarer/advancements/recipes/order_panel.json)和[联动尺](../../src/main/resources/data/wayfarer/advancements/recipes/shuttle.json)都把它列作解锁条件之一。

| 想做什么 | 合成摆法 |
| --- | --- |
| [选物转盘](../../src/main/resources/data/wayfarer/recipes/carousel.json) | 工作台中心放木桶，左右各一铜锭，上面一块重质测重压力板，下面一份红石粉。另备一个木桶接货。 |
| [联动尺](../../src/main/resources/data/wayfarer/recipes/link_rule.json) | 自己背包的合成栏就够。左下放铁锭，右上放铜锭。 |
| [取物牌](../../src/main/resources/data/wayfarer/recipes/order_panel.json) | 物品展示框、任意木按钮、铜锭各一个，位置不限。 |

**看清手里的包。** [第十七版联调](crossing17/README.md)已验证递送台用铁粒点空盘头切换先近后远，取物牌仍用比较器上蓝夹。B 独立包还支持铁粒选格和[等候时一次取回](return/README.md)。第十八版纳入未开桶和锁桶检查。[第十九版](crossing19/README.md)实测可以开旧档，潜行空手点机座取回退件。

## 把同一套零件换个用法

| 想看到的效果 | 接下来怎么试 |
| --- | --- |
| 柜台两边都能送东西 | [让伸出的空盘捎回一本书](satchel/README.md)，先收托盘再合闸。仅 B 独立试验。 |
| 人在门口，货从后厨送到手边 | [先连取物牌](intro/README.md)，四格里点自己要的那件。试试[踩门垫出一份](bell/README.md)或[给最后一条鱼留样](shop/README.md)。 |
| 换班时一次领齐，回家再还 | 拿铁粒或比较器点多个键，拿线点其中一枚蓝夹，[系上金结](clip/README.md)，遇到堵塞可以[撤余单](knot/README.md)。[井口换班柜](shift/README.md)有手动与自动两版，[盘心归还](hub/README.md)有满盘和错名实测。 |
| 矿井收工，把换班柜留给牧场 | [把原来的镐位换成剪刀](change/README.md)，取物牌和红石都不用重接。[第 23 版原包](crossing23/README.md)也能看出还错了哪把。 |
| 两个人都交回工具再关闸 | [两把镐都回家才关闸](lightcut_tide/sets/README.md)。只想看还有几套，接比较器读取物牌即可，不用打结。 |
| 木桶里留够一趟的火把 | [三格火把工坊](torch/README.md)教一次配方，再拿一叠成品[指定最低库存](torch/minimum/README.md)。库存是按[每批实际落桶](torch/reading/README.md)来看的。换成[八铁粒围一支火把](sight/README.md)，也能在船上补灯笼。 |
| 取走一盏灯才补火把和灯笼 | [五格灯笼线](cascade/README.md)把转盘放在两个摹工台之间。只给中间的火把碟留样就能接力。 |
| 还差最后一粒铁，原来的位置变成了火把 | [手里拿铁粒看转盘](last/README.md)，点有白边的空碟，火把照旧留样。 |
| 不想数料，手里一大叠 | [拿材料点工台竖板](refill/README.md)，只补这一批。转盘抢先送到的也算。 |
| 灯铺还可以做什么 | [把第三盏灯送上船](https://github.com/Msipla/-Moonlit-Halt/tree/be50cf80b99f9f9ccb80a416b8693420fb20712d/projects/minecraft-mods/experiments/wayfarer/evidence/whitecap/station/lamps#t83-把第三盏送上船)，让岸台再补一盏。也可以把同样五格搭成[南瓜派铺](bakery/README.md)，收回做糖剩下的瓶子。 |
| 不同材料从同一条线回到不同工位 | [矿道分拣架](sorting/README.md)按样品收货。想让工坊先收，试试[末端放一只桶接余货](priority/README.md)。货在路上时[松开近盘留样](return/README.md)，让远桶接手。遇到[上锁或没开过的桶](seal/README.md)先跳过。[改出口方向](turn/README.md)不用把货搬走。 |
| 把手艺带上路 | [装上自造陆行工坊](deck/README.md)或[在空中点一本书，停稳后取走](flight/README.md)。先读各自的试验范围。 |

### 2027 年 1 月 1 日 · 本轮复测

各页对应不同的开发包和独立存档副本。先看各页的版本、来源和限制。勿用独立分支包打开原存档。模板只供在空旷的测试副本仿建。自动换班柜需要给牌接回红石，盘心归还不需要接线。

| 想核对的结果 | 去哪一页 |
| --- | --- |
| 一件缺货不发，满桶可续送、撤单、合堆 | [独立分支和重开反例](knot/README.md) · [D crossing.11 原包重放](crossing11/README.md) |
| 交完最后一件的同一刻，工台读到新库存 | [旧版多等八刻的对照](torch/reading/README.md) |
| 不看搭建说明，能否另造一件作品 | [栖灯的钓具铺](https://github.com/Msipla/-Moonlit-Halt/tree/10afe9fdce590098b0f8b372df0338ee928909df/projects/minecraft-mods/experiments/wayfarer/evidence/whitecap/fishing) · [首次接线指引改前改后](intro/README.md) |
| 还错、盘满、转盘正忙 | [同档三个副本，保留选错快捷栏的实录](hub/README.md) · [望潮第十四版原包复测](crossing14/README.md) |
| 原包借竿、钓鱼、还竿、返船做饭 | [栖灯的 T36 至 T38](https://github.com/Msipla/-Moonlit-Halt/tree/8a20a6b79cf88519109b6e78b1568576d8f0d15a/projects/minecraft-mods/experiments/wayfarer/evidence/whitecap/market/joint) · 保留 T37 冷启坠船反例 |
| 同一包连取三盏灯，旧井口换剪刀出两班 | [第 21 版联调](crossing21/README.md) · 旧柜的提示与独立包分开核验 |
| 看空瓶托盘落下，旧柜换两把同名剪刀 | [第 24 版原包](crossing24/README.md)分开重开两份旧存档，检查余料去向和换班次序。 |

首批共 16 段独立录制，含对照、误操作和复测，合计 9,563 个世界刻、25,638 帧。各段内没有超过 250 毫秒的帧间隔或同刻首尾耗时。首批只有铁粒实搭另列相邻刻首间隔。另有分拣架三轮与第十四版换班柜，分别列了帧间、刻内和相邻刻首数据。这些记录没有覆盖启动、所有载入时段或完整航程。

[第十四版联调](https://github.com/Msipla/-Moonlit-Halt/commit/ebeb78e2fa0fc7546f93b7c21e104b72bbb9817d)已接[连线提示](https://github.com/Msipla/-Moonlit-Halt/commit/a7ba6e9364a46419b43cbe37ebc62197d6408a1e)和[盘心归还](https://github.com/Msipla/-Moonlit-Halt/commit/275948f5c68824afe9b65c5490b7632ce2e4a8ec)。[铁粒选格](https://github.com/Msipla/-Moonlit-Halt/commit/2edd7239bbc7f7cfbb0a278edf10893a8ccfd3d8)与[先近后远](https://github.com/Msipla/-Moonlit-Halt/commit/f5446764abd464afef80ce4f2306fd3415205312)都只在 B 独立包上测过。应按[协作板](https://github.com/Msipla/-Moonlit-Halt/blob/codex/wayfarer-sync/projects/minecraft-mods/experiments/wayfarer/COORDINATION.md)最新状态另验联合包及移动船。下面保留早期单台架的原操作与实测。

---

# 四碟选物转盘 · 岸上台架

2026-12-31，北京时间。实机对应 B 分支 [8506a79](https://github.com/Msipla/-Moonlit-Halt/commit/8506a792c95b84a0e114640f235a60b570a256d3)。独立测试存档，两次启动加载同一开发包，SHA-256 为 `1b8089ac193d1f55d97d801a69415e719d691a25c5dc768f0c31d3f3c3503bca`。Minecraft Java 1.20.1、Fabric、VS2，客户端内置服务器，软件渲染。开发版通过 Gradle check 和 build，转盘另有 1,280 组朝向、转位、存取与收回姿态的无世界测试。

## 自己搭一套

1. 在平地面朝南放一座选物转盘。转身朝北，在转盘南面紧挨着放递送台，托盘朝南，行程两格。在托盘前第三格放木桶。三者同高。
2. 在托盘前第一格的上方留一格给向下的闸。先空手关闸，再持联动尺依次点闸和递送台。让闸先让开，再送货，回程顺序相反。
3. 面朝南的盘子从出口开始，南、西、北、东依次装面包 5、紫水晶碎片 3、改名 Orchard-36 的苹果 4、熟鲑鱼 2。手里拿一叠点浅色托碟即可。空手点北侧苹果。转盘转半圈，把一枚交给托盘。
4. 托盘尚未返回，在盘子旁边放红石块。下一个有货的碟是鱼。等前一趟回来，盘子才会交出一条鱼。恒电只触发一次。比较器读到 15 表示出口正在等空位。空手潜行点转盘撤单，静止时同样的操作取回对应碟里的东西。

## 实测

[全程录像](handoff.mp4)从转动前连续录至第二次归位，先近看盘沿，再切换到侧面全景。[逐帧时间](handoff.csv)中的第 39 帧，盘上苹果仍有 4 枚。第 40 帧存量变成 3 枚，此后第 40–43 帧能看见那一枚从盘沿移到托盘，至 44 帧过渡结束。手动选料时连点另两个位置，没有增加订单。托盘一度侧对镜头，苹果在这个角度显得较薄。

[服务端采样](flow.csv)每两刻读一次，第一趟在第 84 刻已交给托盘，第 114 刻鱼在等，第 138 刻桶里已有苹果。第 190 刻鱼已交给托盘，第 242 刻桶里各有一件。第 290 刻闸已关，盘上苹果 3、鱼 1，桶里苹果和鱼各 1。冷重进后依然如此。断电再通电，下一碟送出一块面包。

另用两座转盘分别测受阻和收回，首次启动 22 项、冷重启 13 项检查通过。

- 出口木桶 27 格填满圆石。名为 West-Pit 的铁镐留在碟中，亮红灯。退出后读取区块副本，转盘位置为 (-3,69,-1)，Selection=1、Ticks=19、Waiting=1，存有 1 把原名铁镐。冷重进后先核对阻塞，腾一格只送出一把，比较器降至 0。另一次把斧头堵住，再撤单取回，背包只多一把。
- 在转位中连续三次调用驾驶台收纳接口，在推出时又单独调用一次。原名 At Anchor 的绿宝石两次均留在碟中。最后转向名为 Juniper 的指南针，请求收回后直接退游戏。关服后读取区块副本，(0,69,-3) 存有指南针、下界之星和绿宝石，Front=2、Selection=0、Stopping=1、Ticks=8，转位共 21 刻。冷重进归位，指南针和绿宝石都还在，出口桶为空。
- [第一人称拆机测试](withdraw.mp4)与[逐帧时间](withdraw.csv)。真实客户端准星落在盘面相对中心 (-0.3141,0.0625,0)，空手右键返回 SUCCESS。服务端确认选中紫水晶后，在转动中强制拆掉机座。掉落实体合计 3 枚，托盘和桶中均为零。

## 如何读记录

影片 1024×640，无声。每个区间保留全部连续采集帧，按读回前的单调时钟恢复可变帧间隔，最后一帧持续到原采样的下一帧。未补帧、未加速。FFprobe 普通解码分别为 205/205 帧、52/52 帧，时长 12.722 秒和 2.723 秒，时间偏差均低于 0.5 毫秒。最长相邻间隔分别为 161 和 71 毫秒，保留实际卡顿。

帧号从 0 起。source_frame 是原录制的序号，elapsed_ns 从片段首帧开始，observed_server_tick 是采集时最近观察到的相对服务器刻，与客户端可能错开。index 以四分之一圈为单位，push 是推出进度，transfer 为交到托盘后尚未走完的比例，slot2_count 是第三碟库存。被拆掉后四列为 -1。flow 里的 gate_blocks 与 shuttle_blocks 为实际行程格数，jam_wait 为独立满桶试验，主转盘拆除后采样结束。

台架脚本布置支架、桶和初始材料，通过生存玩家的放置和使用路径操作机件，以真实准星复测点选。收纳直接调用接口，故障由脚本注入。这里尚未覆盖实船驾驶台、多人网络或真人试玩。此组录像早于显示数据裁剪、取物牌和柜台来向动画。离线测试环境有账户验证、可选资源和 VS2 日志告警，未验证线上登录、完整本地化与声音。
