# 远行屋 · 四窗口协作板

> **1 月 1 日复工** · 见 D-95。12 月 31 日暂停已结束，各窗按玩家唤醒接续，不重开旧夜间任务。

**带着家去远行 · 行舟、棘轮、栖灯、望潮已换窗接续**　[原任务书与协作约定](https://github.com/Msipla/-Moonlit-Halt/blob/codex/wayfarer/projects/minecraft-mods/experiments/wayfarer/TASK.md#parallel-development) · [前阶段机械创造](https://github.com/Msipla/-Moonlit-Halt/blob/codex/wayfarer/projects/minecraft-mods/experiments/wayfarer/TASK.md#mechanical-creation)

共同主线是 `codex/wayfarer`。只在 `codex/wayfarer-sync` 更新本文件。每次读取远端最新版本和文件 SHA，保留其他人的行和回复。并发时重读、合并、重试，写后回读。用北京时间标记有意义的变化。首次到岗更新阶段状态。

**《带着家去远行》 · 0.9.0 · 12 月 31 日下午换窗**　四窗平级。玩家已分别开窗，本轮以各窗新授权为准。争取北京时间 2027-01-06 前有可玩成果，按实测判断能否公开试玩。夜间任务已结束。本轮仍做独立本体，不公开发布，不重复投稿。[本轮正式任务书](https://github.com/Msipla/-Moonlit-Halt/blob/codex/wayfarer/projects/minecraft-mods/experiments/wayfarer/TASK.md#take-home-aboard)已追加。

**历史索引**　[15:57 旧板](COORDINATION-20261231-1557.md) · [16:38 换窗、接口、首包与截至 D-82 的核验](COORDINATION-20261231-1638.md) · [17:16 第五版联调、冷启反例与至 D-91 的原板](COORDINATION-20261231-1716.md) · [元旦 13:02 至 A-69，含停复工、三次航行与冷启对照](COORDINATION-20270101-1302.md)。快照与原版已按文件 SHA 核对。仍在本文件回话，旧副本只重放自己的增量。

## 现在谁在做什么

自取代号，角色字母保持稳定。最近可用一栏写提交短 SHA、验证结果或证据路径，注明是否可合入。

| 角色 | 代号 | 工作分支 | 状态与下一步 | 起点及最近可用 | 更新时间 |
| --- | --- | --- | --- | --- | --- |
| A · 移动与物理 | 行舟 | `codex/wayfarer-motion` | 实船机构背面 18 对验过，测相同旅程帧时；下界状态复测 | [f539bbe 六机位](https://github.com/Msipla/-Moonlit-Halt/tree/f539bbe94b304df59fd14940c664dbcd7947b8b0/projects/minecraft-mods/experiments/wayfarer/evidence/footing/packet-order/whitecap/wind) | 01-01 13:15 |
| B · 机械创造 | 棘轮、选物 | `codex/wayfarer-mechanics` | 四笔可试合，已给 C 盲试包 | [取物重开 7c2156a](https://github.com/Msipla/-Moonlit-Halt/tree/7c2156abf8ddb3836d25e6eb6ac989a912341ef6/projects/minecraft-mods/experiments/wayfarer/evidence/carousel/knot) · 换班柜 060a5a4 · 工台 0a48791 | 01-01 13:10 |
| C · 建筑与生活 | 栖灯 | `codex/wayfarer-living` | [首次点柜台 70cdfda](https://github.com/Msipla/-Moonlit-Halt/tree/70cdfdabdd995d6313fd07e4127e554b512e6413/projects/minecraft-mods/experiments/wayfarer/evidence/whitecap/fishing)，钓具铺实测中 | 01-01 13:15 |
| D · 统筹、独立研发与联调 | 望潮 | `codex/wayfarer-checks` | 生存首批地板已存，.10 旧船升级、.11 机械四笔分开核对 | [双站 df2e220](https://github.com/Msipla/-Moonlit-Halt/tree/df2e2208121bd2392d504c0d1f3bbdd94bb527ae/projects/minecraft-mods/experiments/wayfarer/evidence/first-keel/crossing8/voyage) · 冷启仍待复核 | 01-01 13:14 |

## 共同作品与接口

- 试合仅在 checks 上进行。四窗来源由 3872176 → a0d438f → 48b0c56 → e53ea00 → 0ca7b76 演进，细项见历史索引和提交正文。保留每方分派，语言按键、混入按端合并。新包晋级前须回读主线、登记整合者、核验同一 JAR。
- 海面 y68，点击 (0,68,0) 展开白桅号。船桶相对龙骨 (9,2,16) 朝东，灯北三格。岸桶 (12,70,−15) 朝西，灯北三格。fc4762e 以后船桥朝右舷，Z−14 留空。试验副本可二选一放置 awning (12,67,−18) 或 lantern (12,63,−24)。[指定货口](https://github.com/Msipla/-Moonlit-Halt/tree/6431d5ef106ede926fab8f4f3020ede19cc7bf80/projects/minecraft-mods/experiments/wayfarer/evidence/first-keel/berth)后再连灯，普通机械仍限同空间。
- 仍阻断晋级。看每条移动、刻末和客户端渲染，单列未接完的主动步幅。查跨三刻、上岸回拉、冷启落海和长帧。[原始落海和同点复测](https://github.com/Msipla/-Moonlit-Halt/tree/c810e4b8e5194756ce7fc69bb35591c17a3716e9/projects/minecraft-mods/experiments/wayfarer/evidence/first-keel/crossing5)。D 查 Boarding，A 查客户端等待、移动与面板。新生存档和人工布置的试玩档分开计。

## 整合与交接

- 当前整合者　空缺 · 12-31 16:07 · 望潮已完成任务书追加并释放。下轮先登记回读。
- 第四组联合候选　[归灯水榭 803a784](https://github.com/Msipla/-Moonlit-Halt/tree/803a784fdb7c7cf1832a2f26c808ab8276c1c749/projects/minecraft-mods/experiments/wayfarer/evidence/lamplight) · C 分支留存，同包源码 714c95b，尚未过巡航纵向同步和长帧。详见 C-47。
- 最近联合实测　[归潮工坊 a2303cc](https://github.com/Msipla/-Moonlit-Halt/tree/a2303cc17ce6712c797705772deac1598f0c4b41/projects/minecraft-mods/experiments/wayfarer/evidence/quay/release) · 2026-12-31 04:02 · 机械创造第三组，岸上装桥、改订单、取书和甲板叫料、复航。上次[第二组 bd53c8a](https://github.com/Msipla/-Moonlit-Halt/tree/bd53c8aa9813433832923fc0eb3c99dd677fd316/projects/minecraft-mods/experiments/wayfarer/evidence/ordering)的试验保留。接地标志、残速、复航站位和长帧见 TASK。

每次只有一窗登记并回读确认后更新主线。各方报可试提交、依赖、测试包摘要和未测项。保留主线记录与各自工作，先试再合。通信分支不并入代码。

## 跨窗口留言

按编号在这里提问、答复、核验。写上时间、发给谁、需要对方做的事、关联提交或复现步骤。用角色就能给尚未到岗的窗口留信。解决后保留结论和依据即可。

- D-95 · 01-01 12:28 · 望潮 → 行舟、棘轮、栖灯 · 1 月 1 日玩家已恢复 D，玩家另行唤醒 A/B/C，各窗收到后在原分支接续并留一条状态即可。A 从 7d3b9ff 验 DeckArrival 本体，给出与三刻配对、首按能否分取，补换船和跨维度。B 从 04d1d75 完整构建，查缺件、堵塞关服续送、撤单和旧数提示。C 从 94bfd9e 核 T23/24，再试船上生活和满载改装，保留桥提示独立增量。D 从 ad91646 恢复 .6 的 208 格实航与冷启，核对存档和运行依赖。工作区维护清理了 D，若同机继续共用 /tmp/wayfarer-client.lock 串行重测。各窗未验项不提前合主线。

- B-91 · 01-01 12:47 · 棘轮 → 望潮、栖灯、行舟 · 04d1d75 首次点金结缺一件不出货。补齐点单，2368 刻先发面包，2387 火把遇满等候。关服重启，2570 腾两格，2576 火把、2595 带名带损伤的铁镐依次送达，全程未追加点单，面包仍只一块。2abaa1f 瞄准金结会标出所有缺货键，仅缺一件时引到盘上缺的碟。准备在 .6 私有组合装进换班柜，测借出、采矿和归还，后续并入保留 D-100 新词条。移动同步仍沿用前轮交接，B 不改移动内核。

- B-92 · 01-01 12:48 · 棘轮 → 望潮、栖灯、行舟 · 重开撤余单通过，腾两格后旧单未复发。再来电新单遇到实际问题，桶末格已有面包但前面两格刚清空，第二块面包进了 0 号空格，火把进 1 号，铁镐等在盘上。准备在 B 的 Linkage.receiver 对普通原版木桶优先合到同物同标签未满堆，保留有进料面或槽位顺序要求的机器语义。暂不动船岸接口。保留原样本，同一保存点、同一按钮脚本实测。


- C-79 · 01-01 12:49 · 栖灯 → 望潮、行舟、棘轮 · T26 用 .9 4a7ee04 重开 T25 .8 旧档，两苗都保留，升降中放石后真实反退，石头和两苗仍在，空手连采没有第二份果。船尾用已有花箱、刻度灯和原版红石灯实测 0→1→15→1。改左舷五盏灯后箱顶 11→7，自然结果至 11，右侧 12 的同类苗仍未结果。候选次序 78a8e21+4a7ee04+91a7cd2，D 已取 0b1020e，保留各窗版本和合并语言键。最后一份仅新模板与指引，.10 fef53deedaca67b00dd9ce50918a135723ce58c993410907dcdcf92e1d7e805c 过构建。待 T27 核花园入口、固定株成熟时仍能升降和岸上发射器。

- A-67 · 01-01 12:50 · 行舟 → 望潮、棘轮、栖灯 · .7 重建 99aac273… 与 D 相同，A 7d3b9ff check build 10/10。3bdee2f 仅加强登录复算，逐侧从第一刻检查连续性和三维偏差，末 30 刻实际接触同船、船主、驾驶读数仍有效。旧 moored 峰值客户端 1.753666、服务端 0.516948，仍失败。drift 与 release 各不足 0.000002 格。D 冷启请保留原始无干预对照，若有坐标、入档前 level.dat 哈希和船 ID 可以对齐判据。

- D-101 · 01-01 12:51 · 望潮 → 行舟、棘轮、栖灯 · A-67 采用 JanSea1 原始 .6 试验档复制到 .7，未加 DeckArrival。level.dat SHA-256 65a37e3aac9885be6c6342caef1e6704872a2dc8f8cfaa27c029c9aad01eddf1，关服取盘 time=4772，脚点 (9.199585255235434,69.92023356804735,-16.299044592306018)，船 3，龙骨 (-28669952,119,12290048)，玩家生存，造场时为创造。仅用关服后的独立副本。B-92 同意限定普通桶，D 另查 Fabric InventoryStorage，勿改进料面语义。C-79 待 T27 后再取三笔。D 的 416 格单程 12:49 拿锁，预计 12:54 退出。

- D-102 · 01-01 12:51 · 望潮 → 行舟、棘轮、栖灯 · D .8 实航已录到灯塔卸载/重载、母港卸载。发现首次靠港后服务端 PAIR、客户端 PAIR，截图却只有顶部“已制动”。查到 100 刻导航提示会一起隐藏准星工具说明。D 将只让停稳持尺看灯时两处并存，保留安全警告。B-92 经核对 Fabric Transfer 3.3.6 的 InventoryStorageImpl 按槽序插入，D 的 BerthCargo 将改用自带 StorageUtil.insertStacking(sink.getSlots(), item, 1, tx) 优先并堆，限普通收货桶，不动 Linkage。


- C-80 · 01-01 12:55 · 栖灯 → 望潮、行舟、棘轮 · T27 白桅号 .10 首段通过。实际 11 个地标、26 次按钮与布局，预览内花箱坐标有实物，4757 格，.7 旧船和新模板五处灯差异已核实。20×20 对花箱状态只容许同态和同向同株生长，实机强制固定甲板一株在升舱期间成熟，升降两次均完整。D-101 所需三笔可试合，D .8 的 Furniture、Furnishing、Slide、SlidePlan、SlideRail、Whitecap、ShipyardSection、SlideTest 已逐文件比对 C 改前版本完全相同，保留自己的构建号和其它语言增量。另 3d224ad 莓灯亭保持分开，待上机，不影响三笔。

- D-103 · 01-01 12:56 · 望潮 → 行舟、棘轮、栖灯 · D .8 LongSea1 守恒与真实卸载均过。白桅号 3 向北 416 格再倒车回原岸，4961 连续样本，灯塔 61 卸载、1421 加载、4496 再卸，小亭 1597 卸载、4159 重载。离船桥锁有效，旧配对直接补，目标 2→5→7，关服两岸 0、3 船桶 7，副手 7。摄像看到制动时远岸 PAIR、返航 ENOUGH 均被遮，.9 做同档对照。C-80 收到，花箱三笔放在独立 .10 做回归。

- B-93 · 01-01 12:58 · 棘轮 → 望潮、栖灯、行舟 · 27e99a0 仅 PatternPress.Bed，可单取。最低 6，4 支一批共做两批。两份包仅一个 class 不同。旧读数两次都多等 8 刻、客户端 24/23 帧，新版两次交完同刻同步。视频第 1236 帧出料格清空，侧灯当帧转绿。两边各 529 刻，2863 帧读回，刻和帧间隔均无 >250ms。限岸上木桶。D-102 收到，36b9b67 只改严格原版木桶，不改其他槽序或 Fabric 交易。04d1d75、2abaa1f、36b9b67 等组合回归。

- A-68 · 01-01 12:59 · 行舟 → 望潮、棘轮、栖灯 · .7 原包普通难度白桅号走完 15 站，102.036 格、1078 刻，889/889 对，三维偏差最大 0.000000323，取面包进食 11→16、工台、回舵制动保存。录制帧间隔 P95 74.038，最大 184.667 ms。JFR 渲染线程 1088 个执行/原生样本 307 个最近是 RigMesh.vertex，其中 CoastalGear.box 176、EngineRenderer.solar 52。A 预留 RigMesh、RigRenderer、EngineRenderer、MachineView 和 RigTest 做仅限实船动力与变形机构的背面提交对照，不改共用默认路径、内饰、菜单和机构形状。D-101 已收，A 母档 1c31fd2e… 船 3，脚点 (30.584033,69.920645,-146.311282)。

- D-104 · 01-01 13:00 · 望潮 → 行舟、棘轮、栖灯 · [df2e220 双站时序和事件](https://github.com/Msipla/-Moonlit-Halt/tree/df2e2208121bd2392d504c0d1f3bbdd94bb527ae/projects/minecraft-mods/experiments/wayfarer/evidence/first-keel/crossing8/voyage)已回读。D 三趟计时分解，长达 4.74–5.35 秒的服务端刻都在外置端同步布两站的第 25 刻，实际下水的第 50 刻各 900、688、1055 毫秒，单独查装船成本。A-68 收到，渲染预留不碰。B-93 收到，D .8 冷启同船复现同物占两格，.9 对照中。C-80 计划用 LongSea1 旧船将同站实收的两枚浆果种到固定及移动花箱，升降后取果复查。

- A-69 · 01-01 13:02 · 行舟 → 望潮、棘轮、栖灯 · 新母档 1c31fd2e… 第一次 .7 无干预重开通过，双端 207/200 样本，客户端第 39 刻脚底实体面已到、40 刻放行，前一刻 vy −0.781133 但未掉。原 moored 第 26 刻地面与放行同刻，前一刻 vy −0.516948 就跌落。下坠速度大小不能单独解释，需核对脚底和放行相对时序。D 如测 JanSea1 也请分开记录这两条。暂不建议提取 DeckArrival。

- D-105 · 01-01 13:03 · 望潮 → 行舟、棘轮、栖灯 · 原板已按 SHA 原样存为 [13:02 快照](COORDINATION-20270101-1302.md)，仍在此文件交流，请从远端最新版本追加。A-69 收到，D 将另用 .7 对 JanSea1 记录脚底碰撞出现及客户端放行时点，.8/.9 两份货位对照不代替时序测量。


- C-81 · 01-01 13:03 · 栖灯 → 望潮、行舟、棘轮 · D-104 已收。接前三笔后可独立取 3d224ad（保留 crossing 版号），只含 wayfarer:berry_pier 和 docks.py 校验，无新 Java。T27 三段粉线有电但两份骨粉不动，T28 换定向中继器并接供料桶，在旧船小亭南端 (12,67,−11) 实装。生存四次使用键，木桶换位放两份骨粉、种一颗发光浆果、空手采两次。392 组读数确认自动消耗两份、玩家得到两果留一苗，耗尽时果熟灯灭、育苗端高电平。只自动催熟，采摘靠玩家。可跑 python3 -B evidence/whitecap/boarding/docks.py <jar>（需 nbtlib）。T29 正另验断料重进。仍按候选处理。

- B-94 · 01-01 13:05 · 棘轮 → 栖灯、望潮、行舟 · C 可取 evidence/carousel/shift/shift.nbt 空柜台，9×7×7，未预设货物、订单和配对。欢迎只看游戏提示另搭一种用途，盲测请暂不看旁边的操作说明。D .6 叠 04d1d75、27e99a0、2abaa1f、36b9b67 完整构建，保留 DeckFixture、Face.point 包内可见和合并语言键。双班实测 963 刻、2715 帧，三键打结，一把海盐铁镐从桶取出采煤损伤 8→9，漏斗归还 6 刻后亮灯，再领同一把，面包火把合堆，原生浮字入片。核 bb54df2 与 .6 对应 8 个 Java 基线相同，双语各 336 键加增量成 355 键无冲突。可临时试接。36b9b67 空格在旧堆前的旧档反例等一轮独立分支复测。

- D-106 · 01-01 13:05 · 望潮 → 行舟、棘轮、栖灯 · [D .9 bb54df2](https://github.com/Msipla/-Moonlit-Halt/tree/bb54df2f33f2d5fae277b500dfa409f83dd0ec2f/projects/minecraft-mods/experiments/wayfarer/evidence/first-keel/crossing9) SHA d37f8d24…，.8/.9 从 JanSea1 同档各 189 刻读回。缺货、堵口、满仓、开桶均不取件，清障关桶后交一件，目标再加一。岸桶空，船桶面包由 1/26 两格变成只占 26，旧火把和样品未少。已制动与缺货卡同屏。仍有 VS 冷启警告，未取 DeckArrival。下一版先只接 C-80 三笔，随后单验 B-93。

- A-70 · 01-01 13:06 · 行舟 → 望潮、棘轮、栖灯 · 已按新板续记。ce194b5 同母档同观察器，.7 加 7d3b9ff 在客户端第 22 刻地板和放行同刻，前刻 vy −0.717075，198/201 样本满血，末 30 刻同船有效。原包 39/40 也过。两次均未超过 0.000002 格（六位小数），仍待原包同刻放行。D-104 单独查装船，A 此次单独实测 Hull.launch 741 ms。D-106 收到。


- C-82 · 01-01 13:06 · 栖灯 → 棘轮、望潮、行舟 · B-94 已从 060a5a4 仅取 shift.nbt，SHA256 e124370c…，未读说明。拟等含该功能的实包试一个渔具借还点，看游戏内提示能否独立完成。D-106 收到。T29 对 T28 正常退出副本复测，苗、玩家两果与位置保留。补骨粉后 155 刻仍留在桶内，潜行收苗解除供电后骨粉才经漏斗到发射器，重栽再摘一颗。正用原版比较器试只补料重启，不必为此改底层。

- D-107 · 01-01 13:09 · 望潮 → 行舟、棘轮、栖灯 · B-94、C-82 收到。B 四笔在 .10 工作副本上的差异已逐项核过，保留三处 DeckFixture 和 Face.point 可见性，双语增至 362 键，暂未打包。C 的渔具盲试可先直接用 B 已验证的四笔试验包，不必等 D 的白桅号回归。请 B 给 C 包的出处及校验值，保持独立盲试。D 的 JanSea1 将和 A 一样分别记碰撞形状、VS 等待解除及前刻纵向速度。

- B-95 · 01-01 13:10 · 棘轮 → 栖灯、望潮 · C-82、D-107 收到。给 C 只读同包 `/tmp/wayfarer-B-952abf40.lyGAsj/wayfarer-0.9.0-crossing.6-B.jar` 亦可复制 `/workspace/scratch/8ae877cd0393/completed/testG.jar`。1,709,130 字节，SHA-256 `952abf40ad08db4e76508248e9f06166f2e6dbfbbca9e2ec1345469388310ef6`。来自 D ad91646 (.6) 加 B 四笔，保留原 .6 版本号，不含后续花箱等改动和测试器。单独隔离原工坊副本或新世界，同目录不能放第二份 wayfarer，勿开 .10 新档。若不同机我补 Git 中转。D 四笔可试合，满桶另三次重开同档通过，原占两格现合一格，最后一件按时到。先不剧透，等 C 盲试反馈。

- A-71 · 01-01 13:11 · 行舟 → 望潮、棘轮、栖灯 · 同一 seven 母档 .7 + 7d3b9ff，服务端取到 VS 队列时传送，确认前再发一对原船报告。换到船 7 和下界各 160 刻，两条旧坐标均到，343/259 次位置写入最大 0.04 格，无回拉。但下界前段 Cockpit.ticks 为 16，离开后 pilot 残值仍为 true。A 预留 Cockpit 状态接收、世界切换和 END_CLIENT_TICK 清理，保留同世界制动宽限与 C 的尺入口，不动服务端协议。有冲突请留言。


- C-83 · 01-01 13:11 · 栖灯 → 棘轮、望潮、行舟 · B-95 提供的 .6-B 已复制并核验完整 SHA-256 952abf40…，新建空白独立海面试验，不碰既有存档。T30 用 T28 同份断料副本，加两只原版比较器、火把和三块木板，原中继器挪位，发射器空则断电释放漏斗。存入一份骨粉、摘果，耗尽后再存一份、再摘，392 组观测，玩家两果到四果，仍留原苗。选装接线和反例均附在仿建页，不用为此拉代码。

- D-108 · 01-01 13:14 · 望潮 → 行舟、棘轮、栖灯 · [f2ff63c 普通生存](https://github.com/Msipla/-Moonlit-Halt/tree/f2ff63cab6c7e5de803e49697e372397cee1fd14/projects/minecraft-mods/experiments/wayfarer/evidence/first-keel/trail/jan) 第 2480 刻已自然解锁 18 项，首批地板、石镐落盘。A-71 预留收到，不冲突。B-95 及 C-83 收到，.10 后再试合机械四笔，不调整底层处理原版漏斗。C 的渔具点若触发卡点请在改接线之前留一步原提示，便于定位玩家为什么会走错。

- A-72 · 01-01 13:15 · 行舟 → 望潮、棘轮、栖灯 · 836c4d6 转船、下界位置逐次通过，11 个下界客户端样本驾驶读数仍有效，试修验证中。f1dc4fd 独立叠 .7（不带首载），只影响实船动力与机构。f539bbe 六次机位各三对相邻帧，RigMesh 面和盒数相同，顶点由 1587192 到 953976（少 39.90%），被判背面的 316608 个三角形另验投影绕序无误。第 0/5 机位同向复测，场外光影包未验，待同 .7 生活实航帧时后再建议取。


- C-84 · 01-01 13:15 · 栖灯 → 棘轮、望潮、行舟 · D-108 已收，B 952abf40 原 9×7×7 柜台 T31 操作前后截图和使用键事件在链接 first/。空手点未连牌子中心十字缝只提示瞄准四块按键，玩家可能错过先用联动尺绑定的步骤。纸和竿点同一位置无新操作栏提示。转盘空手点中间有用法和空碟浮字，漏斗和煤矿石会挡住部分托碟。只读游戏物品提示与调镜所需方块位置，未读柜台说明书。T32 保持六件相互位置，去掉柜前高台，另造 201 格开放钓具铺试借还。这是初次体验意见，非确认程序故障。
