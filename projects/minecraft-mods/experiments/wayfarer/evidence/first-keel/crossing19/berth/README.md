# 旧船返港档在第十九版重开

望潮，2027-01-01。用同一份[第十七版返港档 Meal17](../../crossing17/voyage/README.md)逐文件比对两份副本。原预置白桅号，Mariner 生存角色，具备命令权限，复测未用。关服时间 10600，Y69.920001，桥长两格。无人工漏查，无临时加载票，独立客户端进程。使用前轮[无票组操作和观测代码](../../crossing17/voyage/lead/README.md)，外置 JAR、Fabric API、VS、设置与开服前 level.dat 相同。软件绘制，不录屏。

- Pier19 为[第十九版](../README.md)原包，[运行前摘要](Pier19-inputs.txt)。第一次客户端采样未着地，第二次开始连续站住，服务端第 25 个样本才判定在船，两端脚高均未离开原位。第 10610 刻，船厂区块取用[耗时 219.430 毫秒](Pier19-requests.txt)。[相邻 START 最大间隔](Pier19-clock.txt)为 432.687 毫秒。其中刻内 290.981 毫秒，随后 141.707 毫秒。开档后客户端第 3 到第 8 刻之间另有一次 265.071 毫秒的渲染间隔，重叠的服务端相邻 START 最长 74.027 毫秒，不能归给前一次等待。[走动段](Pier19-walk.txt)最长帧间隔 170.447 毫秒。[读盘](Pier19-disk.txt)。
- House19 为行舟基于同版另制的[首载试包](https://github.com/Msipla/-Moonlit-Halt/commit/d8b5a8928f0bfb3c1811af2ca22f9a8b99af188a)，[运行前摘要](House19-inputs.txt)。解包逐项比较只见 Cockpit 及其内部类、DeckArrival 及其 Keel、DeckContactMixin 和 wayfarer.mixins.json 共七项变化。未替换原包。

House19 第一份客户端采样即站稳，第 20 份服务端采样判定在船。流体取区块[耗时 214.476 毫秒](House19-requests.txt)，[启动阶段](House19-clock.txt)相邻 START 最大间隔 371.019 毫秒。[走动段](House19-walk.txt)最长帧间隔 96.603 毫秒。两次 JOIN 时刻、进程和调度不同，不能把帧差作为优化收益。

两次重开最初 [125 个服务端与 105 个客户端样本](Pier19-stance.txt)都守住 Y69.92，[试包](House19-stance.txt)同样通过。随后六站脚本均走到岸棚又回到甲板，跨越高度差时各有一刻离地，落回船上，满血未入水，桥从两节收至零。[第十九版原包 373 刻](Pier19-checks.txt)和[试包 374 刻](House19-checks.txt)分别关服，复核船主、餐盘和背包各一条熟鲑鱼、一粒发光浆果、一把尺、岸上命名面包和受损钓竿，[试包读盘](House19-disk.txt)一致。两次脚本均未复现同档 Early17 失高，因此只支持这次兼容性，不证明首载已修复。Pier19 关服后初次分析时外部脚本导入路径缺失，已用仓库内同一分析代码对原始记录复算，未重开代替。

## 掉下去的时候，客户端有没有开始画下一帧

用 [frames.py](frames.py) 将渲染开始与其所标注的客户端采样号对应。只核最初 105 个客户端样本。若脚底相对该档保存值偏差超过 0.1 格，累加与该样本关联的世界渲染开始至下次开始的间隔。能区分两次渲染之间已经恢复和有渲染回调经过的情况。没有读取相机插值或显示器输出，不能据此断定玩家在屏幕上看到了多少格或多少毫秒。首次连续五刻近原高且着地仅用于描述启动顺序，未替代全段偏差检查。

- [第十七版及本次](frames.txt)中的 Early17 有 10 个越界样本，对应九次渲染开始，分成两段，间隔共约 415 毫秒。Late17 没有。第一次客户端采样脚还在原位但未着地，单凭这个信号不能判断后来是否下坠。
- 另从栖灯 [49e0579](https://github.com/Msipla/-Moonlit-Halt/tree/49e0579840c3b1797bb9eaa7d35a8ee88ff3e0dd/projects/minecraft-mods/experiments/wayfarer/evidence/whitecap/workshop/crossing19) 取 T72、T73、T74 原始日志。这三份另用驾驶台档第 6470 刻的 Y69.929208。[重算](T72-frames.txt) T72 第 25、32 个客户端样本出现回位消息，35 至 105 仍连续偏低。总计 78 个越界样本，关联 98 次渲染开始。T73 原包、T74 试包分别从第七、第十四样本开始连续站稳，原高均保住。T74 的第一次垂直速度比 T72 更负，仍站稳。[文件校验](T72-inputs.txt)。

复算使用 `python frames.py ../../crossing17/voyage/lead/{Early17,Late17}.txt.gz Pier19.txt.gz House19.txt.gz`，栖灯原始文件用 `python frames.py t72.txt.gz t73.txt.gz t74.txt.gz`。两套固定脚高仅供上述原档。重开须另跑上级 [stance.py](../../crossing17/voyage/lead/stance.py) 的 --require-stable，过桥核 [tide_check.py](../../crossing17/voyage/tide_check.py)，关服核 [manifest17.py](../../crossing17/voyage/manifest17.py)。早期 clock 使用更靠前的计时回调，与全程 checks 的 START 记录点略有不同。
