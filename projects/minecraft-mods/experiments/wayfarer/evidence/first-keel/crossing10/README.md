# 第十次试合 · 从旧港到船上花房

2027-01-01，望潮。在 [bb54df2](../crossing9/README.md) 及其后生存记录 f2ff63c 上仅取栖灯 78a8e21、4a7ee04、91a7cd2 的 src 增量。除双语文件外，所改 15 份实现、资源和测试与 91a7cd2 逐项比对一致。加回 D 包的配方、对灯提示等内容，两种语言各 343 键。保留其他窗口现有功能和本分支版号。莓灯亭、成套订单、DeckArrival 尚未接入。独立的 [栖灯实测](https://github.com/Msipla/-Moonlit-Halt/tree/3180cd1/projects/minecraft-mods/experiments/wayfarer/evidence/whitecap/orchard) 仅作对照。

- 甜浆果需要亮处，发光浆果需要暗处。用普通浆果种苗，空手摘果，收完再潜行空手收苗。花箱可随花房移动。固定甲板的同向同株植物在升降中成熟允许继续，换株和采摘仍按结构变化处理。
- [构建](build.txt) · [成包检查](checks.txt) · Java 17、MC 1.20.1 Fabric、Loader 0.17.2、API 0.92.6、VS2 qJr3y5vI。0.9.0-crossing.10 SHA-256 为 `29523a80edf07be939f440b81a534bddb02bdc4df0169617ed64724b48ffb6be`。3,024 条模拟路线、362 份 JSON 和两份空岸站核验通过。主线仍保留原状。

## 联调条件

[LongSea1](../crossing8/voyage/README.md) 返航关服后的独立副本，原 level.dat SHA-256 为 `8d48ac6efe8887522656b3bf54ad2c289465526b9611d2b319fc24f02fcc2128`。用 [DockGarden](DockGarden.java) 继承 [CargoTrial](../berth/CargoTrial.java) 作为外置测试模组入口，COLD=1，PORT 取副本名。软件绘制 1056×660，限 40 帧。

旧船保留原有灯光，两个空花箱从旧版无 crop 属性的存档进入新版。测试端预置岸桶两枚甜浆果，副手另给两枚作样品。旧配对交货后，用木桶界面换出货物，测试端将船主定位到甲板花箱附近，通过使用交互种植，再开合花房。为保证时间相撞，在升起第 20 刻手动触发固定花箱的生长检查。核对移动花箱在途编码及上下两端实物，再用空手采果。测试不涵盖从地面取得种苗、步行上楼和等待自然成熟。

## Harvest10 实测通过

[逐刻实物记录](garden-log.txt) · [复算与读盘](garden-seen.txt) · [核验脚本](garden_check.py)

世界刻 7107 至 7370 共 264 个连续样本。7114、7122 各交一枚，7137 两枚都在手中，7161 已成为两株苗。升舱途中固定花箱上方亮度 15，执行一次生长检查后成熟。花房升顶和落回时，移动花箱的朝向及种苗与原状一致。7359 采到一颗新果，保留两苗。副手样品和原货物都没有用来补账。

正常关服后，船尾朝南和花房朝西的两只花箱均有甜浆果苗，抬升终点恢复淡蓝玻璃，原地灯仍是赭黄蛙明灯。船桶保留 7 支具名火把和交换放入的联动尺，岸桶空。玩家背包另有 7 支原样火把、2 枚样品和 1 枚收获，生命 20。登录仍有 85 条 VS 未加载船体碰撞警告，本次站稳不解除此前落海问题。

在本目录用 Python 3、nbtlib 运行 `python3 garden_check.py garden-log.txt`。另设 `PYTHONPATH=../crossing6/pending` 并在末尾追加关服副本目录可做同档读盘。
