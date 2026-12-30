"""Synthetic API doubles for local tests. No implementation from the optional mod."""
from pathlib import Path
root=Path('build/iron-src')
base='io.redspace.ironsspellbooks.'
def api(name,body):
    p=base+name
    path=root/(p.replace('.','/')+'.java')
    path.parent.mkdir(parents=True,exist_ok=True)
    path.write_text("package "+p.rsplit('.',1)[0]+";\n"+body,"utf8")
api('api.spells.CastType','public enum CastType {INSTANT,LONG,CONTINUOUS}')
api('api.spells.CastSource','public enum CastSource {SPELLBOOK,COMMAND}')
api('capabilities.magic.CooldownInstance','''public class CooldownInstance{
 private final int time; public CooldownInstance(int ticks){time=ticks;}
 public int getCooldownRemaining(){return time;}
}''')
api('capabilities.magic.PlayerCooldowns','''import java.util.*;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
public class PlayerCooldowns{
 private final Map<String,CooldownInstance> values=new HashMap<>();
 public Map<String,CooldownInstance> getSpellCooldowns(){return values;}
 public boolean isOnCooldown(AbstractSpell s){return values.containsKey(s.getSpellId());}
}''')
api('api.magic.MagicData','''import net.minecraft.world.entity.LivingEntity;
import io.redspace.ironsspellbooks.capabilities.magic.PlayerCooldowns;
public class MagicData {
 public static final MagicData test=new MagicData();
 public boolean busy; public float mana=100; public int starts,attempts,bonus,rank; public boolean veto;
 public String last; private final PlayerCooldowns cooldowns=new PlayerCooldowns();
 public boolean isCasting(){return busy;}
 public PlayerCooldowns getPlayerCooldowns(){return cooldowns;}
 public float getMana(){return mana;}
 public static MagicData getPlayerMagicData(LivingEntity living){return test;}
}''')
api('api.spells.AbstractSpell','''import io.redspace.ironsspellbooks.api.magic.MagicData;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.item.ItemStack;
public class AbstractSpell{
 private final String id;
 public AbstractSpell(String key){id=key;}
 public boolean enabled=true;
 public SchoolType school=new SchoolType("ender");
 public SchoolType getSchoolType(){return school;}
 public String getSpellId(){return id;}
 public boolean isEnabled(){return enabled;}
 public int getMinLevel(){return 1;}
 public int getMaxLevel(){return 6;}
 public int getLevelFor(int level,LivingEntity p){return level+MagicData.test.bonus;}
 public int getManaCost(int rank){return 10+(rank-1)*2;}
 public CastType getCastType(){
   return switch(id){
     case "irons_spellbooks:fire_arrow","irons_spellbooks:poison_arrow","irons_spellbooks:ice_block",
          "irons_spellbooks:lightning_lance","irons_spellbooks:magic_arrow","irons_spellbooks:arrow_volley" -> CastType.LONG;
     case "irons_spellbooks:starfall" -> CastType.CONTINUOUS;
     default -> CastType.INSTANT;
   };
 }
 public boolean attemptInitiateCast(ItemStack it,int rank,Level l,Player p,CastSource source,boolean check,String slot){
   var data=MagicData.test;
   if(it!=ItemStack.f_41583_||source!=CastSource.SPELLBOOK||!check||!slot.equals("mainhand")||data.busy||!enabled)
       throw new AssertionError("Incorrect native call");
   data.attempts++;
   if(data.veto)return false;
   data.rank=rank;data.last=id;data.starts++;data.busy=true;
   // The fixture debits the resource; the bridge must not charge it again.
   data.mana-=getManaCost(rank);
   return true;
 }
}''')
api('api.registry.SpellRegistry','''import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import net.minecraft.resources.ResourceLocation;
import java.util.*;
import net.minecraftforge.registries.RegistryObject;
public class SpellRegistry{
 public static boolean miss;
 public static final Map<String,AbstractSpell> test=new HashMap<>();
 private static RegistryObject<AbstractSpell> ref(String path){
   String key="irons_spellbooks:"+path;
   test.put(key,new AbstractSpell(key));
   return new RegistryObject<>(()->test.get(key));
 }
 public static final RegistryObject<AbstractSpell>
   FIREBOLT_SPELL=ref("firebolt"),ICICLE_SPELL=ref("icicle"),MAGIC_MISSILE_SPELL=ref("magic_missile"),
   HEAL_SPELL=ref("heal"),BLOOD_SLASH_SPELL=ref("blood_slash"),GUIDING_BOLT_SPELL=ref("guiding_bolt"),
   BALL_LIGHTNING_SPELL=ref("ball_lightning"),LIGHTNING_LANCE_SPELL=ref("lightning_lance"),
   MAGIC_ARROW_SPELL=ref("magic_arrow"),ARROW_VOLLEY_SPELL=ref("arrow_volley"),BLOOD_NEEDLES_SPELL=ref("blood_needles"),
   WITHER_SKULL_SPELL=ref("wither_skull"),CHAIN_LIGHTNING_SPELL=ref("chain_lightning"),STARFALL_SPELL=ref("starfall"),
   FIRE_ARROW_SPELL=ref("fire_arrow"),POISON_ARROW_SPELL=ref("poison_arrow"),ICE_BLOCK_SPELL=ref("ice_block");
 public static AbstractSpell getSpell(ResourceLocation loc){return miss?null:test.get(loc.toString());}
}''')
api('api.events.SpellOnCastEvent','''import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.entity.player.PlayerEvent;
import io.redspace.ironsspellbooks.api.spells.CastSource;
public class SpellOnCastEvent extends PlayerEvent{
 private Player p; private String id;
 public SpellOnCastEvent(Player p,String id){this.p=p;this.id=id;}
 public Player getEntity(){return p;}
 public String getSpellId(){return id;}
 public CastSource getCastSource(){return CastSource.SPELLBOOK;}
}''')
api('entity.spells.AbstractMagicProjectile','''import net.minecraft.world.entity.*;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
public abstract class AbstractMagicProjectile extends Projectile{
 protected boolean m_5603_(Entity e){return e!=caster;}
 private Entity caster;private float damage;public Vec3 direction;
 private final Level level;
 public double x,y,z;public boolean removed,noGravity;public LivingEntity tracking;public float radius;
 private final net.minecraft.nbt.CompoundTag data=new net.minecraft.nbt.CompoundTag(){
   private final java.util.Set<String> keys=new java.util.HashSet<>();
   public boolean m_128441_(String key){return keys.contains(key);}
   public void m_128405_(String key,int v){keys.add(key);}
 };
 public net.minecraft.nbt.CompoundTag getPersistentData(){return data;}
 public Level m_9236_(){return level;}
 public void m_6034_(double x,double y,double z){this.x=x;this.y=y;this.z=z;}
 public void m_20334_(double x,double y,double z){direction=new Vec3(x,y,z);}
 public void m_20242_(boolean yes){noGravity=yes;}
 public void m_146870_(){removed=true;}
 public boolean m_6084_(){return !removed;}
 public void setHomingTarget(LivingEntity target){tracking=target;}
 public void setExplosionRadius(float r){radius=r;}
 public AbstractMagicProjectile(Level world,Entity caster){this.caster=caster;level=world;}
 public Entity m_19749_(){return caster;}
 public void shoot(Vec3 v){direction=v;}
 public void setDamage(float n){damage=n;} public float getDamage(){return damage;}
}''')
for path,proj in [('firebolt','FireboltProjectile'),('fire_arrow','FireArrowProjectile'),('icicle','IcicleProjectile'),('magic_missile','MagicMissileProjectile'),('blood_slash','BloodSlashProjectile'),('guiding_bolt','GuidingBoltProjectile'),('ball_lightning','BallLightning'),('magic_arrow','MagicArrowProjectile'),('comet','Comet'),('lightning_lance','LightningLanceProjectile')]:
    api('entity.spells.'+path+'.'+proj,'''import io.redspace.ironsspellbooks.entity.spells.AbstractMagicProjectile;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
public class '''+proj+''' extends AbstractMagicProjectile {
 public '''+proj+'''(Level w,LivingEntity p){super(w,p);}
}''')

api('entity.spells.poison_arrow.PoisonArrow','''import io.redspace.ironsspellbooks.entity.spells.AbstractMagicProjectile;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
public class PoisonArrow extends AbstractMagicProjectile {
 public int clouds;
 public PoisonArrow(Level w,LivingEntity p){super(w,p);}
 public void createPoisonCloud(Vec3 location){clouds++;}
}''')
api('entity.spells.ice_block.IceBlockProjectile','''import io.redspace.ironsspellbooks.entity.spells.AbstractMagicProjectile;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
public class IceBlockProjectile extends AbstractMagicProjectile {
 public int airTime;public final LivingEntity target;
 public IceBlockProjectile(Level w,LivingEntity p,LivingEntity target){super(w,p);this.target=target;}
 public void setAirTime(int ticks){airTime=ticks;}
}''')

api('particle.BlastwaveParticleOptions','''public class BlastwaveParticleOptions implements net.minecraft.core.particles.ParticleOptions {
 public static float radius;
 public BlastwaveParticleOptions(float r,float g,float b,float reach){radius=reach;}
}''')
api('api.util.Utils','''public class Utils {
 public static int tremors;
 public static net.minecraft.world.item.ItemStack worn;
 public static net.minecraft.world.item.ItemStack getPlayerSpellbookStack(net.minecraft.world.entity.player.Player player){return worn;}
 public static void createTremorBlock(net.minecraft.world.level.Level l,net.minecraft.core.BlockPos p,float speed){tremors++;}
}''')
api('entity.spells.ChainLightning','''import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
public class ChainLightning extends AbstractMagicProjectile {
 public int maxConnections,maxConnectionsPerWave;
 public float range;
 public final Entity initial;
 public final java.util.Map<Entity,Float> shocks=new java.util.LinkedHashMap<>();
 public ChainLightning(Level w,Entity owner,Entity target){super(w,owner);initial=target;}
 public boolean hasAlreadyZapped(Entity target){return shocks.containsKey(target);}
 public void doHurt(Entity target){shocks.put(target,getDamage());}
}''')
for path,proj,ctor,fields in [
    ('blood_needle.','BloodNeedle','LivingEntity p','public void setZRot(float angle){}'),
    ('small_magic_arrow.','SmallMagicArrow','Entity p',''),
    ('','WitherSkullProjectile','LivingEntity p',''),
]:
    api('entity.spells.'+path+proj,'''import io.redspace.ironsspellbooks.entity.spells.AbstractMagicProjectile;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
public class '''+proj+''' extends AbstractMagicProjectile {
 '''+fields+'''
 public '''+proj+'''(Level w,'''+ctor+'''){super(w,p);}
}''')

# Spellbook profile API. Only visible on the optional Iron test classpath.
api('api.item.ISpellbook','public interface ISpellbook {}')
api('item.SpellBook','''public class SpellBook extends net.minecraft.world.item.Item implements io.redspace.ironsspellbooks.api.item.ISpellbook {
 public int getMaxSpellSlots(){return 8;}
}''')
api('api.spells.SchoolType','''import net.minecraft.resources.ResourceLocation;
public record SchoolType(String school){
 public ResourceLocation getId(){return new ResourceLocation("irons_spellbooks",school);}
}''')
api('api.spells.SpellSlot','''public record SpellSlot(AbstractSpell spell,int level){
 public AbstractSpell getSpell(){return spell;}
 public int getLevel(){return level;}
}''')
api('api.spells.ISpellContainer','''import java.util.*;
import net.minecraft.world.item.ItemStack;
public interface ISpellContainer{
 Map<Integer,ISpellContainer> samples=new HashMap<>();
 int getMaxSpellCount();
 List<SpellSlot> getActiveSpells();
 static ISpellContainer get(ItemStack stack){
   if(stack.type==999)throw new IllegalStateException("Damaged book data");
   // Older containers can migrate their NBT upon reading.
   stack.wear++;
   return samples.get(stack.type);
 }
}''')

api('util.ParticleHelper','''import net.minecraft.core.particles.ParticleOptions;
public class ParticleHelper {
 public static final ParticleOptions FIERY_SPARKS=new ParticleOptions(){}, SNOWFLAKE=new ParticleOptions(){},
     ELECTRICITY=new ParticleOptions(){}, WISP=new ParticleOptions(){}, FIERY_SMOKE=new ParticleOptions(){},
     UNSTABLE_ENDER=new ParticleOptions(){}, SNOW_DUST=new ParticleOptions(){}, SIPHON=new ParticleOptions(){};
}''')
api('particle.EnderSlashParticleOptions','''public record EnderSlashParticleOptions(
 float xf,float yf,float zf,float xu,float yu,float zu,float scale) implements net.minecraft.core.particles.ParticleOptions {}''')
api('particle.FlameStrikeParticleOptions','''public record FlameStrikeParticleOptions(
 float xf,float yf,float zf,boolean mirror,boolean vertical,float scale) implements net.minecraft.core.particles.ParticleOptions {}''')
api('particle.TraceParticleOptions','''public record TraceParticleOptions(
 float x,float y,float z,float red,float green,float blue) implements net.minecraft.core.particles.ParticleOptions {}''')
api('particle.ZapParticleOption','''public record ZapParticleOption(
 net.minecraft.world.phys.Vec3 destination) implements net.minecraft.core.particles.ParticleOptions {}''')
api('registries.SoundRegistry','''import net.minecraft.sounds.SoundEvent;
import net.minecraftforge.registries.RegistryObject;
public class SoundRegistry {
 private static RegistryObject<SoundEvent> sound(){return new RegistryObject<>(SoundEvent::new);}
 public static RegistryObject<SoundEvent> SHADOW_SLASH=sound(), EARTHQUAKE_IMPACT=sound(), FIRE_IMPACT=sound(),
     ICE_IMPACT=sound(), SHOCKWAVE_CAST=sound(), SMALL_LIGHTNING_STRIKE=sound(), FORCE_IMPACT=sound(), ARCANE_IMPACT=sound();
}''')
