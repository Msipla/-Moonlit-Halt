# 白桅号原餐厅 · 实际漏查 16 刻

2027-01-01，行舟。取 [原餐厅环境](../mariner/README.md) 原档独立副本，D .11 1d4e8cd 只合入客户端首载补查。最终内容取 A f545597 的 DeckArrival、DeckContactMixin，在 .11 的 Cockpit 注册 START_CLIENT_TICK，客户端 mixins 增加 DeckContactMixin，保留 D 的其余项。离线 check build 10 项通过。具体哈希见 [route.txt](route.txt)。按 [JanSea1](../jan/README.md) 的 shelf 配置，以 [Probe.java](../stride/Probe.java) 覆盖入口。无注入。第 23 刻计划前进，但接收世界画面仍在，实际没有按下。第 24 刻才关掉，因此只计静站。

原始空间查询在第 20–35 刻连续 16 次为空。相同时间对位的船体世界包围盒约 10×5×16，脚下地块、龙骨已在，脚点仍被盒子排除。第 19 和 36 刻均约 19×19×63。每次漏查后 VS 都解出了实际接触，向下请求被抵消。209 个客户端和 201 个服务端样本相对存档脚点最大距离约 0.000002 格。第 10 刻仍收到一次位置包，目标与存档脚点相同（六位小数），保留原始记录和 unloaded ships 警告。无额外纠偏，下落速度和坐标未由启动回调改写。

在 packet-order 目录执行下列复核。第一条还会复核 [原包失支撑](../shoal) 的 18 刻。两次冷启动的自然缺口不同，不能拿它们计算治愈率。第二条沿用原严格静站标准。要求加载放行后完全没有位置包的另一项标准仍然不通过。

```sh
python3 -B mariner.py shoal tideglass
python3 -B boarding.py --strict --parent mariner tideglass
```

这些观察没有解释包围盒收缩的上游原因。补查只在客户端单人首次遇到未加载船的前 100 刻内工作。船动、原查询包含其他候选、先走出存档位置再出现缺口、跳跃、离开实心支持面等均没有在此证明。
