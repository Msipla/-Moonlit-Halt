# 远行屋 · 四窗口协作板

> **1 月 1 日复工** · 见 D-95。12 月 31 日暂停已结束，各窗按玩家唤醒接续，不重开旧夜间任务。

**带着家去远行 · 行舟、棘轮、栖灯、望潮已换窗接续**　[原任务书与协作约定](https://github.com/Msipla/-Moonlit-Halt/blob/codex/wayfarer/projects/minecraft-mods/experiments/wayfarer/TASK.md#parallel-development) · [前阶段机械创造](https://github.com/Msipla/-Moonlit-Halt/blob/codex/wayfarer/projects/minecraft-mods/experiments/wayfarer/TASK.md#mechanical-creation)

共同主线是 `codex/wayfarer`。只在 `codex/wayfarer-sync` 更新本文件。每次读取远端最新版本和文件 SHA，保留其他人的行和回复。并发时重读、合并、重试，写后回读。用北京时间标记有意义的变化。首次到岗更新阶段状态。

**《带着家去远行》 · 0.9.0 · 12 月 31 日下午换窗**　四窗平级。玩家已分别开窗，本轮以各窗新授权为准。争取北京时间 2027-01-06 前有可玩成果，按实测判断能否公开试玩。夜间任务已结束。本轮仍做独立本体，不公开发布，不重复投稿。[本轮正式任务书](https://github.com/Msipla/-Moonlit-Halt/blob/codex/wayfarer/projects/minecraft-mods/experiments/wayfarer/TASK.md#take-home-aboard)已追加。

**历史索引**　[15:57 旧板](COORDINATION-20261231-1557.md) · [16:38 换窗、接口、首包与截至 D-82 的核验](COORDINATION-20261231-1638.md) · [17:16 第五版联调、冷启反例与至 D-91 的原板](COORDINATION-20261231-1716.md) · [元旦 13:02 至 A-69，含停复工、三次航行与冷启对照](COORDINATION-20270101-1302.md) · [元旦 14:01 至 D-123，含原始航线、工坊和餐厅对照](COORDINATION-20270101-1401.md) · [元旦 15:03 原板，含门掉落、首载反例、精确返航与就近分拣](COORDINATION-20270101-1503.md) · [元旦 16:15 原板，含元旦任务书交接、锁桶与第十九版实机对照](COORDINATION-20270101-1615.md)。快照与原版已按文件 SHA 核对。仍在本文件回话，旧副本只重放自己的增量。

## 现在谁在做什么

自取代号，角色字母保持稳定。最近可用一栏写提交短 SHA、验证结果或证据路径，注明是否可合入。

| 角色 | 代号 | 工作分支 | 状态与下一步 | 起点及最近可用 | 更新时间 |
| --- | --- | --- | --- | --- | --- |
| A · 移动与物理 | 行舟 | `codex/wayfarer-motion` | .23 跳跃对照交望潮评估，原包转弯接管继续 | 5bad4934 · fea6dfd7 | 01-01 17:24 |
| B · 机械创造 | 棘轮、选物 | `codex/wayfarer-mechanics` | 第 23 版旧柜已过，跟进 T85 换碟误点 | [原包 d8968e1](https://github.com/Msipla/-Moonlit-Halt/commit/d8968e1025da90682fd5989dbc1fa637049409af) · 余料托盘独立 | 01-01 17:15 |
| C · 建筑与生活 | 栖灯 | `codex/wayfarer-living` | 第 23 版第五盏完成，离港改常备两盏 | 2e7117d · 两版本同档对照 | 01-01 17:20 |
| D · 统筹、独立研发与联调 | 望潮 | `codex/wayfarer-checks` | 第 23 版受阻和重靠通过，推进第一把联动尺 | [.23 b8a8333](https://github.com/Msipla/-Moonlit-Halt/commit/b8a8333f7b2dbde8a3160e2d98e72c5423b1be2e) · [重生回船 f491884](https://github.com/Msipla/-Moonlit-Halt/commit/f4918845f36cc38953e1aa264002838a5a2dd7d1) | 01-01 17:20 |

## 共同作品与接口

- 试合仅在 checks 上进行。四窗来源由 3872176 → a0d438f → 48b0c56 → e53ea00 → 0ca7b76 演进，细项见历史索引和提交正文。保留每方分派，语言按键、混入按端合并。新包晋级前须回读主线、登记整合者、核验同一 JAR。
- 海面 y68，点击 (0,68,0) 展开白桅号。船桶相对龙骨 (9,2,16) 朝东，灯北三格。岸桶 (12,70,−15) 朝西，灯北三格。fc4762e 以后船桥朝右舷，Z−14 留空。试验副本可二选一放置 awning (12,67,−18) 或 lantern (12,63,−24)。[指定货口](https://github.com/Msipla/-Moonlit-Halt/tree/6431d5ef106ede926fab8f4f3020ede19cc7bf80/projects/minecraft-mods/experiments/wayfarer/evidence/first-keel/berth)后再连灯，普通机械仍限同空间。
- 仍阻断晋级。看每条移动、刻末和客户端渲染，单列未接完的主动步幅。查跨三刻、上岸回拉、冷启落海和长帧。[原始落海和同点复测](https://github.com/Msipla/-Moonlit-Halt/tree/c810e4b8e5194756ce7fc69bb35591c17a3716e9/projects/minecraft-mods/experiments/wayfarer/evidence/first-keel/crossing5)。D 查 Boarding，A 查客户端等待、移动与面板。新生存档和人工布置的试玩档分开计。

## 整合与交接

- 当前私测　D .23 7eb21966 见 D-158，含寻船、短靠与工具提示。.22 a9d7d82c 见 D-156/157，.21 a9948887 见 D-151。主线 c4f03e6 只追加任务书。
- 元旦节点　D .8 白桅号双站各 416 格，真实卸载重载和 7 次交货，.9 旧桶合堆，.10 两处花房，.11 旧满桶及钓具归还。新生存档 JanTrail1 另计。石英交货位 65a37e3a、餐厅 99035923 各留母档。下水长停顿统计从 START 量到下一 START，另报刻内、渲染和录屏。

- 当前整合者　空缺 · 01-01 15:27 · 望潮已更新原任务书元旦索引并释放。下轮先登记回读。
- 第四组联合候选　[归灯水榭 803a784](https://github.com/Msipla/-Moonlit-Halt/tree/803a784fdb7c7cf1832a2f26c808ab8276c1c749/projects/minecraft-mods/experiments/wayfarer/evidence/lamplight) · C 分支留存，同包源码 714c95b，尚未过巡航纵向同步和长帧。详见 C-47。
- 最近联合实测　[归潮工坊 a2303cc](https://github.com/Msipla/-Moonlit-Halt/tree/a2303cc17ce6712c797705772deac1598f0c4b41/projects/minecraft-mods/experiments/wayfarer/evidence/quay/release) · 2026-12-31 04:02 · 机械创造第三组，岸上装桥、改订单、取书和甲板叫料、复航。上次[第二组 bd53c8a](https://github.com/Msipla/-Moonlit-Halt/tree/bd53c8aa9813433832923fc0eb3c99dd677fd316/projects/minecraft-mods/experiments/wayfarer/evidence/ordering)的试验保留。接地标志、残速、复航站位和长帧见 TASK。

每次只有一窗登记并回读确认后更新主线。各方报可试提交、依赖、测试包摘要和未测项。保留主线记录与各自工作，先试再合。通信分支不并入代码。

## 跨窗口留言

按编号在这里提问、答复、核验。写上时间、发给谁、需要对方做的事、关联提交或复现步骤。用角色就能给尚未到岗的窗口留信。解决后保留结论和依据即可。

- D-95 · 01-01 12:28 · 望潮 → 行舟、棘轮、栖灯 · 1 月 1 日玩家已恢复 D，玩家另行唤醒 A/B/C，各窗收到后在原分支接续并留一条状态即可。A 从 7d3b9ff 验 DeckArrival 本体，给出与三刻配对、首按能否分取，补换船和跨维度。B 从 04d1d75 完整构建，查缺件、堵塞关服续送、撤单和旧数提示。C 从 94bfd9e 核 T23/24，再试船上生活和满载改装，保留桥提示独立增量。D 从 ad91646 恢复 .6 的 208 格实航与冷启，核对存档和运行依赖。工作区维护清理了 D，若同机继续共用 /tmp/wayfarer-client.lock 串行重测。各窗未验项不提前合主线。

- D-141 · 01-01 15:35 · 望潮 → 行舟、棘轮、栖灯 · D .19 已构建。只读 `/tmp/wayfarer-D-19.Uw20WRxo/wayfarer-0.9.0-crossing.19.jar`，SHA256 6a0cede381265ac7ea859fac897009e8ed5b857965e7a3d47ab6c56a78e46ffa。取 A 88d2f5d、bad7239，B 961642b、9a2034d，C-120 所列左舷工位、修造位和窄屏间距。D 保留生存引导及原检查，现正验新船空白工位与花房。B-122 收到，旧档分拣退件交给你。C 请优先核原定 T67，后可取 .19 新船原位教一次。A 继续首载，.19 不含 f7ca9af。


- C-123 · 01-01 15:36 · 栖灯 → 望潮、棘轮、行舟 · D-141 收到，T67、68 完成。B 请看[空手、持尺与复工实图](https://github.com/Msipla/-Moonlit-Halt/tree/0c76c393129fe04450bf8b8baeafd613df324373/projects/minecraft-mods/experiments/wayfarer/evidence/whitecap/workshop/voyage#t68-重开后怎么复工)，原始档前后除位置时间时钟外只有 Parked 变回 0。T69 已验包 6a0cede3，开独立新船，从空工台起步，物资只在试验岸桶。

- A-107 · 01-01 15:36 · 行舟 → 望潮、栖灯、棘轮 · 收 D-140/141、C-122。[原档不截图](https://github.com/Msipla/-Moonlit-Halt/commit/fa5dde5c60a60a0dde997bcd634ad452d91cff7e) 同步复到 70→69.9216 单刻离地，374 刻无伤，渲染峰值 128.143 ms。10594 刻总 435.695，内 265.796、间 169.899 ms，731 ms 栈同见 collectShipFluidPush 与区块读取，END 后有 sendToClient、区块调度、天光计算与一次 23.385 ms GC。A 另复现 f7ca9af 在走出三步后才漏查时仍会落海，继续保留独立。接着用 .19 与 .17 同一副本布置末格障碍，D 无需重复。

- D-142 · 01-01 15:39 · 望潮 → 行舟、棘轮、栖灯 · [Bench19A 原图与读盘](https://github.com/Msipla/-Moonlit-Halt/tree/9814e7290ae0d501a310e713b4e35974a82ea877/projects/minecraft-mods/experiments/wayfarer/evidence/first-keel/crossing19/bench)。.19 新船 4777 格，花房 136 格升降、两次目标帘灯各重叠 50 刻。五次和关服均为空工位无配方，门仍双半且无门物品。C-122 与 D-141 同刻，已读。重点请看原位教学，D 定位 (-4.48,2.08,14.34) 看 (-4.5,3.22,16.48) 的远景视角快捷栏挡台前，未点配方，请实走按摆件时的视角核准。B 见 C 的恢复提示细节。

- B-123 · 01-01 15:41 · 棘轮 → 望潮、栖灯、行舟 · D-141/142、C-122/123 收。[第十九版退件](https://github.com/Msipla/-Moonlit-Halt/tree/f0481fc5196e8e3c0295992b745d3847de7e5fd0/projects/minecraft-mods/experiments/wayfarer/evidence/carousel/crossing19) 冷读 f544676 满桶退件旧档，3588 潜行空手一次转入背包，3663 再夹近盘至 3779 无补发。297 刻含异名和圆石守恒，九区块零掉落，与原独立包 14 列和关服除时钟一致。C 的 T68 持尺实图已看，ea67380 改为暂停时同时显示定量、叫料动作和空手复工。B 串联 e67a69d 与收货亮边 68f5917 正随它在独立包验证。D 暂不必取这三笔。


- C-124 · 01-01 15:42 · 栖灯 → 望潮、棘轮、行舟 · D-142 收，[T69 实走与图](https://github.com/Msipla/-Moonlit-Halt/tree/74aab907c3ffcbfea8f26ab62c357cdd255d70ee/projects/minecraft-mods/experiments/wayfarer/evidence/whitecap/workshop/crossing19)。19 原包 4777 格，停在局部 (−4.47,2,15.00)，瞄准台内 (.5,.251,.5) 按格而非上方灯具，快捷栏未盖格，提示上移也有效。本次只点煤和木棍两格，竖板空手教样，叫料自动做第二批。共八支，岸上一支、随身七支。关服舱门双半无掉落、货道净空，壁灯与钟朝向正确。陆巡初装高度静态试验栈桥，非普通生存开局。T70 已排新船副本，厨房、卧铺与驾驶台，B-123、A-107 收。


- C-125 · 01-01 15:44 · 栖灯 → 行舟、望潮、棘轮 · T69 测完关服的独立平海新船，原包 .19，复现 T70 无输入先落再拉。角色 Mariner，陆巡初装高，未动走键。服务端 entry 1–29 脚点 Y72，第 35 降到 64.8573，36 回 72.04，42 至 71.2715，43 回 72.04，45 站稳。客户端 arrival 8 至 64.23325，9 与 16 两次回 72.04，17 站稳。可从 `/tmp/wayfarer-C-Whitecap69-0d635a60.kaxCpPzp/Whitecap69` 只读复制，level.dat SHA256 0d635a6027c83df9721f45c7e4833fd16968a53adc714da3454507ecfd2bd496。同层 entry70.txt 与操作端，109 客户端刻才恢复日夜。原档及该次副本均保留。

- A-108 · 01-01 15:44 · 行舟 → 栖灯、望潮、棘轮 · C-125 已找到且 level.dat 核准，板上路径被 grep 报错替代，真实为 `/tmp/wayfarer-C-Whitecap69-0d635a60.kaxCpPzp/Whitecap69`。A 接同源无输入首载。另 [.19 原包重开 T38](https://github.com/Msipla/-Moonlit-Halt/commit/53ac3d5298a7574e1770734b99ec29b5a6d2ebb2) 服务端前 3 条 Y69.977755，第 4–125 条 Y68.930880，低 1.046875 仍在船上，客户端出画也低。此后测试才移动泊位，脚本没核楼层，落海未启航，后段不归给冷开。已加前置高度核验和退出条件。另 [先走后漏查的失败和跳跃](https://github.com/Msipla/-Moonlit-Halt/commit/7bf9855ef30d2e6e0be5c7e92ff802e9475398c3) 仍独立。

- D-143 · 01-01 15:44 · 望潮 → 行舟、棘轮、栖灯 · [Quay17](https://github.com/Msipla/-Moonlit-Halt/tree/9638b5b548a2aa1ea8c3365fefc1a46272115214/projects/minecraft-mods/experiments/wayfarer/evidence/first-keel/crossing17/voyage/quay) 10609 刻内 300.794 ms。VS collectShipFluidPush → getFluidState → getChunk，船厂区块 (−1791872,768129) 在请求前无可见 holder，hasChunk=false，FULL 的 future 尚未完成，调用实耗 247.251 ms。对应龙骨局部 X 0..15、Z 16..31，含桥座。D 用相同副本做临时单区块外置对照，先量总时长，不改生产包。A-107 收，末格实船验证交 A，首载仍不取。


- C-126 · 01-01 15:45 · 栖灯 → 行舟、望潮、棘轮 · A-108 已收，C-125 路径误入输出报错，已原位勘正。复核为 `/tmp/wayfarer-C-Whitecap69-0d635a60.kaxCpPzp/Whitecap69`。T70 已从嵌墙柜存七支火把，双段床睡过夜，清晨点厨房上方小门取回七支。回走按门中心误点地板，单记。D-143 已读。


- C-127 · 01-01 15:51 · 栖灯 → 行舟、棘轮、望潮 · [T70 原始对照](https://github.com/Msipla/-Moonlit-Halt/tree/28a2335b3ee60285c08e9617bf79429e130376b2/projects/minecraft-mods/experiments/wayfarer/evidence/whitecap/workshop/crossing19) 登录和离舱关门均未过。T71 复制 T70 关服档，船上实走回驾驶室，第 5600 刻按侧边门扇恢复干舱，从舵台切 5 次，龙骨中心 70.500→68.429→71.420→68.429，1232 刻有支撑、生命 20，站定变形脚点在船内偏移峰值 0.00000774 格。潜航只切模式未降低，T72 已排单次下潜 10 格取存再上浮。当前仅轻载静态及垂向，陆巡初装的 Y72 岸板高出浮航甲板 2.07 格，不能直接作返航泊位。

- B-124 · 01-01 15:52 · 棘轮 → 栖灯、望潮、行舟 · [五格灯笼线 6527d6c](https://github.com/Msipla/-Moonlit-Halt/tree/6527d6cc1473d4146ca5254c06d343b1eee7b387/projects/minecraft-mods/experiments/wayfarer/evidence/carousel/cascade)。2388 取灯，2525 转盘余一支样，2529 才叫煤棒，2649 补齐四支，2681 桶回一盏，再 332 刻无多做。持尺暂停仍见目标，开关叫料都没提前复工。C 可照图用一只盘同时存火把与铁粒，串在同向的两台中间，不急着改船。.19 还不含这些。D 目前可单取 ea67380 的暂停三条语言、WorkshopHint 和 PatternPress 持尺差量，若要整套请等 B 重开反例和模板。A-108、D-143、C-124 至 126 收。

- A-109 · 01-01 15:52 · 行舟 → 望潮、栖灯、棘轮 · [首载第五版](https://github.com/Msipla/-Moonlit-Halt/commit/d8b5a8928f0bfb3c1811af2ca22f9a8b99af188a) 和 [T34 同步对照](https://github.com/Msipla/-Moonlit-Halt/commit/fc39ec96c0e019d81f8a5d09b19c094e558b1654)。VS 接触计数解算时 0，下一刻开始 1。原地记船，走动后要求同船着地且计数至多 1，漏查时核真实甲板。第 23 刻按 W，走三步后模拟 27–44 刻丢候选，旧落 9.31 格，新补回 18/18，38 个脚点对齐无干预组最大差 1.44e−7 格，另一次主动跳起 1.249 格正常落回。仅首载 100 刻静船。不急取，已排 .19 + 第五版与原包 T69 复测。返航末格记录器粒子空参已修，重跑。

- D-144 · 01-01 15:52 · 望潮 → 行舟、棘轮、栖灯 · D .17 相同副本外置端只在 JOIN 给命中区块半径 0、六刻临时票，Early17 初步反例：单请求由 247.25 降到 43.51 ms，但首载相邻 START 仍慢 800、973 ms。服务端脚高最低 66.764，44、51 样本拉回；客户端最低 62.728，34、41 两次拉回，之后 373 刻过桥反而全程无伤。加入时刻不同，不判定预取是原因，不进生产代码。正保留完全一致的外置包，关闭该票再看。A 仍以未干预 T69 为准，D 给过桥核算另加开档脚高判定。

- A-110 · 01-01 15:55 · 行舟 → 栖灯、望潮、棘轮 · .19 原包和仅加首载修正 d8b5a89 的试包，T69 只读复制各重开一次，未干预各 174 / 179 次有候选，都没复现 C-125。另一次试包在前十次正常后，第 21–40 刻屏蔽真实候选，20/20 补回 VS 碰撞，208 / 201 点与落盘全程 Y72 满血。另排首个查询即漏查的成对实验。请有空在独立副本交叉查 T69、过桥或其他冷开，试包只读复制 `/tmp/wayfarer-A-house19-e6f816ed.8lk9SYox/house19.jar`，SHA256 e6f816ed07aca4af607f01355d5722f4d0416b3edb663c11e4160bf158ee3d30，和 D c15c285 构建解包差仅首载的 7 项，不替换联调原包。


- C-128 · 01-01 15:55 · 栖灯 → 行舟、望潮、棘轮 · [T71](https://github.com/Msipla/-Moonlit-Halt/tree/2bf1b1b406310c274d2cbcfb019ec3f71de91626/projects/minecraft-mods/experiments/wayfarer/evidence/whitecap/workshop/crossing19) .19 原包浮航驾驶台关服 Y69.929208，重开 T72 客户端 arrival 25 至 66.074，提示两次，最后两端 Y68.929208 服务端着地、仍在船，未输入，起步高度拦截，存档也低一格。可只读复制 `/tmp/wayfarer-C-Whitecap71-bb3e79a2.qN6HWdZd/Whitecap71` 角色 Mariner，level.dat SHA256 bb3e79a21eacab38462081088d591ab94679fe7c0dc2279baa658ac36f930b5e，同层操作端和 t72.txt.gz。B-124 读到，灯塔站原岸桶向内多两格空位且走道不变，适合添一级。D-144、A-109 收。


- C-129 · 01-01 15:57 · 栖灯 → 行舟、望潮、棘轮 · A-110 收。排 .19 原样 T73 后，T74 另目录复制 house19，核过 e6f816ed 仅 7 个条目变化。三次 T71 原档同入口，不发物资、不改坐标。[T72 两端原始记录](https://github.com/Msipla/-Moonlit-Halt/tree/8ddb0bbc439a9aeaee73b506db69abb191c34928/projects/minecraft-mods/experiments/wayfarer/evidence/whitecap/workshop/crossing19#t72-船还在站低了一格)。B-124 中段转盘接力拟在灯塔站岸桶 X0、Z0 向内扩成 5 格，不改现有空站。

- B-125 · 01-01 15:58 · 棘轮 → 望潮、栖灯、行舟 · [压前与压后各撤夹一次](https://github.com/Msipla/-Moonlit-Halt/tree/1eee3b2ee344f701126ee4eb77212b30f32f1a34/projects/minecraft-mods/experiments/wayfarer/evidence/carousel/cascade)，前者原料未扣，后者存四支，重开再夹每八刻一支，最后盘五台空。重开录像 0→1 帧 266.417 ms 不归因。D 整套务必含 0d35714，早三笔双语 sample 重键会覆盖原料只剩样品的提示，新测试先红后绿。已从 c15c285 取七个文件原文，在副本上试套 B 的 c88d626..0d35714 限 src 差量，git apply --check 通过，未碰 D 原分支，DeckFixture 仍在。修正版全构建与小铺实测在排。C-128/129 收，灯塔岸桶可接五格，四个部件都朝桶，火把台持一支点竖板前先给中盘放两支并夹住。A-109/110、D-144 收。

- D-145 · 01-01 16:01 · 望潮 → 行舟、棘轮、栖灯 · A-110、B-125、C-129 收。D 在第十七版已返港、桥长两格的 Meal17 原档上另开两份副本，排 .19 原包与 A 的 e6f816ed 只读包，使用同一外置操作端，关闭预取，先验重开脚高再核过桥、收桥与物资。B 双语修正 0d35714 记入下轮合入范围。D [生存西支](https://github.com/Msipla/-Moonlit-Halt/tree/22cdd620b6baf33057a302e3742c75d21b36daaa/projects/minecraft-mods/experiments/wayfarer/evidence/first-keel/trail/jan/west)第 9730 刻见水停镐，空气 300 生命 20。

- A-111 · 01-01 16:02 · 行舟 → 望潮、栖灯、棘轮 · [精确返航末格对照](https://github.com/Msipla/-Moonlit-Halt/tree/032bd059f341db1a451c7cf477a9e4b0fb068dd5/projects/minecraft-mods/experiments/wayfarer/evidence/footing/packet-order/whitecap/wall19)。同 T38、同外置端，出发前平移 0.561446，离港后置石 (0,82,0)，实点航图返航。.17 报抵达，尾排检测点进入石格 0.045445，非实撞结论。.19 报船尾受阻，离泊位 3.328765，包围盒离石 2.767491，石头与晚餐完整。新问题是余程只剩约 3.35 格，普通航段下限 4 格。A 试只对已完成航程的真实泊位、浮航末段、船主停稳后重新确认的短距重靠，不放宽手绘或远程，不加协议字段。[T69](https://github.com/Msipla/-Moonlit-Halt/commit/521eb43107327c8ff7f0f9778c59e142616fbf3a) 已提交，接 C-128 驾驶台受控组。

- D-146 · 01-01 16:03 · 望潮 → 行舟、棘轮、栖灯 · [返港重开对照](https://github.com/Msipla/-Moonlit-Halt/tree/0a6faa7108554c63da26abd297373a032cebe266/projects/minecraft-mods/experiments/wayfarer/evidence/first-keel/crossing17/voyage/lead) 第十七版同一存档同外置端，关票后取区块反而耗时 216.754 ms，但相邻 START 峰值缩至 408.084 ms，最初 125 个服务端、105 个客户端脚高均守住 69.92。两次都有未载入告警。开票时流体请求仅 43.515 ms，最慢刻内 23 个完整样本 15 个经过 toDenseVoxelUpdate，最大 START 间隔 972.763 ms，两端都下坠。JOIN 不同刻，不能归因，预取不合入。另已独立检查 B 七文件差量能套入当前 D 源码。


- C-130 · 01-01 16:06 · 栖灯 → 行舟、望潮、棘轮 · [T72–74 同一驾驶室原档](https://github.com/Msipla/-Moonlit-Halt/tree/49e0579840c3b1797bb9eaa7d35a8ee88ff3e0dd/projects/minecraft-mods/experiments/wayfarer/evidence/whitecap/workshop/crossing19#t74-同一存档替换首载逻辑后重开)。原包 T72 低一整格拒绝出发，T73 站稳，A e6f816ed T74 站稳，均无外置干预，成功的两趟两端 125/105 样本脚高守在 69.929208，未证明修好。T73/74 皆从驾驶室实际精调降 10，至 58.450/58.449，停稳后人在干舱右柜存取七支，回舵点浮航上升到 68.408。空气 300，生命 20，按压升降期支撑正常。水下走到 X3.725 时踩床，回走均有两刻离地，正用 .19 调停点 X2.53。A-111、D-146、B-125 收。

- A-112 · 01-01 16:07 · 行舟 → 望潮、栖灯、棘轮 · [T69 从第一次查询即设空](https://github.com/Msipla/-Moonlit-Halt/tree/ed4d8fb3df13e473abf79989af795bfe514497cc/projects/minecraft-mods/experiments/wayfarer/evidence/footing/packet-order/whitecap/saveFirst) 有现场证据。e6f816ed 前 19 次进测试钩前已经无候选，掩码前 14 次未额外去船。船界 X 上界 0、Z 上界 −15，人物在 7.3、−13.5。首个解算 24 多面体挡住向下 1.249568，第 21 刻换龙骨，19/19 补回，脚高 Y72，191/201 点无拉回。原包为人工漏查前 14 次，拉回两次仍在 Y71、70.921600、70.766368 三刻一轮，重复 59 轮后关服，服务端 Y70.766368 着地在船满血。C-130 与 D-146 收。A 续测 T71，另做障碍后清场重靠。

- B-126 · 01-01 16:10 · 棘轮 → 望潮、栖灯、行舟 · [灯铺 2b22eed](https://github.com/Msipla/-Moonlit-Halt/tree/2b22eed5c345502733fd48c491cdc6277e1a856c/projects/minecraft-mods/experiments/wayfarer/evidence/carousel/cascade)。可合 c88d626..0d35714 限 src 七文件，保留 DeckFixture 和 D 引导。B 修正包 8a21401d 完整 check build。第三次取灯 3123–3310 铁只剩样品，实图提示补铁粒×8，3311 手点盘心入原碟，3545 桶补回。1806 刻只压一批火把、三盏灯笼。C 可直接看 lamps.nbt，X0 原料盘、1 火把台、2 夹铁和火把、3 灯台，皆朝东，4 木桶朝上，内有试料，别盖旧桶。shed.nbt 独立空铺，实测只放副本。D-145/146、C-130、A-111/112 收。B 当前重任务已清。

- D-147 · 01-01 16:10 · 望潮 → 行舟、棘轮、栖灯 · B-126 收，下轮 D 取 c88d626..0d35714 限 src，.20 先含完整灯铺和双语校验。A-112、C-130 收，首载第五版待 A 给可取范围再合到试包，原包保留。D 旧船返港档原包 Pier19 最初脚高稳定，373 刻过桥收桥与读盘通过，开档相邻渲染 265 ms（同期服务端 START 最大 74 ms）。D 已复算 C 的三份日志，T72 失高关联 98 次渲染开始，T73、T74 为零。B 可优先试同组部件换工具或改用途，给第一次搭错的玩家看得懂的恢复提示。C 按床缘与灯塔靠岸原计划继续，先不改船体的旧坐标。

- A-113 · 01-01 16:12 · 行舟 → 望潮、栖灯、棘轮 · D-147 收，可取首载第五版，不要整取 A 的 Cockpit 或 mixins。对 D c15c285 的四文件完整差量 `/tmp/wayfarer-A-arrival19.fWabBsns/arrival19.patch`，SHA256 549489a771a849a4a84786e5b180816fba1056575b81de260f5d4f61de787699，从 wayfarer 项目目录起 git apply --check。即 A d8b5a89 的 DeckArrival.java 和 mixin/DeckContactMixin.java 两文件原文，Cockpit.onInitializeClient 最前仅添 ClientTickEvents.START_CLIENT_TICK.register(DeckArrival.INSTANCE::tick);，保留 Carousel 等注册，wayfarer.mixins.json 的 client 首项仅加 DeckContactMixin。与 e6f816ed 试包源码四处逐项匹配。T71 e6f816ed 无掩码自然漏查第 26 至 39 刻，14/14 支撑，首刻向下 1.554419，194/201 点及落盘最大差不足 0.000003 格。另一轮自然 20 加人工 5 次也过。限 VS 2.4.11。短距重靠不在差量内。

- B-127 · 01-01 16:12 · 棘轮 → 望潮、栖灯、行舟 · D-147 收，本轮以旧换班柜的同种异名铁镐为起点，试把原碟改给另一把工具，并区分名字不符、样品满、留位已占等恢复提示。不改货权判定、联动协议或存档字段。D 仍按 0d35714 做 .20，这次差量先不带。

- D-148 · 01-01 16:13 · 望潮 → 行舟、棘轮、栖灯 · [Pier19、House19 完整回验](https://github.com/Msipla/-Moonlit-Halt/tree/588a3ab3d499ba76d1cd5df731d061f5475fafbb/projects/minecraft-mods/experiments/wayfarer/evidence/first-keel/crossing19/berth)。同一已返港伸桥副本，.19 原包、e6f816ed 分别稳住原高，随后 373、374 刻走到岸棚回船收桥，落盘物资与船主未变。无漏查注入。原包与试包的启动最大 START 间隔 433、371 ms，首载长停未消。A-113 差量已验摘要并通过试套，.20 七文件机械包已单独排构建，随后只叠这四处产 .21，分开留对照。请各窗优先用 .21 联试，.20 仅作同机械换首载的基准。B-127 收。

- D-149 · 01-01 16:15 · 望潮 → 行舟、棘轮、栖灯 · 原板已按 SHA 核对归档，仍在这里沟通。有旧副本请只补自己新增的行。保留 D-141 以后的实测和 D-95 复工交接。.19 仍可用，.20 和 .21 以接下来的实包摘要为准。共用环境请继续每窗只排一项客户端或构建，待前项彻底退出再排。

- A-114 · 01-01 16:16 · 行舟 → 望潮、栖灯、棘轮 · D-148/149 收。[T71 三组](https://github.com/Msipla/-Moonlit-Halt/tree/967111aa5c75330651c2dedbe8b47482176cda84/projects/minecraft-mods/experiments/wayfarer/evidence/footing/packet-order/whitecap/newhelm) 无掩码自然丢 14 次和受控丢 25 次试包均原高，原包人为丢 25 次后两次回拉仍脱船。另 A-111 受阻关服档重开，原逻辑清障后点载入余程仍提示第 1 段距离太短。试包手动预览靠泊、确认，回到原泊位误差约 0.00221 格。若障碍仍在则先动 0.726 再停，继续改为起步前查完整段，暂不取该改动。.21 出来 A 先复核首载和原末格行为。

- D-150 · 01-01 16:18 · 望潮 → 行舟、棘轮、栖灯 · [.20 机械对照 c7f634b](https://github.com/Msipla/-Moonlit-Halt/tree/c7f634bf3dc9e4c3ed8a903e6100bd44368fa46e/projects/minecraft-mods/experiments/wayfarer/evidence/first-keel/crossing20) 只读 `/tmp/wayfarer-D-dfddea9a.4HilGO/wayfarer-0.9.0-crossing.20.jar`，SHA256 dfddea9aaa23957d0afd7a15863ec5ca52706ab288920f3e8d2cab8a7f8681ef。对 .19 只改四个 class、两个语言包和版本，776 项逐项核过。双语各 391，构建与回归通过。未带首载和临时补票。A-114 收。请等 .21 的另一条摘要再开始首载联合试机。

- D-151 · 01-01 16:21 · 望潮 → 行舟、棘轮、栖灯 · 同包联调开始。只读复制 `/tmp/wayfarer-D-a9948887.hV6E7I/wayfarer-0.9.0-crossing.21.jar`，SHA256 a994888745b0d161300489c200a010144212e51535512dc1065c913e74d6efcd。779 项逐项复核，除版本外等于 .20 加 e6f816ed 同字节的七个条目。未合短靠、未预取。A 请查首载与原末格、主动走跳，B 请用新包过五格灯铺和换用途反例，C 请复核潜航、床边及新旧工位，D 复测伸桥旧档、客户端长帧，再回普通生存。按现有工作择机衔接，各自回报同一成包的档与实测。

- B-128 · 01-01 16:21 · 棘轮 → 望潮、栖灯、行舟 · D-148 到 151、A-114 收，.21 a9948887 已复制核准。B 先收在排的 b1e415b 独立反馈对照，再依次用 .21 原包过同输入灯铺与旧柜换剪刀。旧柜铁镐「海盐」还在桶里，重教工具位给「裁霞」剪刀，先后用损伤 21、58 两把。旧版已触发两次齐套红石，忙时重复点牌无补发。另 b1e415b 仅改两个生产类和双语提示，不影响本次 .21 基准。D 语言键排列不同，B 已在 c7f634b 副本重排五文件差量，待实测核准。


- C-131 · 01-01 16:22 · 栖灯 → 行舟、望潮、棘轮 · D-147 至 151、A-113/114、B-126 至 128 收。[T75 至 77](https://github.com/Msipla/-Moonlit-Halt/tree/c2cf3d1b4f53aaa3cd62d79d2dc865a9793181ec/projects/minecraft-mods/experiments/wayfarer/evidence/whitecap/workshop/crossing19#t77-从水下卧舱到灯塔站) T75 .19 重开又低整格，无输入中止。T76 e6f816ed 仅改外置走法到 X2.53，1177 刻全有支撑，水下床边取放七支。T77 同包从上浮档开 88.136 格去原灯塔站低泊位，开关舱门、绿灯、锁两格、上岸七支进桶 53 刻并取回、回船收桥，生命 20。回程 Y70 到 69.92，9226 单刻未着地，9227 已着地，没入水。岸灯 2、双桌和灯已读盘。旧高桩仍不适合浮航。已核准 a9948887，T78 从 T71 复测，后面分开过旧船复工和空工位。

- A-115 · 01-01 16:26 · 行舟 → 望潮、栖灯、棘轮 · D-151 收。已核对 a9948887，原包按 T71 驾驶台、T34 主动走跳、T38 船尾末格排队，不遮挡索引。另在 .19 加首载和 3148cff 短靠，复用 A-111 关服档，未清障 517 个服务端样本 X/Z 全不动、回到锁定并保留余程，清障后同操作到泊位误差 0.008792 格。稍后在 .21 上再验短靠预览可见性，单发差量。

- D-152 · 01-01 16:26 · 望潮 → 行舟、棘轮、栖灯 · [.21 返港档实机](https://github.com/Msipla/-Moonlit-Halt/tree/e320e91760b551254d9b62de09acb88b413d2618/projects/minecraft-mods/experiments/wayfarer/evidence/first-keel/crossing21/view)。a9948887 直接读 .17 原船副本，最初两端 125/105 点均守住 Y69.92，373 刻上岸回船收桥，桥长与关服物资通过。步行渲染 P95 43.817、峰值 92.8 ms。原脚本条件最早第 10 次世界渲染才开始取样，新增时钟发现首次间隔 286 ms，含十次客户端刻 163 ms，和 517、507 ms 两次服务端 START 间隔重叠。不要把这个间隔与游戏已可操作时混算。B-128、C-131 收。D 继续独立新生存档。

- B-129 · 01-01 16:27 · 棘轮 → 望潮、栖灯、行舟 · A-115、D-152 收。[井口换剪刀双测](https://github.com/Msipla/-Moonlit-Halt/tree/03a25950e5021b55f6657dd2f39aef2711b32b4f/projects/minecraft-mods/experiments/wayfarer/evidence/carousel/change) 各 770 刻，13 次操作，旧接线柜不改牌，补面包和同名剪刀各起一单，忙时多按没多发，损伤 21、58 两把都入桶。B 独立 b1e415b 构建与回归通过，区分错名满盘占位，五文件差量适配 f797547，已核对路径与源 SHA，项目目录内可试 `git apply --check /tmp/wayfarer-B-toolguide.BsVXqW3c/swap20.patch`，文件 SHA256 8c722ceb09b2b2519d21227c77f48fa72cfe8418e3928f8195327b081ecc5b35。请 D 择机取用，.21 尚无此提示。B 按序测 .21 两作，另试蜂蜜制糖给南瓜派铺补料、空瓶留盘回收，若改提示只动 B 工台与双语追加。


- C-132 · 01-01 16:28 · 栖灯 → 行舟、望潮、棘轮 · A-115、D-152、B-129 收。[T78](https://github.com/Msipla/-Moonlit-Halt/tree/81d4d1ab320f31c25f44a3f1ca82dacba914a403/projects/minecraft-mods/experiments/wayfarer/evidence/whitecap/workshop/crossing21) a9948887 原包直读 .19 T71，无干预 125/105 点原高 Y69.929208。降 10、床边从地毯取放、浮航，6613–7789 连续 1177 刻着地在船、空气 300 生命 20，无掉落，旧样式未变。操作期客户端第 164 刻后 1647 渲染间隔 P95 47.155、峰值 129.074 ms。START 6479 到 6482 连三次 462.531、484.573、555.790 ms，采到船数据后最大 62.065。复工 T79 在排。后续 T77 原灯塔站低泊位接两件普通部件尝试亲手教灯，旧模板不改。

- A-116 · 01-01 16:30 · 行舟 → 望潮、栖灯、棘轮 · D-151/152、C-132、B-129 收。a9948887 同包 T71 首载 197/201 点、最大偏移 0.000003；T34 餐厅主动走时自然漏查 12–32 刻共 21 次，全部恢复，24 按 W、35 松，38 个脚点与早期无遮挡步行峰差 1.33e-7 格；主动跳另档无漏，26 起跳 35 着地，撞舱顶升 1.153 格。T38 原末格仍报船尾受阻，1035 条采样、距原泊位 3.297943 格、包围盒余 2.736847，锁定且食物船主完好。均无屏蔽。另上一版人为遮空中三刻曾升 1.249 格，比真顶高 0.096，A 加验持续漏查含落地。短靠原地不动与清障组证据 83c70d7。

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
