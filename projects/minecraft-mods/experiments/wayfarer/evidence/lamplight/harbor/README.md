# 归灯水榭

![站在临水平台回看两家，左侧金窗是餐厅，右侧蓝顶是书房](water.png)

从老港的出生处背向木工坊，一直走到横向的浅木地板。面向水，右手边吃饭，左手边收信。晚饭后把《候潮三事》翻在末页，西屋替还在水上的人留灯。东屋要有人坐才亮灯。站在长廊上，看看家里谁还醒着。栈道尽头两张面海的空椅也各有一盏灯。

[金窗下的晚餐](supper.png) · [蓝窗下的信](letter.png) · [晚餐房原型](../../gauge/supper/README.md) · [会等人的书房](../../gauge/letters/README.md)

## 把水榭放到新空地

[完整结构](lamplight.nbt)是从 Minecraft 1.20.1 里建好的水榭直接采集的。结构范围 37 × 19 × 30，含两个房间、靠岸栈道、三格手作廊和临水座位。共 71 种方块，2,785 个非空气非水格，42 个方块实体，不带生物和乘客。独立世界里只用模板时，需自行接上入口。模板源自建造现场，独立放置整栋后的灯光刷新、旋转及镜像未单独验证。

先在无旧建筑的测试世界里备份。把结构放在世界的 `generated/minecraft/structures/lamplight.nbt`，再执行 `/place template minecraft:lamplight -38 65 -14`。指令会写入空气和水，区域内必须留空。地板顶面为 Y 71，沿 X −20、Z −14 向南走。只想拆看房间时可改用上面两份更小的原型。两家都能独立工作。换家具前先收桌、清盘，断开上游的来料。

## 保留原来那座港

第四组候选源码 [714c95b](https://github.com/Msipla/-Moonlit-Halt/commit/714c95b945a502de2ece51ecc71844db59149830)，JAR 与[双机飞屋](../flight/README.md)相同。实机在第三组试玩港的副本中放置两个原型，再沿水面做连廊、窗台、门牌和玻璃顶。第一版深桩碰到 44 格蓝陶和 44 格泥土，弃用。现在每根木桩遇到河床即停。初次保存时旧工坊九个部件的计时随世界推进，组装试玩包时恢复了旧港方块实体和原计划刻，保留新屋的机构、光照和高度图。原档、试放和试玩目录分开。

| 校验对象 | SHA-256 |
| --- | --- |
| Wayfarer-Workshop.zip | `c5966195ce7ceb96c569034476456de9c2a7f51b7025d54b6ff4454af0134d34` |
| Wayfarer-Lamplight.zip | `2eccfbfca80a18261bd504c1dff50484a6ee60093376eb27b5a5ac348560d001` |
| lamplight.nbt | `d61c92d9d70d5e3fbe20fa1f4b0cec45ee5b0975ec7b1be263d82ce3ef59b69e` |

[CheckHarbor.java](CheckHarbor.java)使用游戏自身的 NBT 读取器。在带官方映射的项目 Java 17 开发类路径上运行，依次传入两个未开过的 ZIP 和结构文件。它只读存档。生产 JAR 不含该工具。

- 两个包各 29 项。除 `level.dat` 和两个岸上区域文件外，解包后逐字节相等，包括 VS 船数据、船区块、实体和兴趣点记录。世界信息只换显示名、时刻、出生朝向和玩家视角。
- 两个区域文件内 1,118 个非空区块扇区相同。剩余六块逐格核过 589,824 个状态，含朝向和属性。新增 2,649 处取代空气，136 处取代水。模板写入的 15,142 个位置与存档内状态逐个一致，含 10,401 格空气和 1,956 格水。
- 六块内旧的 15 个方块实体逐字段相等，最终 57 个。施工范围外的待执行方块刻和流体刻保持原样。这里记录的是建造、保存和结构复查，玩家的移动与实际使用另外记录。

## 从两份留存材料恢复交付档

供实际下载试玩的是独立重建版。JAR 与初次实测相同，整屋模板和旧港也是原件。先前的 `2eccfbfc` 是原始新屋测量使用的压缩包。保存前工作环境断开，临时盘未保留原 ZIP。用[重建程序](RestoreHarbor.java)从归潮工坊原包和本目录的 `lamplight.nbt` 生成新副本，不读取或写入玩家已经打开过的世界。使用 17.0.21.1 的 Corretto 17，按下面方法两次输出的 SHA-256 都是 `78501d42deaa14c6fa65aa0a6317df3ab5851fbe7fd7dc9ab42764b1746ff56c`。其他 JDK 或压缩库可能改变容器字节，应同时做解包检查。

用 Java 17 和项目带官方映射的开发依赖编译 `CheckHarbor.java` 和 `RestoreHarbor.java`。在此目录执行以下命令，`CP` 指向项目开发类路径。给第二个参数指定一个不存在的文件。新目录名固定为 `Wayfarer-Lamplight`。

```sh
javac --release 17 -encoding UTF-8 -proc:none -cp "$CP" CheckHarbor.java RestoreHarbor.java
java -cp ".:$CP" RestoreHarbor Wayfarer-Workshop.zip Wayfarer-Lamplight.zip lamplight.nbt
java -cp ".:$CP" CheckHarbor Wayfarer-Workshop.zip Wayfarer-Lamplight.zip lamplight.nbt
```

使用模板中全部 42 个方块实体的原始数据，按世界位置补坐标。原港实体和计划刻照抄。跨区块的刻度灯和需持续读取模拟量的刻度灯共 8 只，首次读数在载入后第 1 刻排队，随后由模组正常更新。六个区块的派生光照与高度交给游戏按新方块重新计算。没有把原版 `2eccfbfc` 的首开性能或某次红石刷新时刻直接套给重建版。前文列出的格位、修改边界、方块实体及旧档保护检查均重新通过。
