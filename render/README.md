# 沉月光影 II · 3.1.0-render.2

[测试包](../dist/EmberCrypt-3.1.0-render.2-Forge-1.20.1.jar) · [六组对比图](../docs/rendering-v2/) · [上一版设计与性能记录](https://github.com/seemfhu/rouge_mc/blob/19835ffa99937ab6f05a2ad8410c38911206d869/render/README.md)

适用 Java 版 1.20.1、Forge 47.x、Java 17。先备份存档，在 mods 内替换旧版 EmberCrypt，联机两端使用相同版本。保留 3.1.0 的玩法和全局死亡保留物品设置。

## 进游戏看哪里

1. 进地牢后按 Ctrl + F8 选均衡或精致。若地形光影关闭，用 Shift + F8 开启。在花港的树下或集市的棚布旁停住，把屋檐、路面或灯列放到画面中央。
2. Shift + F7 开同屏对比，左半关闭建筑光照，右半开启。再按一次恢复全屏。F7 单独开关建筑光照。切换只在本次客户端运行中生效，两侧共享本版水面、地表和后续泛光。用原版 F2 可截图。完整的两版对照见上方离线对比图。
3. 留意檐下木纹、灯下石板、树冠的向光面，以及人物经过灯柱时的遮挡。再看第三层船间航道和第四层水闸，检查流水是否穿墙、倒影是否盖住脚下标记。F9 切换泛光，Shift + F9 切换水反。
4. 若同屏左右相同，可在 logs/latest.log 或启动器控制台搜索 `[embercrypt.grade]`。Active 表示至少有一次建筑光照绘制成功。Frame skipped 会给出首次跳过的原因。开关状态提示只表示所选模式。第三方渲染器替换主缓冲、使用多重采样或特殊格式时，新通道可能自动跳过。

## 改了哪些地方

- 前版地面与墙面着色只覆盖有限的接收面。现在用后台地形快照为上层建筑照明。三条略微偏移的方向光射线估算遮蔽，树叶部分透光，冷暖灯各自保留最强贡献。利用 1024² 光照图下半部两个分区的空闲 alpha 通道，存放 128 × 128 × 16 格的材质、遮蔽和灯光信息。灯块用遮蔽位标记灯色。超过该范围的高处仍有方向着色，缺少局部体素灯光。
- 在 AFTER_CUTOUT_BLOCKS 阶段、原有地面投影之前，从主颜色与深度纹理还原正交镜头下的可见表面。读取实际方块颜色，按朝向、材质、楼层和预计算数据着色。精致档多取四个邻近深度样本。只回写颜色，保留原透明度和深度，角色、技能和界面沿用后续绘制路径。
- 贴地阴影、湿润石板和水反继续独立处理。压低连排灯柱的叠加亮度，收窄岸边焦散，水面先解码再平滑阴影，按航道方向生成碎光。法术灯在水上的亮斑按高度偏移。水反沿用静态地图快照，不能映出所有实体或任意外部方块变化。
- F7 关闭建筑光照可省去每帧新增绘制。Shift + F7 同屏时只复制右半图，场景只绘制一次。若需要始终关闭新增通道，客户端可设置 `-Dembercrypt.skipGrade=true`。性能档还会跳过新版光照贴图烘焙。紧凑水反设置 `-Dembercrypt.mirrorScale=4`，贴图采样兼容性回退设置 `-Dembercrypt.paletteOnly=true`。

## 开销

均衡和精致档每帧增加一次全屏着色和一次颜色复制。复用原深度和静态纹理，额外的 RGBA8 颜色缓冲在 1080p 约占 7.91 MiB、1440p 约 14.06 MiB、4K 约 31.64 MiB，未计驱动开销。原三张光影贴图仍约 12 MiB，紧凑水反约 9 MiB。

下表为本次离线 CPU 测试。两版使用隔离类加载器在同一 JVM 内按楼层交替顺序，各做七轮，前三轮预热，后四轮各 20 个样本。光照与水反串行调用，记录当前线程 CPU 时间与总经过时间。合计按单次两项之和取中位数。原始数据见 [paired.csv](bench/paired.csv)。

| 版本 | 光照 CPU 中位数 | 水反 CPU 中位数 | 合计 CPU 中位数 | 经过时间中位数 |
|---|---:|---:|---:|---:|
| render.1 | 172.82 ms | 33.57 ms | 215.25 ms | 215.33 ms |
| render.2 | 181.75 ms | 40.47 ms | 225.90 ms | 226.01 ms |

该测量涵盖楼层和机关变动时的预计算。共享机器与 JVM 热身会带来波动。未加载 Forge 或资源包，无法据此推算游戏帧率、显卡耗时或首帧卡顿。

## 构建和检查

本版增量源码在 render，使用仓库内已校验的 3.1.0 底包。构建用 JDK 21 编译到 Java 17，需 Bash 和 Python 3。构建期 OpenGL 签名位于 stubs，未打入测试包。缺少 Forge 编译期注解时 javac 可能提示 Dist.CLIENT 和 EventPriority.HIGH。运行客户端仍需真实 Forge 依赖。

```bash
bash render/build.sh
bash fixture/bytecode.sh
bash fixture/texture.sh
old=dist/EmberCrypt-3.1.0-render.1-Forge-1.20.1.jar
new=dist/EmberCrypt-3.1.0-render.2-Forge-1.20.1.jar
bash fixture/run.sh "$old" fixture/before
bash fixture/run.sh "$new" fixture/after 1 0 check
MIRROR_SCALE=4 bash fixture/run.sh "$new" fixture/compact 1 0 check
python3 fixture/verify.py fixture/before fixture/after
python3 fixture/verify.py fixture/before fixture/compact
java -Xmx768m fixture/BakePair.java
python3 preview/gl.py
python3 preview/check_world.py fixture/after
python3 preview/compare.py fixture/before fixture/after docs/rendering-v2
```

离屏测试另需 Linux、Mesa EGL/OpenGL、NumPy、Pillow 和 Noto Sans CJK。固定种子、同机位、38° 俯角、均衡光照、柔和水面。地图、烘焙数据、地形和水面着色器取自两个 JAR，方块几何简化、材质使用程序化示意，缺少真实角色、天气粒子、资源包与界面。

本次检查覆盖 Java 字节码结构、合成材质与缺图回退、五层可通行几何、水域覆盖、四种水闸状态与恢复、低画质烘焙、两档水反分辨率、奇偶宽度同屏及全屏颜色复制、天空、透明度和深度。离屏检查直接调用 OpenGL 图形操作，尚未验证真实 Forge 事件、LWJGL 链接、第三方渲染器或帧时间。
