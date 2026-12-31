package io.embercrypt;

import java.lang.ref.WeakReference;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.UUID;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraftforge.registries.ForgeRegistries;

/** Per-run facade. The capability, when present, remains the only spendable mana pool. */
public final class FireMana {
    private static final UUID LIMIT = UUID.fromString("efe7ac88-528a-4f3e-91e8-710414cd2562");
    private static final String IRON = "io.redspace.ironsspellbooks.";
    private static final Bridge API = Bridge.find();
    private final FireBuild build;
    private final WeakReference<ServerPlayer> owner;
    private boolean linked;
    private int ticks;

    // Do not link optional mod types in class signatures. Resolve once, after server startup.
    private record Bridge(Method lookup, Method read, Method write, Constructor<?> packet, Method send,
                          Attribute limit, Attribute recovery, Attribute damage, Attribute cooldown, Attribute haste) {
        static Attribute attr(String id) {
            return ForgeRegistries.ATTRIBUTES.getValue(new ResourceLocation("irons_spellbooks",id));
        }
        static Bridge find() {
            try {
                Class<?> data = Class.forName(IRON+"api.magic.MagicData");
                Class<?> packetType = Class.forName(IRON+"network.ClientboundSyncMana");
                Class<?> messages = Class.forName(IRON+"setup.Messages");
                Attribute max = attr("max_mana");
                if (max == null) return null;
                return new Bridge(data.getMethod("getPlayerMagicData",LivingEntity.class),
                    data.getMethod("getMana"), data.getMethod("setMana",float.class),
                    packetType.getConstructor(data), messages.getMethod("sendToPlayer",Object.class,ServerPlayer.class),
                    max,attr("mana_regen"),attr("spell_power"),attr("cooldown_reduction"),attr("cast_time_reduction"));
            } catch (ReflectiveOperationException | RuntimeException | LinkageError unavailable) {
                return null;
            }
        }

        Object data(ServerPlayer player) throws ReflectiveOperationException {
            return lookup.invoke(null,player);
        }
        float current(Object data) throws ReflectiveOperationException {
            return ((Number) read.invoke(data)).floatValue();
        }
        float set(ServerPlayer player, Object data, float value) throws ReflectiveOperationException {
            write.invoke(data,value); // let Iron's ChangeManaEvent adjust or veto
            send.invoke(null,packet.newInstance(data),player);
            return current(data);
        }
    }

    private FireMana(ServerPlayer p, FireBuild b) {
        owner = new WeakReference<>(p);
        build = b;
        if (API != null && p != null && p.m_21051_(API.limit) != null) {
            try {
                Object cap = API.data(p);
                // Unattached capabilities yield a new throwaway MagicData on each call.
                linked = cap != null && cap == API.data(p) && Float.isFinite(API.current(cap));
            } catch (ReflectiveOperationException | RuntimeException | LinkageError unavailable) {
                linked = false;
            }
        }
        if (!linked && (!Float.isFinite(build.reserve) || build.reserve < 0)) build.reserve = max();
    }

    public static FireMana get(ServerPlayer p, FireBuild b) {
        if (!(b.manaCache instanceof FireMana m) || m.owner.get() != p)
            b.manaCache = new FireMana(p,b);
        FireMana m = (FireMana)b.manaCache;
        if (m.linked) adjustLimit(p,20*b.lv(4));
        return m;
    }

    // Raising only the local display limit would silently lose mana to Iron's setMana clamp.
    private static void adjustLimit(ServerPlayer p, int bonus) {
        var attr = p.m_21051_(API.limit);
        if (attr == null) return;
        var mod = attr.m_22111_(LIMIT);
        if (mod != null && mod.m_22218_() == bonus) return;
        if (mod != null) attr.m_22120_(LIMIT);
        if (bonus > 0) attr.m_22118_(new AttributeModifier(LIMIT,"EmberCrypt mana",bonus,AttributeModifier.Operation.ADDITION));
    }

    public static void clear(ServerPlayer p) {
        if (API == null || p == null) return;
        var attr = p.m_21051_(API.limit);
        if (attr == null || attr.m_22111_(LIMIT) == null) return;
        adjustLimit(p,0);
        try {
            Object data = API.data(p);
            float cap = (float)p.m_21133_(API.limit);
            if (API.current(data) > cap) API.set(p,data,cap);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError unavailable) {
            // The temporary modifier is already gone. Iron's next regen tick also clamps.
        }
    }

    private float stat(Attribute attr, float base) {
        ServerPlayer p = owner.get();
        if (p == null || attr == null || p.m_21051_(attr) == null) return base;
        float value = (float)p.m_21133_(attr);
        return Float.isFinite(value) ? value : base;
    }

    public boolean nativeMana() { return linked; }
    public float max() { return linked ? Math.max(0,stat(API.limit,100)) : 100+20*build.lv(4); }
    private float natural(){return max()*.02f*(linked?Math.max(0,stat(API.recovery,1)):1);}
    private float extra(){
        float flat=2*build.lv(4);
        return build.lv(25)>0&&mana()<.3f*max()?flat+natural()*.25f:flat;
    }
    public float regen() { return natural()+extra(); }
    public float power() { return Math.max(0,(linked?stat(API.damage,1):1) + build.bookBonus + .10f*build.lv(6)); }
    public float cdr() {
        float raw = (linked?stat(API.cooldown,1):1) + .05f*build.lv(7);
        // Iron's 1.20.1 soft cap starts at 75%. Leave an actual cooldown even on extreme gear.
        return Math.max(-1,Math.min(.9f,raw<=1.75f ? raw-1 : 1-.0625f/(raw-1.5f)));
    }
    public float speed() { return Math.min(4,Math.max(.1f,(linked?stat(API.haste,1):1) + .08f*build.lv(7)+(build.form==2&&build.lv(27)>0?.15f:0))); }

    public float mana() {
        if (!linked) return Math.min(max(),Math.max(0,build.reserve));
        try {
            return Math.max(0,Math.min(max(),API.current(API.data(owner.get()))));
        } catch (ReflectiveOperationException | RuntimeException | LinkageError unavailable) {
            return 0; // never conjure a second pool after an adapter error
        }
    }

    public boolean spend(float cost) {
        if (!Float.isFinite(cost) || cost < 0) return false;
        if (cost == 0) return true;
        if(!change(-cost))return false;
        if(build.lv(25)>0){
            build.recycled+=cost;
            if(build.recycled+1e-5>=100){
                build.recycled=Math.max(0,build.recycled-100);
                give(15);
            }
        }
        return true;
    }

    public void give(float amount) {
        if (amount > 0 && Float.isFinite(amount)) change(amount);
    }

    private boolean change(float delta) {
        if (!linked) {
            float next = mana()+delta;
            if (next < 0) return false;
            build.reserve = Math.min(max(),next);
            return true;
        }
        try {
            ServerPlayer p = owner.get();
            Object data = API.data(p);
            float before = API.current(data);
            float cap = max();
            float next = Math.min(cap,before)+delta;
            if (!Float.isFinite(next) || next < 0 || (delta>0 && before>=cap)) return false;
            float after = API.set(p,data,Math.min(cap,next));
            return delta<0 ? after<before : after>before;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError unavailable) {
            return false;
        }
    }

    public void tick() {
        // Iron's runs its own 10-tick recovery. Only apply the flat blessing on top of it.
        if (++ticks%10 == 0) give((linked ? extra() : regen())*.5f);
    }
}
