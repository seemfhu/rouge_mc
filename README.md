# 烬石地牢 · 沉月光影 II

**独立光影测试分支 · 3.1.0-render.1 · Minecraft Java 1.20.1 · Forge 47.x**

[下载测试包](dist/EmberCrypt-3.1.0-render.1-Forge-1.20.1.jar) · [本次源码、构建与性能记录](render/) · [五组同机位对比图](docs/rendering/) · [校验值](dist/SHA256SUMS)

客户端和服务端替换原来的 EmberCrypt，mods 文件夹只留一份。保留 3.1.0 的五点晋升、商铺、精英奖励和全局死亡保留物品规则。建议先备份存档。想看清倒影，可用 Ctrl + F8 选择均衡或精致，用 Shift + F9 选择明澈。

左侧为 3.1.0，右侧为本分支。以下是地图生成器和包内着色器的离线渲染，基础方块材质为示意。

![湖心王庭](docs/rendering/Mooncourt.jpg)
![铜灯集市](docs/rendering/Market.jpg)
![樱津花港](docs/rendering/Garden.jpg)
![铜灯船队](docs/rendering/Fleet.jpg)
![风暴之眼](docs/rendering/Storm.jpg)

---

# 烬石地牢 3.1.0 · 命运织造

[下载 3.1.0 测试包](dist/EmberCrypt-3.1.0-Forge-1.20.1.jar) · [3.0.4](dist/EmberCrypt-3.0.4-Forge-1.20.1.jar) · [3.0.3](dist/EmberCrypt-3.0.3-Forge-1.20.1.jar) · [3.0.2](dist/EmberCrypt-3.0.2-Forge-1.20.1.jar) · [3.0.1](dist/EmberCrypt-3.0.1-Forge-1.20.1.jar) · [3.0.0](dist/EmberCrypt-3.0.0-Forge-1.20.1.jar) · [玩法、安装和构建说明](firemage/README.md) · [校验值](dist/SHA256SUMS) · [2.9.1 构建底包](firemage/reference/base.jar)

适用 Minecraft Java 1.20.1、Forge 47.x、Java 17。先备份世界，客户端和服务端同时换成 3.1.0，同一 mods 文件夹只保留一份 EmberCrypt。沿用整个存档死亡保留物品的规则。

## 这一局怎么玩

1. 右键沉月钥匙或输入 `/ember enter`。法术书可从局外带入，没有书也能用局内基础书。按 B 切换自动探索。
2. 普通升级从七张基础祝福中选。带法术或火法标签的祝福每拿一张累积一点，重复有效。五点时选烈焰风暴、爆裂火球或焚天箭雨，也可稍后晋升。缺蓝时改用免费火焰箭。
3. 精英领悟可选当前形态的专属祝福，也可保留或拆成两次基础选牌。按 K 暂缓或继续。战斗中可预约战后选择。
4. 经过已清理的鱼市、巡堤站、补给船、前三层出口或第四层集市，按 J 购买共鸣、重铸、铭刻或祈愿。烈焰风暴可改造成烈焰吐息。按 E 查所有配方、当前形态的实际频率和法力消耗。

四种形态各有六张专属。八种共鸣最多装备三种，另有五种铭刻和四种传说联动。落雷从敌人头顶降下，三级会在首次落点留下短时雷暴。已安装的铁魔法可提供弹体、粒子和施法表现，伤害由地牢结算。

[分支源码与玩法明细](firemage/) · [离线测试记录](firemage/offline-test-results.txt) · [原主线 2.6.1 说明](README-2.6.1.md)

在仓库根目录运行 `bash firemage/build.sh`，需 JDK 21、Python 3.11+。这是基于 2.9.1 底包的增量工程，根目录旧工程保留。离线测试使用接口桩，游戏内画面、手感、性能和联机仍需实机验证。
