# 烬石地牢 3.0.2 · 火焰法师测试分支

[下载 3.0.2 测试包](dist/EmberCrypt-3.0.2-Forge-1.20.1.jar) · [3.0.1](dist/EmberCrypt-3.0.1-Forge-1.20.1.jar) · [3.0.0](dist/EmberCrypt-3.0.0-Forge-1.20.1.jar) · [玩法、安装和构建说明](firemage/README.md) · [校验值](dist/SHA256SUMS) · [2.9.1 构建底包](firemage/reference/base.jar)

Minecraft Java 1.20.1 · Forge 47.x · Java 17。安装时只放入 3.0.2 测试包。请先备份世界。

3.0.2 接入铁魔法的持续施法动作。烈焰弹幕单手引导，烈焰吐息双手前伸，焚天箭雨举手施法，爆裂火球蓄力后收招。客户端和服务器需一同更新。动作使用已安装的铁魔法和 Player Animator 资源，无需额外动作包。未安装时保留原有战斗逻辑。

3.0.1 支持暂缓祝福。点等级区或按 K 继续，E 装备页可关闭自动弹出。金币、经验分开上浮。结算可直接在船上选，云雾合拢后返航。地牢内停用饱食回血，保留回春和补给。Ctrl + F8 可切换湿地反光档位。

按 J 在集市进阶、重铸或觉醒，E 查看构筑。四种进阶为烈焰弹幕、爆裂火球、烈焰吐息、焚天箭雨。新开局有 30 金，可立即支付第一次进阶。无铁魔法时有局内基础书和备用法力池。

增量工程位于 [firemage/](firemage/)，使用 JDK 21 和 Python 3.11+ 在仓库根目录运行 `bash firemage/build.sh`。构建使用已核对的 2.9.1 JAR 与本仓库的接口定义，根目录旧版源码保留供查阅。[离线测试记录](firemage/offline-test-results.txt) 仅用于离线验证，尚未在真实 Forge 客户端中测试。

[原主线 2.6.1 说明](README-2.6.1.md)
