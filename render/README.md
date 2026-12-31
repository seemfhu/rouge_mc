# 沉月光影 IV · 3.1.0-render.4

[测试包](../dist/EmberCrypt-3.1.0-render.4-Forge-1.20.1.jar) · [四组离屏预览](../docs/rendering-v4/) · [render.3 测试包](../dist/EmberCrypt-3.1.0-render.3-Forge-1.20.1.jar) · [上一版设计记录](https://github.com/seemfhu/rouge_mc/blob/e8512b45c75b0601818722a74c11403ecffdc1b0/render/README.md) · [SHA-256](../dist/SHA256SUMS)

Minecraft Java 1.20.1，Forge 47.x，Java 17。备份存档后在 mods 内替换旧版 EmberCrypt，联机两端使用相同版本。无需外置光影包。继承 3.1.0 的玩法、全局死亡保留物品设置与 Skywake 可选返航过场。

## 五层光照

自动模式以楼层为单位推进时间。换层沿用原有云雾过场，同一层在房间之间移动不会改变时间。四套风格的参数集中在 [Dusk.java](src/io/embercrypt/client/Dusk.java) 和三个片段着色器中。

| 楼层 | 自动模式 | 观察位置 |
|---|---|---|
| 1 樱津花港 | B 微缩童话 | 樱树透光、粉金色石板与绿松石浅水 |
| 2 白鹭长堤 | 52% B ＋ 48% D | 云隙光落在堤岸，桥下水道转冷 |
| 3 铜灯船队 | D 暮色融合 | 船舷暖灯、甲板明暗和深色航道 |
| 4 沉月水城 | 60% D ＋ 40% A，额外减弱暖色直射 | 集市檐口偏蓝，灯芯保留暖色，水闸边缘有反光 |
| 5 风暴之眼 | C 暗黑奇幻 | 冷紫环境、橙红灯火、暴雨与浪尖 |

## 客户端操作

在地牢内结束转场、关掉菜单后操作。风格覆盖在本次客户端运行期间跨层保持，重启恢复自动。

| 按键 | 操作 |
|---|---|
| Ctrl + F7 | 自动 → A 月夜写实 → B 微缩童话 → C 暗黑奇幻 → D 暮色融合 → 自动 |
| Ctrl + Shift + F7 | 直接回到自动，第四层看偏蓝的 D |
| Ctrl + F8、Shift + F8 | 分别切换光照质量、地形光影开关。建议先打开地形光影并选均衡 |
| F7、Shift + F7 | 开关建筑光照、切换同屏对比。左关右开，共用地面、雾、水和泛光 |
| F8、F9、Shift + F9 | 分别切换环境装饰、泛光、水反 |

第四层在集市站定，切换自动、纯 D 和纯 A，观察棚布、岸边、水面和灯柱。对白天和深夜也可以用同一位置比较。画面中心留给玩家、攻击预警和技能。切换风格不会更改战斗数据、天气事件和伤害结算。

若同屏左右相同，可在 logs/latest.log 搜索 `[embercrypt.grade]`。Active 表示至少一次建筑绘制成功，Frame skipped 会报告首次跳过原因。第三方渲染器替换主缓冲、多重采样或特殊颜色格式可能导致跳过。初始化失败后按 F7 手动重试，避免每帧重复编译。使用 `-Dembercrypt.skipGrade=true` 可固定关闭建筑光照。紧凑水反使用 `-Dembercrypt.mirrorScale=4`，方块贴图读取兼容性回退使用 `-Dembercrypt.paletteOnly=true`。

## 环境与门

- [Orchard](src/io/embercrypt/client/Orchard.java) 在水面烘焙线程提取树冠、岸线和水闸坐标。用原始缓冲区身份关联小型轨迹表，避免过期任务串层。第一层和第四层的叶片从实际树块出发，水中落点经过水域掩码校验。叶片和波纹使用同一时钟和落点，落水后继续短距离漂浮。第二层有斜飞的海鸟和拍岸浪花，第三层有船边飞沫。第四层水闸由关闭变为打开时才发出水波。
- [Drift](src/io/embercrypt/client/Drift.java) 在水面原有状态内批量绘制可见的叶片、光点、海鸟、飞沫和靠近水面的暖色法术光产生的蒸汽。F8 或水反关闭时会停用这批效果。树冠、船帆和高处灯光用材质明暗与局部偏移表现风吹，碰撞和几何不移动。水面另有鱼影、倒影扰动和岸边碎浪。
- [Squall](src/io/embercrypt/client/Squall.java) 复用第五层的阵风和关卡时钟，暴雨有远处雾带、世界空间雨丝、场地水花和近镜头雨丝。雷柱落在预设海域，水面按同一坐标反光，雷声按距离延迟。这里不生成闪电实体，也不引入伤害或着火。陆地溅水按现有场地和栈桥轮廓裁剪，未逐滴模拟所有屋顶。菜单期间隐藏水滴。环境音复用原版音效与天气音量。
- [Locks](src/io/embercrypt/client/Locks.java) 只观察已加载且在视野内的门，按客户端实际方块状态播放动画。关门时门心换用原版浅蓝色玻璃，碰撞和开门状态不变。前三层为退向两侧的水幕，第四层为旋转青铜锁，第五层有八颗悬浮晶体。关闭动效时玻璃仍在。
- [MoonGate](src/io/embercrypt/client/MoonGate.java) 沿用原门所在平面和换层条件。通关时十二块环片归位、水珠逆升、门前箭头亮起。门中展示下一层的程序化剪影，不需要同时加载下一张地图。展开效果不阻塞通行。

## 自定义

第一次使用新版效果时，客户端会尝试在 Forge 配置目录创建 [embercrypt-tides.properties](embercrypt-tides.properties)。已有文件保持不变，文件缺失或不可读时使用内置参数。编辑后重启，单人和联机均只影响本机显示。

| 设置 | 作用 |
|---|---|
| `storm.flash`、`storm.thunder` | 分别控制环境雷柱及闪光、延迟雷声 |
| `storm.lensDrops`、`storm.rainSound` | 分别控制镜头雨滴、雨声 |
| `harbour.drift`、`harbour.ambience` | 前四层飘落与水面附加效果、港口环境音。关闭 drift 也会停用该批次附带的环境音 |
| `gates.animated` | 战斗隔断门特效，保留实体障碍 |
| `gate.openSeconds`、`gate.closeSeconds` | 开合动画时长，默认 0.65 秒、0.30 秒，允许 0.1–1.5 秒、0.1–1 秒 |
| `portal.unfoldSeconds` | 月环展开用时，默认 1.45 秒，允许 0.1–4 秒 |
| `gate.water`、`gate.brass`、`gate.amethyst` | 三类隔断主色，六位十六进制 RGB，例如 `gate.water=39D2EF` |
| `portal.water`、`portal.gold`、`petal.tint` | 月渡水色、金色装饰和花瓣亮部颜色，留空恢复默认 |

启动参数 `-Dembercrypt.noFlash=true`、`-Dembercrypt.noThunder=true`、`-Dembercrypt.noLensRain=true`、`-Dembercrypt.noRainSound=true`、`-Dembercrypt.noDrift=true`、`-Dembercrypt.noHarbourSound=true`、`-Dembercrypt.skipLocks=true` 可分别强制关闭对应项。

## 开销和验证

- 前四层在原水面通道上传最多 8 个接触波，只有相交的水面网格计算波纹。飞行物按视野裁剪，性能、均衡和精致档最多各 18、44、64 个，合计最多多绘制一批。隔断门无可见动效时不画，最多一批。换层门沿用原有的一次绘制。未增加服务端粒子或天气同步包。
- 第五层性能档保留雨幕与雷柱。均衡增加地面水花、前景雨和镜头水滴高光。精致档额外复制宽高各四分之一的场景色用于折射，1080p 的 RGBA8 缓冲约 0.49 MiB。无 CPU 画面回读。高档树叶和帆布局部增加颜色、深度取样。
- [预计算数据](bench/paired-4.csv) 在同一 JVM 用隔离类加载器逐层交替测量。各版七轮，前三轮预热，后四轮各 20 个样本。光照与水面先按样本求和再取中位数。未运行 Forge 客户端，数据仅对应换层和机关更新时的预计算，不能推算游戏帧率或显卡负载。

| 版本 | 光照 CPU | 水面 CPU | 合计 CPU | 经过时间 |
|---|---:|---:|---:|---:|
| render.3 | 133.06 ms | 25.57 ms | 155.59 ms | 159.21 ms |
| render.4 | 137.05 ms | 26.19 ms | 160.63 ms | 161.91 ms |

验收覆盖 32 种子 × 5 层，共 95,200 次门方块更新和 1,812 个门面，开闭占用一致。五层水域边界和可行走行数据与上一版一致，第四层部分门的材质和墙面受光范围有预期变化。两个水反分辨率均检验落叶起点、入水点与批次数量。离屏 GL 验证了三种封印、四个目的地、水滴中心净区、雨幕和 128 秒循环接缝。真实 Forge 事件顺序、声音播放、第三方渲染器兼容性和帧时间需要实机确认。

## 复现

在根目录用 JDK 21、Python 3、Bash 构建，输出 Java 17 字节码。使用仓库内已校验的 3.1.0 底包，构建期间对缺少 Forge 编译期注解的提示可忽略。签名桩不会进入 mod。预览测试另需 Mesa EGL/OpenGL、NumPy 和 Pillow。

```bash
bash render/build.sh
bash fixture/bytecode.sh
bash fixture/texture.sh
bash fixture/styles.sh
bash fixture/tides.sh
bash fixture/locks.sh
old=dist/EmberCrypt-3.1.0-render.3-Forge-1.20.1.jar
new=dist/EmberCrypt-3.1.0-render.4-Forge-1.20.1.jar
bash fixture/run.sh "$old" fixture/v3
bash fixture/run.sh "$new" fixture/v4 1 0 check
MIRROR_SCALE=4 bash fixture/run.sh "$new" fixture/compact4 1 0 check
python3 fixture/verify.py fixture/v3 fixture/v4 --glass-locks
python3 fixture/verify.py fixture/v3 fixture/compact4 --glass-locks
bash fixture/drift.sh "$new" fixture/v4
MIRROR_SCALE=4 bash fixture/drift.sh "$new" fixture/compact4
java -Xmx768m fixture/BakePair.java
python3 preview/check_world.py fixture/v4
python3 preview/check_styles.py fixture/v4 fixture/compact4
python3 fixture/moongate.py "$new"
python3 fixture/storm.py "$new"
python3 fixture/locks.py "$new"
python3 preview/tides.py "$new" fixture/v4 docs/rendering-v4
```
