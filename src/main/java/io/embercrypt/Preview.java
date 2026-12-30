package io.embercrypt;

import java.lang.reflect.Method;
import java.util.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.*;
import net.minecraftforge.registries.ForgeRegistries;
import static io.embercrypt.Tactics.*;

/** Projection only. Do not briefly equip a candidate to obtain its attribute values. */
final class Preview {
    private Preview(){}
    private static final class Accessories {
        static final Method get=lookup("top.theillusivec4.curios.api.CuriosApi","getCuriosInventory",LivingEntity.class);
        static final Method resolve=lookup("net.minecraftforge.common.util.LazyOptional","resolve");
        static final Method equipped=lookup("top.theillusivec4.curios.api.type.capability.ICuriosItemHandler","getEquippedCurios");
        static final Method size=lookup("net.minecraftforge.items.IItemHandler","getSlots");
        static final Method stack=lookup("net.minecraftforge.items.IItemHandler","getStackInSlot",int.class);
        static Method lookup(String owner,String name,Class<?>... args){
            try{return Class.forName(owner,false,Preview.class.getClassLoader()).getMethod(name,args);}
            catch(ReflectiveOperationException|RuntimeException|LinkageError unavailable){return null;}
        }
    }
    static List<ItemStack> curios(ServerPlayer p){
        var list=new ArrayList<ItemStack>();
        if(Accessories.get!=null&&Accessories.resolve!=null&&Accessories.equipped!=null&&
                Accessories.size!=null&&Accessories.stack!=null)try{
            var cap=Accessories.get.invoke(null,p);
            if(Accessories.resolve.invoke(cap) instanceof Optional<?> optional&&optional.isPresent()){
                var view=Accessories.equipped.invoke(optional.get());
                int n=(int)Accessories.size.invoke(view);
                for(int i=0;i<n&&list.size()<MAX_CHARMS;i++)
                    if(Accessories.stack.invoke(view,i) instanceof ItemStack s&&!s.m_41619_())list.add(s.m_41777_());
                return List.copyOf(list);
            }
        }catch(ReflectiveOperationException|LinkageError|RuntimeException ignored){list.clear();}
        var worn=Weapon.Books.worn(p);
        return worn.m_41619_()?List.of():List.of(worn.m_41777_());
    }
    static List<ItemStack> gear(ServerPlayer p){
        var inv=p.m_150109_();var list=new ArrayList<ItemStack>();
        for(int index:new int[]{39,38,37,36,40})list.add(inv.m_8020_(index).m_41777_());
        return List.copyOf(list);
    }
    static boolean unchanged(List<ItemStack> a,List<ItemStack> b){
        if(a.size()!=b.size())return false;
        for(int i=0;i<a.size();i++)if(!same(a.get(i),b.get(i)))return false;
        return true;
    }
    static boolean same(ItemStack a,ItemStack b){
        return a.m_41613_()==b.m_41613_()&&ItemStack.m_150942_(a,b);
    }
    static int flags(ServerPlayer p,List<ItemStack> gear){
        int flags=0;
        for(int i=0;i<gear.size();i++){
            var s=gear.get(i);
            if(i<4&&s.m_41619_())flags|=UNARMORED;
            if(!s.m_41619_()&&s.m_41776_()>0&&(long)s.m_41773_()*10>=9L*s.m_41776_())flags|=LOW;
        }
        if(!Weapon.Books.worn(p).m_41619_()){
            for(int i=0;i<36;i++)if(p.m_150109_().m_8020_(i).m_41619_())return flags;
            flags|=NO_SPACE;
        }
        return flags;
    }

    private static Attribute attribute(String key){
        return ForgeRegistries.ATTRIBUTES.getValue(new ResourceLocation(key.substring(0,key.indexOf(':')),key.substring(key.indexOf(':')+1)));
    }
    private static final Attribute CHANCE=attribute("attributeslib:crit_chance"),DAMAGE=attribute("attributeslib:crit_damage"),
            POWER=attribute("irons_spellbooks:spell_power");
    private static int hundredths(double n){
        return !Double.isFinite(n)?0:(int)Math.min(Integer.MAX_VALUE,Math.max(0,Math.round(100*n)));
    }
    // Snapshot both hands once per card. Forge returns a Multimap with all the
    // native and item-event modifiers. UUIDs prevent double-counting a held sword.
    private static final class Projection {
        private final ServerPlayer p;
        private final Set<UUID> remove=new HashSet<>();
        private final Map<Attribute,List<AttributeModifier>> add=new HashMap<>();
        Projection(ServerPlayer p,int slot){
            this.p=p;
            if(slot<0)return;
            var inventory=p.m_150109_();
            var before=inventory.m_8020_(inventory.f_35977_);
            if(slot==Loadout.LOAN){
                // With a full bag the basic book overlays the selected slot.
                boolean room=false;
                for(int i=0;i<36;i++)if(inventory.m_8020_(i).m_41619_()){room=true;break;}
                if(!room)return;
            }
            var after=slot==41||slot==Loadout.LOAN?ItemStack.f_41583_:inventory.m_8020_(slot);
            if(before==after)return;
            change(before,after,EquipmentSlot.MAINHAND);
            if(slot==40)change(after,before,EquipmentSlot.OFFHAND);
        }
        private void change(ItemStack before,ItemStack after,EquipmentSlot slot){
            if(!before.m_41619_())for(var v:before.m_41638_(slot).values())remove.add(v.m_22209_());
            if(!after.m_41619_())for(var entry:after.m_41638_(slot).entries())
                add.computeIfAbsent(entry.getKey(),k->new ArrayList<>()).add(entry.getValue());
        }
        double read(Attribute key,double fallback){
            var attr=key==null?null:p.m_21051_(key);
            if(attr==null)return fallback;
            if(remove.isEmpty()&&!add.containsKey(key))return p.m_21133_(key);
            var modifiers=new HashMap<UUID,AttributeModifier>();
            for(var mod:attr.m_22122_())if(!remove.contains(mod.m_22209_()))modifiers.put(mod.m_22209_(),mod);
            for(var mod:add.getOrDefault(key,List.of()))modifiers.put(mod.m_22209_(),mod);
            double base=attr.m_22115_(),percent=1,multiplier=1;
            for(var mod:modifiers.values())switch(mod.m_22217_()){
                case ADDITION -> base+=mod.m_22218_();
                case MULTIPLY_BASE -> percent+=mod.m_22218_();
                case MULTIPLY_TOTAL -> multiplier*=1+mod.m_22218_();
            }
            return key.m_6740_(base*percent*multiplier);
        }
    }
    static Stats stats(ServerPlayer p,Loadout.Choice c,int slot,Kit active){
        var values=new Projection(p,slot);
        var kit=active==null?new Kit(null):active;
        var b=kit.blessings;
        var w=c.weapon();
        if(active==null){
            b.activate(w);
            if(w==Weapon.SPELL){
                var view=c.view();
                b.book(view.slots());
                String kind=switch(view.affinity()){
                    case FIRE->"fire";case ICE->"ice";case LIGHTNING->"lightning";default->"ender";
                };
                var school=attribute("irons_spellbooks:"+kind+"_spell_power");
                b.focus((float)(1+.45*(values.read(POWER,1)*values.read(school,1)-1)+view.bonus()*.01),view.affinity());
            }
        }
        int power=w==Weapon.BOW?EnchantmentHelper.m_44843_(Enchantments.f_44988_,c.icon()):0;
        var summary=CombatStats.water(kit,w,values.read(Attributes.f_22281_,1),
                values.read(Attributes.f_22283_,4),power,false);
        double chance=b.critChance(),multiplier=150+b.critDamage();
        if(Criticals.present(p)){
            chance=100*values.read(CHANCE,0);multiplier=100*values.read(DAMAGE,1.5);
        }
        return new Stats(hundredths(values.read(Attributes.f_22276_,p.m_21233_())),
            hundredths(values.read(Attributes.f_22284_,0)),summary.normal(),hundredths(20d/Math.max(1,summary.interval())),
            hundredths(chance),hundredths(multiplier),hundredths(100*values.read(POWER,1)));
    }
}
