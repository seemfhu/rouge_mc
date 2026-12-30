package io.embercrypt;

import io.redspace.ironsspellbooks.api.spells.*;
import io.redspace.ironsspellbooks.api.util.Utils;
import io.redspace.ironsspellbooks.item.SpellBook;
import java.util.*;
import net.minecraft.core.DefaultedRegistry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.item.*;
import net.minecraftforge.registries.ForgeRegistries;

/** Simulates the optional 1.20.1 book container, Curios stack and player's live attributes. */
public final class SpellGearTest {
    static final SpellBook BASE=new SpellBook();
    static final Item SWORD=new SwordItem();
    static final Attribute GLOBAL=new Attribute(),FIRE=new Attribute(),ICE=new Attribute();
    static final class Hero extends ServerPlayer {
        final CompoundTag data=new CompoundTag();
        final Map<Attribute,Double> power=new IdentityHashMap<>();
        public CompoundTag getPersistentData(){return data;}
        public double m_21133_(Attribute key){return power.getOrDefault(key,1d);}
        public AttributeInstance m_21051_(Attribute key){return power.containsKey(key)?new AttributeInstance():null;}
    }
    static ItemStack item(int type,Item item){
        return new ItemStack(type,1,1){
            public Item m_41720_(){return item;}
            public ItemStack m_41777_(){return item(type,item);}
        };
    }
    static SpellSlot slot(String school,int level){
        var spell=new AbstractSpell("pack:custom_spell");
        spell.school=new SchoolType(school);
        return new SpellSlot(spell,level);
    }
    static ItemStack book(int id,int slots,SpellSlot... content){
        ISpellContainer.samples.put(id,new ISpellContainer(){
            public int getMaxSpellCount(){return slots;}
            public List<SpellSlot> getActiveSpells(){return Arrays.asList(content);}
        });
        return item(id,BASE);
    }
    static void check(boolean test,String what){if(!test)throw new AssertionError(what);}
    static void close(float result,double expected){
        check(Math.abs(result-expected)<.0001,"power "+result+" != "+expected);
    }
    static void profiles(){
        var unused=slot("fire",9);unused.spell().enabled=false;
        var tome=book(320,10,slot("fire",3),slot("ice",2),slot("ice",3),unused,null);
        check(Weapon.bookSlots(tome)==10&&Weapon.affinity(tome)==Skill.ICE&&Weapon.bookBonus(tome)==8,"rank weighting");
        check(tome.wear==0,"read-only profile");
        check(Weapon.book(book(321,99,slot("lightning",9),slot("lightning",9))).equals(
            new Weapon.BookView(16,Skill.LIGHTNING,15)),"caps");
        check(Weapon.affinity(book(322,8,slot("nature",5)))==Skill.ARCANE,"other schools");
        check(Weapon.book(item(999,BASE)).equals(new Weapon.BookView(8,Skill.ARCANE,0)),"bad codec fallback");
        check(Weapon.book(item(324,BASE)).equals(new Weapon.BookView(8,Skill.ARCANE,0)),"uninitialized book");
        check(Weapon.book(item(325,SWORD)).equals(Weapon.NO_BOOK),"non-book");
    }
    static int worn(Loadout gear,Hero player){
        return gear.choices(player).stream().filter(c->c.weapon()==Weapon.SPELL).findFirst().orElseThrow().id();
    }
    static void carried(){
        Utils.worn=null;
        Hero p=new Hero();var gear=new Loadout();gear.bind(p,13);
        var sword=item(10,SWORD);var tome=book(451,9,slot("fire",5));
        p.bag.items[2]=sword;p.bag.f_35977_=2;p.bag.items[27]=tome;
        p.power.put(GLOBAL,1.25);p.power.put(FIRE,1.2);p.power.put(ICE,9.);
        check(gear.choose(p,worn(gear,p))&&gear.maintain(p)&&gear.affinity()==Skill.FIRE&&gear.bookSlots()==9,"carried");
        close(gear.spellPower(),1.275);
        p.power.put(FIRE,10.);check(gear.maintain(p),"updated stats");close(gear.spellPower(),1.6);
        p.power.clear();check(gear.maintain(p),"unknown stats");close(gear.spellPower(),1.05);
        check(p.bag.items[27]==sword&&p.bag.items[2]==tome&&tome.wear==0,"real carried stack");
        gear.release(p);
        check(p.bag.items[2]==sword&&p.bag.items[27]==tome&&gear.spellPower()==1,"returned carried stack");
    }
    static void worn(){
        Hero p=new Hero();var gear=new Loadout();gear.bind(p,17);
        var sword=item(13,SWORD);p.bag.items[3]=sword;p.bag.f_35977_=3;
        var tome=book(452,7,slot("ice",5));Utils.worn=tome;
        check(gear.choose(p,worn(gear,p))&&gear.maintain(p)&&p.bag.f_35977_==0&&p.bag.items[3]==sword,"free hotbar");
        check(Utils.worn==tome&&p.bag.items[0].m_41619_(),"never hold a stat stick");
        p.bag.f_35977_=3;check(gear.maintain(p)&&p.bag.f_35977_==0,"re-lock main hand");
        gear.release(p);
        check(p.bag.f_35977_==3,"original selection");
        for(int i=0;i<36;i++)if(i!=3&&i!=19)p.bag.items[i]=item(500+i,new Item());
        var token=worn(gear,p);var last=item(701,new Item());p.bag.items[19]=last;
        check(!gear.choose(p,token)&&p.bag.items[19]==last&&p.bag.items[3]==sword,"stale vacancy");
        check(gear.choices(p).stream().noneMatch(c->c.weapon()==Weapon.SPELL),"offhand alone not safe");
        p.bag.items[19]=ItemStack.f_41583_;
        check(gear.choose(p,worn(gear,p))&&p.bag.items[19]==sword&&p.bag.items[3].m_41619_(),"protected stash");
        gear=new Loadout();gear.bind(p,17);
        check(gear.maintain(p)&&gear.affinity()==Skill.ICE&&gear.weapon()==Weapon.SPELL,"worn reconnect");
        Utils.worn=null;
        check(!gear.maintain(p)&&p.bag.items[3]==sword&&p.bag.items[19].m_41619_(),"restore when Curios removed");
        Utils.worn=tome;
        check(gear.choose(p,worn(gear,p)),"repeat equip");
        p.bag.items[3]=last;
        check(!gear.maintain(p)&&p.bag.items[3]==last&&p.bag.items[19]==sword&&Utils.worn==tome,
            "foreign hand contents must never be overwritten or accepted");
    }
    public static void main(String[] args){
        BuiltInRegistries.f_257033_=new DefaultedRegistry<Item>(){
            public Item m_7745_(ResourceLocation location){return null;}
            public ResourceLocation m_7981_(Item item){
                return new ResourceLocation("test",item==BASE?"book":item==SWORD?"sword":"food");
            }
        };
        ForgeRegistries.ATTRIBUTES=id->switch(id.toString()){
            case "irons_spellbooks:spell_power"->GLOBAL;
            case "irons_spellbooks:fire_spell_power"->FIRE;
            case "irons_spellbooks:ice_spell_power"->ICE;
            default->null;
        };
        profiles();carried();worn();
        System.out.println("Pass: Iron book slots, weighted affinities, optional power, nonmutating reads, worn hand reservation, reconnect and no-loss release.");
    }
}
