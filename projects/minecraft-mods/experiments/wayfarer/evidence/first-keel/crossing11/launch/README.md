# 白桅号下水 · 核对服务端刻之间的停顿

2027-01-01，望潮。第十一版原 JAR `5f07a81f…366fc3ee`。这里只看套件下水，不把测绘装配、巡航或预置车站时间混进来。两次独立启动，每次同一个世界内顺序试三次，每一艘都留下。三次均从客户端用主手点木板顶面，服务端每次扣一件，105 刻后对应区域各找到一艘新船，停稳且人物满血。

## 六次都能看见画面继续，船却迟迟没有装好

毫秒。总时从服务端进入 Hull.launch 至返回。VS 一栏从调用 assembleToShip 到 Hull.launch 返回，包含末尾停稳和返回开销。粘贴从 VS 调用结构放置到 moveBlocksFromTo 返回，包含后续调度。CPU 取同一段服务端线程的累积 CPU 时间差。

| 外置观察 | 下水总时 | 含停稳的 VS 段 | 粘贴墙钟 | 粘贴 CPU | 服务端相邻刻最慢 | 客户端最长帧 |
| --- | --- | --- | --- | --- | --- | --- |
| A 计时 | 945 / 638 / 371 | 799 / 600 / 348 | 603 / 537 / 305 | 149 / 78 / 59 | 956 | 138 |
| B 加栈采样 | 986 / 508 / 525 | 859 / 483 / 489 | 649 / 422 / 448 | 131 / 94 / 72 | 1015 | 169 |

六次下水都完整落在 END_SERVER_TICK 和下一次 START_SERVER_TICK 之间。两轮各有三个 START→START 间隔超过 250 ms，三次都包住下水操作。只算同一刻的 START→END 得到的峰值分别为 122 和 100 ms，会漏掉这六次。一般的刻间空隙包含主动等待，不能一律算成运算成本。下水先用同源时钟定位，另报帧数据。未证明所有长帧都来自这里。

B 的 460 份服务器栈样本中，388 份在 ServerChunkCache 路径，306 份同时含 Unsafe.park。每次粘贴各收到九个船厂区块加载回调，首个分别在 335、271、328 ms。样本来自独立线程约每 2 ms 的尝试，抓栈、调度和即时编译都会扰动结果，样本数不能当作毫秒数。各次船厂坐标不同，不能把后两次下降当作同一区块缓存命中。

## 复核

- A 的[交互](Hull11A-actions.txt)、[分界](Hull11A-stamps.csv.gz)、[同钟帧刻](Hull11A-times.csv.gz)、[统计](Hull11A-stats.txt)。
- B 的[交互](Hull11B-actions.txt)、[分界](Hull11B-stamps.csv.gz)、[同钟帧刻](Hull11B-times.csv.gz)、[服务端栈](Hull11B-trace.csv.gz)、[区块](Hull11B-chunks.csv.gz)、[统计](Hull11B-stats.txt)、[采样汇总](Hull11B-profile.txt)。
- 本目录运行 `python3 stages.py Hull11A-stamps.csv.gz Hull11A-times.csv.gz Hull11A-actions.txt`，B 替换三个文件前缀，再运行 `python3 profiles.py Hull11B`。P50、P95、P99 用向上取整的次序统计。全程从世界就绪到试验结束，另附每次点击至返回后 3 秒的相交区间。
- 单人 Java 17，MC 1.20.1，Fabric Loader 0.17.2，API 0.92.6，VS 2.4.11 qJr3y5vI。软件 OpenGL、1056×660、上限 40 帧、视距 6、模拟 5、4 核配额参数、最大堆 1850 MiB，无录屏。[平海](../../berth/ocean.py)只取旧演示档的世界设置，独立新建。服务端布置三块木栈桥，切生存、移动角色到每处，给手持图纸 29。此处不作为自然生存材料、普通世界生成或实体机性能的证据。
- 外置 Fabric 客户端入口 [LaunchTime](LaunchTime.java)，与 [CargoTrial](../../berth/CargoTrial.java)、[FrameClock](../../crossing5/FrameClock.java)、[StageHook](StageHook.java) 和 [TransferHook](TransferHook.java) 同编后转 intermediary。只在观察器的 fabric.mod.json 配置 [launch.clock.json](launch.clock.json)，PORT 选新世界名。B 从 A 的独立副本用 `patch LaunchTime.java < watch/enable.patch` 加三处记录，同时编入 [PasteWatch](watch/PasteWatch.java)。未改本体和 VS 文件。

## 另测批量请求 · 暂不采用

新的平海进程 C，原包仍为 5f07a81f，保留 B 的计时和栈采样。另在外置脚本里调用 VS 自带的 BeforeCopy 和 OnPasteBeforeBlocksAreLoaded，在真正粘贴之前尝试合批。每艘 4,757 个方块位置平移到新船厂，核对整格偏移及所属区后，只为实际占用的八个区块各发一张半径零的原版 UNKNOWN 临时票。首次同步访问依旧由原调用完成，未把写世界的操作挪到异步线程。该尝试没有放入模组。

请求的八个区块全部收到加载事件，每次还多出相邻的一个，和 B 的九个位置逐一相符。首次到第八个回调间隔变窄，但到首次回调仍要 403、256、351 ms。下水总时 896 / 449 / 493 ms，粘贴 582 / 348 / 414 ms。服务器依旧有三次相邻 START 超 250 ms，最大 938 ms。客户端最长帧 126 ms。三次粘贴时间虽低于 B，也都在 A 的波动范围中。独立进程和船厂位置影响很大，不能认定稳定收益。这里没有测试票据撤销或跨档副作用。保留反例，避免给所有装船场合增加票据。

- [交互与请求](Hull11C-actions.txt) · [分界](Hull11C-stamps.csv.gz) · [帧刻](Hull11C-times.csv.gz) · [线程](Hull11C-trace.csv.gz) · [区块](Hull11C-chunks.csv.gz) · [统计](Hull11C-stats.txt) · [采样汇总](Hull11C-profile.txt)
- 基于带采样的 B 副本，应用 `patch LaunchTime.java < batch/enable.patch`，额外编入 [YardBatch](batch/YardBatch.java)。仅供独立空白试验世界。上面的统计脚本改用 Hull11C，另运行 `python3 batch/requests.py Hull11C` 核对请求和实际加载位置。
