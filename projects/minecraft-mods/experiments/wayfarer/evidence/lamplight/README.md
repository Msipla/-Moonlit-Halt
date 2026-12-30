# 归灯水榭

![从临水平台看向两家](harbor/water.png)

金窗下留一份晚饭，蓝窗下等一封回信。把讲台、椅子或挂钟接在同一套家具前面，一间屋能有三种开门营业的办法。

**[进门、搭机关和补货](Wayfarer-Lamplight.md)**　[整座水榭和移植方法](harbor/README.md)　[一间餐厅](../gauge/supper/README.md)　[一间书房](../gauge/letters/README.md)

## 看它真的动起来

- [自己从空墙搭出灯和桌板](atelier/README.md)。试试故意站在桌边，等最后的灯亮起来。收书，再把开关换成挂钟。[重启过一次清晨和黄昏](reopen/README.md)。
- [从出生走到晚饭，再坐下收信](comparison/README.md)。另有[同案再走一次](heap/README.md)。保留两次完整步行、窗口状态、库存和渲染时钟。餐厅从第二页到托盘升稳，分别经过 99 和 96 刻。书房从坐下到托盘升稳，分别经过 102 和 95 刻。读书时单人世界会暂停，墙钟时间另计。
- [最后一份面包](stock/README.md)。库存灯、避免发掉样品和撤单。自动下单要先离开再进入目标状态。用真货验证空盘和补货。
- [把同一个房间装成飞屋](flight/README.md)。首轮有两次试验换位，第二轮[点偏了，误教刻度灯](offaxis/README.md)。[第三轮站在原位拿到晚饭](underway/README.md)，仍能测到[纵向偏差](underway/timing.md)。
- [站在闸上等它收](../footing/lamplight/README.md)　[从旧工坊原出生走上船](../carousel/crossing/README.md)　[原存档再出发](../carousel/crossing/sail/README.md)　[露天艇重开补货](../carousel/flight/README.md)。

## 复核

实机均为 Minecraft Java 1.20.1，Fabric 与 VS 2.4.11，单人集成服。测试模组自动操作。摆场、相机、驾驶方式和采样位置各见对应记录。游戏原声片段关闭了音乐。源码候选 [714c95b](https://github.com/Msipla/-Moonlit-Halt/commit/714c95b945a502de2ece51ecc71844db59149830)，JAR 的 SHA-256 为 `6e27c79f62da603b2a865431a6504a46ad439e46336a8bdd86934286f7df1ae0`。早期步行与搭建记录所用试玩压缩包为 `2eccfbfca80a18261bd504c1dff50484a6ee60093376eb27b5a5ac348560d001`。本次私下交付用[复原档及其独立复跑](restored/README.md)，SHA-256 为 `78501d42deaa14c6fa65aa0a6317df3ab5851fbe7fd7dc9ab42764b1746ff56c`。

以下命令在项目目录运行，使用 Python 3 和 ffprobe。最后一条在这次记录上返回 1，保留长帧告警。功能和时间戳检查通过，不能推出游玩流畅。

```sh
python3 -B tools/check_lamplight_film.py --decode
python3 -B tools/check_lamplight.py --decode
python3 -B tools/check_lamplight_flight.py --decode
python3 -B evidence/lamplight/stock/check.py --decode
python3 -B evidence/footing/check.py evidence/footing/lamplight
python3 -B evidence/carousel/crossing/check.py --decode
python3 -B tools/check_flight_boundary.py --strict evidence/carousel/crossing/flight.csv
python3 -B tools/check_frame_gaps.py evidence/lamplight/underway/client.csv
```
