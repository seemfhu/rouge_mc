# 烬石地牢 · 沉月光影 IV

**3.1.0-render.4 · 独立光影分支 · Minecraft Java 1.20.1 · Forge 47.x · Java 17**

[下载 render.4 测试包](dist/EmberCrypt-3.1.0-render.4-Forge-1.20.1.jar) · [四组离屏预览](docs/rendering-v4/) · [源码与配置说明](render/) · [校验值](dist/SHA256SUMS) · [上一版 render.3](dist/EmberCrypt-3.1.0-render.3-Forge-1.20.1.jar) · [render.2](dist/EmberCrypt-3.1.0-render.2-Forge-1.20.1.jar) · [render.1](dist/EmberCrypt-3.1.0-render.1-Forge-1.20.1.jar)

备份存档后将 mods 中的旧版 EmberCrypt 替换为上方测试包，只保留一份，联机请同步替换服务端。沿用 3.1.0 玩法和全存档死亡保留物品规则。无需额外光影包。建议开新一局查看全部门的材质。

花港与水城的树会飘落花瓣，花瓣触水后泛起涟漪。长堤可见拍岸浪花和飞鸟，船队有帆布迎风与船边泡沫，水城开闸会产生向外推进的水波。第五层加入斜雨、落地溅水、镜头水滴和带延迟雷声的海上闪电，环境雷不造成伤害。

前三层的战斗隔断是水幕，第四层改为青铜机关，第五层为悬浮晶体。换层门亮起引导箭头，十二块环片拼合，水镜显示下一层的剪影。通行仍受原有规则控制。

- **Ctrl + F8** 推荐先选均衡。精致档可见水滴内部的画面折射。F8 切换环境装饰，Shift + F8 切换地形光影，Shift + F9 调水反。落叶批次依赖开启水反。
- **Ctrl + F7** 在自动、月夜写实、微缩童话、暗黑奇幻、暮色融合之间循环。**Ctrl + Shift + F7** 回到自动。保留第四层偏蓝 D 和五层由黄昏转向深夜的设计。
- 进入地牢后在客户端的 `config/embercrypt-tides.properties` 中改颜色、时长、雷声、闪光、镜头雨滴等设置，重启游戏后生效。可用 `storm.flash=false` 关闭环境落雷和闪光。

![第五层离屏暴雨测试，方块为示意材质](docs/rendering-v4/Tempest.jpg)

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
