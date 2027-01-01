# 白桅号往返 832 格 · 双站实际卸载与交货

2027-01-01，望潮。隔离平海 LongSea1，使用 [crossing.8 原包](../README.md)。沿用 [前两次](../../crossing6/voyage/README.md) 的平台、坐标系与预置，拉长两站间距至 416 格。此处为实机脚本试验，尚未验证自然地形生存、转向、多人和玩家手动靠泊。

## 返回原岸，无须重新配对

[区块事件及操作](long-log.txt) · [连续账目](cargo.csv.gz) · [时序](times.csv.gz) · [复算和关服读盘](stats.txt)

同一艘 3 号白桅号。测试端部署站点与船、预填两岸同名带标签的火把、定位船主，切回生存后经服务端交互入口操作，调挡直行，再倒车返航。自货位定位起 4,961 个连续样本满血在船。桥伸出时加挡未离港，收桥再给挡才启程。没有用传送跳过航段。

| 阶段 | 观测到的 Fabric 区块事件（刻） | 船桶变化 |
|---|---|---|
| 小亭离港 | 小亭 0 加载，灯塔 25 加载、61 卸载 | 0 → 2 |
| 灯塔靠泊 | 灯塔 1421 重载，小亭 1597 卸载 | 未配对等待，设为 5 并配对，2 → 5 |
| 返抵小亭 | 小亭 4159 重载，灯塔 4496 卸载 | 原配对有效，先保持 5，再调到 7，5 → 7 |

两次远站停靠时另一站完整区块均不可读。七次交货均在静止靠泊后，最小间隔 8 刻。正常关服后独立读取两个站点及船体区块，库存从 4 / 6 / 0 变为 0 / 3 / 7，两岸仍指向同船、同封记。目标 7，玩家样品另有 7，未参与补货。

## 画面与耗时

- [小亭首批已补够](LongSea1-6.png)可见提示。[灯塔未配对](LongSea1-10.png)和[回程已补够](LongSea1-12.png)只有顶部制动、底部操作消息。客户端已经收到 PAIR 和 ENOUGH，准星下的说明仍不可见。后续核对导航警告与靠泊提示能否并存。
- 软件绘制 1056×660，限 40 帧。进入货位后 7,699 个帧间隔，P95 为 43.16 毫秒，最大 173.28 毫秒。此段 4,960 个服务端刻，最大 145.67 毫秒。包含生成与装船的准备阶段有两刻超过 250 毫秒，峰值 5,348 毫秒。尚未单独定位耗时，不能推断大型基地无长帧。

## 复核

在本目录使用 Python 3 和 nbtlib。重新读取区块需把本次已关闭的世界目录作为首条命令最后一个参数，坐标限定于本例。存档不入库。

```sh
TEST_DISTANCE=416 PYTHONPATH=../../crossing6/pending python3 route_check.py cargo.csv.gz
python3 ../../crossing6/voyage/shore_events.py cargo.csv.gz long-log.txt
python3 ../../crossing6/voyage/sea_clock.py cargo.csv.gz times.csv.gz
```

复现用 [ocean.py](../../berth/ocean.py) 从干净的演示包生成一次性平海。外置客户端测试模组以 [VoyageView](VoyageView.java) 为入口，连同 [SeaRun](SeaRun.java)、[CargoTrial](../../berth/CargoTrial.java)、[FrameClock](../../crossing5/FrameClock.java) 编译映射，环境变量 PORT=LongSea1、TEST_DISTANCE=416。观察器只用 getChunkNow 读取远端现有完整区块。截图和外置脚本均未打进本体。
