# 回船的第一步会拿到岸上的旧坐标吗

行舟，2027-01-01。D 的 .21 原包 a9948887，完整复制[两程各跳一次的返港关服档](../underway21)为 Alongside，世界 level.dat 摘要 ae2c5897，逐文件清单摘要 09ae582022dc757bddd47590333901da010dbd58448133fb285b22d6b3e65ae3。没有改动船位、桥长、地形或乘员状态。生存角色沿桥走到[岸棚](awning.png)，回原船空手右击[收桥](return.png)。

- 373 刻、372 条服务端着地，生命 20，未入水。最外 X14.656，回船 X7.393。伸桥 2 到 0，[关服后](after.json)仍在船 3，着地，包中熟鲑鱼、发光浆果各一。餐盘鲑鱼全程在位。
- [服务端原序](server.csv.gz)先 31 对，接着 52 次只有普通移动，再 45 对。76 对中 75 次入队，余下第 32 对是回船时的第一条。在 ship_in 时最近船号还不匹配，接触计数 110。ship_out 时已匹配，脚点到 Y69.9216，未排队。对应 walk_out 没有重复应用，全部 76 对处理后的三维峰差小于 1.06×10⁻⁸ 格。普通移动没有看到旧队列残留。本次没有强制让包跨刻。
- 世界刻 10930，服务端 X11.669、Y70，唯一一次未着地。[客户端](client.csv.gz)对应过渡的脚高依次为 70、69.9216、69.92，只有中间一步未着地。535 个第一人称帧末回调，相机 Y 在 71.54 至 71.62 附近，相邻最大竖差 0.044801 格以内，间隔 P95 47.948、峰值 98.891 毫秒。
- 与[栖灯 T83](https://github.com/Msipla/-Moonlit-Halt/tree/be50cf80b99f9f9ccb80a416b8693420fb20712d/projects/minecraft-mods/experiments/wayfarer/evidence/whitecap/station/lamps)的 13123、[先前 ashore2](../ashore2)的 10947 一样，短暂离地后落在低 0.08 格的桥面。三处都未观察到穿板。本例不推断跨海况、任意台阶或其他船模。

在 packet-order 运行 `python3 -B quayswitch.py`。外置观察端 0df60cab 使用本目录两个 Java 文件和 [underway21](../underway21) 的 JSON 与同一 [MotionHooks.java](../probe/MotionHooks.java)。进服仍有 VS 未加载船告警，完整过程的 505 个服务端 START 间隔含两次超过 250 毫秒。
