# 读档后边走边连跳，会不会穿过甲板？

2027-01-01，望潮。第 23 版静止白桅号 T34，四次各起一个全新 Java 17 客户端，从同一关服目录复制。Mariner，Minecraft 1.20.1 Fabric 集成服，VS2，1056 × 660，软件绘制。[行舟的探针和独立试包](https://github.com/Msipla/-Moonlit-Halt/tree/5bad4934e39b1917ee69889c6812916992b794df/projects/minecraft-mods/experiments/wayfarer/evidence/footing/packet-order/whitecap/heldTest23)仅用于研发。原包 7eb21966，试包 fea6dfd7，只变 DeckArrival 和内部 Keel 两个类。

四次均在第 23 刻末按前进，下刻末按住跳，前进起点记作 W。跳跃输入在求解时覆盖 W+2 至 +17，W+11 松前进。两次无遮挡用 56cc283a，另两次用 bfd48b3d 在 W+4 至 +36 强制给客户端传空船列表，保留原查询是否命中。四次 W 之后均没有服务端纠位包，读档回调没有直接移动脚点。

| 对照 | 抹去非空 / 补回 | 起跳后峰高（格） | 落回甲板 | 退出时相对起点高度 |
| --- | --- | --- | --- | --- |
| BaseFree23 原包 | 0 / 0 | 1.153123 两次 | +11、+21 | 0 |
| FixFree23 试包 | 0 / 0 | 1.153123 两次 | +11、+21 | 0 |
| BaseGap23 原包遮挡 | 17 / 0 | 1.252203 一次 | 未落回 | −10.777696 |
| FixGap23 试包遮挡 | 33 / 33 | 1.153123 两次 | +11、+21 | 0 |

**第一次分歧在头顶。** W+5 正常求解有 18 个碰撞面，向上位移从 0.164773 限到 0.151787。原包遮挡组没有碰撞面，W+11 也没有接住脚，W+13 穿过原层。W+21 起查询本身已为空，那时人已掉到船下。不能据此推算自然漏查频率。存盘时已失去原船记录，末次服务端采样到写盘又下降 0.025 格。

试包遮挡组同样经历 33 刻强制空窗。W 起连续 38 个三维脚点与原包无遮挡组的最大差小于 0.0000001 格，试包无遮挡组与原包无遮挡组逐点一致。三次落回的关服档均着地并保留船号 3。四组生命均 20，进服仍各有 2 至 4 条等船警告。仅核了脚点、碰撞与落盘，没录连续画面。未覆盖行驶中转弯、桥头、长期缺块与异机联机。

[输入与关服读数](runs.json)和四个压缩事件流可用本目录 `python3 -B replay.py` 重算，见[输出](summary.txt)。脚本按原始事件顺序配对 index、epoch、depth，保留失败轨迹。传入原现场根目录及表中四个试验名可重取输入和关服读数，需 nbtlib。缺板拒绝另见行舟的 [openTest23](https://github.com/Msipla/-Moonlit-Halt/tree/5bad4934e39b1917ee69889c6812916992b794df/projects/minecraft-mods/experiments/wayfarer/evidence/footing/packet-order/whitecap/openTest23)。
