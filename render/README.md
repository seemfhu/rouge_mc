# 沉月光影 III · 3.1.0-render.3

[测试包](../dist/EmberCrypt-3.1.0-render.3-Forge-1.20.1.jar) · [上一版测试包](../dist/EmberCrypt-3.1.0-render.2-Forge-1.20.1.jar) · [上一版设计记录](https://github.com/seemfhu/rouge_mc/blob/b4d70137464fe984e1e833013ee28ae330e4f590/render/README.md) · [SHA-256](../dist/SHA256SUMS)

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

## 接入方式与性能

- [Patch.java](Patch.java) 在构建时为地面和水面绑定风格。建筑与地面读取当前光照图的层号，水面读取自己的地图层号，雾色沿用 VaultAir 的转场保护与 40% 混合。程序链接后缓存 uniform 位置，每个通道每次绘制前传一组四维权重。全部预设在初始化时构造，热键切换不重编着色器、不生成新贴图、不重烘焙。
- [world.frag](shaders/world.frag) 基于客户端实际颜色、深度与预计算体素灯光，调整朝向光、云隙、灯色、远景和高光。均衡档每个有效像素至多读取 4 个纹素。精致档沿用 4 个邻近深度样本，含 B、D 的方案对视野外侧高处非灯具表面最多额外读取 4 次邻近颜色。以深度差限制柔化范围。
- [depthcue.frag](shaders/depthcue.frag) 将阴影色、灯光、潮湿程度、岸边焦散与地面倒影纳入同一时间变化。保留脚下接触阴影、原有障碍标记和法术光色。[lagoon.frag](shaders/lagoon.frag) 复用岸线和镜像采样，改变水色、波幅、天光碎片与灯光拖影。倒影来自静态地图快照，法术光另行计算，不能映出所有实体。
- 相比 render.2，本版没有增加绘制通道、缓冲或贴图，仍增加了像素运算。均衡和精致档沿用一次建筑全屏着色和一次颜色复制。RGBA8 缓冲在 1080p 约 7.91 MiB、1440p 约 14.06 MiB、4K 约 31.64 MiB。三张静态贴图约 12 MiB，紧凑水反约 9 MiB，均未计驱动开销。性能档跳过建筑光照和高阶地面烘焙。泛光和过场继续使用原绘制顺序。

[预计算测试原始数据](bench/paired-3.csv) 来自同一 JVM 内隔离类加载器、逐层交替测试。每版 7 轮，每轮 5 层，前 3 轮预热，后 20 个样本取中位数。合计列先对每个样本求和，再取中位数。

| 版本 | 光照 CPU | 水反 CPU | 合计 CPU | 经过时间 |
|---|---:|---:|---:|---:|
| render.2 | 202.01 ms | 42.83 ms | 245.38 ms | 249.46 ms |
| render.3 | 213.03 ms | 39.57 ms | 250.37 ms | 252.89 ms |

以上仅测换层或机关改变时的离线预计算，未加载 Forge、资源包和实际显卡。相同条件下两档分辨率五层共 30 张烘焙贴图与 render.2 逐字节相同。计时有共享主机和 JVM 波动，无法据此推算实际帧率。

## 构建和复核

在仓库根目录用 JDK 21、Bash 和 Python 3 构建，输出 Java 17 字节码。使用仓库内已校验的 3.1.0 底包。编译接口桩未打入测试包，缺少 Forge 注解时 javac 会提示 Dist.CLIENT 和 EventPriority.HIGH。离屏检查另需 Linux、Mesa EGL/OpenGL、NumPy 和 Pillow。

```bash
bash render/build.sh
bash fixture/bytecode.sh
bash fixture/texture.sh
bash fixture/styles.sh
old=dist/EmberCrypt-3.1.0-render.2-Forge-1.20.1.jar
new=dist/EmberCrypt-3.1.0-render.3-Forge-1.20.1.jar
bash fixture/run.sh "$old" fixture/after
bash fixture/run.sh "$new" fixture/v3 1 0 check
MIRROR_SCALE=4 bash fixture/run.sh "$new" fixture/compact3 1 0 check
python3 fixture/verify.py fixture/after fixture/v3
python3 fixture/verify.py fixture/after fixture/compact3
java -Xmx768m fixture/BakePair.java
python3 preview/gl.py
python3 preview/check_world.py fixture/v3
python3 preview/check_styles.py fixture/v3 fixture/compact3
python3 preview/scene.py fixture/v3 4 market.png --style auto --center 4 2 -22 --span 30 --quality 1
```

导出程序直接读取 JAR 内的五层地图、光照数据、着色器和 25 组风格权重。检查覆盖按键与提示、光照参数传递、低画质、四种闸门状态与复位、两档水反、同屏与全屏颜色复制、天空、透明度和深度。预览脚本仅用简化几何与示意材质。尚未在真实 Forge 客户端核验事件时序、LWJGL、第三方渲染器兼容性和帧时间。
