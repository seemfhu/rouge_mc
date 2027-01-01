package io.embercrypt;

import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.event.level.ExplosionEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Public sightseeing commands. This level never creates a Journey or writes the vault's home tag. */
@Mod.EventBusSubscriber(modid = "embercrypt")
public final class EncoreAccess {
    private EncoreAccess() {}

    static final ResourceKey<Level> ENCORE = ResourceKey.m_135785_(
            Registries.f_256858_, new ResourceLocation("embercrypt", "encore"));
    private static final String HOME = "embercrypt.encore.";
    private static final String HELP = "雨幕安可  ·  输入 /encore leave 返回原处。";

    @SubscribeEvent
    public static void commands(RegisterCommandsEvent e) {
        e.getDispatcher().register(Commands.m_82127_("encore")
                .executes(ctx -> enter(ctx.getSource().m_81375_()))
                .then(Commands.m_82127_("leave")
                        .executes(ctx -> leave(ctx.getSource().m_81375_()))));
    }

    private static boolean inside(LevelAccessor level) {
        return level instanceof Level actual && ENCORE.equals(actual.m_46472_());
    }

    private static int tell(ServerPlayer player, String line, int result) {
        player.m_213846_(Component.m_237113_(line));
        return result;
    }

    private static boolean move(ServerPlayer p, ServerLevel to, double x, double y, double z,
                                float yaw, float pitch) {
        p.f_19789_ = 0;
        p.m_20334_(0, 0, 0);
        p.m_8999_(to, x, y, z, yaw, pitch);
        return p.m_284548_() == to;
    }

    private static boolean bridge(ServerPlayer player, ServerLevel level) {
        return move(player, level, 0.5, 80, 66.5, 180, 0);
    }

    static int enter(ServerPlayer p) {
        ServerLevel from = p.m_284548_();
        if (inside(from)) return tell(p, HELP, 0);
        if (EmberCrypt.vault(from) || Passage.travelling(p) || TidePrize.pending(p))
            return tell(p, "请先离开地牢，等结算和传送完成后再来。", 0);
        if (!p.m_6084_() || p.m_20159_() || p.m_20160_() || p.m_5803_())
            return tell(p, "请先起身并离开坐骑。", 0);
        ServerLevel stage = from.m_7654_().m_129880_(ENCORE);
        if (stage == null) return tell(p, "雨幕安可维度未加载，请检查服务端安装。", 0);

        EncoreStage.build(stage);
        // Save before teleport so a save triggered by a dimension change cannot lose the way back.
        CompoundTag data = p.getPersistentData();
        data.m_128359_(HOME + "level", from.m_46472_().m_135782_().toString());
        data.m_128347_(HOME + "x", p.m_20185_());
        data.m_128347_(HOME + "y", p.m_20186_());
        data.m_128347_(HOME + "z", p.m_20189_());
        data.m_128347_(HOME + "yaw", p.m_146908_());
        data.m_128347_(HOME + "pitch", p.m_146909_());
        if (!bridge(p, stage)) {
            forget(data);
            return tell(p, "未能进入雨幕安可。", 0);
        }
        return tell(p, HELP, 1);
    }

    private static void forget(CompoundTag data) {
        for (String key : new String[] {"level", "x", "y", "z", "yaw", "pitch"})
            data.m_128473_(HOME + key);
    }

    private record Spot(ServerLevel level, double x, double y, double z) {}

    /** Read the floor first to load the destination chunk before querying collision shapes. */
    private static boolean safe(ServerLevel level, double x, double y, double z) {
        int bx = (int) Math.floor(x), by = (int) Math.floor(y), bz = (int) Math.floor(z);
        BlockPos ground = new BlockPos(bx, by - 1, bz);
        if (!level.m_6857_().m_61937_(ground)) return false;
        if (EntityType.f_20532_.m_20630_(level.m_8055_(ground))
                || EntityType.f_20532_.m_20630_(level.m_8055_(new BlockPos(bx, by, bz)))
                || EntityType.f_20532_.m_20630_(level.m_8055_(new BlockPos(bx, by + 1, bz)))) return false;
        AABB body = new AABB(x - .3, y, z - .3, x + .3, y + 1.8, z + .3);
        AABB feet = new AABB(x - .29, y - .55, z - .29, x + .29, y, z + .29);
        return level.m_45772_(body) && !level.m_46855_(body) && !level.m_45772_(feet);
    }

    /** If someone built over the original spot, look around it before using world spawn. */
    private static Spot previous(MinecraftServer server, CompoundTag data) {
        if (!data.m_128441_(HOME + "x") || !data.m_128441_(HOME + "y")
                || !data.m_128441_(HOME + "z")) return null;
        double x = data.m_128459_(HOME + "x"), y = data.m_128459_(HOME + "y"),
                z = data.m_128459_(HOME + "z");
        if (!(Math.abs(x) < 30_000_000 && Math.abs(z) < 30_000_000 && Math.abs(y) < 4096)) return null;
        String name = data.m_128461_(HOME + "level");
        for (ServerLevel level : server.m_129785_()) {
            if (!name.equals(level.m_46472_().m_135782_().toString())
                    || inside(level) || EmberCrypt.vault(level)) continue;
            if (safe(level, x, y, z)) return new Spot(level, x, y, z);
            for (int r = 0; r <= 4; ++r) {
                for (int dx = -r; dx <= r; ++dx) for (int dz = -r; dz <= r; ++dz) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != r) continue;
                    double cx = Math.floor(x) + .5 + dx, cz = Math.floor(z) + .5 + dz;
                    for (int dy : new int[] {0, 1, -1, 2, -2, 3, -3, 4, -4}) {
                        double cy = Math.floor(y) + dy;
                        if (safe(level, cx, cy, cz)) return new Spot(level, cx, cy, cz);
                    }
                }
            }
        }
        return null;
    }

    private static Spot spawn(ServerLevel level) {
        BlockPos pos = level.m_220360_();
        for (int r = 0; r <= 8; ++r) {
            for (int dx = -r; dx <= r; ++dx) for (int dz = -r; dz <= r; ++dz) {
                if (Math.max(Math.abs(dx), Math.abs(dz)) != r) continue;
                int x = pos.m_123341_() + dx, z = pos.m_123343_() + dz;
                int y = level.m_6924_(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                if (safe(level, x + .5, y, z + .5)) return new Spot(level, x + .5, y, z + .5);
            }
        }
        return null;
    }

    static int leave(ServerPlayer p) {
        ServerLevel from = p.m_284548_();
        if (!inside(from)) return tell(p, "你当前不在雨幕安可。", 0);
        MinecraftServer server = from.m_7654_();
        CompoundTag data = p.getPersistentData();
        Spot to = previous(server, data);
        boolean fallback = to == null;
        if (fallback) to = spawn(server.m_129783_());
        if (to == null) return tell(p, "未找到安全落脚点，请联系管理员检查主世界出生点。", 0);
        float yaw = (float) data.m_128459_(HOME + "yaw"), pitch = (float) data.m_128459_(HOME + "pitch");
        if (!move(p, to.level, to.x, to.y, to.z, Float.isFinite(yaw) ? yaw : 0,
                Float.isFinite(pitch) ? pitch : 0)) return tell(p, "传送失败，请重试 /encore leave。", 0);
        forget(data);
        return tell(p, fallback ? "原位置不可用，已返回主世界出生点附近。" : "已离开雨幕安可。", 1);
    }

    @SubscribeEvent
    public static void reconnect(PlayerEvent.PlayerLoggedInEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && inside(p.m_284548_())) {
            EncoreStage.build(p.m_284548_());
            tell(p, HELP, 1);
        }
    }

    @SubscribeEvent
    public static void tick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.player instanceof ServerPlayer p)
                || !inside(p.m_284548_())) return;
        p.f_19789_ = 0;
        if (p.m_20186_() < 77) bridge(p, p.m_284548_());
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void breakBlock(BlockEvent.BreakEvent e) {
        if (inside(e.getLevel())) e.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void place(BlockEvent.EntityPlaceEvent e) {
        if (inside(e.getLevel())) e.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void mine(PlayerInteractEvent.LeftClickBlock e) {
        if (inside(e.getLevel())) e.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void useBlock(PlayerInteractEvent.RightClickBlock e) {
        if (inside(e.getLevel())) e.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void useItem(PlayerInteractEvent.RightClickItem e) {
        if (inside(e.getLevel())) e.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void attack(LivingAttackEvent e) {
        if (inside(e.getEntity().m_9236_())) e.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void spawnMob(EntityJoinLevelEvent e) {
        if (e.getEntity() instanceof Mob && inside(e.getLevel())) e.setCanceled(true);
    }

    @SubscribeEvent
    public static void explosion(ExplosionEvent.Detonate e) {
        if (inside(e.getLevel())) e.getAffectedBlocks().clear();
    }
}
