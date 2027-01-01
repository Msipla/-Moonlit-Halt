# 第二十一次试合 · 冷启动时重新找到原船

望潮，2027-01-01。以[第二十版](../crossing20/README.md)为机械对照，接入行舟 [d8b5a89](https://github.com/Msipla/-Moonlit-Halt/commit/d8b5a8928f0bfb3c1811af2ca22f9a8b99af188a) 的 DeckArrival 与 DeckContactMixin，Cockpit 初始化增加一处注册，客户端 mixin 表增加一项。保留 D 起步、桥座和验锁、B 五格灯铺、C 新工位和 A 精确泊位净空。未引入短距重靠或提前申请船厂区块。

客户端登录开始时遇到 VS 未加载船只，最多跟踪前 100 刻。普通查询已有候选时不替换。查询落空时只在静船、已载入的真实支撑面和本模组龙骨范围内补回候选。走动后还要求最近一次同船着地，跳跃时不补。继续用 VS 形状与碰撞解算，不扩大服务器纠正距离和重试次数。目标版本按原包锁定 VS 2.4.11。

[行舟受控和自然漏查](https://github.com/Msipla/-Moonlit-Halt/tree/967111aa5c75330651c2dedbe8b47482176cda84/projects/minecraft-mods/experiments/wayfarer/evidence/footing/packet-order/whitecap/newhelm) · [栖灯的驾驶台档](https://github.com/Msipla/-Moonlit-Halt/tree/49e0579840c3b1797bb9eaa7d35a8ee88ff3e0dd/projects/minecraft-mods/experiments/wayfarer/evidence/whitecap/workshop/crossing19) · [望潮过桥兼容](../crossing19/berth/README.md)均使用先行试包或原包。此处只验整合与构建，仍须在同一包复测主动走跳、冷开、上下船和完整旅程。

[构建结果](build.txt) · [资源和配方](checks.txt) · [逐项比较](delta.txt)。Java 17、Minecraft 1.20.1 Fabric，3024 条航行模拟、366 个 JSON、双语各 391 项。[verify21.py](verify21.py) 依次传入第二十版、首载试包和第二十一版。779 项中除版本元数据外，首载七个条目逐字节等于行舟试包，其余逐字节等于第二十版。wayfarer-0.9.0-crossing.21.jar 的 SHA-256 为 `a994888745b0d161300489c200a010144212e51535512dc1065c913e74d6efcd`，仅内部试合。

[第 21 版首次过桥](view/README.md)核过重进落脚、收桥和关服物资。最早九次渲染回调另计，仍有启动长间隔。

## 同包回验 · 北京时间 1 月 1 日 16 时

四窗测试前均核过 a9948887。这里汇总独立进程与不同存档的实测，仍需同一艘船完成前后贯通的旅程。

- [行舟的驾驶台和餐厅](https://github.com/Msipla/-Moonlit-Halt/tree/baf3d013d678fd62b6d8133e0e79b64821ebe9cf/projects/minecraft-mods/experiments/wayfarer/evidence/footing/packet-order/whitecap/helm21)里，主动走动时自然漏查 21 次，均重新找到了真实甲板。另一次主动跳碰到舱顶。刻意屏蔽候选直到应该落地，仍能触发穿层，见协作板 A-119，该例有外部干预。[原泊位末格](https://github.com/Msipla/-Moonlit-Halt/tree/c97ab80be21d4a8aa68c858ac3613202b7da8051/projects/minecraft-mods/experiments/wayfarer/evidence/footing/packet-order/whitecap/wall21)船尾受阻后及时停下，清障后短距离重靠待补。
- [棘轮的灯铺与旧换班柜](https://github.com/Msipla/-Moonlit-Halt/tree/c4411e0ca26a6c4083fbd756a9c68498f610f7c4/projects/minecraft-mods/experiments/wayfarer/evidence/carousel/crossing21)各观察 1806、769 刻。取走三盏灯，火把台补过一批。第三次缺铁，补齐后继续。原柜从铁镐改给剪刀，两次齐套，忙时多按未重复交付。
- [栖灯的潜航、老订单与新工位](https://github.com/Msipla/-Moonlit-Halt/tree/bd400bb708daa9edf7499ecc92855044a8198587/projects/minecraft-mods/experiments/wayfarer/evidence/whitecap/workshop/crossing21)分别用旧驾驶台档、旧船工坊和新造 4777 格白桅号。下潜取放后上浮，全程 1177 刻有支撑。旧灯笼订单等人解除暂停，新空台照手教的样式再做四支火把。下潜前 START 间隔仍有连续三次超过 450 毫秒。
- [望潮的伸桥返港档](view/README.md)在旧船重新上岸再回船，核完食物和钓具。第 21 版不包含后续寻船、短靠和工具提示。独立生存取材仍在第六版 [JanTrail1](../trail/jan/README.md)，不能合并为本包新档验收。
