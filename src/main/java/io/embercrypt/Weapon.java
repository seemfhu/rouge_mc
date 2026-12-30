package io.embercrypt;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.*;
import net.minecraft.world.entity.player.Player;
import java.lang.reflect.Method;

/** The item instance, not a name suffix or an entire mod namespace, determines eligibility. */
public enum Weapon {
    FIST("徒手",14,325), SWORD("剑",14,325), AXE("重斧",24,300), BOW("弓",20,1400),
    OTHER("非武器",0,0), TACZ("TaCZ",0,0), BLADE("拔刀剑",0,0), SPELL("法术书",0,0);
    public final String title;
    final int ticks,reach;
    Weapon(String title,int ticks,int reach){this.title=title;this.ticks=ticks;this.reach=reach;}
    public boolean enabled(){return ticks>0;}
    public static Weapon byId(int n){return n>=0&&n<values().length?values()[n]:OTHER;}
    static String key(ItemStack stack){
        if(stack==null||stack.m_41619_())return "minecraft:air";
        var item=stack.m_41720_();
        if(item==null)return "";
        var id=BuiltInRegistries.f_257033_.m_7981_(item);
        return id==null?"":id.toString();
    }
    /** Resolve the actual held item. The legacy string resolver is kept for old packets. */
    public static Weapon of(ItemStack stack){
        if(stack==null||stack.m_41619_())return FIST;
        Item item=stack.m_41720_();
        if(item instanceof SwordItem)return SWORD;
        if(item instanceof AxeItem)return AXE;
        if(item instanceof BowItem)return BOW;
        if(Books.TYPE!=null&&Books.TYPE.isInstance(item))return SPELL;
        Weapon legacy=resolve(key(stack));
        return legacy==SPELL?OTHER:legacy;
    }
    /** The Iron API is optional. The worn book remains in Curios, even while attacking. */
    static final class Books {
        private static Class<?> optional(String name){
            try{return Class.forName("io.redspace.ironsspellbooks."+name,false,Weapon.class.getClassLoader());}
            catch(ClassNotFoundException|LinkageError|RuntimeException ignored){return null;}
        }
        private static Method lookup(String owner,String method,Class<?>... args){
            Class<?> type=optional(owner);
            if(type!=null)try{return type.getMethod(method,args);}
            catch(NoSuchMethodException|LinkageError|RuntimeException ignored){}
            return null;
        }
        static final Class<?> TYPE=optional("api.item.ISpellbook");
        static final Method CAPACITY=lookup("item.SpellBook","getMaxSpellSlots");
        static final Method WORN=lookup("api.util.Utils","getPlayerSpellbookStack",Player.class);
        static ItemStack worn(Player player){
            if(WORN!=null&&TYPE!=null)try{
                if(WORN.invoke(null,player) instanceof ItemStack book&&of(book)==SPELL)return book;
            }catch(ReflectiveOperationException|RuntimeException|LinkageError ignored){}
            return ItemStack.f_41583_;
        }
        static int capacity(ItemStack stack){
            if(CAPACITY!=null&&CAPACITY.getDeclaringClass().isInstance(stack.m_41720_()))try{
                if(CAPACITY.invoke(stack.m_41720_()) instanceof Number n)return Math.max(1,Math.min(16,n.intValue()));
            }catch(ReflectiveOperationException|RuntimeException|LinkageError ignored){}
            return 1;
        }
    }
    static Weapon resolve(String id){
        if(id.startsWith("tacz:"))return TACZ;
        if(id.startsWith("slashblade:"))return BLADE;
        if(id.startsWith("irons_spellbooks:"))return SPELL;
        return switch(id){
            case "minecraft:air" -> FIST;
            case "minecraft:wooden_sword","minecraft:stone_sword","minecraft:iron_sword",
                "minecraft:golden_sword","minecraft:diamond_sword","minecraft:netherite_sword" -> SWORD;
            case "minecraft:wooden_axe","minecraft:stone_axe","minecraft:iron_axe",
                "minecraft:golden_axe","minecraft:diamond_axe","minecraft:netherite_axe" -> AXE;
            case "minecraft:bow" -> BOW;
            default -> OTHER;
        };
    }
}
