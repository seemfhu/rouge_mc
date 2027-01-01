package io.embercrypt;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.registries.ForgeRegistries;

/** Offline integration check. Uses only the test API and the unmodified dungeon classes. */
public final class AccessCheck {
    private static ResourceKey<Level> key(String name) {
        return ResourceKey.m_135785_(Registries.f_256858_, new ResourceLocation("minecraft", name));
    }

    static final class Server extends MinecraftServer {
        final World overworld = new World(this, key("overworld"));
        final World other = new World(this, key("the_nether"));
        final World encore = new World(this, EncoreAccess.ENCORE);
        boolean missing;
        public ServerLevel m_129783_() { return overworld; }
        public Iterable<ServerLevel> m_129785_() { return List.of(overworld, other, encore); }
        public ServerLevel m_129880_(ResourceKey<Level> key) {
            for (ServerLevel level : m_129785_())
                if (key == level.m_46472_() && !(missing && level == encore)) return level;
            return null;
        }
    }

    static final class World extends ServerLevel {
        final Server server;
        final ResourceKey<Level> key;
        int floor = 64, writes;
        boolean hasBridge;
        World(Server server, ResourceKey<Level> key) { this.server = server; this.key = key; }
        public Server m_7654_() { return server; }
        public ResourceKey<Level> m_46472_() { return key; }
        public BlockPos m_220360_() { return new BlockPos(22, 64, 30); }
        public boolean m_45772_(AABB box) { return box.testMinY >= floor; }
        public boolean m_7731_(BlockPos pos, BlockState state, int flags) {
            if (pos.equals(new BlockPos(0, 79, 66))) hasBridge = true;
            ++writes;
            return true;
        }
    }

    static final class Tag extends CompoundTag {
        final Map<String, Double> nums = new HashMap<>();
        final Map<String, String> texts = new HashMap<>();
        public void m_128347_(String key, double value) { nums.put(key, value); }
        public double m_128459_(String key) { return nums.getOrDefault(key, 0d); }
        public void m_128359_(String key, String value) { texts.put(key, value); }
        public String m_128461_(String key) { return texts.getOrDefault(key, ""); }
        public boolean m_128441_(String key) { return nums.containsKey(key) || texts.containsKey(key); }
        public void m_128473_(String key) { nums.remove(key); texts.remove(key); }
    }

    static final class Player extends ServerPlayer {
        ServerLevel world;
        Tag tag = new Tag();
        double x = -32.125, y = 64, z = 84.375;
        float yaw = 132.5f, pitch = -4.25f;
        boolean fail, mounted;
        Player(ServerLevel world) { this.world = world; }
        public ServerLevel m_284548_() { return world; }
        public Level m_9236_() { return world; }
        public CompoundTag getPersistentData() { return tag; }
        public double m_20185_() { return x; }
        public double m_20186_() { return y; }
        public double m_20189_() { return z; }
        public float m_146908_() { return yaw; }
        public float m_146909_() { return pitch; }
        public boolean m_20159_() { return mounted; }
        public void m_8999_(ServerLevel level, double x, double y, double z, float yaw, float pitch) {
            if (fail) return;
            this.world = level; this.x = x; this.y = y; this.z = z;
            this.yaw = yaw; this.pitch = pitch;
        }
    }

    static void check(boolean okay) {
        if (!okay) throw new AssertionError();
    }

    static void protections(Player p, boolean active) {
        var attack = new LivingAttackEvent(p, null, 10);
        EncoreAccess.attack(attack);
        var mine = new BlockEvent.BreakEvent() { public Level getLevel() { return p.world; } };
        var place = new BlockEvent.EntityPlaceEvent() { public Level getLevel() { return p.world; } };
        var key = new PlayerInteractEvent.RightClickItem() { public Level getLevel() { return p.world; } };
        var mob = new EntityJoinLevelEvent(new Mob() { public Level m_9236_() { return p.world; } });
        var player = new EntityJoinLevelEvent(p);
        EncoreAccess.breakBlock(mine);
        EncoreAccess.place(place);
        EncoreAccess.useItem(key);
        EncoreAccess.spawnMob(mob);
        EncoreAccess.spawnMob(player);
        check(attack.isCanceled() == active && mine.isCanceled() == active && place.isCanceled() == active);
        check(key.isCanceled() == active && mob.isCanceled() == active && !player.isCanceled());
    }

    @SuppressWarnings("unchecked")
    public static void main(String[] args) throws Exception {
        ForgeRegistries.BLOCKS = id -> new Block();
        Server s = new Server();
        var field = EmberCrypt.class.getDeclaredField("VAULT");
        field.setAccessible(true);
        World vault = new World(s, (ResourceKey<Level>) field.get(null));
        check(EncoreAccess.enter(new Player(vault)) == 0);
        Player p = new Player(s.other);
        protections(p, false);
        p.mounted = true;
        check(EncoreAccess.enter(p) == 0);
        p.mounted = false;
        s.missing = true;
        check(EncoreAccess.enter(p) == 0 && s.encore.writes == 0);
        s.missing = false;
        p.tag.m_128347_("embercrypt.home.x", 7);
        check(EncoreAccess.enter(p) == 1 && p.world == s.encore);
        int built = s.encore.writes;
        check(s.encore.hasBridge && p.x == .5 && p.y == 80 && p.z == 66.5 && p.yaw == 180);
        check(EncoreAccess.enter(p) == 0 && EmberCrypt.enter(p) == 0);
        protections(p, true);
        var tick = new TickEvent.PlayerTickEvent();
        tick.player = p;
        tick.phase = TickEvent.Phase.END;
        p.y = 76;
        p.f_19789_ = 7;
        EncoreAccess.tick(tick);
        check(p.y == 80 && p.f_19789_ == 0);

        // Recreate the player with just the persisted data. A denied transfer keeps the return point.
        Player back = new Player(s.encore);
        back.tag = p.tag;
        EncoreAccess.reconnect(new PlayerEvent.PlayerLoggedInEvent() {
            public ServerPlayer getEntity() { return back; }
        });
        check(s.encore.writes == built);
        back.fail = true;
        check(EncoreAccess.leave(back) == 0 && back.world == s.encore);
        back.fail = false;
        check(EncoreAccess.leave(back) == 1 && back.world == s.other);
        check(back.x == -32.125 && back.y == 64 && back.z == 84.375);
        check(back.yaw == 132.5f && back.pitch == -4.25f);
        check(back.tag.nums.equals(Map.of("embercrypt.home.x", 7d)) && back.tag.texts.isEmpty());
        check(EncoreAccess.leave(back) == 0);
        check(EncoreAccess.enter(back) == 1);
        s.other.floor = 66;
        check(EncoreAccess.leave(back) == 1 && back.y == 66 && back.world == s.other);
        Player unknown = new Player(s.encore);
        check(EncoreAccess.leave(unknown) == 1 && unknown.world == s.overworld);
        check(unknown.x == 22.5 && unknown.z == 30.5 && unknown.y == 64);
        System.out.println("EncoreAccess OK: travel, isolation, reconnect, fall, obstruction and spawn fallback");
    }
}
