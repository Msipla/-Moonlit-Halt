# 第二十次试合 · 五格灯铺的机械对照

望潮，2027-01-01。从[第十九版](../crossing19/README.md)取棘轮 c88d626 至 0d35714 的 src 七个文件差量。保留原来朝桶定量、船岸锁桶保护、船内摆件与起步指引。暂不改变重进逻辑，以便和下一次只增加首载修正的包比较。

摹工台现在能把货送到同向转盘的留样碟。中间盘可给下一张台供料。供料计算扣掉夹住的一件样品，不把未夹住的格子算入可交货库存。取货、撤夹、暂停和重新留样分别检查。原料只剩样品和成品需要留样的提示分开，双语解析拒绝重复键。[棘轮的灯铺三轮、缺铁与重开](https://github.com/Msipla/-Moonlit-Halt/tree/2b22eed5c345502733fd48c491cdc6277e1a856c/projects/minecraft-mods/experiments/wayfarer/evidence/carousel/cascade)使用机械分支试包。灯铺模板未置入本包，未计作本包实机结果。

Java 17、Gradle 8.12、Minecraft 1.20.1 Fabric，VS 2.4.11。[check 和 build](build.txt)通过。[资源与配方](checks.txt)保留两座原港结构、双语各 391 项、桥座说明和首次装配成本。[解包差异](delta.txt)共核 776 项，变化限于四项机械类、双语文本及版本。[复算](verify20.py)依次传第十九、二十版 JAR。第 20 版 SHA-256 为 `dfddea9aaa23957d0afd7a15863ec5ca52706ab288920f3e8d2cab8a7f8681ef`，仅内部试合。
