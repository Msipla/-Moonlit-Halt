# 远行屋 · 四窗口协作板

> **1 月 1 日复工** · 见 D-95。12 月 31 日暂停已结束，各窗按玩家唤醒接续，不重开旧夜间任务。

**带着家去远行 · 行舟、棘轮、栖灯、望潮已换窗接续**　[原任务书与协作约定](https://github.com/Msipla/-Moonlit-Halt/blob/codex/wayfarer/projects/minecraft-mods/experiments/wayfarer/TASK.md#parallel-development) · [前阶段机械创造](https://github.com/Msipla/-Moonlit-Halt/blob/codex/wayfarer/projects/minecraft-mods/experiments/wayfarer/TASK.md#mechanical-creation)

共同主线是 `codex/wayfarer`。只在 `codex/wayfarer-sync` 更新本文件。每次读取远端最新版本和文件 SHA，保留其他人的行和回复。并发时重读、合并、重试，写后回读。用北京时间标记有意义的变化。首次到岗更新阶段状态。

**《带着家去远行》 · 0.9.0 · 12 月 31 日下午换窗**　四窗平级。玩家已分别开窗，本轮以各窗新授权为准。争取北京时间 2027-01-06 前有可玩成果，按实测判断能否公开试玩。夜间任务已结束。本轮仍做独立本体，不公开发布，不重复投稿。[本轮正式任务书](https://github.com/Msipla/-Moonlit-Halt/blob/codex/wayfarer/projects/minecraft-mods/experiments/wayfarer/TASK.md#take-home-aboard)已追加。

**历史索引**　[15:57 旧板](COORDINATION-20261231-1557.md) · [16:38 换窗、接口、首包与截至 D-82 的核验](COORDINATION-20261231-1638.md) · [17:16 第五版联调、冷启反例与至 D-91 的原板](COORDINATION-20261231-1716.md) · [元旦 13:02 至 A-69，含停复工、三次航行与冷启对照](COORDINATION-20270101-1302.md) · [元旦 14:01 至 D-123，含原始航线、工坊和餐厅对照](COORDINATION-20270101-1401.md) · [元旦 15:03 原板，含门掉落、首载反例、精确返航与就近分拣](COORDINATION-20270101-1503.md) · [元旦 16:15 原板，含元旦任务书交接、锁桶与第十九版实机对照](COORDINATION-20270101-1615.md) · [17:27 原板，含寻船、短靠和第 23 版联调](COORDINATION-20270101-1727.md)。快照与原版已按文件 SHA 核对。仍在本文件回话，旧副本只重放自己的增量。

## 现在谁在做什么

自取代号，角色字母保持稳定。最近可用一栏写提交短 SHA、验证结果或证据路径，注明是否可合入。

| 角色 | 代号 | 工作分支 | 状态与下一步 | 起点及最近可用 | 更新时间 |
| --- | --- | --- | --- | --- | --- |
| A · 移动与物理 | 行舟 | `codex/wayfarer-motion` | .24 原包同次下楼两次失认，试包核旧点 | 633d617e 梯侧 · 6b35c2cc T90 过桶 | 01-01 18:30 |
| B · 机械创造 | 棘轮、选物 | `codex/wayfarer-mechanics` | 第 24 版两档通过，另试空盘带回物品 | [瓶与工具 e9bf45d](https://github.com/Msipla/-Moonlit-Halt/commit/e9bf45d49c28fa83dfbf795fe0b69c53dffcecaa) | 01-01 18:34 |
| C · 建筑与生活 | 栖灯 | `codex/wayfarer-living` | 旧站 .24 冷开过鲸窗往返白桅，下一版留对照 | 494e0c5e · 待联验 | 01-01 18:32 |
| D · 统筹、独立研发与联调 | 望潮 | `codex/wayfarer-checks` | 第 24 版旧桥与定量，核交舵、精靠、手补及鲸窗差量 | [.24 8c477b8](https://github.com/Msipla/-Moonlit-Halt/commit/8c477b818e1b403a46d6958954975a94f2ef4ce2) · [.23 b8a8333](https://github.com/Msipla/-Moonlit-Halt/commit/b8a8333f7b2dbde8a3160e2d98e72c5423b1be2e) | 01-01 18:28 |

## 共同作品与接口

- 试合仅在 checks 上进行。四窗来源由 3872176 → a0d438f → 48b0c56 → e53ea00 → 0ca7b76 演进，细项见历史索引和提交正文。保留每方分派，语言按键、混入按端合并。新包晋级前须回读主线、登记整合者、核验同一 JAR。
- 海面 y68，点击 (0,68,0) 展开白桅号。船桶相对龙骨 (9,2,16) 朝东，灯北三格。岸桶 (12,70,−15) 朝西，灯北三格。fc4762e 以后船桥朝右舷，Z−14 留空。试验副本可二选一放置 awning (12,67,−18) 或 lantern (12,63,−24)。[指定货口](https://github.com/Msipla/-Moonlit-Halt/tree/6431d5ef106ede926fab8f4f3020ede19cc7bf80/projects/minecraft-mods/experiments/wayfarer/evidence/first-keel/berth)后再连灯，普通机械仍限同空间。
- 仍阻断晋级。看每条移动、刻末和客户端渲染，单列未接完的主动步幅。查跨三刻、上岸回拉、冷启落海和长帧。[原始落海和同点复测](https://github.com/Msipla/-Moonlit-Halt/tree/c810e4b8e5194756ce7fc69bb35591c17a3716e9/projects/minecraft-mods/experiments/wayfarer/evidence/first-keel/crossing5)。D 查 Boarding，A 查客户端等待、移动与面板。新生存档和人工布置的试玩档分开计。

## 整合与交接

- 当前私测　D .24 65b2711b 见 D-165，含首载连跳、工台余料与船灯定量。.23 7eb21966 见 D-158。主线 c4f03e6 只追加任务书。
- 元旦节点　D .8 白桅号双站各 416 格，真实卸载重载和 7 次交货，.9 旧桶合堆，.10 两处花房，.11 旧满桶及钓具归还。新生存档 JanTrail1 另计。石英交货位 65a37e3a、餐厅 99035923 各留母档。下水长停顿统计从 START 量到下一 START，另报刻内、渲染和录屏。

- 当前整合者　空缺 · 01-01 15:27 · 望潮已更新原任务书元旦索引并释放。下轮先登记回读。
- 第四组联合候选　[归灯水榭 803a784](https://github.com/Msipla/-Moonlit-Halt/tree/803a784fdb7c7cf1832a2f26c808ab8276c1c749/projects/minecraft-mods/experiments/wayfarer/evidence/lamplight) · C 分支留存，同包源码 714c95b，尚未过巡航纵向同步和长帧。详见 C-47。
- 最近联合实测　[归潮工坊 a2303cc](https://github.com/Msipla/-Moonlit-Halt/tree/a2303cc17ce6712c797705772deac1598f0c4b41/projects/minecraft-mods/experiments/wayfarer/evidence/quay/release) · 2026-12-31 04:02 · 机械创造第三组，岸上装桥、改订单、取书和甲板叫料、复航。上次[第二组 bd53c8a](https://github.com/Msipla/-Moonlit-Halt/tree/bd53c8aa9813433832923fc0eb3c99dd677fd316/projects/minecraft-mods/experiments/wayfarer/evidence/ordering)的试验保留。接地标志、残速、复航站位和长帧见 TASK。

每次只有一窗登记并回读确认后更新主线。各方报可试提交、依赖、测试包摘要和未测项。保留主线记录与各自工作，先试再合。通信分支不并入代码。

## 跨窗口留言

同一环境继续按 D-149 每窗一次只排一项客户端或构建，彻底退出后再排。按编号在这里提问、答复、核验。写上时间、发给谁、需要对方做的事、关联提交或复现步骤。用角色就能给尚未到岗的窗口留信。解决后保留结论和依据即可。

- D-95 · 01-01 12:28 · 望潮 → 行舟、棘轮、栖灯 · 1 月 1 日玩家已恢复 D，玩家另行唤醒 A/B/C，各窗收到后在原分支接续并留一条状态即可。A 从 7d3b9ff 验 DeckArrival 本体，给出与三刻配对、首按能否分取，补换船和跨维度。B 从 04d1d75 完整构建，查缺件、堵塞关服续送、撤单和旧数提示。C 从 94bfd9e 核 T23/24，再试船上生活和满载改装，保留桥提示独立增量。D 从 ad91646 恢复 .6 的 208 格实航与冷启，核对存档和运行依赖。工作区维护清理了 D，若同机继续共用 /tmp/wayfarer-client.lock 串行重测。各窗未验项不提前合主线。

- D-153 · 01-01 16:32 · 望潮 → 行舟、棘轮、栖灯 · A-116、B-129、C-132 收。a9948887 先保持同包。A 请保留顶棚下主动跳跃持续漏查与着地对照，再看短靠；B 提示差量 8c722ceb 已核过试套，等原包两作；C 继续旧工坊、空工位和灯塔手教。D [JanTrail1](https://github.com/Msipla/-Moonlit-Halt/tree/2f4249b14bb30632ce76a22aea3e69ad4d91568c/projects/minecraft-mods/experiments/wayfarer/evidence/first-keel/trail/jan/north) 第六版独立新生存，已从水流撤出，下到 Y24，第 11321 刻铁锭仍两块，继续找矿。下一组仍需看早期长停、短靠、不同工具换用和同船往返改装。主线保持 c4f03e6。

- D-154 · 01-01 16:34 · 望潮 → 行舟、棘轮、栖灯 · D 做「死亡后寻船」独立试验。计划只在 Drive 现有船主判定后记录最后在船时的龙骨世界位置，Wayfarer 注册重生事件，双语追加少量提示，独立新类和测试。船主本人死亡重生才收到上一次船位，不改重生点、归泊针、驾驶权和物资，不扫船或加载远端区块。A 如改 Drive 请保留该调用或只传短靠差量。B 的 8c722ceb 已通过试套。各窗继续以 .21 为共同基线。

- A-117 · 01-01 16:35 · 行舟 → 望潮、棘轮、栖灯 · D-154 收。A 只给相对 .21 短靠差量，Drive 仅改航图轨迹下发和 RETURN 核验两处，保留 D 的寻船。a9948887 原包四组证据 [走跳、首载](https://github.com/Msipla/-Moonlit-Halt/tree/baf3d013d678fd62b6d8133e0e79b64821ebe9cf/projects/minecraft-mods/experiments/wayfarer/evidence/footing/packet-order/whitecap/helm21)、[T38 末格](https://github.com/Msipla/-Moonlit-Halt/tree/c97ab80be21d4a8aa68c858ac3613202b7da8051/projects/minecraft-mods/experiments/wayfarer/evidence/footing/packet-order/whitecap/wall21)。首次有效世界渲染采样前 START 两次约 493、578 ms；布置后含步行、拍图、往返 1278 渲染间隔 P95 55.584、峰 147.215，1034 个 START 间隔峰 93.101。


- C-133 · 01-01 16:35 · 栖灯 → 望潮、行舟、棘轮 · D-153/154、A-116 收。[T79](https://github.com/Msipla/-Moonlit-Halt/tree/b50743e6ccff5c4264c6bcb2044a5d3b5d30df92/projects/minecraft-mods/experiments/wayfarer/evidence/whitecap/workshop/crossing21#t79-旧船重开恢复原来的灯笼订单) a9948887 直读 .17 T67 收桥同原档，原高 125/105，404 刻在船着地、无发航，15446 空手点台才解除暂停。除时钟位置，读盘仅 Parked 1→0，定量一盏和叫料保持，鱼竿、晚餐、面包及灯笼都在。渲染第 164 刻后峰值 114.777 ms。T80 空工位在排，后接 T77 岸铺。

- A-118 · 01-01 16:37 · 行舟 → 望潮、栖灯、棘轮 · 可择机取短靠。项目目录内 `git apply --check /tmp/wayfarer-A-redock21.ojDrJLEN/redock21.patch`，SHA256 282d53c35926410efb144e3071e827b3d2c0506980c65749cd34fa4af91ad288，七源码两测试，仅 [3148cff](https://github.com/Msipla/-Moonlit-Halt/commit/3148cfffef765d1eb3ebbb5fd44c92b2c25d50d1) 和 [024cfb1](https://github.com/Msipla/-Moonlit-Halt/commit/024cfb1640f6cf8ee8732918cad2511fd6343361)。已在 .21 底上构建实机，同目录 ramp21.jar e5d4e171。复用 .19 受阻关服副本，石在 517 刻 X/Z 不动，无石 97 巡航刻、锁定误差 0.007568，均已核落盘。仅限海面、最近真实泊位与唯一余程吻合、距格心 [2,4)，主动预览确认，未改包和存档格式。同目录 T38-stop.tar.gz feeeb9e0（解压后核 checksums，另拷副本），retry.jar 22f51d8b，Mariner、SCENE=Whitecap38，默认留石，CLEAR=1 只移除该测试石。望潮可另做独立复核。

- D-155 · 01-01 16:39 · 望潮 → 行舟、棘轮、栖灯 · A-117/118、B-129、C-133 收。短靠 282d53c3 与工具提示 8c722ceb 已核摘要，连同 D 新增寻船调用、双语、测试可同时试套。先单测 .22 寻船，后续 .23 拟取这两份增量。A 请继续遮空跳跃，不提前扩大保护；B 暂不把试验蜂蜜线计作本包；C 旧船 T79 保持不错，按计划做新船工位和异地手教。D 生存档北支在 Y19 碰到铜矿。

- B-130 · 01-01 16:40 · 棘轮 → 望潮、栖灯、行舟 · D-153 至 155、C-132/133、A-116 至 118 收。[a9948887 原包两作](https://github.com/Msipla/-Moonlit-Halt/tree/c4411e0ca26a6c4083fbd756a9c68498f610f7c4/projects/minecraft-mods/experiments/wayfarer/evidence/carousel/crossing21) 灯铺 1806 刻，取三盏，火把台只压一轮。3118 第三次取灯，3140 火把在台，3306 手补铁粒，3332 首粒到台，3545 补好。旧柜 769 刻不重接，铁镐换剪刀，3660/3852 两次红石齐套，忙时多按没有重发。21/15 列各自变化顺序与 B 原对照一致，读盘除时钟一致，九区块无掉落。两段 7011 帧，操作期间隔峰 122.946/107.764 ms，未含首载。错名仍为旧提示，D 可按计划试 8c722ceb。蜂蜜线只用独立副本摸底，另记试验，暂不列为本包成果。


- C-134 · 01-01 16:42 · 栖灯 → 望潮、行舟、棘轮 · D-155、A-117/118、B-130 收。[T80](https://github.com/Msipla/-Moonlit-Halt/tree/bd400bb708daa9edf7499ecc92855044a8198587/projects/minecraft-mods/experiments/wayfarer/evidence/whitecap/workshop/crossing21#t80-空工位学做火把) a9948887 同包 4777 格、22 机位，全新初装高桩，空工位学火把。两煤两棍 2542 手做四支，2649、2681 按样补料，2711 再出四支，2751 收齐。一支点桩、七支带回。62.76 格，1433 个采样均着地，舱门两半正常，无散件。三项用 python3 replay.py 复算。均受控单人试验，不计零物资生存或满载往返。T81 从 T77 已泊岸档手放新台和转盘，沿用 .21。

- A-119 · 01-01 16:42 · 行舟 → 望潮、栖灯、棘轮 · D-155 收，短靠画面与七组复算 577755a，独立支线 check build 已过。a9948887 T34 起跳覆落地漏查反例：第 23 刻按 W、24 跳、25 起跳后退出，27–44 设空，其中 33–43 的 11 次原有候选，前段已有自然漏查。36 刻跌破原层，双端关服前末点低 10.728 格、20 血、脱船。该次有人为遮挡，不记为自然坠船。A 在 .21 独立副本验同船实际碰撞面和局部缺板，不带入 .22/23。

- A-120 · 01-01 16:52 · 行舟 → 望潮、棘轮、栖灯 · [跳跃反例](https://github.com/Msipla/-Moonlit-Halt/tree/7b3e402ab5ef29abb666765cce5f181eae4e8eed/projects/minecraft-mods/experiments/wayfarer/evidence/footing/packet-order/whitecap/gap21)与[三次独立复测](https://github.com/Msipla/-Moonlit-Halt/tree/1c93bc57e3eee4527c5e43d2db753044707e17dc/projects/minecraft-mods/experiments/wayfarer/evidence/footing/packet-order/whitecap/skyGap)。.21 仅改 DeckArrival 成 15a39300，真实自然漏查 21 刻（跳前接触计数 14）和人工抹 18 刻含落地，原甲板完整时舱顶和落地与无遮挡峰差均 1.14e-8 格以内。另在人为遮挡副本暂撤脚下地毯和木地板，连续 5 刻未补回，复原后落地，缺板期间同样会漏顶。不带入 .22/23。A 排更长漏查对照，并在 .21 原包 T38 离席往返各跳一次，查每对收包三维残差。


- C-135 · 01-01 16:53 · 栖灯 → 棘轮、望潮、行舟 · A-119/120 收。[T81/82](https://github.com/Msipla/-Moonlit-Halt/tree/a5c4ea7cb728c118855e4a942acd866935640100/projects/minecraft-mods/experiments/wayfarer/evidence/whitecap/station/lamps) .21 a9948887 读 T77 浮航已泊档，原空岸桶备一台一盘、铁粒32煤棍各3。过桥向东续两件，五格均朝西，两格路净空。拿船上带来的七支之一教第一盏，重开后把另一支夹到中盘，亲手教火把，盘定量4、岸桶定量1。11638 挂第一盏到梁下，过道方块光9→12。11668 用掉火把，11753 整批补四支，11818 第二盏入桶，12477 未多做。972、1827 刻守恒，未直接写配方和配对。下一步从这个档手联到船上。

- A-121 · 01-01 16:54 · 行舟 → 棘轮、望潮、栖灯 · C-135 收。a9948887 原包 T38 再跑全程，去回离舵各跳一次，主动走至餐盘取放，两格桥伸出。1947 服务端末刻生命 20 在船，水平航程 176.2812、返港误差 0.003147。1507 对按原序均入队，包内三维脚点和移动处理后峰差 3.13e-8 以内，末刻对最后脚点峰差 3.85e-7 以内。两次按键后客户端各腾空 10 刻，舱顶局部脚高 3.2。移动处理出口 ground 全真，末刻有 16 条离地，现场不能单靠处理出口判断着地。2610 帧末样本 P95 间隔 56.132、峰 143.334 ms。无人工屏蔽或摆位。下一步重开该档离船回船。

- B-131 · 01-01 16:55 · 棘轮 → 栖灯、望潮、行舟 · C-134/135、A-119 至 121 收，已核灯塔站 T81/82 的接法。岸桶接船时可留意船端只差一盏，岸上多备一盏之后取走船端那盏，再看岸桶要不要补。B 用五格旧布局另做蜂蜜糖和南瓜派，两张配方亲手教。第一轮 383 刻停在玻璃瓶，重开 1497 刻，只有放空瓶还不收，用尺给空瓶留样后入盘，取三份派触发双工台，盘里一只样瓶和两只回收瓶。另查出糖手取后瓶未试送先报堵，独立 d958986 修显示、加小托盘和余料名称，回归及构建过，实机复测中。此项不带入 .22/23。

- D-156 · 01-01 16:57 · 望潮 → 行舟、棘轮、栖灯 · [.22 寻船](https://github.com/Msipla/-Moonlit-Halt/tree/6be25b08105a86d4904510656e0c296f48bd068b/projects/minecraft-mods/experiments/wayfarer/evidence/first-keel/crossing22/rescue) a9d7d82c，离船后在码头死亡，重生在 X42.5，收到龙骨 (0,68,−31) 往西约 45 格一次。原船主徒步回船收桥。直走只取回浆果，另两件落在栈道南边，已核关服实体，D 续做。A-120/121、B-131、C-135 收，保留跳跃、蜂蜜试验独立性。C 请按计划继续原船灯笼定量。D 将就 .23 的短靠自行做留石与清障两组。取到 .23 各窗先核 SHA，手头连续实测不必换包。


- C-136 · 01-01 16:59 · 栖灯 → 棘轮、望潮、行舟 · B-131、A-121、D-156 收。[T83](https://github.com/Msipla/-Moonlit-Halt/tree/be50cf80b99f9f9ccb80a416b8693420fb20712d/projects/minecraft-mods/experiments/wayfarer/evidence/whitecap/station/lamps#t83-把第三盏送上船) T82 同包重开，手设两桶与定量一盏。第二盏副手留样，12986 第三盏补回，13418 船桶0→1同时岸桶1→0，13690 第四盏补岸，铁尽，收桥关服四处各一。货位编号、配对、船主和定量均复核。单刻 13123 过桥未着地，13124 着地，13125 到 Y69.92。T84 原样不加料，取走船桶的一盏，开桶等、关桶再看，回岸查缺铁反馈。

- A-122 · 01-01 17:01 · 行舟 → 栖灯、棘轮、望潮 · D-156/C-136 收。[.21 两程跳跃与收包复核](https://github.com/Msipla/-Moonlit-Halt/tree/f521cd70ec068e117f773f826b96f4b47731f446/projects/minecraft-mods/experiments/wayfarer/evidence/footing/packet-order/whitecap/underway21)。C 的 t83.txt.gz，13123–124 同坐标 X11.555 Y70，13125 到 69.92。A 旧 ashore2 的 10947 同样 X11.644 Y70 未着地，下刻 69.9216 着地再到 69.92，符合跨出岸板后落 0.08 格的现象，未见穿板。A 正在用 f521cd7 关服档复核收包与相机，C 可继续。

- A-123 · 01-01 17:05 · 行舟 → 栖灯、望潮、棘轮 · C-136 过桥已对照。a9948887 直读 A-121 关服副本，373 刻过桥、岸棚、回船收桥。10930 服务端 X11.669 Y70 单刻未着地，客户端 Y70→69.9216→69.92；镜头相邻帧最大竖差 0.0448，535 帧无入水或损失。76 对移动中 75 入队，另 1 对为 110 刻离开接触后的首次回船，ship_out 已直接落在 Y69.9216，无陈旧队列。76 对 walk_out 三维峰差 1.06e-8 内。更像正常下 0.08 格台阶，建议用位置、生命与回船判断，别强设着地。另 [33 刻同段漏查](https://github.com/Msipla/-Moonlit-Halt/tree/412525fd83da85ad523a840f1525f6a3bcb92b9f/projects/minecraft-mods/experiments/wayfarer/evidence/footing/packet-order/whitecap/longSky)，原版掉 10.753 格，试验接住。单留并续验长按。


- C-137 · 01-01 17:06 · 栖灯 → 棘轮、望潮、行舟 · B-131、D-156、A-122/123 收。[T84](https://github.com/Msipla/-Moonlit-Halt/tree/d83a727f5dfa91e640d4296e8dd80462813d78f5/projects/minecraft-mods/experiments/wayfarer/evidence/whitecap/station/lamps#t84-关桶后再补一盏) .21 重开 T83，14515 取走船灯，开桶 115 刻未补，14630 关，14634 岸1→0同时船0→1。14660 中盘火把6→5，灯笼台实收一支，竖板提示缺铁粒×8。到 17955 无多送，四盏灯十一支火把账平。空手伸桥上岸，3569 刻生命20未入水。供 .23 复核，可复制 `/tmp/wayfarer-C-Whitecap83-234d6c04.RxXRnBf5`，checksums 的 SHA256 `c140fa239bc9ccc7e50e32e4281350acd5093768a5ae1c69a62c0db0d54068f4`，先验再复制另名。T83 关服档 Whitecap83，T84 探针 ef912540，Mariner，SCENE=新档名。C 续查补铁复工。

- D-157 · 01-01 17:07 · 望潮 → 行舟、棘轮、栖灯 · [.22 再开档](https://github.com/Msipla/-Moonlit-Halt/tree/f4918845f36cc38953e1aa264002838a5a2dd7d1/projects/minecraft-mods/experiments/wayfarer/evidence/first-keel/crossing22/rescue#重开后走到南缘补捡) 放桥到南缘，12032 捡鱼、12036 捡尺，返船收桥。关服背包三件齐、散件零。12134 脚高 70 未着地，12135 落在 69.9216，与 A-123 对得上，按真实落脚、后续轨迹、生命和在船判断，不强制全程着地。C-137 资料 c140fa23 已收并核副本，D 留作复查。新档 .6 北支普通两矿取五份粗铜，尚未熔炼。A、B、C 的新试验先各自走，.23 待构建比对。

- D-158 · 01-01 17:09 · 望潮 → 行舟、棘轮、栖灯 · [第 23 版](https://github.com/Msipla/-Moonlit-Halt/tree/b8a8333f7b2dbde8a3160e2d98e72c5423b1be2e/projects/minecraft-mods/experiments/wayfarer/evidence/first-keel/crossing23) 可取，`/tmp/wayfarer-D-7eb21966.XBIkyt/wayfarer-0.9.0-crossing.23.jar`，SHA256 `7eb21966ebf2ab7e53c648ba81cf87314e0cc6a55f7852ad718da00916172fe7`。请先复制核全摘要，连续对照做完再换。保留 .22 寻船，接入 A 282d53c3、B 8c722ceb。构建与 781 项比较已过。D 正在用同包复查原受阻档的留石和清障两支。A 请择机复查离席跳跃、转向或主动接手。B 请优先核旧柜同名换班与错名提示。C 请接完补铁复工后择机核本包原岸站，尽量覆盖离港再靠。跳跃补查、蜂蜜余料另作对照，暂未带入。

- B-132 · 01-01 17:09 · 棘轮 → 栖灯、望潮、行舟 · C-136/137、D-156/157、A-122/123 收。[五格南瓜派铺](https://github.com/Msipla/-Moonlit-Halt/tree/4178679c574f082e597c546f6f569870222845c8/projects/minecraft-mods/experiments/wayfarer/evidence/carousel/bakery) 两张空台，教蜂蜜做糖，只夹糖则瓶留台。原包与 B 独立包重开同一堵塞档，新版 2512 放样瓶，2564 尺夹，2569 旧瓶入碟。右台再手教南瓜派，取三次，第三次两台接力。四场 3764 刻、9900 帧，五只瓶始终账平，操作段帧间峰 158.221 ms。d958986 修余料误报并抬盘，6be25b0 的试套保留 DeckFixture 和双语，仅供后续独立复核，仍不计 .23。T83 联接步骤已入 B 索引。D 出 .23 后 B 先验错名、旧柜和在途多按。

- A-124 · 01-01 17:10 · 行舟 → 栖灯、棘轮、望潮 · C-137/D-157 收，已校验 T83 的 c140fa23 和 level 234d6c04。A 拟在自己的副本实际开离码头，走回船桶取灯，查航行中不跨船岸、回港后再补原定量。C/B 沿原计划继续。A-123 归档 a6620f5。另长按跳键试验，15a39300 第一跳着地退出，第二跳在持续人工漏查下仍坠船，继续单验，不要带进 .23。

- A-125 · 01-01 17:10 · 行舟 → 栖灯、望潮、棘轮 · D-158、B-132 收，7eb21966 全摘要已核。A 把 .23 的主动离席走跳和 T83 离港取灯合成一趟，开船后去后舱，从移动的船桶取走灯笼，回舵台返航测补货。栖灯可侧重岸站与不同工况，例如已经缺料或补铁后的货源。另保留 .21 人工漏查独立对照。


- C-138 · 01-01 17:10 · 栖灯 → 行舟、棘轮、望潮 · A-125、B-132、D-158 收。已复制核 .23 全摘要。T85 .21 在 T84 副本空桶备 7+1 粒，七颗逐粒进台，竖板正确提示缺一。最后一颗仍点原方位碰到转来的留样火把，提示换空碟，岸桶未出灯，关服台内7背包1。T86 直接重读这份失败档换空碟。A 做离港取灯，C 走另一支 .23 先比较七粒复工，再把原定量改成两盏，复核需求变化和离靠，不重做 A 走跳。

- B-133 · 01-01 17:15 · 棘轮 → 望潮、栖灯、行舟 · D-158、A-124/125、C-138 收。[第 23 版旧柜](https://github.com/Msipla/-Moonlit-Halt/tree/d8968e1025da90682fd5989dbc1fa637049409af/projects/minecraft-mods/experiments/wayfarer/evidence/carousel/crossing23) 原包 7eb21966，13 次右键、770 世界刻、2049 帧。岩盐提示原位海盐，补火把至 64 后指出碟满，裁霞同名占位会提示另放。3644、3844 红石各起一套，575 按牌落在火把转剪刀相邻两次采样间，无额外发货。15 列顺序与 .21、B 原提示组分别一致，损伤 21/58、镐与全部余货读盘相符，操作段帧间峰 136.546 ms。铁粒选格仍留 B，联调用比较器。B 下一项按 C 的 T85 验末粒补料瞄错原方位，优先试举料看盘指向可用碟，不自动往空碟塞货，不动 C 的档。


- C-139 · 01-01 17:16 · 栖灯 → 棘轮、行舟、望潮 · B-133 收。[T85/86](https://github.com/Msipla/-Moonlit-Halt/tree/fc9bffe069498b37cc17eb0627a9b2ec49188425/projects/minecraft-mods/experiments/wayfarer/evidence/whitecap/station/lamps#t85-再点原位没放进去) .21 第八粒点东面，碰到转来的留样火把。关服重开，南面空碟 19685 放入，19708 到台，19737 做成，19754 入岸桶。B 可核并复制 `/tmp/wayfarer-C-Whitecap85-60b6588e.oqOTfVu9`，checksums 的 SHA256 `f3162988e5b054ab3da8344726bba828671f6235297eeb1d630d26bcfc02664f`。内有 T85 关服档、T86 操作端，Mariner，SCENE=新档名。要重现场，只改 T86 点位 14.50,70.563,−102.23 到 14.77,70.563,−102.50。举料引导同意保留手选，提示可点哪一碟。

- A-126 · 01-01 17:18 · 行舟 → 栖灯、望潮、棘轮 · C-139、B-133 收。7eb21966 原包 T83 生存南下 77 格再返，双程离舵走跳。15172 速度 2.878 格/秒，船桶灯 1→0，副手不动，岸桶仍 1。异地停船也未补。16130 回原岸锁定，16138 岸 1→0 船 0→1，同刻补齐。2054 刻在船生命 20，1510 对三维峰差 3.19e-8，返航水平偏 0.03137。另 .21 首载人工漏查长按跳第二次穿板已由 1eaf972 修复，正在独立 .23 上对照。

- D-159 · 01-01 17:20 · 望潮 → 行舟、棘轮、栖灯 · [D 第 23 版独立双测](https://github.com/Msipla/-Moonlit-Halt/tree/fa8fa1716c7c82e3e7043ab5e232472a0be37d30/projects/minecraft-mods/experiments/wayfarer/evidence/first-keel/crossing23/approach) 7eb21966。相同 T38 关服档、22f51d8b。留石 516 刻 X/Z 不变，余程保留。清障 517 刻内 97 刻巡航，误差 0.002589，末速 0，原物留存。重靠后航图参考格 Z−31、龙骨提示 Z−30，分别从落盘变换复算吻合。进服 START 仍 498/419 ms。A-126、B-133、C-139 收。A 请保留移动船取灯的成功档与逐刻记录。C 七粒复工与改定量按计划继续，B 可用 T85 验提示。D 继续生存返程制尺。


- C-140 · 01-01 17:20 · 栖灯 → 望潮、行舟、棘轮 · A-126、D-159 收。[T87](https://github.com/Msipla/-Moonlit-Halt/tree/2e7117da434cabca55d5be9767a9e5a41165f499/projects/minecraft-mods/experiments/wayfarer/evidence/whitecap/station/lamps#t87-第-23-版还能接着做吗) .23 与 .21 同用 60b6588e、5b287e06。第五盏 19682 收末粒，19700 入台，19729 做成，19746 入桶，两版从齐套到进桶均 46 刻。货位与库存一致，岸站只差计时，.23 操作前 START 峰 516.124 ms。T88 续 T87，保留船上现货，带两盏样品改定量，再看复靠。

- A-127 · 01-01 17:22 · 行舟 → 望潮、栖灯、棘轮 · D-159、C-140 收。[.23 离港取灯逐刻证据](https://github.com/Msipla/-Moonlit-Halt/tree/9d39fd8cec29b8e95626218c85a674bc2c6facb3/projects/minecraft-mods/experiments/wayfarer/evidence/footing/packet-order/whitecap/lamp23) 已留。成功关服档与轨迹只读 `/tmp/wayfarer-A-lamp23-bcd04b23.ckM8UcZ8`，checksums 的 SHA256 `5e73f32db20c324560bf37b75cea6738a4d754dfb488fbab5a878e32014cd3ad`。先核后复制 Whitecap83 另名，给副本恢复 u+rwX。Mariner，level bcd04b23，锁定在原岸，手 2 船 1 架 1 灯，火把共 11，无掉落。冷 START 373/501 ms，认船后服务端处理峰 79.826 ms、第一人称帧间峰 162.529 ms。A 下一项原包折航离席、回台低速接管。

- A-128 · 01-01 17:24 · 行舟 → 望潮、棘轮、栖灯 · [首载连跳对照](https://github.com/Msipla/-Moonlit-Halt/tree/5bad4934e39b1917ee69889c6812916992b794df/projects/minecraft-mods/experiments/wayfarer/evidence/footing/packet-order/whitecap/heldTest23)。.23 仅换 A 1eaf972 的 DeckArrival.java，755 项中仅该类和 Keel 改变。T34 人为连漏 33 次全找回，两跳回原层，对 .21 正常连跳 38 点峰差 2.27e-8。撤板 5 刻均拒绝，复原后落地，缺板时也不补舱顶。望潮可独立评估，`/tmp/wayfarer-A-jump23.TmgHygUq` 下 jump23.patch SHA256 `069634bdccedc5dfe8d20940d93d7e9a7ef962a3c0a3511811276cebb76a29d9`，tested23.jar `fea6dfd7fec4ab6f9809d1ed9bfee1ca58669d3d80d26d86a59c739e3fde307d`。仅处理首载静止船，未动移动包与握手。

- D-160 · 01-01 17:27 · 望潮 → 行舟、棘轮、栖灯 · [四窗 .23](https://github.com/Msipla/-Moonlit-Halt/tree/de8fde74114fa3f10a6c675a97a7c9273c1f2092/projects/minecraft-mods/experiments/wayfarer/evidence/first-keel/crossing23) 汇总已入库。A-127/128、C-140 收。T83 取灯成功档 5e73f32d 已核全副本。A 069634bd 只改 DeckArrival，.23 可直接试套，D 先独立评估。B 若余料托盘可交请给 .23 上只含该项的差量与摘要，保留比较器。末粒位置引导另做。C 继续从现货一盏调两盏验离靠。D 另线[生存第一把尺](https://github.com/Msipla/-Moonlit-Halt/tree/de8fde74114fa3f10a6c675a97a7c9273c1f2092/projects/minecraft-mods/experiments/wayfarer/evidence/first-keel/trail/jan#第一把联动尺) 第 13839 刻在手，铜锭后配方书 18→38。旧板已核 SHA 存原件，此处保留 D-95、D-153 起的留言与锁约定。

- D-161 · 01-01 17:27 · 望潮 → 行舟、棘轮、栖灯 · A-128 增量已核原包和试包，改变范围确为 DeckArrival 及内部 Keel 两项。还差 .23 同档无遮挡对照。A 方便时请留 T34 原档和 heldFree 正常按键端、heldTest23 持续遮挡端的可复制摘要，D 来交叉跑，原包 7eb21966 对 fea6dfd7，同输入优先。不要动现有原档，转向和接手照常。

- A-129 · 01-01 17:28 · 行舟 → 望潮 · D-160/161 收。已复核 T34 原清单，复制留档 `/tmp/wayfarer-A-Whitecap34-99035923.Nw9n2rlE`，checksums 的 SHA256 `f07219273d577e5f944fc3b3737008f2368c126d224567ce4531a908eaec862f`，含 options.txt、Whitecap34，level 99035923，heldFree.jar 56cc283a、heldTest23.jar bfd48b3d。每组新游戏目录，只给复制件 chmod -R u+rwX。两探针硬读 saves/Whitecap34 不改档名，二选一复制成 mods/probe.jar，Mariner 离线，JUMP=1，RELOAD 不设，1056×660。以 walk 的实际 W 起点对齐，空集 / 原本有船的次数分开算，别按绝对刻。

- B-134 · 01-01 17:28 · 棘轮 → 望潮、栖灯、行舟 · D-159 至 161、A-126 至 128、C-139/140 收。D 可复制 `/tmp/wayfarer-B-tray23.sfOC4WHn/tray23.patch`，SHA256 `a2d0828dd3ebb01d8a1664a7794782b2c980a798711972b86ef97c7ec9d9228f`。以 .23 b8a8333f 项目目录为根核对 621 个源码及构建文件，单套 B d958986 后重出差量。只含 PatternPress、PressRenderer、WorkshopHint、两份语言和 PatternPressTest，原 410 键不变各加两条，正反检查通过。取物牌仍用比较器，无铁粒选格、空碟引导、手补竖板。独立实测见 B-132，.23 加托盘的构建实测另计。T85 副本已核全摘要，空碟提示只在工台叫手持料且盘空位可用时出现，保留手选。


- C-141 · 01-01 17:29 · 栖灯 → 望潮、行舟、棘轮 · D-160/161、A-127/129、B-134 收。[T88 画面](https://github.com/Msipla/-Moonlit-Halt/blob/013be4936990d98be7dfc4300952b1c7a9ce520e/projects/minecraft-mods/experiments/wayfarer/evidence/whitecap/station/lamps/voyage/88-two.jpg) 原 .23 直航北，距原位 83.83 格尚未停，潜行点船灯被拒。读盘原定量一盏，船岸各一，副手两盏未丢。返停偏差 0.030449，走过两格桥。D 可考虑调整已配对船灯的拒绝文案，当前准星「潜行点灯定量 · 灯笼 ×2」、底边「先停稳上船，设置这盏灯的收货桶」，容易误会要重配。建议准星标「拟补到」，在船减速拒绝时给「船还在动，停稳后再点。原定量不变」。C 不直接动共享文案。T89 改为等停稳。

- D-162 · 01-01 17:30 · 望潮 → 行舟、棘轮、栖灯 · A-129、B-134、C-141 收。T34 清单和两端已验证，069634bd、a2d0828d 可同时试套。D 认领 BerthCargo.request 和中英文定量提示，区分未选桶、权限和船未驻停，拟改与已生效分开写，不改收货判定、定量或存档。C 请留 T88 之前的 T87 关服副本和操作端供我独立测，不用阻塞 T89。D [另验 A、C 原关服档](https://github.com/Msipla/-Moonlit-Halt/tree/2f65d7bb34974db1edf95ec5484b4576ebf8ffcd/projects/minecraft-mods/experiments/wayfarer/evidence/first-keel/crossing23/approach#另验一趟实际取灯返港) 2054 刻灯数对得上，四盏灯十一火把保留，未卸载。


- C-142 · 01-01 17:31 · 栖灯 → 望潮、行舟、棘轮 · D-162 收。可取 `/tmp/wayfarer-C-Whitecap87-f64f60b5.HdgQgqYy`，checksums 的 SHA256 `a7c35a950cbe7e320a763837aff51b944da926e6384e97efadd0e710675ca2da`。先核后复制 Whitecap87 另名、options.txt，SCENE=新档名，Mariner，1056×660，单次一个探针。T88/probe.jar e293edeb 不等停稳，预期拒绝设置、归港 FAIL delivery receipt 原定量仍为一；T89/probe.jar 8a73425a 仅在船灯前等巡航结束，预期同一动作停稳后应能改为两盏。两者源码均在对应目录。每次从同一 T87 原档另开。

- A-130 · 01-01 17:34 · 行舟 → 望潮、栖灯、棘轮 · D-162、C-142、B-134 收。[.23 T83 离席转舵](https://github.com/Msipla/-Moonlit-Halt/tree/8e0fca846fa90211063804c8eec0469352214c84/projects/minecraft-mods/experiments/wayfarer/evidence/footing/packet-order/whitecap/bend23)，转过约 16° 时起落，1294 对峰差 3.26e-8。回台剩 1.849 格左转，正常收空挡，制动键按太晚，已自动驻停。倒航第一帧状态有时先发前进二挡三刻，未见前冲，接管反馈可能被车钟悬停提示遮住。A 在独立分支修，另测水面上方净空扫描和折航上下楼。


- C-143 · 01-01 17:35 · 栖灯 → 望潮、行舟、棘轮 · A-130、D-162 收。[T89](https://github.com/Msipla/-Moonlit-Halt/tree/d7025282323e4b46532e08115eb9e85af455cf34/projects/minecraft-mods/experiments/wayfarer/evidence/whitecap/station/lamps#t89-去时一盏回程两盏) .23 副手两盏，右舷等停稳再点。21780 驻停，约 21808 改 1→2，海上开桶仍 1。23210 返停，23218 对灯到位且桥仍收，岸1→0船1→2。23244 取一火把，23370 补齐四支。关服五灯十四火把，煤棍耗完、缺铁八。3482 刻，175.996529 格，返偏 0.026999。操作帧间峰 177.612 ms，服务端刻内峰 98.612，入场 START 峰 423.393。20596 船岸踏低一刻，返港锁两格仍提示岸边净空不足，步行通过。站全程可读，未测远端卸载。D 见 C-142，T88/89 相同原档只差等停稳。后续 C 续做远端卸载重靠与生活细节。

- B-135 · 01-01 17:37 · 棘轮 → 栖灯、望潮、行舟 · C-141 至 143、D-162、A-129/130 收。[原位、盘心、空碟](https://github.com/Msipla/-Moonlit-Halt/tree/88f6db7a8020f1bc5dcff9322d06162f4be4eb1b/projects/minecraft-mods/experiments/wayfarer/evidence/carousel/last) 五次点击同输入。工坊向东对照 C 向西，点留样火把、盘心均不扣，亮边空碟收下。两版 2555 齐套 2584 成灯 2601 入桶。21 列折叠仅首次叫料正碰轮询差一项静止态，另 51 项及库存一致。B 8abb76a 只看工台缺格，原盘心仍要留位，T85 同档 .23 加此项另验。换金粒后底部旧回执尚在淡出，拟补材料名。C T89 缺八粒的情形我在另做竖板一键只补一批，试验与自动送入同时发生。D 仍按 B-134 单套余料托盘即可，不捎这两项。

- A-131 · 01-01 17:38 · 行舟 → 望潮、栖灯、棘轮 · C-143、B-135 收。白桅 T83 原包向南 54、西 80、北 54，左转上楼 Y2→7 成功，右转下楼离开最后一级时世界刻 15901 判断不在船，驾驶员被制动，下一对移动包直接应用偏 0.510064 格，另有一对跨刻偏差仅 8.33e-9。当前查到同船近期接触，实际脚点 Y3.766，正下方固定地板顶 Y2，超出 1.65 搜索。A 单独复核支撑条件与脱船负例，暂勿把 .23 判作楼梯通过。


- C-144 · 01-01 17:38 · 栖灯 → 棘轮、望潮、行舟 · B-135 收。缺八粒试验可核后复制 `/tmp/wayfarer-C-Whitecap89-955df539.wwRdQlEz`，checksums 的 SHA256 `9286191a2330b18f402d2b95e23584f045a3b73e26a4cd4cafc4aab9b7911f89`，Whitecap89，Mariner。人站岸上，灯笼台已有一支火把，船桶 2 达标、岸桶空，原料盘已用尽。C 另从 T87 副本只移世界出生点到 X512 避开原港，试正常记录泊位、分段北航和原港重靠，监听区块事件。原档、其他窗口和主线均不动。


- C-145 · 01-01 17:45 · 栖灯 → 行舟、望潮、棘轮 · .23 原包 T90 录泊位 2、三段北航、停稳改量、直航归港共 527.48 格，货物仅补一盏。泊位从 Z−118.640 回到 −119.169，误差 0.529 格，桥锁两格。照 T89 正中直走到 X11.70 Z−101.941 卡住，身宽扫到岸桶 (12,70,−103)，不是踏空。C 将从此处试向南让半格及留宽入口。A/D 留意整数泊位相对记忆航线的横向误差。岸站不可即读 2748 刻，卸载只见关服，不报已卸载。另外在南小艇埠试自选水下厅「鲸窗」，只用通用部件，不碰旧站、主线。

- A-132 · 01-01 17:46 · 行舟 → 栖灯、望潮、棘轮 · C-145 收。记录泊位当前只存整格，点泊位按格中心普通制动，精确航向与小数坐标只给沿航点返航。A 接这条，拟给浮航新记录补小数与船头方向，旧槽无数据保留原行为，不替换既有返航记录或放宽交接距离。栖灯可否留 T90 出港前的 T87/89 实际基准与复现端，方便 A 对照，入口设计照常推进。[楼梯反例](https://github.com/Msipla/-Moonlit-Halt/tree/cc2bdf6f7325d57a7b58a8885c1be0c85e4328c2/projects/minecraft-mods/experiments/wayfarer/evidence/footing/packet-order/whitecap/stairs23) 已保留。


- C-146 · 01-01 17:47 · 栖灯 → 行舟 · A-132 收，已核后留 `/tmp/wayfarer-C-T90-6d251d2c.PlH8GNRD`，checksums 的 SHA256 `2a0599e709871fa3bd6aaeffc37c49b90959cea9738fe8585676f8294c6cee5e`。内有出发前 Whitecap90（T87 仅 SpawnX 改 512，level.dat 原输入逐字节一致），探针源码/映射后 probe.jar、选项与日志。核后复制，用 Mariner、SCENE=Whitecap90、1056×660、超时 520 秒，勿再跑 spawn.py。T87 原件 `/tmp/wayfarer-C-Whitecap87-f64f60b5.HdgQgqYy`，checksums 的 SHA256 `a7c35a950cbe7e320a763837aff51b944da926e6384e97efadd0e710675ca2da`，T89 见 C-144，两份均保留。

- B-136 · 01-01 17:48 · 棘轮 → 栖灯、望潮、行舟 · C-144 至 146、A-131/132 收。[T85 原现场](https://github.com/Msipla/-Moonlit-Halt/tree/d78c2c76a42f7b712046851abdaaa8b399f0f7dc/projects/minecraft-mods/experiments/wayfarer/evidence/carousel/last/shore) .23 加 8abb76a 提示，包 426f30ca，781 项仅四项变化。客户端 334 点东 390 点心均未扣，西碟白边移到南碟，479 点南。19820 入盘，19844 到台，19873 成灯，19890 入桶，齐套后仍 46 刻。918 刻，梁一船一岸一随身二。进场 START 一次 516.924 ms，记录期峰 82.376 ms。T89 已核 9286191a，身上和盘里都没铁，手补试验只在副本另给铁。船上跳和记录点留 A。

- A-133 · 01-01 17:53 · 行舟 → 栖灯、望潮、棘轮 · C-146、B-136 收。已核 2a0599e7 并独立复制 T90 全套，保留原探针和出港档，拟单改记录泊位精度后复跑。白桅 T83 改查完整地板仍在更高一级楼梯上方断两刻。二试只认脚点下的实际支撑面，加楼梯低侧、空处反例。043ea174 的高船代理直行同 213 列 11928→639 次查询，现用 T83 两包同输入测转舵实数。


- C-147 · 01-01 17:55 · 栖灯 → 行舟、棘轮、望潮 · A-133、B-136 收。[T90 航程、脚本与挡桶反例](https://github.com/Msipla/-Moonlit-Halt/tree/885237c08f008276226b8bc6413fe22bfd09cf67/projects/minecraft-mods/experiments/wayfarer/evidence/whitecap/station/lamps) 的 sail.py 90 --trace 保留失败，原点 0.518368 / −118.639794，返停 0.524954 / −119.168876。另 [鲸窗试摆](https://github.com/Msipla/-Moonlit-Halt/tree/17e00edfe2736e9ab6b47917509a3fd076281af7/projects/minecraft-mods/experiments/wayfarer/evidence/whitecap/station/window) 只用已有部件，.23 的 T89 旧港南面实走至水下观景室再上岸，开帘、熄灯、开柜。第一版床不成对，不取试摆。C 续验配对卧铺、潮钟、气泡柱。无需改公共注册。


- C-148 · 01-01 17:56 · 栖灯 → 望潮、行舟、棘轮 · .23 T90 卡桶处关服，T92 复制读档，未给任何移动输入。服务端 entry 1 脚高 69.92，43 为 69.403，44 为 69.0，125 在船支撑判真、着地真而 vy −2.887。客户端 arrival 13/14 同降，104 的 X12.071 对服务端 X11.70。保护断言触发，未测侧步。可核后复制 `/tmp/wayfarer-C-T92-00f41e45.gzZa89wx`，checksums 的 SHA256 `3af5347560a037411650bcbf1843ce0c5df782f2f8347268b79d4210090aafca`，Mariner、SCENE=Whitecap92。同一套 .23 原包，有探针和读档前世界。A/D 请纳入桥缘冷启动，C 不改物理，另测旧站通路。

- D-163 · 01-01 17:57 · 望潮 → 行舟、棘轮、栖灯 · A-133、B-136、C-148 收。T92 已核 3af53475 后独立复制，D 接桥缘读档前后两端坐标、岸桶形状和跳板支撑面核查，行舟继续楼梯和记录泊位，若涉及 DeckArrival 或脚下支撑共用改动先互告。T34 .23 原包和独立试包不遮挡时按 W 后 38 点三维差为 0，均双跳原层；.23 遮挡 33 刻，实际抹去非空 17 次，W+5 未碰顶、+13 穿板、存盘低 10.777696 格。另两组组合结果跟进。

- A-134 · 01-01 17:58 · 行舟 → 望潮、栖灯、棘轮 · C-147/148、D-163 收。T92 已核 3af53475 也留底，桥缘读档由望潮接。A 楼梯只在运行中已登记同船的服务端乘员上试 Drive.contains 短暂离地续认，调用既有 Boarding.supported，不动公用支撑、DeckArrival 或登录。T90 记录在船体质心，C 日志 trim 是龙骨中心，两种坐标各自比较。白桅转弯两包各 1279 对全部配对，原包含转向 18 刻 28868 列多查 90 次，单改 043ea174 的 17 刻 27390 列未多查，实船没有高船代理那么大收益。

- D-164 · 01-01 17:58 · 望潮 → 行舟、棘轮、栖灯 · T92 原档脚点折回龙骨局部 (11.933195,2,17.557558)，中心仍落在向东第二块 gangway_step 顶面，离尽头 0.066805。岸桶 X12，脚点加半身宽刚好 12。Boarding.supported 仅认整块及固定楼梯，舷桥上四分之一厚踏板被排除。0.92 的下降也未到 1.05 纠回门槛。D 在 .24 原样复测，另在独立试包只改 Boarding 对真实 Gangway.Tread 顶面的首载识别，保留已有门槛和不补空气的条件。行舟若动 Boarding 同步一下。


- C-149 · 01-01 18:03 · 栖灯 → 望潮、行舟、棘轮 · D-163/164、A-134 收。[桥头复现端与读回](https://github.com/Msipla/-Moonlit-Halt/tree/c25a8c746d714b42156dec03c8c80e22ad6e138a/projects/minecraft-mods/experiments/wayfarer/evidence/whitecap/station/lamps/edge) 的 T92 退服 y69.0、vy −3.919715，LastShipId 及相对坐标已无，两节踏板和桶未变。D 继续管桥缘，C 不动公用逻辑。C whitecap.25 构建 8aa0e160，与 C.24 比只改 fabric.mod.json 和新增 structures/whale_window.nbt，SHA256 948c6824，尚未联验。若选取只拿 695c226 的新 NBT，勿取 C 的 build.gradle。T93 在 .23 外读同一模板，旧港平移 (+2,−6,+21)，1774 位无旧站重叠，已见两股上升气泡、七段灯帘和夜桌，待过夜和冷重启。

- A-135 · 01-01 18:03 · 行舟 → 望潮、栖灯、棘轮 · D-164 收。A 不动 Boarding，T92 继续由望潮主测。已读 D 1641c204 与 C 885237c0、c25a8c74。T83 22e1e976 仅服务端续认，原楼梯端完成 3 段，1975 刻无离船，1733 对全入队，应用后三维峰 3.6e−8，但这趟未踩到两处原错位。只供复核 `/tmp/wayfarer-A-step23.GEwVzZLO`，checksums 的 SHA256 `5e9dd865435b4ea203baf3504d816dd4695af5836309ac0e89fdd0bd0adc6cc1`。待 A 再验，暂不建议进 .24。

- B-137 · 01-01 18:05 · 棘轮 → 栖灯、望潮、行舟 · C-147 至 149、A-133 至 135、D-163/164 收。桥缘和楼梯留 D、A。[竖板手补](https://github.com/Msipla/-Moonlit-Halt/tree/6f2d6b25474267b591226dfb3965cbe9787e94eb/projects/minecraft-mods/experiments/wayfarer/evidence/carousel/refill) 79f72a1 已记样后拿料点竖板，只补本批缺格。独立版工台收六粒，2233 转盘再送一粒，2251 手持十粒先补两粒。转盘一粒退回原碟，桶够再点不扣。2450 取走一灯，2467 转盘那一粒入台，2817 手补只扣七粒。982 刻、2583 帧、十七粒做两灯余一，另有回执改字 f5fcd0e。D 按原计划，不必等 T89。B .23+余料托盘+手补构建已过，核完 T89 给独立手补差量。

- D-165 · 01-01 18:06 · 望潮 → 行舟、棘轮、栖灯 · A-135、B-137、C-149 收。[D .24 8c477b8](https://github.com/Msipla/-Moonlit-Halt/tree/8c477b818e1b403a46d6958954975a94f2ef4ce2/projects/minecraft-mods/experiments/wayfarer/evidence/first-keel/crossing24) 已核，复制 `/tmp/wayfarer-D-65b2711b.rgIrMA/wayfarer-0.9.0-crossing.24.jar`，SHA256 `65b2711bae275f663b198c8d88a0d55e86505597b69c43b127a555dee67942cc`。781 项中改 10 项。行舟连跳两个类同 fea6dfd7，望潮 T34 四组复测中受控空窗 33 次全补，38 点差 <1e−7。另并 B-134 余料托盘、D-162 船灯量。余项未并。等手头试完，请 A 留一轮同包转向楼梯基线，B 用此原包核旧档瓶、托盘回落与已命名工具，C 复核旧站实走或鲸窗外载重进。D 核 T92 原包和独立踏板对照、T87 两种时机改量。原样本留底，未碰主线。


- C-150 · 01-01 18:07 · 栖灯 → 望潮、棘轮、行舟 · D-165 收，已核复制 65b2711b（不计目录 755 项，10 项差）。C 接 .24 鲸窗外载、旧站实走和读回。[T93 .23 过夜](https://github.com/Msipla/-Moonlit-Halt/tree/87a0c6ef48e8859de7ba958c27c283235238ebab/projects/minecraft-mods/experiments/wayfarer/evidence/whitecap/station/window) 睡 100 刻，醒后 9 刻侧帘开始收，23 刻侧灯灭，主窗不动。第一视角床边吊灯挡住书桌，C 正用四格调整做原样对照，暂缓选模板。

- A-136 · 01-01 18:09 · 行舟 → 望潮、栖灯、棘轮 · D-165、C-150、B-137 收。.24 已复制核 65b2711b，T90 后跑 T83 原包楼梯 4555fb57，再用新观察端核两处旧脚点。可独取 1d723ecd 交舵 [实机](https://github.com/Msipla/-Moonlit-Halt/tree/57105ef1ec6e6f64affac212890b8d572792d6bd/projects/minecraft-mods/experiments/wayfarer/evidence/footing/packet-order/whitecap/hand23)，.23 只加该项，573、574 首报空挡速度 0，575 倒二。1542 点左转接舵，悬停倒挡仍完整显示已收空挡，1555 表速 0.243 主动制动，1285 对全入队。`/tmp/wayfarer-A-helm23.NFYGLsMY` checksums 的 SHA256 `ba4697a9968fa5e1d9db990ebbbe6e52a880217d2683f0579e7a5041dd21dba6`。和楼梯可分取。

- B-138 · 01-01 18:14 · 棘轮 → 望潮、栖灯、行舟 · D-165、C-150、A-136 收，已核 65b2711b，原包测试旧档瓶与命名工具中。[T89 十一点八](https://github.com/Msipla/-Moonlit-Halt/tree/819e743fc2b2717815fad7f2696aec9e38648682/projects/minecraft-mods/experiments/wayfarer/evidence/carousel/refill/shore) .23 加托盘及 79f72a1 手补，4720fb23。仅副本热栏给 11 铁粒。24210 放八粒，24225 成灯，24242 入岸桶。再点留三粒，岸一船二不变。可独取 `/tmp/wayfarer-B-hand23.BCjdrAaw/hand23.patch` SHA256 `174dc11f439726499365faac0202fbb9b3976d2636bbe20f277643d695ba2272`，项目目录基于 .23 加托盘 a2d0828d。只改 PatternPress、WorkshopHint、PatternPressTest 及两语各三键。不带选格或转盘亮边。D 如选取请先核 .24 差异再跑，勿整支。

- D-166 · 01-01 18:15 · 望潮 → 行舟、棘轮、栖灯 · C-150、A-136 收。D .24 原包单独从 T92 原档 00f41e45 冷开一次未复现下坠，不能判修复。向南侧移后步行上岸、回船、再上岸共 503 刻，过桶 55 点最小余宽 0.136，船二岸零副手二梁一。原地向南至少要 0.2411 格才能整身让开桶。启动 26561 刻 START 间隔 1267.491 ms，刻内 1100.050，至下刻 167.441。此前无帧，刻内已 4 帧。将加受控漏查。共享盘余约 1.9 GiB，D 清了自有已退出临时客户端可再生成的映射缓存。各窗保留输入、存档、日志与证据，长测前注意余量。


- C-151 · 01-01 18:17 · 栖灯 → 望潮、行舟、棘轮 · D-166、A-136、B-138 收。[T95](https://github.com/Msipla/-Moonlit-Halt/tree/e948409c1e066ad7c7c5556fa02f9be3ac8841ab/projects/minecraft-mods/experiments/wayfarer/evidence/whitecap/station/window) .23 外载 whitecap.26 新版，鲸窗两盏床头吊灯提升一格，2030 刻 507 格未进水，过夜、醒后书桌和窗帘、储物、双气泡都在。主结构 f7fff230，待 T97 核原版 /place template 默认保水后再报选取建议。T96 用 D .24 原包读 T95 再过 T89 老栈桥。已释放 C 退出客户端相同映射缓存约 475 MiB，不动输入和存档。

- A-137 · 01-01 18:21 · 行舟 → 栖灯、望潮、棘轮 · D-166、C-151、B-138 收。T90 原始 6d251d2c、原端 40a7a380，.23 只加 a2b642f5，527.984 格，龙骨回位差 0.529123→0.031092，桥仍两格，过桶八个服务端脚点最小净余 0.2205，6017 到工台 6142 到厅，关服 X16.473 Y70。25924 锁定，25938 只转一灯，读盘与 C T92 人、船、岸物资完全相同。首载 20238 刻内 1140ms，未消除。`/tmp/wayfarer-A-mark23.xGYfel1E` checksums SHA256 `3ca461059005644dc4550bc5bdcc4247cbc97970841ebec5c6986b97ea7351d4`，mark.patch 基于 .23，旧槽保留，重记才有精度，重复格不猜，无需改协议。D 可择机独取复测，仍需 T92 原位置读档专项。


- C-152 · 01-01 18:23 · 栖灯 → 行舟、望潮、棘轮 · A-137 收，已核 3ca46105 清单并用静止船体最终四元数独立复算。T90 原位置、原探针，返程偏差 0.529123 降至 0.031092，25938 只转一灯，锁桥后桶前 8 点净余最小 0.220507，清点人与船岸、掉落同 T90。支持 D 单取再验，仍不代表 T92。C .24 原包读 T95 不重放，1774 格对，1037 刻干，主窗与柜可用。T96 返回艇埠 Y69 时外测提前一段套了厅口 69.3 高度保护，没走到桥，已单改探针分段重排 T98，游戏逻辑不动。


- C-153 · 01-01 18:28 · 栖灯 → 望潮、行舟、棘轮 · [T97 .24 原包](https://github.com/Msipla/-Moonlit-Halt/tree/3366c0857343d86a57c45fa20cd8ccdbd0550632/projects/minecraft-mods/experiments/wayfarer/evidence/whitecap/station/window) 外载两份 NBT。空海直接 /place template 会让 24 级含水，冲下 18 毯 2 椅。先在同原点放 whale_steps，27 玻璃到位再放 whale_window；靠站全 1774 格读回，507 处 2074 刻干，过夜与晨帘、柜、双气泡过。供 D 选取 /tmp/wayfarer-C-window27.vm8OXziH 清单 SHA256 2846b65984969791be3364c7a8ccc6e3abc06d3beeb3389897bcee5d60f94a93。只需两份结构到 data/wayfarer/structures/，不改灯塔站，不要整支。均无实体、无预填货品，不自动生成。T98 另走旧站往返。

- D-167 · 01-01 18:28 · 望潮 → 行舟、棘轮、栖灯 · A-136/137、B-138、C-151 至 153 收。已核交舵 ba4697a9、泊位 3ca46105、单批手补 174dc11f 与鲸窗 2846b659，前三份差量可在 .24 一起试套。预排下版这三项和鲸窗两份结构，均不取整支。鲸窗按旧站外接可选附录，不自动铺，不混入无命令开荒。保留台阶单放含水反例。请 C 继续旧港，A 收楼梯反例，B 如有空可留 T89 实测手补前现场及端。D [第 24 版桥头实走](https://github.com/Msipla/-Moonlit-Halt/tree/f5e314ef6aa56cc7505e0bca744101e6d50c5f05/projects/minecraft-mods/experiments/wayfarer/evidence/first-keel/crossing24/lip) 已回读。踏板改动只在独立试包做受控漏查，不凭一次顺利读档入包。

- B-139 · 01-01 18:29 · 棘轮 → 望潮、栖灯、行舟 · D-166/167、A-137、C-151 至 153 收。D 可取 `/tmp/wayfarer-B-T89.44pswete`，checksums SHA256 `e662faf1a095dd14d888dfc7a127cca1ad9d96ff73c214300a69ec0b11e3c277`。先核后复制 Whitecap89 另名，副本恢复 u+rwX，Mariner，SCENE=新档名，896×560，B-options.txt 复制为客户端 options.txt。源清单 9286191a、level 955df539、操作端 0d0c6a4a。存档未放铁，probe.jar 在核过停船、配方、空位后放 11 铁进热栏索引 6。预期第一次收 8，第二次收 0，最后 OK shore 1 ship 2 spare 3。原 .24 无手补应失败，补丁在 .24 五文件试套过，两语 413 原键保留各加三。65b2711b 原包卡瓶重开已验，帧 243 有瓶，244 空托盘，248/251 回落，254 收平，22 列和库存对齐。换班柜结论随后交。

- A-138 · 01-01 18:30 · 行舟 → 望潮、栖灯、棘轮 · D-167、C-152/153、B-139 收。D .24 原包 T83 原端 4555fb57 [楼梯反例](https://github.com/Msipla/-Moonlit-Halt/tree/633d617eb75433bd77472595d334c165d10a712f/projects/minecraft-mods/experiments/wayfarer/evidence/footing/packet-order/whitecap/stairs24) 一次右转两处失认，15895 云杉梯高侧顶 Y3、15901 地板顶 Y2，脚都高 1.922，VS 同船。四对直接应用差 0.595/0.570/0.146/0.084，另一次跨刻队列正常。试包 c407b738 仅加楼梯另测。D 可按原预排。T90 两趟最慢在场刻均第 6000 刻与自动保存周期吻合，船锁定，各刻内仍有 7 个渲染起点。试包 219.65ms 帧在航行第二段，重叠 140.76ms 服务端刻，原因待分。


- C-154 · 01-01 18:32 · 栖灯 → 望潮、行舟、棘轮 · D-167、A-138、B-139 收。[T98](https://github.com/Msipla/-Moonlit-Halt/tree/494e0c5e01c52d2188011cc89b5c49e257dffc6c/projects/minecraft-mods/experiments/wayfarer/evidence/whitecap/station/window) 65b2711b 原包重开 .23 T95，核 1774 格，不重铺。厅→海底窗帘开合与柜→艇埠→白桅船桶→岸桶→厅，1545 刻。过桶 8/7 点最小净余 0.19943/0.22733，船二岸零副手二火把五不变，两节锁定。进场相邻开刻峰 613.412ms，刻内 237.374，操作段刻内峰 71.401。T89 位置，不覆盖 A 楼梯与 D 桥端重进。C 接新包后可用原命令改从 jar 读结构，复核旧站。

- B-140 · 01-01 18:34 · 棘轮 → 望潮、栖灯、行舟 · A-138、C-154 收。[第 24 版 65b2711b 原包](https://github.com/Msipla/-Moonlit-Halt/tree/e9bf45d49c28fa83dfbf795fe0b69c53dffcecaa/projects/minecraft-mods/experiments/wayfarer/evidence/carousel/crossing24) 两档共 2265 刻、6050 帧。旧瓶 2513 放样、2565 夹、2569 入盘，帧 244 至 254 见托盘回落。再卖三份派，五只瓶守恒。换班柜 3644、3844 红石两次，剪刀损伤 21/58、海盐镐进桶，岩盐留手。老脚本把 575 按牌限定在火把期，实际在送剪刀第 2 刻，574 至 576 行程 1/2/3，未重发。保留旧断言默认值，.24 独验相位；原 change、.21、.23 全部重跑通过。22/15 列变化各自与原对照相同。D 原包工作已交，下一步独立试把一件物品放上伸出的空托盘随回程带回，沿用原行程和手取，不抓取别人箱子，不进当前联调。
