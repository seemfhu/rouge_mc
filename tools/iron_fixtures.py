"""Synthetic API doubles for local tests. No implementation from the optional mod."""
from pathlib import Path
root=Path('build/iron-src')
base='io.redspace.ironsspellbooks.'
def api(name,body):
    p=base+name
    path=root/(p.replace('.','/')+'.java')
    path.parent.mkdir(parents=True,exist_ok=True)
    path.write_text("package "+p.rsplit('.',1)[0]+";\n"+body,"utf8")
api('api.spells.CastType','public enum CastType {INSTANT,LONG}')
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
 public String getSpellId(){return id;}
 public boolean isEnabled(){return enabled;}
 public int getMinLevel(){return 1;}
 public int getMaxLevel(){return 6;}
 public int getLevelFor(int level,LivingEntity p){return level+MagicData.test.bonus;}
 public int getManaCost(int rank){return 10+(rank-1)*2;}
 public CastType getCastType(){return CastType.INSTANT;}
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
 public static final RegistryObject<AbstractSpell> FIREBOLT_SPELL=ref("firebolt"),ICICLE_SPELL=ref("icicle"),MAGIC_MISSILE_SPELL=ref("magic_missile"),HEAL_SPELL=ref("heal"),BLOOD_SLASH_SPELL=ref("blood_slash"),GUIDING_BOLT_SPELL=ref("guiding_bolt"),BALL_LIGHTNING_SPELL=ref("ball_lightning");
 private static RegistryObject<AbstractSpell> ref(String path){return new RegistryObject<>(()->test.get("irons_spellbooks:"+path));}
 public static final Map<String,AbstractSpell> test=new HashMap<>();
 static{for(String path:List.of("firebolt","icicle","magic_missile","heal","blood_slash","guiding_bolt","ball_lightning","lightning_lance","magic_arrow","arrow_volley","blood_needles","wither_skull","chain_lightning","starfall")){
 String key="irons_spellbooks:"+path;test.put(key,new AbstractSpell(key));}}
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
for path,proj in [('firebolt','FireboltProjectile'),('icicle','IcicleProjectile'),('magic_missile','MagicMissileProjectile'),('blood_slash','BloodSlashProjectile'),('guiding_bolt','GuidingBoltProjectile'),('ball_lightning','BallLightning'),('magic_arrow','MagicArrowProjectile'),('comet','Comet'),('lightning_lance','LightningLanceProjectile')]:
    api('entity.spells.'+path+'.'+proj,'''import io.redspace.ironsspellbooks.entity.spells.AbstractMagicProjectile;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
public class '''+proj+''' extends AbstractMagicProjectile {
 public '''+proj+'''(Level w,LivingEntity p){super(w,p);}
}''')

api('particle.BlastwaveParticleOptions','''public class BlastwaveParticleOptions implements net.minecraft.core.particles.ParticleOptions {
 public static float radius;
 public BlastwaveParticleOptions(float r,float g,float b,float reach){radius=reach;}
}''')
api('api.util.Utils','''public class Utils {
 public static int tremors;
 public static void createTremorBlock(net.minecraft.world.level.Level l,net.minecraft.core.BlockPos p,float speed){tremors++;}
}''')
for path,proj,ctor,fields in [
    ('blood_needle.','BloodNeedle','LivingEntity p','public void setZRot(float angle){}'),
    ('small_magic_arrow.','SmallMagicArrow','Entity p',''),
    ('','WitherSkullProjectile','LivingEntity p',''),
    ('','ChainLightning','Entity p,Entity target','public int maxConnections,maxConnectionsPerWave;public float range;')
]:
    api('entity.spells.'+path+proj,'''import io.redspace.ironsspellbooks.entity.spells.AbstractMagicProjectile;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
public class '''+proj+''' extends AbstractMagicProjectile {
 '''+fields+'''
 public '''+proj+'''(Level w,'''+ctor+'''){super(w,p);}
}''')
