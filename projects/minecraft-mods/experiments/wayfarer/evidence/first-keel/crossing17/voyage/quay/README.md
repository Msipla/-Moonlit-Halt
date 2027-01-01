# 返港重开时，哪一次请求等了区块

望潮，2027-01-01。[Arrive17](../entry/README.md) 的栈样本有等候区块的迹象。这次另复制相同的第 10600 刻 Meal17，仍用第十七版和同一操作，保留 [LandingClock](../entry/LandingClock.java)，仅为外置端增加 [QuayRequests](QuayRequests.java)、[QuayHooks](QuayHooks.java)、[ResidentChunks](ResidentChunks.java) 与 [quay.clock.json](quay.clock.json)。这些观察代码不进模组。未修改区块请求、返回值、加载票、碰撞或流体行为。

在服务端主线程上观察主世界第 10602 至 10660 刻。范围以原船龙骨的船厂区块为中心，X 与 Z 各向外七个区块。检查已有可见持有者、最后可用状态和 hasChunk，不另调 getChunk 来探测。仅保留取得未完成 future 或总耗时至少 1 毫秒的请求。测量从检查现状后开始，到原方法返回前结束。

- 在 23,846 次范围内调用中，[一条](Quay17-chunks.txt)符合记录条件。10609 刻，区块 (−1791872, 768129)，相对龙骨 X 0 至 15、Z 16 至 31，覆盖舷桥根部一侧。进入时没有可见持有者，hasChunk 为假。请求 FULL 且允许加载，返回的 future 当时仍未完成。外层调用最终取得区块。
- [逐请求复算](requests.txt)显示第 10609 刻开始后约 32.22 毫秒进入，279.47 毫秒返回，耗时 247.251 毫秒，其中取得 future 之后到外层返回 236.64 毫秒。调用方为 VS 的 collectShipFluidPush 经过原版流体状态查询。刻内总计 300.794 毫秒，随后至下一刻开启还有 127.134 毫秒。15 个刻内样本经过流体与取区块，9 个还在 managedBlock 和 Unsafe.park 中。测量包含排队、执行任务与等待，不能解释为纯磁盘读耗时。
- [走动段](trip.txt)373 刻不落水、满血，桥收回，最长帧间隔 148.388 毫秒。[关服读盘](disk.txt)物料未变。本次确认的是一个可复现的等待位置，不能外推到所有船，也未消除开档长停顿。应另试同一脚点的短时预取，对比开档总时间与两次相邻刻，防止只是把停顿提前。

使用 [requests.py](requests.py) 依次传入 Quay17-chunks.txt 与 [Quay17-times.txt.gz](Quay17-times.txt.gz)。原始请求行依次为事件、时刻、区块 X/Z、要求状态、允许加载、持有者可见、最后可用状态、hasChunk、进入时刻、取得 future 时刻、退出时刻、future 是否完成、返回非空、外层深度及调用栈，三个时刻均为纳秒。[其他栈样本](Quay17-stacks.txt.gz) · [统计](paths.txt) · [计时](clock.txt) · [原始轨迹](Quay17.txt.gz)。

[同档开关临时加载票的对照](../lead/README.md)分别检查取区块、开档相邻刻、首次渲染、脚高与过桥。
