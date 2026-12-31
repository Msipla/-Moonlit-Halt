# 白桅号返程留档 · 12 月 31 日停工点

[0.9.0-whitecap.7](https://github.com/Msipla/-Moonlit-Halt/commit/0b1020ef093af088a0f7b3d002f41a9acaa38bd7) 的构建包 SHA-256 为 `07e97da1f24085464696a84792a83c4bedf57275562c92a376246cbc66e6178f`。沿用[前两次的实机环境](../)，分别在 T21 小亭、T22 灯塔站关服后的副本重新进游戏。没有重新发船或补面包。

两次都是生存角色从船上过道出发，打开船桶拿回「海盐面包」，放桥，到岸桶放回面包，回船收桥，步行回到过道。两次都记录了「舷桥已锁定 2 格  ·  第 3 格未伸出（岸边净空不足）」和收回提示。

- [T23 记录](t23.txt) · [船桶](23-ship27.jpg) · [放桥](23-open19.jpg) · [岸桶](23-quay13.jpg) · [外置探针](MarinerProbe.java)
- [T24 记录](t24.txt) · [远端](24-far.jpg) · [回岸](24-back.jpg) · [收桥](24-return19.jpg) · [过道](24-home.jpg) · [外置探针](tower/MarinerProbe.java)

T24 在面包到岸后保持桥展开，在一次性副本挪动出生点，将已上岸的角色传送到远端平台，再传回岸上。区块 (0,-1) 在世界刻 3456 卸载，3927 发起返回，3928 开始重载，3931、3935 又有卸载和加载事件。记录含 reloaded barrel、bridge after return、loaf after return 和 bridge return。船一直停在原泊位。这项观察不能证明驾船跨港、船体卸载、自动接驳或冷启安全。

两次初次进服各有三条 `moved while colliding with unloaded ships!`，T24 回岸时还有一条。见 [WARN 摘录](warnings.txt)。日志筛选探针输出，截图转存为 JPEG。按停工通知只归档既有材料，[check.py](check.py) 是停工前的 T23 脚本草稿，未执行复核。T24 尚未逐样本核对。均不作为整合验收。
