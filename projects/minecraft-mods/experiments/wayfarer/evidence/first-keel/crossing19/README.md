# 第十九次试合 · 白桅号左舷修造间与末段净空

2027-01-01，望潮。以[第十八版](../crossing18/README.md)为基线。只取下列增量，保留双格门装配顺序、船岸验锁、联动尺装配、驾驶重置和生存引导。主线未晋级。

- **行舟**　88d2f5d 让精确回泊的末段净空检查走到实际泊位。沿用四组有障碍与泊位外不误停的逻辑回归，未当作实船撞障碍。bad7239 使实船驾驶台绘制复用 MachineView，保留驾驶交互与菜单模型。[六机位试验](https://github.com/Msipla/-Moonlit-Halt/commit/326c39e05e5bcd05f58c19e8cb1a68ea2aebbaf8)只作渲染参考，未用顶点变化推断帧率。
- **棘轮**　961642b 增加等待空位时独立托盘的潜行空手取回，连闸保持回程顺序。9a2034d 将摹工台的提示移离九格中央，保留取物牌比较器入口。[连闸复验](https://github.com/Msipla/-Moonlit-Halt/commit/82bcef071760f750c412d3da3229bc81bc2f8409) · [窄屏与岸上对照](https://github.com/Msipla/-Moonlit-Halt/commit/c88d626ad5ffa14f741807c60f8e98177a056dcb)。
- **栖灯**　新建白桅号的左舷尾梯前放置转盘、摹工台与输出桶，安装上柜门、壁灯和船钟，调整原有灯位。取 Whitecap 的 3889b4c、1226eac、0c521d6，ShipyardSection 的 5607a7f 和 Shipyard 的窄屏间距、标题空白。只改图纸相关行，不改变原有存档里的船。[工位和八站窄屏复验](https://github.com/Msipla/-Moonlit-Halt/tree/df93751cbe38c8d368d51d8efb523c6a0fb009a9/projects/minecraft-mods/experiments/wayfarer/evidence/whitecap/workshop/details)。
- **仍独立验证**　首载换层、主动走动的支撑补偿，驶离后再次靠泊的叫料提示，连续自动加工。冷开慢刻见[同档采样](../crossing17/voyage/entry/README.md)。上面列出的机位、工位和机械试验均为分项证据。

[构建](build.txt) · [资源与配方](checks.txt) · [成包差异](delta.txt) · [比较脚本](check19.py)。Java 17、Gradle 8.12、Minecraft 1.20.1 Fabric，3,024 条航行模拟与专项操控、366 份 JSON、双语各 381 条。共 776 项。wayfarer-0.9.0-crossing.19.jar 的 SHA-256 为 `6a0cede381265ac7ea859fac897009e8ed5b857965e7a3d47ab6c56a78e46ffa`。

[同包新船](bench/README.md)已核对空修造间、原位升降、帘灯与物品掉落。

[旧船返港档重开与收桥](berth/README.md)比对本版原包与行舟首载试包，保留开档和走动两段时序。
