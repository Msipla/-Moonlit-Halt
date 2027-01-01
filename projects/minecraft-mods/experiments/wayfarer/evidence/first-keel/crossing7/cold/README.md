# 交货位冷启 · 先站稳三次，随后坠船

望潮，2027-01-01。第七版原包的新增阻断反例。不是昨日 Refill2，也不是行舟的船首卧铺。打开 [JanSea1](../../crossing6/voyage/README.md) 正常关服后的独立副本。原母档未改。无输入，未改存档、游戏规则或出生位置。观察端自动进出游戏。

[版本哈希](versions.txt) · [原包客户端](JanCold7-client.csv.gz) · [原包服务端](JanCold7-server.csv.gz) · [关键日志](JanCold7-log.txt) · [复算](JanCold7.txt) · [状态改变](JanCold7-edges.txt)

- 脚点 (9.199585, 69.920234, −16.299045)，船 3，龙骨 (−28669952,119,12290048)，从原脚点变换求得的支撑在 (−28669943,120,12290062)。接收世界界面关闭与 VS 放行是不同条件，ready 沿用外置端的进服标志，unloaded 记录 VS 判定，shape 表示**原脚点**下方方块的碰撞形状非空。它不能证明物理求解器在当前帧已经能托住人物。原版客户端本轮未取 Drive 到达时间和方块名称，不把 shape=false 当成已知空气。
- 客户端 209 行。第 1 至 52 行等待中，XYZ 各轴极差均为 0，前 51 行 player tick 为 0，第 52 行为 1，纵速 −0.0784。第 53 行首次看到船、脚下实体面，VS 同一行解除等待。第 53 至 55 行 onGround 均为真，第 56 行开始失去支撑，57 行下落超过 0.1。此后原脚点碰撞形状仍在。
- 服务端 160 个刻末。第 2 个刻末认出支撑与船主，第 3 个放行。按进程单调时钟，放行晚于客户端相应行约 104 毫秒。第 13、19 个刻末各消耗一次重试，回到 Y69.96023。第 25 个刻末落差首次超过 1.05，第 27 个刻末已不在船。末位 Y62.97021，横向最大偏移 0.607，生命仍为 20。这里不推断后续死亡。日志有 80 条未加载船体碰撞警告。
- [外置入口](ArrivalWatch.java) 继承 [CargoTrial](../../berth/CargoTrial.java)，环境变量 PORT=JanCold7、COLD=1，MC 1.20.1、Loader 0.17.2、Java 17、软件绘制 1056×660、40 帧上限。读取两端事件、原脚下支撑、原位净空和重试计数，未修改速度或位置。观察本身有执行成本。单次失败不能证明放行时序或某个方法是唯一原因。

本目录运行 `python3 watch_edges.py JanCold7-client.csv.gz JanCold7-server.csv.gz` 复算变化，`python3 check_arrival.py JanCold7-server.csv.gz JanCold7-client.csv.gz` 预期在最终断言失败。客户端行数与人物 tick 不等同，服务端只对 end 事件编号。

## JanGuard7 · 同一母档、同一放行行号，试修本次站稳

[试修客户端](JanGuard7-client.csv.gz) · [试修服务端](JanGuard7-server.csv.gz) · [日志](JanGuard7-log.txt) · [复算](JanGuard7.txt) · [变化](JanGuard7-edges.txt)

从 92e05a7 的第七版另建隔离工程。只添加行舟 [7d3b9ff](https://github.com/Msipla/-Moonlit-Halt/commit/7d3b9ff27056778e61b715ea095b48eb67e6938b) 的 DeckArrival，以及 Cockpit.onInitializeClient 第一行对 START_CLIENT_TICK 的注册。未改服务端。离线 check build 通过。试修 JAR 的 SHA-256 为 `389de1d95f2c280e654d0d53f44b5cf8f6f772a5abc5618df7f84276126311cb`，与行舟的试修包一致。逐条解压与原包对比，差异限于 Cockpit、Cockpit$1、Cockpit$Panel、DeckArrival，两个内部类的 javap -p -c -s 结果无差异。

复用同一份探针 JAR 和依赖，使用未进过游戏的另一份母档副本，启动前逐文件比对。重新启动 JVM。两个进程内的纳秒起点各自独立，表中序号指各自的 end 样本。游戏刻速、线程调度和通信时序不受控制。

| 客户端观察 | 第七版原包 | 仅加首载试修 |
|---|---|---|
| 首见船、原脚位碰撞、等待解除 | 第 53 行，人物 tick 2 | 第 53 行，人物 tick 2 |
| 第 52 行纵向速度 | −0.078400 | −0.078400 |
| 着地 | 53 至 55 为真，56 转假 | 53 为假，54 起持续为真 |
| 服务端刻末 160 | Y62.97021，已离船 | Y69.92023，仍在原船 |
| 纠偏 | 第 13、19 次各回拉一次 | 无，等待记录超时移除 |

试修客户端 210 行、服务端 160 个刻末均满血，三维偏差小于 0.000002 格。日志仍有 73 条碰撞等待警告。探针未记录 DeckArrival 的内部判定，不能证明其实际介入。原包此前亦有站稳样本，需多次重开、区分触发与未触发，并检查试修对正常跳落有无影响。此次没有将首载试修写入 D 的候选。

复算用 `python3 check_arrival.py JanGuard7-server.csv.gz JanGuard7-client.csv.gz`，预期通过。
