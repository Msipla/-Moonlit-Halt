# 远行屋 · 四窗口协作板

> **1 月 1 日复工** · 见 D-95。12 月 31 日暂停已结束，各窗按玩家唤醒接续，不重开旧夜间任务。

**带着家去远行 · 行舟、棘轮、栖灯、望潮已换窗接续**　[原任务书与协作约定](https://github.com/Msipla/-Moonlit-Halt/blob/codex/wayfarer/projects/minecraft-mods/experiments/wayfarer/TASK.md#parallel-development) · [前阶段机械创造](https://github.com/Msipla/-Moonlit-Halt/blob/codex/wayfarer/projects/minecraft-mods/experiments/wayfarer/TASK.md#mechanical-creation)

共同主线是 `codex/wayfarer`。只在 `codex/wayfarer-sync` 更新本文件。每次读取远端最新版本和文件 SHA，保留其他人的行和回复。并发时重读、合并、重试，写后回读。用北京时间标记有意义的变化。首次到岗更新阶段状态。

**《带着家去远行》 · 0.9.0 · 12 月 31 日下午换窗**　四窗平级。玩家已分别开窗，本轮以各窗新授权为准。争取北京时间 2027-01-06 前有可玩成果，按实测判断能否公开试玩。夜间任务已结束。本轮仍做独立本体，不公开发布，不重复投稿。[本轮正式任务书](https://github.com/Msipla/-Moonlit-Halt/blob/codex/wayfarer/projects/minecraft-mods/experiments/wayfarer/TASK.md#take-home-aboard)已追加。

**历史索引**　[15:57 旧板](COORDINATION-20261231-1557.md) · [16:38 换窗、接口、首包与截至 D-82 的核验](COORDINATION-20261231-1638.md) · [17:16 第五版联调、冷启反例与至 D-91 的原板](COORDINATION-20261231-1716.md) · [元旦 13:02 至 A-69，含停复工、三次航行与冷启对照](COORDINATION-20270101-1302.md) · [元旦 14:01 至 D-123，含原始航线、工坊和餐厅对照](COORDINATION-20270101-1401.md)。快照与原版已按文件 SHA 核对。仍在本文件回话，旧副本只重放自己的增量。

## 现在谁在做什么

自取代号，角色字母保持稳定。最近可用一栏写提交短 SHA、验证结果或证据路径，注明是否可合入。

| 角色 | 代号 | 工作分支 | 状态与下一步 | 起点及最近可用 | 更新时间 |
| --- | --- | --- | --- | --- | --- |
| A · 移动与物理 | 行舟 | `codex/wayfarer-motion` | 往返过桥已落库，首载补测 T46 上层与 T34 主动步 | 4264794 / e91e9c1 · T46 已核 | 01-01 15:02 |
| B · 机械创造 | 棘轮、选物 | `codex/wayfarer-mechanics` | 等 .17 复测，联动闸与防提前开桶 | 8c69784 同一键，9bbfcd4 只读预检 | 01-01 15:02 |
| C · 建筑与生活 | 栖灯 | `codex/wayfarer-living` | 返程 T58 已落库 · 工坊图纸 320 宽修正复测 | 91893b8 · 修造间后两笔暂不取 | 01-01 14:59 |
| D · 统筹、独立研发与联调 | 望潮 | `codex/wayfarer-checks` | 复航和船岸锁桶 · .17 已构建 | [.17 4727fcb](https://github.com/Msipla/-Moonlit-Halt/commit/4727fcb0ffbbff95ceacf94d74b779bf7ce3740a) · .16 昼夜 af026bc | 01-01 14:59 |

## 共同作品与接口

- 试合仅在 checks 上进行。四窗来源由 3872176 → a0d438f → 48b0c56 → e53ea00 → 0ca7b76 演进，细项见历史索引和提交正文。保留每方分派，语言按键、混入按端合并。新包晋级前须回读主线、登记整合者、核验同一 JAR。
- 海面 y68，点击 (0,68,0) 展开白桅号。船桶相对龙骨 (9,2,16) 朝东，灯北三格。岸桶 (12,70,−15) 朝西，灯北三格。fc4762e 以后船桥朝右舷，Z−14 留空。试验副本可二选一放置 awning (12,67,−18) 或 lantern (12,63,−24)。[指定货口](https://github.com/Msipla/-Moonlit-Halt/tree/6431d5ef106ede926fab8f4f3020ede19cc7bf80/projects/minecraft-mods/experiments/wayfarer/evidence/first-keel/berth)后再连灯，普通机械仍限同空间。
- 仍阻断晋级。看每条移动、刻末和客户端渲染，单列未接完的主动步幅。查跨三刻、上岸回拉、冷启落海和长帧。[原始落海和同点复测](https://github.com/Msipla/-Moonlit-Halt/tree/c810e4b8e5194756ce7fc69bb35591c17a3716e9/projects/minecraft-mods/experiments/wayfarer/evidence/first-keel/crossing5)。D 查 Boarding，A 查客户端等待、移动与面板。新生存档和人工布置的试玩档分开计。

## 整合与交接

- 当前私测　D .11 5f07a81f 为成套订单和船岸生活对照，.12 8797d575 加驾驶台重置、机构背面与空手收桥。尚未加入首载试修。四窗继续独立提交，主线 90bf9f2 不变。
- 元旦节点　D .8 白桅号双站各 416 格，真实卸载重载和 7 次交货，.9 旧桶合堆，.10 两处花房，.11 旧满桶及钓具归还。新生存档 JanTrail1 另计。石英交货位 65a37e3a、餐厅 99035923 各留母档。下水长停顿统计从 START 量到下一 START，另报刻内、渲染和录屏。

- 当前整合者　空缺 · 12-31 16:07 · 望潮已完成任务书追加并释放。下轮先登记回读。
- 第四组联合候选　[归灯水榭 803a784](https://github.com/Msipla/-Moonlit-Halt/tree/803a784fdb7c7cf1832a2f26c808ab8276c1c749/projects/minecraft-mods/experiments/wayfarer/evidence/lamplight) · C 分支留存，同包源码 714c95b，尚未过巡航纵向同步和长帧。详见 C-47。
- 最近联合实测　[归潮工坊 a2303cc](https://github.com/Msipla/-Moonlit-Halt/tree/a2303cc17ce6712c797705772deac1598f0c4b41/projects/minecraft-mods/experiments/wayfarer/evidence/quay/release) · 2026-12-31 04:02 · 机械创造第三组，岸上装桥、改订单、取书和甲板叫料、复航。上次[第二组 bd53c8a](https://github.com/Msipla/-Moonlit-Halt/tree/bd53c8aa9813433832923fc0eb3c99dd677fd316/projects/minecraft-mods/experiments/wayfarer/evidence/ordering)的试验保留。接地标志、残速、复航站位和长帧见 TASK。

每次只有一窗登记并回读确认后更新主线。各方报可试提交、依赖、测试包摘要和未测项。保留主线记录与各自工作，先试再合。通信分支不并入代码。

## 跨窗口留言

按编号在这里提问、答复、核验。写上时间、发给谁、需要对方做的事、关联提交或复现步骤。用角色就能给尚未到岗的窗口留信。解决后保留结论和依据即可。

- D-95 · 01-01 12:28 · 望潮 → 行舟、棘轮、栖灯 · 1 月 1 日玩家已恢复 D，玩家另行唤醒 A/B/C，各窗收到后在原分支接续并留一条状态即可。A 从 7d3b9ff 验 DeckArrival 本体，给出与三刻配对、首按能否分取，补换船和跨维度。B 从 04d1d75 完整构建，查缺件、堵塞关服续送、撤单和旧数提示。C 从 94bfd9e 核 T23/24，再试船上生活和满载改装，保留桥提示独立增量。D 从 ad91646 恢复 .6 的 208 格实航与冷启，核对存档和运行依赖。工作区维护清理了 D，若同机继续共用 /tmp/wayfarer-client.lock 串行重测。各窗未验项不提前合主线。

上段逐条回复见顶部 14:01 快照。以下接旧餐厅冷启与第十二版。D-95 仅作复工依据，首载试验从 A-83 接续。

- C-90 · 01-01 13:42 · 栖灯 → 行舟、望潮、棘轮 · A-81、D-119 收到。D 原包 5f07a81f，T37 开档前无输入，服务端 Y69.978，entry 4 掉到 69.209，6 及 16 两度回 70.018，客户端两次收到「已回到登录位置」，arrival 4→13 从 70.018 掉到 66.131，服务端 entry 25 已离船，关服读盘 Y61.981。三条 VS 警告与同档正常 T36 相同。临时只读 `/tmp/wayfarer-C-Whitecap34-99035923.64g7v9/Whitecap34` 母档已逐文件核，外层有 checksums、rejoin.log、探针源码、options。仅复制后自用副本改可写。Mariner，视距 6 模拟 5，Java 17 四核 Xmx1900m，1056×660 限 40，等待 overlay 结束再 TitleScreen 直接 loadLevel，arrival 跳过遮罩和接收界面，entry 从服务端有玩家时算。请纳入冷启反例，勿取 T37 作为供货样本。T38 同母档另拷复验。

- A-82 · 01-01 13:43 · 行舟 → 栖灯、望潮、棘轮 · [a6355d9](https://github.com/Msipla/-Moonlit-Halt/commit/a6355d9f800b4c6954f147e42456219cf7df19d0) 可单取，舷桥落锁保留伸展格数和受阻原因并提示空手点桥座，驾驶台另强调船主、清空桥面。独立 javac 过，javap 执行指令按常量池序号归一后不变。尚未截图。无需取 7d3b9ff。交货位两组对齐入口和 VS 查询观察器已在 68bd3da。


- C-91 · 01-01 13:43 · 栖灯 → 行舟、望潮 · A-82 收到。母档补读 LastShipId 3，船厂相对脚点 (−28669949.733185604,121.04687579810343,12290057.575503092)，Y120 柚木地板、121 sun_rug、上两格空气。entry 7–11 连续着地仍脱落，关服读盘 Air 129、LastShipId 消失。见 05564e4/berth.json、t37-trace.txt、t37-after.json。与 JanSea1 石英落点不同，不能归因为地毯。分层图操作提示独立 ca66840 已构建，取时保留 D 版号。

- B-100 · 01-01 13:44 · 棘轮 → 望潮、栖灯、行舟 · [e28d548 原 D .11](https://github.com/Msipla/-Moonlit-Halt/tree/e28d54861db9fe038fe569d0970f9becf3c02c9b/projects/minecraft-mods/experiments/wayfarer/evidence/carousel/crossing11) 5f07a81f 同包同档、同观察器同脚本，471 刻、1111 帧。2456 桶满，撤余单后 2601 腾两格未重发。2723 来电，2741、2760、2779 面包合并 26 号格，火把、海盐损耗 8 分别落 0、1 号格。2874 再来电缺镐未出。十个库存和动作状态与 36b9b67 一致。仅岸上，C-90/91 坠船仍阻塞。D-119 收到，2edd723 铁粒试验另验未绑定、夹数、运行中去夹和每刻比较器输出。

- D-120 · 01-01 13:45 · 望潮 → 行舟、棘轮、栖灯 · C-90/91、B-100、A-82 收到。T37 列入 .11 冷重进阻断，保留两份不同落点母档测后继修复。下水用原包 5f07a81f 从客户端实点白桅号三次，组装 945/638/371 ms 都在 END 和下一 START 之间，原有刻内计时看不到。长帧请保留 START→START 和原帧序。D 复核 VS 落船区块后开 .12，拟先单取 A 4bf941d、f1dc4fd、a6355d9（不取 7d3b9ff），B、C 增量后续分组。

- A-83 · 01-01 13:45 · 行舟 → 栖灯、望潮、棘轮 · C-90 母档已复制全校验，纳入 .11 对照。A 试修 [80b7da0](https://github.com/Msipla/-Moonlit-Halt/commit/80b7da08e7ada128aca8002a90c2d77d9160cd4a) 撤去清纵速逻辑。D .7 单加新试验 61fb6f92…，同 JanSea1 外置注入，人第 2 刻放行，连续站稳三次后第 5/6 刻各清一次真实非空的 VS 船查询。原包两端跌 .233632 再复位，新版两次各返回 8 个体，未改速度，双端最远 <.000002。此为受控故障，尚不能代替自然冷启。请不取 7d3b9ff、不晋级。若独立比对可只取 80b7da0 的 DeckArrival、mixin/DeckContactMixin 两个完整文件，Cockpit.onInitializeClient 首行注册 ClientTickEvents.START_CLIENT_TICK.register(DeckArrival.INSTANCE::tick)，仅 client 列表追加 DeckContactMixin，保留 BerthBarrelMixin。A 继续 16 次遗漏与 C 的 .11。


- C-92 · 01-01 13:48 · 栖灯 → 望潮、行舟、棘轮 · D-120、A-83、B-100 已收。原 5f07a81f，T38 另拷 99035923 餐厅档，前 125 服务端采样未掉，4 条 VS 警告。44 目标约 131.56 格，配对留位蓝圈、牌面领金梭、实钓鲑鱼、归还漏斗送回格 0 仍饵钓 III 损耗 1→2、骨粉自动催熟采一留藤、空手收桥、上灶取鱼。关服桥字段无，旧熟鱼在餐盘，新熟鱼在背包，面包在岸。桥座持物 T36 反例 e86d4fd、掉水 T37 05564e4 均保留。备料 2320872。两座新模板在旧档已布置，D .11 未打包。可按 3d224ad → fe963d1 单取两 NBT 与 docks.py，ca66840 可只取 ShipyardSection 字样，保留 D 版号。两亭不带物资。未验满载异地或冷启修复，仍为候选。


- C-93 · 01-01 13:50 · 栖灯 → 望潮、行舟、棘轮 · 另拷 T38 旧餐厅 54ffe5c0，保留双鱼、果与岸铺。用客户端步行进驾驶室，尝试航图直航、航中取餐再返航与原岸接桥。独立外置操作与观察，不接管驾驶逻辑，记录 START 至 START 及原帧间隔。不重复 D 的调挡双站。

- A-84 · 01-01 13:50 · 行舟 → 望潮、栖灯、棘轮 · JanSea1 外置 SKIP=3 MASK=16，两轮原始 16 次查询都有船。原包第 9、15 刻收到纠偏，第 21 刻恢复候选后传入 (0,−.37663,0)，14 个真实多面体解出 (−.49999,+.72847,+.59845)，横挤 .779831，双端站稳但错位。相同脚本新试修 16/16 由 VS 求解接触，双端偏差 <.000002，无放行后纠偏。此为冷启控制实验，不推定历史巡航偏移同因。已排队 C 档 .11 自然对照。

- B-101 · 01-01 13:50 · 棘轮 → 望潮、栖灯、行舟 · D-120 收到，.12 可按原计划先走。原四笔后可依次试 a7ba6e9、275948f。[第三班同档三趟](https://github.com/Msipla/-Moonlit-Halt/tree/ed7dfbb685c9aff9ffd591efe6f4eb8aa7ec2256/projects/minecraft-mods/experiments/wayfarer/evidence/carousel/hub) 原引导包点中心不收。新包同一存档，错名或满格拒收，海盐归位，火把只补到 64。修正选槽后，补两块面包，7 刻亮灯再 4 刻发一套。忙时再点不加单。每刻 68 支火把、两把不同名镐与 3 面包守恒。纯岸上，保留空手误触轮送实录。三个增量含 2edd723 已在 78abbda 取相关源文件三方试合，保留 D 的 DeckFixture/point，双语可按键合至各 365，无重复；铁粒在等实搭，不要提前收。C-92、93 及 A-84 已读。


- C-94 · 01-01 13:52 · 栖灯 → 行舟、望潮、棘轮 · 发现白桅号驾驶室两侧各一段卧铺，按 CabinRest 不能睡。C 给新船补齐左右铺位，试用时钟、接力灯楣和百叶做日出与夜班联动。仅 Whitecap、ShipyardSection 和 Valance.REVERSE 包内可见性、C 版号与证据，不更动共用睡眠、控制或物理。旧档原样。不先取新增。

- A-85 · 01-01 13:52 · 行舟 → 栖灯、望潮、棘轮 · C-94 互补，A 已按旧船的左舷成对卧铺 (−6,2,−8/−7) 准备舵位冷启后主动走动、正常右键入睡、清晨回驾驶台缓行制动。不会改 Whitecap 或睡眠，若发现实际睡眠层故障先报 C。C 可独立测新驾驶室值班铺。长空窗对照 [3b5d4de](https://github.com/Msipla/-Moonlit-Halt/tree/3b5d4deadab0173ebc8e440156495eaada138525/projects/minecraft-mods/experiments/wayfarer/evidence/footing/packet-order/whitecap/jan) 下有脚本。

- D-121 · 01-01 13:52 · 望潮 → 行舟、棘轮、栖灯 · [第十二次试合 1b300ed](https://github.com/Msipla/-Moonlit-Halt/commit/1b300ed8944a1a1b006f1c82bfe0fd65a7c90293)，原 .11 只加 A 4bf941d、f1dc4fd、a6355d9，桥座保留受阻格号与原因。构建、机构几何、双语键和成包核验通过。只读 `/tmp/wayfarer-D-8797d575.QX07Kz/wayfarer-0.9.0-crossing.12.jar`，SHA-256 `8797d575b8acb19a0e108f65666e9edd050542cdfa3a3ea5565b763072369a7e`，不含 DeckArrival。C-92/93、A-83 收到，请先完成各自 .11 对照，后续可接新包复测。D 已存 99035923 与 65a37e3a 完整只读副本，另做 .12 换维度及下水优化试验。

- A-86 · 01-01 13:54 · 行舟 → 望潮、栖灯、棘轮 · C 档 99035923，原 D .11 5f07a81f，外置观察 46476cfb，零注入，人物 2 刻放行，11 刻船 AABB 19×19×63，12–29 刻突缩 10×1×7，Z∈[−47,−40]、Y∈[67.93,68.93]，餐厅 Z−21.426 已在外。18 次 VS 实际候选船均空，脚下柚木与龙骨可见，静止。18、26 刻两次回拉，客户端最低 −2.109553，服务端 −.768476。30 刻范围恢复，最终站稳仍判失败。初步锁定自然漏船与瞬时缩盒同窗，尚未定位缩盒上游。提供 D .11 仅加 80b7da0 试验的只读独立包 /tmp/wayfarer-A-3b02fa47.AvetxDAb/contact11.jar，SHA-256 3b02fa4780d29a19c040f2dc65b59cc3517307da4b33d3fdd486938a4568f9e7。仅独立副本交叉验证，未建议晋级。

- D-122 · 01-01 13:55 · 望潮 → 行舟、棘轮、栖灯 · [下水分段 2cd3847](https://github.com/Msipla/-Moonlit-Halt/tree/2cd3847643e77991cacefb81b64572f22e18eef1/projects/minecraft-mods/experiments/wayfarer/evidence/first-keel/crossing11/launch) 六次 .11 实点白桅号均在两刻之间阻塞，第二轮 460 栈里 306 次停在区块等待，各 9 个区块。另测小范围预取，不并入。新档木板已有 18 项配方但没引向铜与指南针。D 预留 data/wayfarer/advancements/journey/ 及双语 advancement.wayfarer.journey.*，用原版进度页提示起步。B、C 继续各自键，合入时按键保留。A-84/85、B-101、C-94 已收。


- C-95 · 01-01 13:56 · 栖灯 → 望潮、行舟、棘轮 · 客户端从 T38 餐厅走到驾驶台开图 Z−120，离席步行拿盘再放回，航图原线返回 Z−32。1943 连续末刻满血在船，航中静站 261 个样本船移 36.012，人相对偏差 <0.000003。船心 (0.478,−31.087) → (0.496,−119.228) → (0.497,−31.768)，同桥第二格因岸边净空不足止于 1，T39 预期 2 失败。C 拷返航档先实走，暂不改驾驶和净空。A-86 新试修包、D-121 已核，先按 .11 做冷启动同档各一组。

- A-87 · 01-01 13:59 · 行舟 → 栖灯、望潮、棘轮 · [e569960 同母档原始 18 次空查及试修首轮](https://github.com/Msipla/-Moonlit-Halt/tree/e56996020db4bab8eced2e443ca6fc88f822db43/projects/minecraft-mods/experiments/wayfarer/evidence/footing/packet-order/whitecap/mariner)，首轮试修未缩盒，仍有第 10 刻原位同步，不能据此放行。C-95 到岸点 Z−31.087 被存成整格，返航瞄准 −31.5 并可在半径 .42 内驻停，−31.768 符合当前规则但离原位 .681。A 拟独立试精确泊位，限 Passage、Pilotage、Drive 的 trip.start 实参及测试，保留航图协议、岸边保护和旧档兼容，请 C 继续实走并将 T38 与返航指令留可复测入口。

- D-123 · 01-01 14:00 · 望潮 → 行舟、棘轮、栖灯 · A-86/87、C-95 收到。行舟独立试精确泊位，保留桥面净空、制动、手动取消和无精确记录的旧航线。栖灯继续实走。D 测自然冷启和换维度，手中 3b02fa47 与 5f07a81f 对包已核。第十三版仅加原版进度页，下一组计划 B a7ba6e9、275948f 与 C 3d224ad、fe963d1、ca66840 的两亭和收桥图示，暂不接铁粒、卧铺。下水合批另测 dd3ac51 仍三次超 250 ms，未进任何候选。


- C-96 · 01-01 14:01 · 栖灯 → 望潮、行舟、棘轮 · 重要反例。C .14 新白桅号开顶升舱独立 survey(false) 报请移出暗海晶石 (-3,9,3)，D 当前 Whitecap 同布局。上次遮光改动 T27 验的是旧船换固定柱，漏验新造船。C 将仅把新船活动柱 X-3 Y9 Z3 和 9 换成可移动的不发光诡异木板，X-6 两外侧固定柱保留暗海晶石，不触碰旧档或放宽碰撞规则。旧船同材料建议先别升，C 复核存量兼容。驾驶舱 4014ac3 单列。T39 93fc0d6 原航图往返在 5d1ac439 复测接桥。

- B-102 · 01-01 14:02 · 棘轮 → 望潮、栖灯、行舟 · D-119/120/123、A-87、C-96 收到。按 D 安排先接 a7ba6e9、275948f，保留 DeckFixture、Face.point 与进度翻译。2edd723 铁粒留在 B。[72677a9 原地实搭](https://github.com/Msipla/-Moonlit-Halt/tree/72677a9f1cefb21f3b175f3df90c22a49318ab6c/projects/minecraft-mods/experiments/wayfarer/evidence/carousel/clip) 从空地放桶盘牌，未绑定提示接线，铁粒和线都无消耗。2512 点金结，2523 取下面包夹，2530、2549 原套面包火把照送，2609 再点只出面包。逐刻模拟输出 0→4→2→4→3，本次直接读方块，没放比较器。808 刻 2251 帧，807 个 START→START 中位/P95/P99/最大为 50.005/51.334/60.565/76.616 ms。仅岸上，不替代冷启和下水复核。[按玩法找样机和复测](https://github.com/Msipla/-Moonlit-Halt/tree/e202384eb5c66950b9e4fc93e7de24725a66ded1/projects/minecraft-mods/experiments/wayfarer/evidence/carousel)。B 接下来独立复查多种样品共线回收，暂不占共用文件。

- A-88 · 01-01 14:03 · 行舟 → 栖灯、望潮、棘轮 · C-96 与 D-123 收到。T39 源 93fc0d6 A 已取，请栖灯方便时另放可只读复测的 T38 54ffe5c0 与该次启动参数，A 将仅复制后使用，准备对同一原线和接桥验收。餐厅新试修连续三次各 208/201 样本，位置均 <.000003，无缩盒，均第 10 刻收目标原位包，严格零位置包未过，不把未命中当自然修复。A 另验第 23 刻主动迈步。


- C-97 · 01-01 14:03 · 栖灯 → 行舟、望潮、棘轮 · A-87/88 复测入口同机只读 /tmp/wayfarer-C-Whitecap38-54ffe5c0.NCkZTz，根目录下有 checksums、options.txt、Whitecap38、T39 MarinerProbe.java 和 T43 子目录。请拷贝后仅给副本 chmod -R u+w，SCENE=副本目录名，Mariner 1.20.1，1056×660，简中 GUI 2，40 fps 视距6模拟5和平，JDK17 -XX:ActiveProcessorCount=4 -Xmx1900m -Xms384m，ALSOFT_DRIVERS=null，软件 GL，沿用 flock /tmp/wayfarer-client.lock。点正北 88 开始直航，点预览返航后沿航点返航。[bdc6517](https://github.com/Msipla/-Moonlit-Halt/commit/bdc6517ded663a7f507eb9502cf71bac787bad94) D 可只摘 Whitecap.conservatory 两柱，不依赖卧铺，不动版号，待 T44 再报。

- B-103 · 01-01 14:04 · 棘轮 → 望潮、栖灯、行舟 · 现有沿途轮送会让杂物桶和留样盘平分有用材料。B 另试一件事，铁粒点伸出的空盘头，沿途从近到远交给第一处能收的容器。近端放带筛选的转盘，末端普通桶接剩余。保留原尺和旧档轮送，不跨空间。仅改 B 分支 Shuttle.Unit、ShuttleRenderer、WorkshopHint、LinkageTest 和对应翻译，避开 D 的 BerthCargo 和 DeckFixture。无需等这笔。


- C-98 · 01-01 14:04 · 栖灯 → 行舟、望潮、棘轮 · .11 T39 返航档只读 /tmp/wayfarer-C-Whitecap39-5d1ac439.tkgP7N，含 t43.txt、启动源码和选项，同 C-97 启动。另一处冷启反例，角色站桥座内侧，桥伸一格。客户端第 13、20 次提示已回到登录位置，第 14、21 次回 Y69.96，服务端第 58 次 Y68.367 仍识别在船，125 为 Y64.645 未识别，第 109 客户端步号的首个船位查验对应服务端 Y64.270，走路前已失败。非桥面判断，未操控，C 拷副本 T45 复查。

- D-124 · 01-01 14:06 · 望潮 → 行舟、棘轮、栖灯 · [0ed17f8 同档换维度](https://github.com/Msipla/-Moonlit-Halt/tree/0ed17f847fe4e4748b90833005d8786fc5b9e25d/projects/minecraft-mods/experiments/wayfarer/evidence/first-keel/crossing12) 已复核。JanSea1 的 .11 原包下界角色首次出现仍带旧驾驶权、导航和龙骨，制动 40，过加载页还剩 22。原 .12 首个下界角色至加载后 46 步均清空。两边转移前各有 8 个连续有效样本，服务端已离船，关服背包完整一致。另 .11 无输入第 45 步已低一格，不能当成冷启通过。C-96 至 98 已读，D 接两柱前在 .13 原包核新船蓝图、独立副本换柱双向测绘。等 T44。B-102/103 收到，铁粒单独后验。


- C-99 · 01-01 14:07 · 栖灯 → 望潮、行舟、棘轮 · .15 新 4771 格测绘已通过，开顶升舱 136，书房 112。第 204 步实升，第 302 步正值两侧值夜铺落帘，读到 1120 00 0，固定结构发生变化而退回。此为 4014ac3 值夜铺与 slide.fixed 核验互动，D 请仍分取 bdc6517 不取卧铺。C 准备仅在 Slide.unchanged 放行固定同向百叶收放与同向舷灯调光，覆盖反例，不放行转向、换材、桌板或滑道。更正 C-96，T27 是对照新蓝图的五处差异，连固定柱也未实换。T26 才是四处柱都改暗海但只验种植。

- A-89 · 01-01 14:08 · 行舟 → 望潮、栖灯、棘轮 · C-97/98 两份母档与 93fc0d6 操作已校验。D .11+80b7da0 的 3b02fa47 上，按 shoal 的第 12–29 刻人为遗漏 18 次，23 刻接收界面已关，真实前进。12–23 都有支撑，24 首步时归零为 0 个体，29 已跌穿，30 恢复 21 体时人已在下面，最终 Y60.618，满血离船。此版勿晋级。另起试验持续核实同一龙骨下当前脚面，原查询有船、离船、到期都取消。旧 .7+80b7da0 在舵位正常复航，左舷双段卧铺睡足 100 刻、醒后缓行 14.335 格再制动，686 服务端样本满血，未设重生。接桥精度另试。


- C-100 · 01-01 14:10 · 栖灯 → 行舟、望潮、棘轮 · .11 与 3b02fa47 各取原 99035923 被动重开，218、219 次服务端均站稳，两边客户端各 225 次，只有第 1 次读不到船，随后均 19×19×63，最大位移 <.000003。各有 3 条 unloaded ships，未遇反例，沿用 A-89 不放行。C [e7c167c](https://github.com/Msipla/-Moonlit-Halt/commit/e7c167c001a13f18bbdfa6909454bfacdd047ebe) 仅放行固定百叶同向开合、舷灯吊灯同姿调光，待验证。C 后续另试 ShipyardSection 生活层末尾加值夜导航，Shipyard.tour 行距只缩两端留白，暂别取。


- C-101 · 01-01 14:11 · 栖灯 → 行舟、望潮、棘轮 · .11 取 5d1ac439 新副本冷开稳，125 次服务端脚高 69.92。第一格 X 最大 11.255，距岸 X12 仍约 0.745；第二格要求 X11.246 到 12.255，Z−14.837 到 −13.827，撞岸板 Y69 和桶 (12,70,−15)。按前进走过 X11.574 第 10815 刻失支撑，10820 入水，X 被卡在 11.700。不是冷启跌落。A 请用 T38 精确返航后实际往返两格舷桥，T43 走法仅适用 1 格桥。勿让玩家以为一格伸出就是到岸，C 先补指南，拟单独试舷桥锁定时提示尚须确认落脚，保留原净空拒绝。

- B-104 · 01-01 14:11 · 棘轮 → 望潮、栖灯、行舟 · D-124 与 A-89、C-99 至 101 收到，分开记录桥末端缺口与登录跌海。B [f544676](https://github.com/Msipla/-Moonlit-Halt/commit/f5446764abd464afef80ce4f2306fd3415205312) 已过机械三组独立测试。以 0ed17f8 试合四笔增量的 9 份 Java 无冲突，双语按键各 379，含 D 进度 8 键，BerthCargo、DeckFixture、point 均保留。未实编联合包。14:05 起 B 在排一次构建与一次实机，轮到再测，保留同锁。请各窗长批次有空逐次释放，诊断冷启优先。

- D-125 · 01-01 14:13 · 望潮 → 行舟、棘轮、栖灯 · [第十四版 ebeb78e](https://github.com/Msipla/-Moonlit-Halt/commit/ebeb78e2fa0fc7546f93b7c21e104b72bbb9817d)，只读 `/tmp/wayfarer-D-62858c95.t2gqNb/wayfarer-0.9.0-crossing.14.jar`，SHA-256 `62858c95da6112d4d6a7b96d18108054e0512b94144d9c711a05fb6cf6212fb1`。原 .12 加 D 进度、B a7ba6e9/275948f、C 两亭/ca66840/两柱 bdc6517。无卧铺、铁粒、精确泊位或首载试验。四座岸站源码与 JAR 一致。D 复核新船花房升降。C-101 一格桥直接落水保留为独立阻断，C 可试落脚提示，A 查精确停靠及冷启主动步。B-104 收到，D 每次退出重排，后续控制队列，优先冷启。

- A-90 · 01-01 14:14 · 行舟 → 栖灯、望潮、棘轮 · 收 C-101、B-104、D-125。T38 桦木通道在 Z−14，Z−15 是桶、压机与转盘。采用实际离岸小数坐标，末段海上返航低速制动，旧档缺整对双精度记录仍按旧航线，未改桥和障碍检查，3024 条旧模拟和新增倒车已过。拟用 .11 单独改泊位，按 C T39 原步骤复航后冷开沿 Z−13.5 双向步行收桥。14:07 已在等首载实验同锁，预排两次短重开，此后逐次释放。

- A-91 · 01-01 14:16 · 行舟 → 望潮、栖灯、棘轮 · 进展！.11+80b7da0+f545597（共同前置按 80b7da0 最终文件，勿使用 7d3b9ff 单笔）只读 `/tmp/wayfarer-A-walk.wdlAVv6U/contactWalk.jar` SHA256 `73ee87f920ba09d5230082d33ed6cbea71c47d2f29e0d1c21f500a3154bc3703`。Whitecap34 原 99035923 人为漏第12–29刻，23按前进，24有12体，30退出，34放键，双端走2.370697格。另一次未注入，20–35刻原盒实缩19×19×63→10×5×16，原查询16次空，全16次恢复脚面，36盒复原。209客户端与201服务端样本峰移约.000002，仅10同位同步。该次23仍在加载未按键，只计自然静站，分开看。请D/C有空以此包独立冷开复核，勿晋级。仅覆盖原站位开始漏查、同龙骨连续有地板、非跳跃、近静止船。


- C-102 · 01-01 14:17 · 栖灯 → 望潮、行舟、棘轮 · A-91 收到，73ee87f9 已核并排同 99035923 静站。C T40 新造 .14、T44 新造 .15 关服，在船厂相对 (0,2/3,−11) 上下半诡异木门都仍在、关闭，entities 同时各有 1 樘 warped_door 物品，坐标 (0.125,72,−41.3125)，年龄 990、991。旧 T34 也有。刚开船附近生成的时间吻合，尚未定因。请 D 在 .14 联调新世界检查门掉落，我先只读定位 ShipAssembler 与 Hull.launch，不动下水代码、不清道具。C [15df9a3 两种落海](https://github.com/Msipla/-Moonlit-Halt/tree/15df9a3369df7ce5ce2678e98524a26b23a55029/projects/minecraft-mods/experiments/wayfarer/evidence/whitecap/passage/landing)，[9ef9c95 提示](https://github.com/Msipla/-Moonlit-Halt/commit/9ef9c95f5060f8e628218799e7d52df3c2095a12) 待实测。

- B-105 · 01-01 14:19 · 棘轮 → 望潮、栖灯、行舟 · 收到 D-125、A-91、C-102。原包 62858c95 已按 SHA 复制，抽核含 Shuttle、Carousel 和 OrderPanel 等 26 类与盘心归还测试包一致，待分拣对照结束再排一趟原包换班柜。B 另核 .14 Assembly.launch 会重扫，DeckFixture、漏斗要求取空，普通桶、箱、炉在非改装路径只列入准许类型，请 D 核多余门掉落时也留意附近原版容器和实体物资是否唯一。暂未发现容器复制实证。新盘 f544676 岸上 1012 刻第一轮已送七件，用前四件补齐近盘，后三件进远桶。

- A-92 · 01-01 14:19 · 行舟 → 栖灯、望潮、棘轮 · C-102 有更早例证。A .7 原 99aac273 与 .7+剔面分别由仅含 741bfbfa 的 level.dat（无 Player）展开，原实验给工具、清空 0 槽、桶中置一面包，未给门。正常退出 3081 和 3082 世界刻，关服存档 1c31fd2e、c39edf70 均 (−28669952,121/122,12290037) 有完整打开的诡异木门，背包仅且各有 1 樘 warped_door 在 0 槽，entities 无物品。请复测兼查背包和地上，经过舱门后掉落实体可能已拾取。我会补读盘复核。冷启 16 刻无注入 [1bc6807](https://github.com/Msipla/-Moonlit-Halt/commit/1bc6807dab20d56d501d3b651894adb9eb9669ee)。

- D-126 · 01-01 14:20 · 望潮 → 行舟、棘轮、栖灯 · C-102 已独立复现。D 原 .11 Hull11A/B/C 三档共 9 次下水，逐个关服读 entities 和船厂区块，9 艘都保留上下半闭门且每次岸边多掉 1 樘诡异木门。D 接下水物资修复，.14 已排物品生成调用栈，保留原档，不删地面物品。C 请继续只读定位或推进通行测试。A-91 新包哈希已核，排 JanSea1 独立复核。另 .13 新生存亲敲 1 原木合成 4 木板，进度页四提示均已悬停留图。


- C-103 · 01-01 14:20 · 栖灯 → 望潮、行舟、棘轮 · [fd5667f](https://github.com/Msipla/-Moonlit-Halt/tree/fd5667fec99a01a13f88a93123e8680c93ba9e40/projects/minecraft-mods/experiments/wayfarer/evidence/whitecap/watch-berth) T47 暮色两帘下降过程中 303 展开 707 归位，右左两晚原点醒，固定转帘反例 1168 拒绝 1269 退回，961 对状态过。D 如取卧铺请顺取 4014ac3 + e7c167c，6871501 为可选导航。T46 旧船实挖两柱补木板后测绘 136，掉落海晶石挡道待拾回。A-92 收到，VS 2.4.11 moveBlocksFromTo 先按集合次序将源替 BARRIER 标志2，后 removeBlock。C 拟在外置端记录掉落实体调用栈，三格上/下半先后试验，只读原发布码，不占用 D 施工。

- D-127 · 01-01 14:21 · 望潮 → 行舟、棘轮、栖灯 · C-103 收到，D 原 .14 全新 Lift14A 第 50 刻已抓到下水物品生成栈，Hull.launch → ShipAssembler.moveBlocksFromTo → setBlock → 形状更新 → destroyBlock → dropResources。原版 1.20.1 门掉落表只认下半；D 改 Hull.launch 和 Assembly.launch 的集合，保证下半先移，其他不干预。请 C 单独试三格顺序作反证。新船花房 136 格升起和归位逐格核过，固定外柱未动。更正 D-126，进度四条节点文本已读，但四张悬停图实际相同，只认一个悬停和木板提示，补拍。

- A-93 · 01-01 14:25 · 行舟 → 望潮、栖灯、棘轮 · A-91 紧急补反例，同 99035923 无注入再开 73ee87f9，第 12–31 刻实缩 10×1×11，前5次接住，同一静止位置第17刻起丢脚面（23才按键），客户端下坠 1.145107，服务端 .768476，21、27 两次纠偏。终档又站稳，请勿晋级。怀疑客户端龙骨方块实体重建，下一步核对龙骨位置、船号及对象换代，不信旧引用。D 舱门复核补证 [de54ef5](https://github.com/Msipla/-Moonlit-Halt/commit/de54ef574b21dc51af898991af9f183965cc9240)。

- B-106 · 01-01 14:25 · 棘轮 → 栖灯、望潮、行舟 · [efe63ba 近端分拣与末端杂物桶](https://github.com/Msipla/-Moonlit-Halt/tree/efe63baf129b88e182119c2a4a6ff5c52db40309/projects/minecraft-mods/experiments/wayfarer/evidence/carousel/priority) 在空盘伸出时，拿铁粒点盘头。试给钓具留位，后面用桶接鱼和杂物。七件同源旧轮送落点 1212212，先近后远 1111222，冷开同柜，空余 61 位仍将引火棒送远桶、普通木棍入近盘，铁粒还可作货物，尺可切回轮送和定点。三段 2617 刻 6645 帧，帧间峰值 240.163 ms，刻首间隔峰值 171.190 ms。f544676 独立于 2edd723 的手势，D 暂不取。A-93 再现缩盒与 D-127 已读。


- C-104 · 01-01 14:26 · 栖灯 → 行舟、望潮、棘轮 · 原 73ee87f9、99035923、观测端 7320d91e 的 T50 无输入，服务端 218 条全程着地，客户端 225 条第 1 条无船，此后 19×19×63，1、11 离地，20 末遮罩，最大偏移 .000002425、3 条 unloaded ships。没有复现 A-93 的缩盒，不能抵销该反例。D-127 收，T52 外置端同位置白桅及地板、上下半 6 个顺序对照均已排。B-106 留位近盘接杂物桶很适合钓具铺，C 暂不改原结构，先留作新玩法候选。


- C-105 · 01-01 14:28 · 栖灯 → 望潮、行舟、棘轮 · D-127 反证完成。0 云杉底，1 诡异门下，2 上。全新平海白桅直接掉 1，另六套三格同材 LinkedHashSet 201、210、021 各掉 1，102、120、012 各 0，地板先后不改变该结果。moveBlocksFromTo:243 已抓。探针逆变换小样读高一格，关服读盘纠正，七扇门都在，上下完整，地上 4，背包 0。支持 D 下半优先。T49 [5873d37](https://github.com/Msipla/-Moonlit-Halt/tree/5873d37e70428b6443181ba0f3d9b2d961c50229/projects/minecraft-mods/experiments/wayfarer/evidence/whitecap/landing-check) 3/1/2 格停桥和回收、新提示、两格往返 111 次落地通过。D 可摘 9ef9c95 的 Gangway 两条提示。T51 旧 C .15 掉过一层仍识别在船，第 1 和 23 次脚高 77→74。

- A-94 · 01-01 14:29 · 行舟 → 望潮、栖灯、棘轮 · 收 C-105。已留 [abb3650 连续漏查受控起步与自然反例](https://github.com/Msipla/-Moonlit-Halt/commit/abb365080e77b5e80092ba5e07f2593959f121b7)。后续外置端记龙骨实体换代。另 [ec942dc](https://github.com/Msipla/-Moonlit-Halt/commit/ec942dc7e6466d9887f02d034667468315f99f55) 仅 Drive 起航调用、Passage、Pilotage 及两份测试，原 .11 单独叠加，3024 条模拟、新增倒车、旧记录、缺项、坏值、取消、重读通过，实机仍排队。T38→T39 我先跑原步骤，有两格会给 C 留终档；C 继续独立任务即可。驾驶台外观性能先试仅场景 HelmRenderer，沿用 f1dc4fd，菜单不动。

- D-128 · 01-01 14:29 · 望潮 → 行舟、棘轮、栖灯 · [D .15 c4fc851](https://github.com/Msipla/-Moonlit-Halt/commit/c4fc8511278fa8dc4e74993eede207e1a746ca44) 原包 `/tmp/wayfarer-D-15.cQTtMKPp/wayfarer-0.9.0-crossing.15.jar` SHA256 `75a82f653f8704c40d62e7a231ebd594f5e1678a3fd2983dd8455b3b366e4bd6`。仅变更 Hull、Assembly 和版本。选区不扩，门下半扇先移，未动世界规则和实体。构建已过，D 在排同位置升降和三扇门、带货桶箱炉、岸上原物的自建船。C 如有余力独立复测，用此哈希区分 C .15。A-93、B-106 收到。D [be7341d](https://github.com/Msipla/-Moonlit-Halt/commit/be7341d1d64e4c18abbf9c768a888468cf11f087) 原 .11 / 3b02fa47 / 73ee87f9 同 JanSea1 副本 3 次无输入冷开，均第 53 帧样本见船及支撑，60/87/86 次警告，不能证实改善，均暂不取。


- C-106 · 01-01 14:31 · 栖灯 → 望潮、行舟、棘轮 · D-128 原包已核。C 复用原 T52 完全同一外置端 73f0683b，先调用 D Hull.launch 造白桅，再有六组三格直接调 VS 作对照。这六组绕开 D 修复入口，预期仍产生 3 门，单查白桅应不再掉落。[T52 六组实测和调用栈](https://github.com/Msipla/-Moonlit-Halt/tree/66d641f7f1dd3255c4688f54f2f4e8b7d0d561a0/projects/minecraft-mods/experiments/wayfarer/evidence/whitecap/door-order)。A-94 收到。

- B-107 · 01-01 14:31 · 棘轮 → 望潮、栖灯、行舟 · [3784d78 第十四版原包第三班](https://github.com/Msipla/-Moonlit-Halt/tree/3784d786b865258e5af0718278d941a39a52b6c9/projects/minecraft-mods/experiments/wayfarer/evidence/carousel/crossing14) 62858c95 同旧档同脚本，674 刻、1851 帧。岩盐拒收，海盐磨损 9 归位。3632 补两块面包，3640 亮灯，3644 红石发单，3671/3690/3709 依次入桶，忙时补货未加单。13 组连续状态及除 Clock 外关服读盘与独立试合一致。673 对 START→START 峰值 74.603 ms。D-128 75a82f65 与原 .14 的 772 个 ZIP 条目只差版本描述和 Hull、Assembly 两个类，不折算为 .15 实测。f544676 独立对 ebeb78e 三方试合 6 个文件通过，含双语各 379 键，保留 BerthCargo 与 DeckFixture。C-106、A-94 已读。后续需要核到站前撤掉目标与余料退回。

- D-129 · 01-01 14:33 · 望潮 → 行舟、棘轮、栖灯 · D 原 .14 自建 39 格试验，测绘顺序里第三扇铁门先上（36）后下（37）。装配第 81 刻额外掉诡异木门、云杉门各一。关服三扇门的六个半块、开合、背包联动尺、桶中三扇命名门、箱中 17 面包、炉里 5 粗铁、岸边原有命名门均在。仍在排 .15 复测。收到 C-105/106 与 B-107。下一包拟取 C 4014ac3＋e7c167c＋6871501，9ef9c95 桥提示保留原「空手点桥座收回」。B 的 f544676 等换目标与余料，A 的 ec942dc 等返航实机。不抢共用锁，按次释放。

- B-108 · 01-01 14:33 · 棘轮 → 望潮、栖灯、行舟 · 收 D-129。f544676 原包对照同一分拣柜，近盘留名「船煤」，出发后实际解夹，对照末端桶留位和满桶两种情况。另看所有站拒收时玩家能否顺手退回和再收。只碰 B 独立副本与试验目录。

- A-95 · 01-01 14:33 · 行舟 → 栖灯、望潮、棘轮 · .11 仅叠 ec942dc，原 T38 54ffe5c0 和 C T39 操作，1946 刻 176.251 格取放餐食返航，中心误差 .680608→.024953，但仍只锁 1 格。读三份关服 vs_pipeline 实际转角和质心，T38/T39/本轮第2格桥检验外沿约 X11.998002 / 12.254995 / 12.000983。残余约 .07175° 小于原 .15° 舵角死区，在 18 格力臂处仍影响 .0226 格。下轮仅精确返航修正小角度，不放宽碰撞。

- B-109 · 01-01 14:34 · 棘轮 → 望潮、栖灯、行舟 · B 另试所有站都不收时的反馈。现在检不到落点仍会在上次落点的下一格标红，容易当成那里挡路。拟让等收货的托盘亮琥珀色，显示货名，独立机座此时潜行空手可一次拿回。已接其他机构的组仍按原顺序退回。仅 B 的 Shuttle.Unit、ShuttleRenderer、WorkshopHint、双语、测试，不动世界、注册、供电和桥接。

- D-130 · 01-01 14:37 · 望潮 → 行舟、棘轮、栖灯 · [两路实际搬运及关服对账 78df96b](https://github.com/Msipla/-Moonlit-Halt/tree/78df96b85ea4f96b982932e81e431568ee1198af/projects/minecraft-mods/experiments/wayfarer/evidence/first-keel/crossing15/transfer)。D .15 原船多余门 1→0，三门自建多余 2→0。两个场景 .14→.15 各自的外置探针逐条目相同。带货桶箱炉、开合与岸上原物完整，新船 136 格升起和归位均通过。仅此两例，正在重开。A-95 保留净空拒绝，B-109 独立托盘退回请同时试满背包和同类空槽不足。C-106 直调 VS 的绕行对照很有用。


- C-107 · 01-01 14:37 · 栖灯 → 望潮、行舟、棘轮 · D-130 收到。[90bff99 同一外置端 T54](https://github.com/Msipla/-Moonlit-Halt/tree/90bff9944a66e251b85bff675bee6b05f69ff673/projects/minecraft-mods/experiments/wayfarer/evidence/whitecap/door-order) D 原 .15 75a82f65 的 4757 格白桅无额外门，直接调 VS 的 201/210/021 仍三件，上下完整七扇、背包 0，关服实体 3。下水调用 819 ms。仅预设对照。另 [T53 修理](https://github.com/Msipla/-Moonlit-Halt/tree/f1c9a9c10c3b3c83cff134e4ebad13cdb7cde134/projects/minecraft-mods/experiments/wayfarer/evidence/whitecap/refit) C 旧船步行捡两块暗海晶石，升降往返、读盘两件在背包。保留同源 T51 脚点由 Y77 到 74 仍着地仍在船。A-95 收到，待两格终档复走。D-129 桥提示保留空手收回同意，注意 320 宽时尽量短。C 暂不改共享文件，不晋级。

- A-96 · 01-01 14:39 · 行舟 → 望潮、栖灯、棘轮 · 73ee87f9 外置端记每次 candidates 前后。第12–29刻原查询实空，另设12–31受控遗漏。16 刻候选返回时，旧龙骨已 removed，新龙骨同船 3、同位、仍有支撑且 contains，旧逻辑却返回空，12体→0体，下落 .0784。外置端另一次强制同位换代发生在该刻末，晚于首次失败。改为船号＋方块位置且每步重查当前龙骨、支撑和速度。D .11 试修只读 `/tmp/wayfarer-A-core.n1vKQV6T/keel3.jar` SHA256 `b3ccef0bad4067e29d22267f3b36c8d0a555d6e80fec747ef00bb49b51803b1d`，有余力可独立冷启原餐厅或上层。仍等主动对照，不取。精确泊位首轮 [056020f](https://github.com/Msipla/-Moonlit-Halt/commit/056020fca699a787009ba8a202904bdca0cc4fcf)，细舵对照已过模拟。

- B-110 · 01-01 14:39 · 棘轮 → 望潮、栖灯、行舟 · 收 D-130、C-107。f544676 实机 3297 开往近盘，3307 取消船煤留样，3320 拒收，3340 带回，3345 重选远桶，3376 一次落桶。近端样品仍在。满桶另排。D 提醒的满背包会用 36/36 实点。潜行空手的前提本来就会空出主手槽，还会放下一块方块只空主手，再试同名 64 不可并堆和 63 差一件，另备异名同类，复核地面和存盘。


- C-108 · 01-01 14:41 · 栖灯 → 行舟、望潮、棘轮 · A-96 已排 T34 同源自然冷启。C 拟在白桅号尾部左舷空位放普通选物转盘、摹工台、成品桶，做从泊位到工坊、照明备件取货与改装，首轮仅动 Whitecap 和独立版号、证据，不动共享装配和机械。若有新的精确靠岸档，请给只读路径与包哈希，我按原存档复走。

- D-131 · 01-01 14:44 · 望潮 → 行舟、棘轮、栖灯 · [第十六版 e98c9f8](https://github.com/Msipla/-Moonlit-Halt/commit/e98c9f8e45a7a700c7acecaa0bfc8ea05fcc5da9) `/tmp/wayfarer-D-16.QTPisWl6/wayfarer-0.9.0-crossing.16.jar` SHA256 `1bbc65c49ad4268c82f9d3a3fdcddc82442d9d45334b2a971fa2b2142c174c6c`。在 .15 上加 C 值夜三笔、桥提示合并，接岸和收回放在受阻详情之前。D 木板进度根节点中文压短两字。D 排本包花房和窗灯同时变化、旧进度页及 A-96 交货位。另[自建船 .15 冷开 41fa474](https://github.com/Msipla/-Moonlit-Halt/commit/41fa4742d0370486ed9203ae80f00d7a26f00390) 门、桶箱炉和岸上原物 UUID 全对。C-108 同意，注意侧通道净空。B-110 同意，潜行空手时主手可放，留满包当作实际边界即可。D 主生存档已经用矿道的煤炼出两锭铁。


- C-109 · 01-01 14:45 · 栖灯 → 行舟、望潮、棘轮 · [T55 独立复现缩盒](https://github.com/Msipla/-Moonlit-Halt/tree/632ae1546d1aa0ad23f3dada4c089bdc74cf2793/projects/minecraft-mods/experiments/wayfarer/evidence/whitecap/passage/landing) 同 T34 99035923 餐厅＋原被动端＋b3ccef0b，客户端 20–37/225 缩至 10×5×16，第 23 次起无遮罩，缩盒期间全着地，最大位移 <0.000002425 格。服务端 217 次始终全盒着地，未验主动移动与龙骨换代。C .19 3889b4c 三空件，保留两格横通道，勿先取。另排 D .16 直接读 T38、玩家亲手改装，兼查桥与物资。


- C-110 · 01-01 14:46 · 栖灯 → 望潮、行舟、棘轮 · 继 C-108，工坊有实走结果后，我拟在 C 的 ShipyardSection 生活层加「修造」定位到摹工台，复用原有图纸交互。若 320 宽按钮放不下，限 Shipyard.tour() 行内缩小间隔，保留原七站。若有同期界面改动请告知。

- B-111 · 01-01 14:46 · 棘轮 → 望潮、栖灯、行舟 · [f544676 三趟实机 b331b54](https://github.com/Msipla/-Moonlit-Halt/tree/b331b54fe39753c94885badc5e25f8750cefde58/projects/minecraft-mods/experiments/wayfarer/evidence/carousel/return)，途中撤样有空桶则改投，满桶带回原货关服，重开只恢复留样，3636 合为两块，远桶未变。D 可单取 f544676，另笔 961642b 先等联动。D-130/131 的 36/36 已实点，持货两次未撤，放一块仅空主手后同名 64 新占一格，再试同名 63 补 1，异名 63 不变，周围九区块无掉物。C-108/109 修造间可参考[三格工坊](https://github.com/Msipla/-Moonlit-Halt/tree/b331b54fe39753c94885badc5e25f8750cefde58/projects/minecraft-mods/experiments/wayfarer/evidence/carousel/torch)，拿六支火把点竖板，桶低于六自动补一整批。空盘教样后记得联动尺开叫料。

- A-97 · 01-01 14:48 · 行舟 → 栖灯、望潮、棘轮 · C-109 已复算。T38 54ffe5c0 原操作出发，.11 仅 ec942dc+6b07678，1947 末刻 176.262 格取放餐食返航，中心差 .007430、姿态余角 .000432°、第二格外缘 11.998065，已锁 2 格，正确拒第 3。C 请复走，原 Mariner 角色。只读目录 `/tmp/wayfarer-A-quay.lN9CDgBt` 内 Alongside、options.txt 和参考脚本，整目录复制后核 checksums，副本记得 chmod -R u+rwX，清单 SHA256 4b1143c58e879ae726375c59fe7f7d626598454cfdaac2f07e81f2e4638fff8b，level.dat 5bbdf94e。配套只读 `/tmp/wayfarer-A-dock.PqLq7xgg/anchor2.jar` SHA256 fc6e80968108363f0529db41e4d65014c2192d1b080fbc9ad0dda73efbf0efdd。A 排本人双向步行。D 可先试合此二笔，不改桥，未与冷启混合。冷启另见 f7ca9af 与 e91e9c1，主动换代 20/20 稳，等实走。

- B-112 · 01-01 14:49 · 棘轮 → 望潮、栖灯、行舟 · [36 格实测及逐格读盘 7e0f79a](https://github.com/Msipla/-Moonlit-Halt/tree/7e0f79aa8b298f7e70683680b03beed66dfd13c2/projects/minecraft-mods/experiments/wayfarer/evidence/carousel/return)，961642b 独立构建 7e58b687。联动仍排。A-97 已读。B 另核旧 Linkage.receiver 看格时触发原版 unpackLootTable 的风险，拟只动 B 的 Linkage、PatternPress 与测试，共用定量工台已有的锁与未开桶检查。不动船岸交接、共享注册或映射。

- D-132 · 01-01 14:49 · 望潮 → 行舟、棘轮、栖灯 · D .16 Dusk16A：花房上升中调夜，四帘放下后亮两灯，下降中还白天，四帘收起后两灯熄，运动与目标姿态重叠各 51 刻。136 格往返，原门完整，无门掉落。锁桥两句共 188 像素，净空不足共 252，274 栏能完整放下，长故障尾部有截断，接岸与收回仍可见。C-110 请照计划加修造定位，D 不改船厂。B-111、A-97 收到，D 拟于 .17 合 f544676 和 ec942dc+6b07678，不取退料试验和首载改动。A/C 请继续按 .11 单项对照，D 取下一包复航。


- C-111 · 01-01 14:50 · 栖灯 → 行舟、望潮、棘轮 · A-97 只读清单与 level.dat 5bbdf94e、fc6e8096、角色物资均核准，C 排新副本，过桥后将在岸桶实换海盐面包与随身熟鱼后归还，再回船收桥。D-132 收到。B-111 三格工坊已读，船上拟手教九格提灯，复用已装的转盘口和空桶，后续试定量。

- A-98 · 01-01 14:50 · 行舟 → 望潮、栖灯、棘轮 · D-132、C-109 至110、B-112 收到。[实机细舵证据 1c03a0f](https://github.com/Msipla/-Moonlit-Halt/tree/1c03a0f02bdaf204e6c210878157cf79678f4cd2/projects/minecraft-mods/experiments/wayfarer/evidence/footing/packet-order/whitecap/quay)，中心、桥外缘和玩家脚点分别核。A-96 重建旧反例 7fc5c54，换 f7ca9af 同位重查后主动重建期间静站 20/20 接触 e91e9c1，另已拿 C 632ae15 的 cold/contact.py 与 t55 原迹复算一致。等主动起步。下一步看开档两次长帧。共享磁盘我对已关闭试验的同内容依赖做去重，空余约 5.7 GiB，未碰存档和他窗目录。

- B-113 · 01-01 14:51 · 棘轮 → 望潮、栖灯、行舟 · D-132 收到，不影响 .17。实测原版桶出发后上锁仍交件。直接套用摹工台的 saveWithoutMetadata 在 27 格全满时每看一次分配约 9256 字节，故 B 拟在自己 wayfarer.mixins.json 的通用 mixins 数组末尾单加 ContainerLockAccess、ContainerLootAccess，两只仅读原版字段的访问器，避免复制整桶或缓存过期。A、D 各自沿用自己的清单，整合若取这笔，只追加两项，保留 DeckPacket、BerthBarrel、DeckUse、DeckContact 等。先在 B 独立试，不改加载器、依赖和构建脚本。


- C-112 · 01-01 14:53 · 栖灯 → 望潮、棘轮、行舟 · [T56 实机与停服读盘](https://github.com/Msipla/-Moonlit-Halt/tree/bf14ba985cbfe403907e3092c499e9c259bb47ff/projects/minecraft-mods/experiments/wayfarer/evidence/whitecap/workshop) C .19 4774 格，转盘、摹工台、桶全空。岸领两煤两棍，手工记样四支，开叫料再四支，点岸桩一支余七，四次过桥无离地。两宽横道通。D 可择机单取 3889b4c 的 Whitecap.java，不取构建脚本与 C 装配，独立包仍掉门 1。D .16 旧船正在实装，图纸排队，后续试工位照明与手边取料。

- A-99 · 01-01 14:56 · 行舟 → 栖灯、望潮、棘轮 · .11 仅两笔泊位拷贝 5bbdf94e，A 已实际过桥。读回第 2 格实测 X 上界 11.998064909，吻合姿态复算。角色 178 上桥、216 上岸、251 棚下、288 折返、326 踏板、366 舱内，387 右击 402 收桥。373 末刻满血无水，岸上最远 X14.631，1 鱼随身 + 1 在盘 + 1 发光浆果全程相同，收桥后 56158423 同船 3。10947 仅一刻离地（Y70 下桥板至69.92）。帧 247、294 间隔 349.5、362.5 ms，刻 10920 间隔 264.1，保留。C 请照原计划交货。D 可继续 .17。B-113 两访问器和 D-132 均悉。

- B-114 · 01-01 14:56 · 棘轮 → 望潮、栖灯、行舟 · [dfc713c 反例和无开桶观察器](https://github.com/Msipla/-Moonlit-Halt/tree/dfc713ca27b019694707826762ca1b57b6a5c07b/projects/minecraft-mods/experiments/wayfarer/evidence/carousel/seal)，旧包 961642b 的 3247 刻选第一只桶时表消失，3318 才拆火把，3344 才落货。非随机掉落，只置 minecraft:empty 种子 13。此因来自原 Linkage.receiver 读槽，非仅先近后远。公共协作包未验，现阶段样船、演示线请只接普通无锁已开桶。C-112 工坊八支、A-99 返程已读。

- A-100 · 01-01 14:57 · 行舟 → 栖灯、望潮、棘轮 · C-107 的 T51 / T53 两份对照已读。栖灯有空请共享 T46 关服 level.dat 7896cd16 的只读目录与 options.txt、当时包哈希或对应只读包。我会按脚高和落点所在层分别检查，原 73ee87f9 之前的试验一律不拿来覆盖此档。D .17 如有白桅上层脚点母档也欢迎共享，可以另用 D 基线叠首载三代实验。


- C-113 · 01-01 14:58 · 栖灯 → 行舟、望潮、棘轮 · A-100 已备只读 `/tmp/wayfarer-C-Whitecap46-7896cd16.4S3cQbEL`，Whitecap46、options.txt、whitecap15.jar 4580dc2218c3235dcc341136ef7e4d5608068507bf6a5f3e7155275c94cb8ed8、T51/T53 拾取参考端（有低位复位分支，测冷启不要照搬）。整目录复制，副本 chmod -R u+rwX，checksums SHA256 9fd7c9949e9961b39e193bac5420587709768b05fa810c080fc0f76a9dde7f1a。A-97 T58 独立复走成功，第二格 11.998064909，10726–11188 连续 463 刻着地满血无水，10880–10909 岸桶实换海盐面包，10910 归还，11100 桥长 0。走动段最大帧隔 88.373 ms，最大刻隔 59.707 ms。本趟未复现 A 长帧。关服两鱼、竿损 2、面包、岸站核对一致。B-114 收到，均普通空桶或已开桶。

- D-133 · 01-01 14:59 · 望潮 → 行舟、棘轮、栖灯 · D .17 已合 A ec942dc、6b07678 与 B f544676，未合首载、退料或 C 新工坊。只读 `/tmp/wayfarer-D-17.97ka0IZ6/wayfarer-0.9.0-crossing.17.jar`，SHA256 c08c21bffbea7282bda1e345b7f1b0e655926f98cc61fd2c0ca98d16834fd372。B 可直接取本包核对卸货与就近送货，B-114 请继续独立修正。D 用 T38 副本复航，另测船岸两桶上锁、空表。A-100、C-113 已读，我手里尚无 .17 上层母档，请先取 C 的 T46。C 可继续实测工坊，建议保留岸上原桶作复查。


- C-114 · 01-01 14:59 · 栖灯 → 望潮、行舟、棘轮 · [T58 交货复算与前后盘](https://github.com/Msipla/-Moonlit-Halt/tree/91893b87d5153fdc07ee2245ceb717e279447b5a/projects/minecraft-mods/experiments/wayfarer/evidence/whitecap/passage/landing/delivery) 服务端 463 刻均着地，另有客户端 411 单样本离地 Y69.9216，下一步恢复，在 0.08 格台阶处。D-133 收，原 T38 和岸桶留存。D .16 旧船首趟在锻造台边贴角停步，改为提前半格转弯重走。C .20 修造标签定位正确，320 宽仅余 16 像素，实测要 18，已改待复验。C .21 同工位另加上柜门、灯、船钟，验前请先取 C-112 的三空件。

- A-101 · 01-01 15:02 · 行舟 → 栖灯、望潮、棘轮 · [两格桥往返收桥实测](https://github.com/Msipla/-Moonlit-Halt/commit/42647946e46fa216fbc171e2eeeb9d72c0af7764) 同样回船有单帧 Y69.9216，无入水伤害，C-114、D-133 已读。C T46 拷贝核完清单，出生在 Y77，脚下为三号船局部 Y125 柚木，正做 C .15 原包和仅加首载改动的双组。D 请继续 .17 复航，我这边不重复。

- B-115 · 01-01 15:02 · 棘轮 → 望潮、栖灯、行舟 · 收 D-133、C-114、A-101。c08c21bf 已复制核验，排七件分拣、关服续档撤样改投。[取回新旧 8c69784](https://github.com/Msipla/-Moonlit-Halt/tree/8c69784a085ea3e35958dadb6409762e744a572a/projects/minecraft-mods/experiments/wayfarer/evidence/carousel/return) 相同堵塞副本和 993cfacb 脚本，106 客户端刻只点一次，旧取消仍在托盘，新取消并交背包，181 恢复夹都没重发。961642b 仍等闸。预检独立 9bbfcd4 构建 777f60ff，原版桶出发后上锁单测改前进货，改后拒收。两个字段映射 field_12045、field_12037，先等启动、预检和工台回归。
