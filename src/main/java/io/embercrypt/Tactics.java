package io.embercrypt;

import java.util.*;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.item.ItemStack;
import net.minecraft.server.level.ServerPlayer;

/** Private equipment preview. Decisions carry only an opaque offer, never stacks or stats. */
public final class Tactics {
    private Tactics(){}
    public static final int PREP=1,BOOK=2,REPLAY=3,WAIT=4,FALLEN=5,WON=6,END_WIN=7;
    public static final int LOW=1,NO_SPACE=2,CHANGED=4,UNARMORED=8,RESUME=16;
    public static final int CONFIRM=1,CANCEL=2,AGAIN=3,LEAVE=4,INSPECT=5,REENTER=6,ENDLESS=7;
    static final int MAX_CHARMS=48;
    public record Stats(int life,int armor,int attack,int speed,int crit,int multiplier,int power){
        void encode(FriendlyByteBuf b){
            for(int n:new int[]{life,armor,attack,speed,crit,multiplier,power})b.m_130130_(n);
        }
        static Stats read(FriendlyByteBuf b){
            return new Stats(b.m_130242_(),b.m_130242_(),b.m_130242_(),b.m_130242_(),
                    b.m_130242_(),b.m_130242_(),b.m_130242_());
        }
    }
    public record Sheet(int token,int mode,int origin,List<Loadout.Choice> choices,List<Stats> stats,
                        List<ItemStack> gear,List<ItemStack> charms,int flags){
        public Sheet{
            choices=List.copyOf(choices);stats=List.copyOf(stats);gear=List.copyOf(gear);charms=List.copyOf(charms);
            if(mode<PREP||mode>END_WIN||choices.size()>Loadout.MAX_CHOICES||choices.size()!=stats.size()
                    ||gear.size()!=5||charms.size()>MAX_CHARMS)throw new IllegalArgumentException("Bad expedition sheet");
        }
        void encode(FriendlyByteBuf b){
            b.m_130130_(token);b.m_130130_(mode);b.m_130130_(origin);b.m_130130_(flags);
            b.m_130130_(choices.size());
            for(var c:choices){b.m_130130_(c.id());b.m_130130_(c.weapon().ordinal());b.m_130055_(c.icon());}
            stats.forEach(s->s.encode(b));
            gear.forEach(b::m_130055_);
            b.m_130130_(charms.size());charms.forEach(b::m_130055_);
        }
        static Sheet read(FriendlyByteBuf b){
            int token=b.m_130242_(),mode=b.m_130242_(),origin=b.m_130242_(),flags=b.m_130242_(),n=b.m_130242_();
            if(n<0||n>Loadout.MAX_CHOICES)throw new IllegalArgumentException("Bad gear count");
            var choices=new ArrayList<Loadout.Choice>();var stats=new ArrayList<Stats>();
            for(int i=0;i<n;i++)choices.add(new Loadout.Choice(b.m_130242_(),Weapon.byId(b.m_130242_()),b.m_130267_()));
            for(int i=0;i<n;i++)stats.add(Stats.read(b));
            var gear=new ArrayList<ItemStack>();var charms=new ArrayList<ItemStack>();
            for(int i=0;i<5;i++)gear.add(b.m_130267_());
            n=b.m_130242_();
            if(n<0||n>MAX_CHARMS)throw new IllegalArgumentException("Bad charm count");
            for(int i=0;i<n;i++)charms.add(b.m_130267_());
            return new Sheet(token,mode,origin,choices,stats,gear,charms,flags);
        }
    }
    static List<ItemStack> charms(ServerPlayer p){return Preview.curios(p);}
    record Decision(int action,int token,int value){
        void encode(FriendlyByteBuf b){b.m_130130_(action);b.m_130130_(token);b.m_130130_(value);}
        static Decision read(FriendlyByteBuf b){return new Decision(b.m_130242_(),b.m_130242_(),b.m_130242_());}
    }
}
