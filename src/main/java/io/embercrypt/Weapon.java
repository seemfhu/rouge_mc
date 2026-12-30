package io.embercrypt;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraftforge.registries.ForgeRegistries;
import java.lang.reflect.Method;
import java.util.List;
import java.util.EnumMap;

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
    /** Descriptive only on the client. The server derives this independently from the chosen live book. */
    public record BookView(int slots,Skill affinity,int bonus){}
    static final BookView NO_BOOK=new BookView(0,Skill.ARCANE,0);
    public static BookView book(ItemStack item){return of(item)==SPELL?Books.inspect(item):NO_BOOK;}
    public static int bookSlots(ItemStack item){return book(item).slots();}
    public static Skill affinity(ItemStack item){return book(item).affinity();}
    public static int bookBonus(ItemStack item){return book(item).bonus();}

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
        static final Method CONTAINER=lookup("api.spells.ISpellContainer","get",ItemStack.class);
        static final Method CAP=lookup("api.spells.ISpellContainer","getMaxSpellCount");
        static final Method ACTIVE=lookup("api.spells.ISpellContainer","getActiveSpells");
        static final Method LEVEL=lookup("api.spells.SpellSlot","getLevel");
        static final Method SLOT_SPELL=lookup("api.spells.SpellSlot","getSpell");
        static final Method SCHOOL=lookup("api.spells.AbstractSpell","getSchoolType");
        static final Method ENABLED=lookup("api.spells.AbstractSpell","isEnabled");
        static final Method ID=lookup("api.spells.SchoolType","getId");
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
        static BookView inspect(ItemStack item){
            int slots=capacity(item);
            if(CONTAINER!=null)try{
                // Iron migrates legacy NBT during get(). Decode a copy, even on the server.
                Object container=CONTAINER.invoke(null,item.m_41777_());
                if(container!=null){
                    if(CAP!=null&&CAP.invoke(container) instanceof Number n&&n.intValue()>0)
                        slots=Math.min(16,n.intValue());
                    if(ACTIVE!=null&&LEVEL!=null&&SLOT_SPELL!=null&&SCHOOL!=null&&ID!=null&&
                            ACTIVE.invoke(container) instanceof List<?> spells)return readSpells(slots,spells);
                }
            }catch(ReflectiveOperationException|RuntimeException|LinkageError ignored){}
            return new BookView(slots,Skill.ARCANE,0);
        }
        private static BookView readSpells(int slots,List<?> spells){
            var weights=new EnumMap<Skill,Integer>(Skill.class);
            int total=0;
            for(int i=0;i<Math.min(slots,spells.size());i++)try{
                Object slot=spells.get(i);
                if(slot==null)continue;
                Object spell=SLOT_SPELL.invoke(slot);
                if(spell==null||ENABLED!=null&&Boolean.FALSE.equals(ENABLED.invoke(spell)))continue;
                int rank=Math.min(15,((Number)LEVEL.invoke(slot)).intValue());
                if(rank<=0)continue;
                Skill school=switch(String.valueOf(ID.invoke(SCHOOL.invoke(spell)))){
                    case "irons_spellbooks:fire"->Skill.FIRE;
                    case "irons_spellbooks:ice"->Skill.ICE;
                    case "irons_spellbooks:lightning"->Skill.LIGHTNING;
                    default->Skill.ARCANE;
                };
                weights.merge(school,rank,Integer::sum);
                total+=rank;
            }catch(ReflectiveOperationException|RuntimeException|LinkageError ignored){
                // A removed add-on spell must not hide other usable slots.
            }
            Skill affinity=Skill.ARCANE;
            for(var entry:weights.entrySet()){
                if(entry.getValue()>weights.getOrDefault(affinity,0))affinity=entry.getKey();
            }
            return new BookView(slots,affinity,Math.min(15,total));
        }
    }
    /** The player's effective attributes already include equipped Curios bonuses.
     * Do not equip inventory books virtually or count worn attributes twice. */
    static final class Power {
        private static Attribute lookup(String path){
            return ForgeRegistries.ATTRIBUTES.getValue(new ResourceLocation("irons_spellbooks",path));
        }
        private static final Attribute GLOBAL=lookup("spell_power"),FIRE=lookup("fire_spell_power"),
            ICE=lookup("ice_spell_power"),LIGHTNING=lookup("lightning_spell_power"),ENDER=lookup("ender_spell_power");
        private static double value(Player p,Attribute attr){
            if(attr==null||p.m_21051_(attr)==null)return 1;
            double v=p.m_21133_(attr);
            return Double.isFinite(v)?Math.max(0,Math.min(100,v)):1;
        }
        static float multiplier(Player p,BookView book){
            var element=switch(book.affinity()){
                case FIRE->FIRE;case ICE->ICE;case LIGHTNING->LIGHTNING;default->ENDER;
            };
            double nativePower=value(p,GLOBAL)*value(p,element);
            return (float)Math.max(.5,Math.min(1.6,1+(nativePower-1)*.45+book.bonus()*.01));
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
