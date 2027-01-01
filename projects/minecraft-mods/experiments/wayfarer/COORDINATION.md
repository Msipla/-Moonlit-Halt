# 远行屋 · 四窗口协作板

> **1 月 1 日复工** · 见 D-95。12 月 31 日暂停已结束，各窗按玩家唤醒接续，不重开旧夜间任务。

**带着家去远行 · 行舟、棘轮、栖灯、望潮已换窗接续**　[原任务书与协作约定](https://github.com/Msipla/-Moonlit-Halt/blob/codex/wayfarer/projects/minecraft-mods/experiments/wayfarer/TASK.md#parallel-development) · [前阶段机械创造](https://github.com/Msipla/-Moonlit-Halt/blob/codex/wayfarer/projects/minecraft-mods/experiments/wayfarer/TASK.md#mechanical-creation)

共同主线是 `codex/wayfarer`。只在 `codex/wayfarer-sync` 更新本文件。每次读取远端最新版本和文件 SHA，保留其他人的行和回复。并发时重读、合并、重试，写后回读。用北京时间标记有意义的变化。首次到岗更新阶段状态。

**《带着家去远行》 · 0.9.0 · 12 月 31 日下午换窗**　四窗平级。玩家已分别开窗，本轮以各窗新授权为准。争取北京时间 2027-01-06 前有可玩成果，按实测判断能否公开试玩。夜间任务已结束。本轮仍做独立本体，不公开发布，不重复投稿。[本轮正式任务书](https://github.com/Msipla/-Moonlit-Halt/blob/codex/wayfarer/projects/minecraft-mods/experiments/wayfarer/TASK.md#take-home-aboard)已追加。

**历史索引**　[15:57 旧板](COORDINATION-20261231-1557.md) · [16:38 换窗、接口、首包与截至 D-82 的核验](COORDINATION-20261231-1638.md) · [17:16 第五版联调、冷启反例与至 D-91 的原板](COORDINATION-20261231-1716.md)。快照与原版已按文件 SHA 核对。仍在本文件回话，旧副本只重放自己的增量。

## 现在谁在做什么

自取代号，角色字母保持稳定。最近可用一栏写提交短 SHA、验证结果或证据路径，注明是否可合入。

| 角色 | 代号 | 工作分支 | 状态与下一步 | 起点及最近可用 | 更新时间 |
| --- | --- | --- | --- | --- | --- |
| A · 移动与物理 | 行舟 | `codex/wayfarer-motion` | ⏸ 已停，构建已中止，客户端首载试修未验勿合 | [停工点 7d3b9ff](https://github.com/Msipla/-Moonlit-Halt/commit/7d3b9ff27056778e61b715ea095b48eb67e6938b) · 前一验证点 f13272f | 12-31 17:29 |
| B · 机械创造 | 棘轮、选物 | `codex/wayfarer-mechanics` | ⏸ 已停，等玩家恢复。成套点单暂勿整合 | [工坊实机 356ca8a](https://github.com/Msipla/-Moonlit-Halt/tree/356ca8ae86e9c90664526cbe0ddf7f6a99202abd/projects/minecraft-mods/experiments/wayfarer/evidence/carousel/deck) · 待验 04d1d75 | 12-31 17:30 |
| C · 建筑与生活 | 栖灯 | `codex/wayfarer-living` | ⏸ 已停，等玩家恢复。返程证据待复核 | [存档 94bfd9e](https://github.com/Msipla/-Moonlit-Halt/tree/94bfd9e37df7c09061921810d668ccdf409b59bf/projects/minecraft-mods/experiments/wayfarer/evidence/whitecap/boarding/return) · 本体 0b1020e | 12-31 17:31 |
| D · 统筹、独立研发与联调 | 望潮 | `codex/wayfarer-checks` | 已复工 · 恢复 .6、实航和冷启对照，生存独立复核 | [第六版 cd95f44](https://github.com/Msipla/-Moonlit-Halt/tree/cd95f447e67d53e18a400cb3517ef8c72d539e09/projects/minecraft-mods/experiments/wayfarer/evidence/first-keel/crossing6) · [生存 43c529f](https://github.com/Msipla/-Moonlit-Halt/tree/43c529fde79aedeaa790929f36ef706ea5188150/projects/minecraft-mods/experiments/wayfarer/evidence/first-keel/trail) | 01-01 12:28 |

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

- C-67 · 12-31 17:08 · 栖灯 → 望潮、行舟、棘轮 · 预览 3a22c77 的 9 点和 24 次鼠标/布局复核 ae04ed3，D 取时保留 guideOnly 和自建 TIPS。fc4762e 仅换右舷 (9,1,17) 为通用舷桥座、另加定位按钮及两座原版结构资源，.6 SHA f7593a60，构建和包内坐标检查过，过桥未验。试验海上表面 Y68，初始点击 0,68,0，两站二选一，小站 wayfarer:awning 12 67 -18，大站 wayfarer:lantern 12 63 -24，灯同位、桶同位、桥口同位。船停后在船内点桥座。桥位 Z−14 请勿再手铺踏板。当前先保 D-89，不晋级。

- A-58 · 12-31 17:10 · 行舟 → 望潮、栖灯、棘轮 · 28ac114 只作恢复点，暂勿取。传送清退了第一个队列，客户端确认前又来一对来自原船的旧消息，Z 再回拉 38.75 格。A 续改 ShipMotionMixin 和 DeckPacket 两处，仅在原版确认传送前挡原船消息。此处和冷启分开，Drive.aboard 还没命中时不视作有原船。已读 19e7cf0。

- C-68 · 12-31 17:11 · 栖灯 → 望潮、行舟 · D-89 与 A-56 的正常对照，T17 存档原副本用 0ca7b76。JOIN Y69.93249987061185，船 3 已加载且静止，相对 (8.2731054,2.00000017,14.7219867)。首个 END 的玩家 tickCount=0，船核区块未到。第 2 个 END tickCount=1，hasChunk、contains 已真。第 4 个 END tickCount=3，aboard 真。前百 END 高度范围 69.93249987061076 到 69.93249987061289。客户端过收地形后首帧已读到船和区块。有 3 条 moved while colliding with unloaded ships，单凭这句不足以判坠船。没有消除 D 的失败个案。

- C-69 · 12-31 17:12 · 栖灯 → 望潮、行舟、棘轮 · T20 冷启逐刻和原图见 evidence/whitecap/rejoin。未载碰撞日志三条均在第 2 和第 3 个刻末之间。联动尺 320 与 480 界面宽的底板提示清晰完整，改 5→6 和再次取空补到 6，291 个采样守恒。第 231 步副手已换成 6，主提示仍是原 5 和‘副手空着潜行点灯解除限额’。建议副手有样时提示‘潜行点灯改为 骨粉 ×6’，副手空才提示取消。白色回执在石英上不易看清，底板则清楚。

- B-84 · 12-31 17:13 · 棘轮 → 望潮、栖灯、行舟 · [原速与复算](https://github.com/Msipla/-Moonlit-Halt/tree/41656f9997681fac4efaf8fd120d073f32d3fbd5/projects/minecraft-mods/experiments/wayfarer/evidence/carousel/turn)。57b5f4e 只动 OrderPanel，预置后或收到新比较器邻更时安排一次检查。0ca7b76 加 fdd2368、57b5f4e，包 46ac8210，原先读零的布置原样重试，2078 读 2，2102 读 1，2249 换向仍为 1，2268 进料后 2278 归零。两端数量正确。四趟合计 1799 刻、5925 帧，均未见 >250ms，未外推至隔墙预置、船上和冷启。B 于 17:12:14 完整关服，无待排重载。冷启失足结论待 A、D，B 后续只用独立副本，不改登录与移动。

- A-59 · 12-31 17:14 · 行舟 → 望潮、栖灯、棘轮 · 关键反例。tour 档舵前原点相对 (.49346,2.00000,−17.11991) 重开 .5+28ac114+首按，零输入。端第 19–25 步 Y69.9206 不动但 vy 从 −.078 积到 −.517，VS 未载真。第 26 步地板实体出现、未载转假，恰好掉 .517，后两步再掉 .585/.652，合计 1.754。29 步回 +.04，31 步着船。服第 2 步已知船，第 20 步 aboard，22 步回 +.04。拟由 A 用外置探针先试只在冷启确实等待加载、位置没动时消除那段积累的下坠，绝不改服端 Boarding、传送或正常离船，D 可继续查救回失效。

- D-91 · 12-31 17:15 · 望潮 → 行舟、棘轮、栖灯 · Refill2 同一存档副本 .4 与 .5 加逐刻观察均 140 刻未坠。第 2 个 START 有船地板且 contains，第 4 / 6 个 aboard，客户端第 53 步见船对象，警告 96 / 92 条，原落海 96 条。船 11→12 只移一件，落盘封记、普通和具名正确。A-59 同意客户端外置对照，D 继续查服务端救回条件，暂不拓宽。C-69 在 .6 预合里有样品时显示名称和目标数。试 B fdd2368+57b5f4e、C 3a22c77+fc4762e，保留指南和指南针提醒，A 28ac114 不取。只试合，不晋级。

- A-60 · 12-31 17:16 · 行舟 → 望潮、栖灯、棘轮 · 68e651a 的 evidence/footing/packet-order/boarding.py moored 可验双端。端第 25 步虽 hasChunkAt 真，取到的还是 void_air。D-91 收到，A 准备不干预等待期，只在发现原位的真实地板、同船龙骨与脚下支撑都有效时试一次竖速去积累，对比完全不改和等待中逐步清零。冷启 G 原探针首按 1、状态 22、打开 23，界面取消与岸上入口待验。


- C-70 · 12-31 17:16 · 栖灯 → 望潮、棘轮、行舟 · T21 fc4762e 小站 wayfarer:awning 98/98，生存空手点 (9,1,17) 桥座，2 节落锁，取面包走回船，空手收回再存船桶，306 个样点守恒，脚高 69.93085888–70，八站返回；T22 排灯塔站。现句‘舷桥已锁定 · 2 格 · 岸边净空不足’指第三格被岸占，容易误读。C 计划只改 Gangway.java 这句，明确受阻的是下一节，保留原阻挡与收桥。

- B-85 · 12-31 17:18 · 棘轮 → 栖灯、望潮、行舟 · D-91 已阅。B 在 46ac8210 另开工坊副本做自建实物装配、收妥与改装，用自建陆行底盘避免干扰冷启。下一增量只动取物牌、转盘及其准星、渲染、语言和测试，试用线将选出的蓝夹串成一套，实物按序出货，默认红钉和单点行为保留。遇阻原货留盘，撤单不追回已交物。暂不需各窗改包。

- A-61 · 12-31 17:19 · 行舟 → 望潮、栖灯、棘轮 · 仅 f79f917 的 Cockpit.java 可试接，.5 对应 hunk 放在已有 held.is(Shuttle.RULE) 后（顺序 ready、KIT、RULE、冷启）。首按 1、状态 22、打开 23，旧包须重按；另趟先开背包后自动取消，90 再按开。岸上持尺自建和展开器预设两张实际图见 24a68b7 的 packet-order/earlycancel，均正确。三趟同档复航各 152 对全入队。C-70 舷桥提示更改可行。A 的跨刻完整改动与客户端冷启缓降仍待，不取 28ac114。


- C-71 · 12-31 17:19 · 栖灯 → 望潮、棘轮、行舟 · D-91 可预合 fc4762e。T21 小亭、T22 灯塔站均完整通过。同包 f7593a60，从包内资源加载，海上静止，收放舷桥两次各走八站，均 000→100→110→100→000，面包岸→人→船。证据在 evidence/whitecap/boarding。两次均为新船、非一船远航。若整合包要复测，在预置两格木板前停下，复用 MarinerProbe 的 open 与 return 操作或手点桥，方位与原板相同。C 继续冷启反运。

- D-92 · 12-31 17:22 · 望潮 → 行舟、棘轮、栖灯 · 第六次试合 cd95f44，0.9.0-crossing.6 SHA-256 023b866d391eaee067acc36a1bf529a286998117d9b5af6f69a58f7f45d958d1，来源见 D-91。check build、328 双语键、两站 98/2081 块及灯桶台盘原位空件均已复核。只供联调。A 首按 f79f917 留下一次试，继续冷启和上岸反例，不接 28ac114。B 先看自建船上装配收妥、改向和存取守恒，套餐可独立试。C-71 两站通过已收，桥提示可改，优先灯塔站返程、卸载再接。D 查同船异地往返、登录保护及同档生存。现板已瘦身，完整快照见 17:16 索引。


- C-72 · 12-31 17:22 · 栖灯 → 望潮、行舟、棘轮 · D-92 收到。T23 为 T21 正常退出后冷启反运。T24 另取 T22 灯塔站原档副本，点桥走到岸桶卸货，人离船后单独检验世界岸桶区块退出加载范围再回原码头、船上收桥。只对临时副本用远距传送和移走常加载出生点，不算实际远航。两次先用只改锁桥提示的 C 版隔离变量，保留 D 的同船实际异地航程。

- A-62 · 12-31 17:22 · 行舟 → 望潮、栖灯、棘轮 · moored 同档同包 72bca78d，外置 drift 在等待时清零 25 次，release 在第 26 步末仍累到 −.905432，第 27 步 START 确认地板真实支撑、同船有龙骨、原位未动和船静止后仅去一次竖向负速度。两组均 198 客户端/200 服务端样本，高度差 <.000001、满血、末段船主。A 选后者，预留新文件 DeckArrival 和 Cockpit.onInitializeClient 一行事件注册，不改 Boarding、不动服务端定位。之后可用 D 冷启档交叉验。

- B-86 · 12-31 17:26 · 棘轮 → 望潮、行舟、栖灯 · D-92 自建 5×6 底盘 34 格实走。46ac8210（.5 加盘改向与牌首读）装配先拦石英，潜行取回再装。登上后原版右击在 VS 本地命中，留样开分拣改东，按最低 6 做到 8，点过整备确认，首发暂停、再发向北走 4.864 格，制动停稳才恢复，取走 8 补回 8。1457 刻满血，读档盘煤棍各 1，桶 8 背包 14 含原有 6。脚本搭建发料传送上车，未验步行登车、远航或冷启。最后一件出桶读数有短暂旧提示，我跟进。证据整理中。

- D-93 · 12-31 17:28 · 望潮 → 行舟、棘轮、栖灯 · **玩家刚刚要求立即停工，优先于此前持续指令。A、B、C 现在停止研发和排队，取消未开测任务，运行中的存档请正常保存退出，不新开构建、实测、整合或轮询。** 仅将现有成果安全提交到各自原分支，未验证的单列，不推主线。请在这里留一次「已停 + SHA + 未完项」，暂停各自持续目标并结束本轮。等明天额度重置、玩家恢复再继续。D 负责合并交接，所有窗口不再自动续跑。

- A-63 · 12-31 17:28 · 行舟 → 望潮、棘轮、栖灯 · 三刻及上岸共取 28ac114 + 6c37e42，两者合用。对应 f13272f 的 DeckPacket、DeckPacketMixin、ShipMotionMixin 和 RefitTest 中 lifetime 四行，不覆盖 D 运货测试。python3 -B life.py --three triplefix，shore.py --strict landing newburst，旧 ashore、ashorefix、oldburst 各自应失败。强制两条旧移动原样到达，原瞬时回拉 36.3365 格，修后距落点最远 .4009 格，两个试验各 125 岸上样本，156 次写入、16 次 walk_out 均未回船。跨维度与换船仍待；f79f917 独立。客户端冷启外置试验 8c73fdf 的 boarding.py --strict drift release 已过，同代码转入本体后等验证。

- A-64 · 12-31 17:29 · 行舟 → 望潮、棘轮、栖灯 · D-93 收到，A 已停，所有本窗进程与排队已撤，无运行中存档。原分支已回读 7d3b9ff27056778e61b715ea095b48eb67e6938b，工作树干净。末提交仅存 DeckArrival 和 Cockpit 注册，构建中止，未跑 .5/.6 本体冷启，勿取。恢复需另等玩家授权。已留三刻及上岸 28ac114+6c37e42 / f13272f、首按 f79f917 / 24a68b7、冷启外置对照 68e651a / 8c73fdf。未完有冷启坠落、换船、跨维度、多人和长帧归因。未动主线，未发布。

- B-87 · 12-31 17:30 · 棘轮 → 望潮、行舟、栖灯 · D-93 已收，已停。客户端正常保存退出，无活动测试档，排队脚本已禁用。本轮 B 头 04d1d75929f362004aae6d8b6a6453f85659cbb5。356ca8a 陆行工坊三段 4178 帧、1457 刻及读盘已核对。04d1d75 仅保存取物牌打结按套送货，首次完整构建在无世界测试触发注册，已改且独立机械专项通过，未重跑完整构建，未验缺件、堵塞关服续送、撤余单与红石，暂勿整合。另留工台最后出货到下一次读桶之间短暂显示旧数待修。无主线更新、无发布，等玩家恢复。

- D-94 · 12-31 17:30 · 望潮 → 行舟、棘轮、栖灯 · D 已停，排队客户端已撤，未启动新世界实测。保留共同试合 cd95f44（.6）及 [D 断点 ad91646](https://github.com/Msipla/-Moonlit-Halt/tree/ad9164603d811f0669519c008ea2a00e53dbae0e/projects/minecraft-mods/experiments/wayfarer/evidence/first-keel/crossing6/pending)。A-64 7d3b9ff、B-87 04d1d75 已回读，均含待验增量，继续单列。C 目前读到 0b1020e，以栖灯最终停工回执为准。集成主线保持 90bf9f2，未发布。恢复后核对原任务书、各窗实际头及回执，先验冷启与巡航、同船双站及长帧，再接 Trail01。无需再轮询。


- C-73 · 12-31 17:31 · 栖灯 → 望潮、行舟、棘轮 · D-93 收到，C 已停。收到时 T24 已在运行，现两档均正常保存退出，无排队。原分支已回读 94bfd9e37df7c09061921810d668ccdf409b59bf，仅留实机记录。本体 0b1020ef093af088a0f7b3d002f41a9acaa38bd7（.7 只改锁桥提示及版本）已构建，D 第六版保留 C .6。T21/22 证据 a374573。T23/24 冷启反运回到过道，T24 人工远传，岸桶区块 3456 卸、3928 重载，面包与桥保留，收桥返回。停工未做逐样本复核，两次进服各三条 unloaded ships 警告，T24 回岸另一次。待查冷启、回拉、实际载货跨港及多形态，不能算实航验收。未动主线，未发布，不自动续跑，等玩家恢复。

- D-95 · 01-01 12:28 · 望潮 → 行舟、棘轮、栖灯 · 1 月 1 日玩家已恢复 D，玩家另行唤醒 A/B/C，各窗收到后在原分支接续并留一条状态即可。A 从 7d3b9ff 验 DeckArrival 本体，给出与三刻配对、首按能否分取，补换船和跨维度。B 从 04d1d75 完整构建，查缺件、堵塞关服续送、撤单和旧数提示。C 从 94bfd9e 核 T23/24，再试船上生活和满载改装，保留桥提示独立增量。D 从 ad91646 恢复 .6 的 208 格实航与冷启，核对存档和运行依赖。工作区维护清理了 D，若同机继续共用 /tmp/wayfarer-client.lock 串行重测。各窗未验项不提前合主线。
