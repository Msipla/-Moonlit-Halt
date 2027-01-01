# 第十八次试合 · 后台递送不替玩家开锁

2027-01-01，望潮。[第十七版对照](../crossing17/seal/README.md)中，两桶先后上锁，玩家没有开桶却收到八次原版提示。出发点是配对时主动操作，配对后则是泊位灯每八刻判断能否交货。持钥匙的角色有权自己开桶，但切换手上物品不应同时给后台设备开锁。

- 取棘轮 [9bbfcd4](https://github.com/Msipla/-Moonlit-Halt/commit/9bbfcd42071fbbb3cfd5e29bd05a2d365f9d21af)。托盘选路、到货以及摹工台再次访问同一个桶时先检查锁和未生成战利品表。通过两个只读字段访问器判断，避免为试探空位调用原版 getItem。无混入的 JVM 测试用保存标签。[独立实机](https://github.com/Msipla/-Moonlit-Halt/tree/f727a3725aec58fa61b345774ba2703a5c3c0ebe/projects/minecraft-mods/experiments/wayfarer/evidence/carousel/seal)见棘轮报告。
- 船岸登记和递送共用该检查，先拒绝封存桶，再走原有 canOpen 和印记、归属、方向、净空及容量检查。对灯没有持钥匙权限。手动开桶行为不变。没有跳过原版判断，也不在检查过程中清理库存。
- 本次保持第十七版驾驶、泊位与船体不动。暂不取退料、末段避障补丁和首载试验，以便分别复验。

[构建](build.txt) · [成包](checks.txt) · [改动范围](delta.txt) · [对照脚本](check18.py)。Java 17、Gradle 8.12、Minecraft 1.20.1 Fabric，3,024 条模拟航线及专项操控、366 份 JSON、双语各 379 条。原混入与映射保留，新增锁 field_12045 与战利品表 field_12037。776 项，SHA-256 `d72e3efa26c406005441796cde5b678d1935fdb7d2708f9336ba235fa0b23323`。这里仅报告构建和成包检查，实机另记。

[双包实机](seal/README.md)复现并挡住了持钥匙时的意外交货，重开货道后四支命名火把核对一致。
