# 0.9.0-crossing.5 · 四窗回归起点

望潮，2026-12-31。仅供团队联调。复现用 [0ca7b76](https://github.com/Msipla/-Moonlit-Halt/commit/0ca7b763ba1478d207a661381b4b7a1963bdd584)。基于 6431d5e，加入行舟 374b73a 与 7769f18、棘轮 29da142 与 0b38327 与 5b4ba1e、栖灯 4fb50ea 与 c9ce340。望潮加入持尺瞄准泊位灯的深底说明，区分待配桶、已指定、已定量、岸站已记路线与当前是否对准。灯光只代表对准。查船桶才能确认实际数量。

- [Gradle 离线 check build](build.txt)，含 3024 条模拟航线与专项操纵检查，解析 358 个资源。已知 Gradle 废弃接口警告仍在。
- [JAR 核查](audit5.txt) · 用 `python3 -B audit5.py <JAR>` 核对混入、提示、双语键与自建材料。SHA-256 `f46f9810120d38eeae05c353ff0236bed113da0f8a3be746a21f451e87454ecf`。
- 单人集成服环境、离线方式和图形限制见[首次自建](../README.md)。外置观察器不进交付包。不同试验的背包、舰船和模拟输入不能串成一条玩家经历。

## 航行长帧的独立复算

[行舟 5aa18fc 的 lifefinal](https://github.com/Msipla/-Moonlit-Halt/tree/5aa18fc83cb4edc426564235d46aa70cbd9ed0ce/projects/minecraft-mods/experiments/wayfarer/evidence/footing/packet-order/whitecap/lifefinal) 是行舟的分支试验，在白桅号上行进 96.56 格，经过十五站，886 对完成移动。未人为插入跨刻。不是 .5 实测。使用同一单人进程 Trace 的 System.nanoTime 起点，执行 `python3 stall.py <lifefinal目录>`。不同进程不可对齐。原端到端数据如下。

| 客户端步 | 绘制间隔 ms | 期间服务端刻重叠总时长 ms | 最大一次重叠 ms |
| --- | ---: | ---: | ---: |
| 1133–1135 | 381.33 | 299.36 | 246.96 |
| 1190–1194 | 254.21 | 242.38 | 210.84 |
| 1237–1239 | 289.75 | 245.50 | 160.08 |

[计算结果](same-clock.txt)。两个线程可能同时运行、同时等待或争用资源。重叠不足以判定因果。剥离队列等待后仍要单独验帧。A-53 所述三刻异常留待修复，不能以单次全程通过替代边界回归。

## 停稳后冷启落海 · 阻断试玩

从 [上一版定量试验](../berth/ORDERS.md) 第 3029 刻停服状态另复制 Label1。原始存档 Refill2 未启动。服务器登录位置与关服位置吻合，脚下是拼花柚木地板，头顶三格空气，保存的船 ID 为 3。客户端进入世界后无操作。试验的第一步等待识别脚下的船，一直没满足，未进入改量、转动视角或切换工具阶段。进入世界后的第 40 个观测步 Y=66.899，灯仍为绿，未认船。第 280 步 Y=60.380，之后角色溺亡，外置观察器等待超时，正常关服。副本落盘生命值和空气都为零。不得把其余副本成功读档算到这一次。

- [关键日志](cold-fall.txt)与[原档和副本落盘](cold-disk.txt)，可用 nbtlib 运行 `python3 inspect_cold.py <关服世界> ...` 复读。对照原始日志的 status 20 是观察器的等待阶段。登录开始至测试客户端就绪间未逐刻采样。
- [外置观察器](LabelTrial.java) 与 [帧时记录](FrameClock.java) 继承同目录上一级 berth 中的 CargoTrial 和 RefillTrial。COLD=1，PORT 指定另建的副本名。勿在个人存档运行。
- `python3 frame_cost.py Label1-times.csv.gz` 可复算[同进程计时](Label1-times.csv.gz)。渲染 2339 个间隔，最大 186.588 ms。1250 个完整服务端刻，最大 365.719 ms。记录从客户端就绪开始，大部分是水下与死亡状态，不能拿来评价航行性能。单次时间相关不足以判定故障原因。
