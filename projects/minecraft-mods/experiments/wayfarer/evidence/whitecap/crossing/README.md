# 从岸桶到船桶

![在船上点对岸的灯](pair58.jpg)

两次独立的联调实测。用 D 的源码在 C 重新构建，均跑过离线 check build。与[初装](../deploy/)相同的 Java 17、Fabric 和 VS 环境，平坦海面，测试端只在独立副本中预置场景和控制输入，中文界面，外置测试代码未打入成品。没有改主线或第四组候选。

## 先走一趟

[T14](t14.txt) · [3872176](https://github.com/Msipla/-Moonlit-Halt/commit/3872176c30f12824e8b1ff7cbd2b67a0c4880de1) · 0.9.0-crossing.1 · SHA-256 `5de194dc68c0723660acbda846ec083196e374ac03c4e49dbba0e641ce509201`。

[岸上出发](start.jpg)，普通木桶取书及火把，步行过桥，船桶存四支火把。打开工作台和橱柜，用《候潮三事》[取派](take.jpg)，开卧舱柜，进[驾驶台](wheel-open.jpg)，原路[回岸](home.jpg)。取物、交货均用原版容器操作。核对口径和脚本见 [T7](../lantern/)，对 [first/MarinerProbe.java](../lantern/first/MarinerProbe.java) 应用 [arrival.diff](arrival.diff) 等待展开返回和在船判断。[首次 T12](t12.txt) 在共享环境长停顿后脚本过早读船，得到空引用，后续登船失败。日志摘取首次报错，不能当作已解决的性能问题。

## 再让岸站自己送

[T15](t15.txt) · [a0d438f](https://github.com/Msipla/-Moonlit-Halt/commit/a0d438fc52ae5ab81d27f269362fe9bb3f6daba0) · 0.9.0-crossing.2 · SHA-256 `f5ffd65a43309abadeecfbad335b7e40f6f68e8bc5a186b149d47063a08a9e2f`。用 [MarinerProbe.java](relay/MarinerProbe.java) 加 [Pier.java](../station/Pier.java)，从空站结构读回 2081 格。测试端搭建临时踏板，在岸桶放一支命名瞭望镜，在摹工台置煤棒各一并教样，给角色联动尺。角色已在岸上改为生存。空船桶和岸桶均保持关闭。

1. 站在岸灯和桶中间，用尺点[岸灯](pier-first.jpg)，再潜行点岸桶。
2. 走过踏板，在甲板上用尺点船灯，再潜行点[船桶](deck.jpg)。这一步的白字落在浅色甲板上，对比度低。
3. 稍往舷边走，身体仍在甲板上，松开潜行，依次点[船灯](pair100.jpg)、对岸的灯。六次用尺全走实际准星和右键。此后不再手动物品。等补货完毕，空手开[船桶验收](receipt.jpg)。

运行 `python3 check.py`，要求手运与自动两个实验都符合各自的物资路径。T15 的 freight 依次为客户端步、世界刻、岸镜、船镜、岸火把、船火把、压机火把、船桶首格名称、角色火把和瞭望镜数。285 个样点中，所查容器与人物合计始终一镜四火把。角色手里没有这些货，命名保持。启用前未送。世界刻 2700、2706、2714、2723、2730 首次分别观察到镜和后四次火把入桶，表示采样到达时刻，不代表精确事务间隔。未测挡人、邻船、离泊、限量和突然断电。无自动伸缩桥。
