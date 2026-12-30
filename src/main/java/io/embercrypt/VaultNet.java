package io.embercrypt;

import java.util.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.*;
import net.minecraftforge.network.simple.SimpleChannel;

/** Only the server chooses targets, damage, loot, and cooldowns. No positions arrive from clients. */
public final class VaultNet {
    private static SimpleChannel channel;
    private static volatile Frame latest;
    private static volatile Battle battle;
    public static Battle battle(){return battle;}
    public static Frame frame(){return latest;}
    private static final ArrayDeque<Burst> drops=new ArrayDeque<>();
    public static void clear(){latest=null;battle=null;water=null;drops.clear();harvests.clear();impacts.clear();lights.clear();}
    private static volatile Water water;
    public static Water water(){return water;}
    public static final int EQUIP=15;
    /** Private equipment and card offers are only transmitted to their owner. */
    public record Water(int origin,int offer,int xp,int level,boolean premium,List<Loadout.Choice> choices,
                        List<Blessings.Card> cards,List<Integer> ranks,int refreshPrice){
        public Water(int origin,int offer,int xp,int level,boolean premium,List<Loadout.Choice> choices,
                     List<Blessings.Card> cards,List<Integer> ranks){
            this(origin,offer,xp,level,premium,choices,cards,ranks,0);
        }
        public Water{
            choices=List.copyOf(choices);cards=List.copyOf(cards);ranks=List.copyOf(ranks);
            if(refreshPrice<0||choices.size()>Loadout.MAX_CHOICES||cards.size()>3||ranks.size()!=Blessings.ALL.length)
                throw new IllegalArgumentException("Invalid water hand");
        }
        void encode(FriendlyByteBuf b){
            b.m_130130_(origin);b.m_130130_(offer);b.m_130130_(xp);b.m_130130_(level);b.m_130130_(premium?1:0);
            b.m_130130_(choices.size());
            for(var c:choices){b.m_130130_(c.id());b.m_130130_(c.weapon().ordinal());b.m_130055_(c.icon());}
            b.m_130130_(cards.size());
            for(var c:cards)b.m_130130_(c.ordinal());
            for(int n:ranks)b.m_130130_(n);
            b.m_130130_(refreshPrice);
        }
        static Water read(FriendlyByteBuf b){
            int origin=b.m_130242_(),offer=b.m_130242_(),xp=b.m_130242_(),level=b.m_130242_();
            boolean premium=b.m_130242_()==1;
            int count=b.m_130242_();
            if(count<0||count>Loadout.MAX_CHOICES)throw new IllegalArgumentException("Invalid weapon count");
            var choices=new ArrayList<Loadout.Choice>();
            for(int i=0;i<count;i++)choices.add(new Loadout.Choice(b.m_130242_(),Weapon.byId(b.m_130242_()),b.m_130267_()));
            count=b.m_130242_();
            if(count<0||count>3)throw new IllegalArgumentException("Invalid blessing count");
            var cards=new ArrayList<Blessings.Card>();
            for(int i=0;i<count;i++){
                int card=b.m_130242_();
                if(card<0||card>=Blessings.ALL.length)throw new IllegalArgumentException("Invalid blessing ID");
                cards.add(Blessings.ALL[card]);
            }
            var ranks=new ArrayList<Integer>();
            for(var c:Blessings.ALL)ranks.add(b.m_130242_());
            return new Water(origin,offer,xp,level,premium,choices,cards,ranks,b.m_130242_());
        }
    }
    static void water(ServerPlayer p,Water data){channel.send(PacketDistributor.PLAYER.with(()->p),data);}
    // The ordinary HUD cache is reset on dimension swaps. Departure and arrival
    // packets must instead survive that swap and be flushed on disconnect.
    private static final ArrayDeque<PassageCue> cues=new ArrayDeque<>();
    public static PassageCue pollCue(){return cues.poll();}
    public static void clearCues(){cues.clear();}
    public record PassageCue(int token,int mode,int room,int origin,int x,int z,int riseHalf){
        public PassageCue(int token,int mode,int room,int origin){
            this(token,mode,room,origin,0,origin+Arena.center(room)+5,0);
        }
        public static final int CANCEL=0,ENTRY=1,FLOOR=2,ARRIVE=3,VICTORY=4,FAILURE=5;
        void encode(FriendlyByteBuf b){
            b.m_130130_(token);b.m_130130_(mode);b.m_130130_(room);b.m_130130_(origin);
            b.m_130130_(x);b.m_130130_(z);b.m_130130_(riseHalf);
        }
        static PassageCue read(FriendlyByteBuf b){
            return new PassageCue(b.m_130242_(),b.m_130242_(),b.m_130242_(),b.m_130242_(),
                b.m_130242_(),b.m_130242_(),b.m_130242_());
        }
    }
    private record Covered(int token){
        void encode(FriendlyByteBuf b){b.m_130130_(token);}
        static Covered read(FriendlyByteBuf b){return new Covered(b.m_130242_());}
    }
    public static void covered(int token){if(channel!=null)channel.sendToServer(new Covered(token));}
    static boolean online(){return channel!=null;}
    static void cue(ServerPlayer player,PassageCue cue){
        channel.send(PacketDistributor.PLAYER.with(()->player),cue);
    }
    // World-space light events are visual only. Two positions at 1/16 block
    // fit in two ints relative to the lake centre, even at the world border.
    public enum Tint { ARCANE, FIRE, ICE, STORM, SUN, BLOOD }
    public record LightRay(int from,int to,Tint tint,int ticks,int quarters){
        public LightRay{
            if(tint==null||ticks<0||ticks>20||quarters<8||quarters>32||ticks==0&&from!=to)
                throw new IllegalArgumentException("Invalid light");
        }
        public static int point(double x,double y,double z){
            return ((int)Math.round(x*16)&2047)<<21|((int)Math.round(y*16)&1023)<<11|((int)Math.round(z*16)&2047);
        }
        public static float x(int pos){return (pos>>21)/16f;}
        public static float y(int pos){return (pos<<11>>22)/16f;}
        public static float z(int pos){return (pos<<21>>21)/16f;}
    }
    public record Lights(int origin,int seed,int room,int node,List<LightRay> rays){
        public static final int MAX=4;
        private static final Tint[] TINTS=Tint.values();
        public Lights{
            if(!Moon.series(seed)||room<0||room>=Arena.COUNT||node<0||node>Moon.BOSS||
                    rays.isEmpty()||rays.size()>MAX)throw new IllegalArgumentException("Invalid light batch");
            rays=List.copyOf(rays);
        }
        public boolean matches(Frame f){
            return f!=null&&origin==f.origin()&&seed==f.seed()&&room==f.room()&&node==f.node();
        }
        void encode(FriendlyByteBuf b){
            b.m_130130_(origin);b.m_130130_(seed);b.m_130130_(room);b.m_130130_(node);
            b.m_130130_(rays.size());
            for(var ray:rays){
                b.m_130130_(ray.tint.ordinal()|ray.ticks<<3|ray.quarters<<8);
                b.m_130130_(ray.from);
                if(ray.ticks!=0)b.m_130130_(ray.to);
            }
        }
        static Lights read(FriendlyByteBuf b){
            int origin=b.m_130242_(),seed=b.m_130242_(),room=b.m_130242_(),node=b.m_130242_(),n=b.m_130242_();
            if(n<1||n>MAX)throw new IllegalArgumentException("Invalid light count");
            var rays=new ArrayList<LightRay>(n);
            for(int i=0;i<n;i++){
                int flags=b.m_130242_(),kind=flags&7,ticks=flags>>3&31;
                if(kind>=TINTS.length)throw new IllegalArgumentException("Invalid light tint");
                int from=b.m_130242_(),to=ticks==0?from:b.m_130242_();
                rays.add(new LightRay(from,to,TINTS[kind],ticks,flags>>>8));
            }
            return new Lights(origin,seed,room,node,rays);
        }
    }
    private static final ArrayDeque<Lights> lights=new ArrayDeque<>();
    public static Lights pollLights(){return lights.poll();}
    public static void clearLights(){lights.clear();}
    static void lights(ServerPlayer p,Lights batch){
        if(channel!=null)channel.send(PacketDistributor.PLAYER.with(()->p),batch);
    }
    // Ordered by priority. Only preset and direction cross the wire, never an
    // arbitrary amplitude, duration, camera transform or client hit request.
    public enum ImpactKind { LIGHT, STRIKE, HEAVY, CRIT, HURT, BOSS }
    public record ImpactCue(int origin,int seed,int room,int node,ImpactKind kind,int bearing){
        public ImpactCue{
            if(kind==null||bearing<0||bearing>255||room<0||room>=Arena.COUNT||node<0||node>Moon.BOSS)
                throw new IllegalArgumentException("Invalid combat impact");
        }
        public boolean matches(Frame f){
            return f!=null&&origin==f.origin()&&seed==f.seed()&&room==f.room()&&node==f.node();
        }
        void encode(FriendlyByteBuf b){
            b.m_130130_(origin);b.m_130130_(seed);b.m_130130_(room);b.m_130130_(node);
            b.m_130130_(kind.ordinal());b.m_130130_(bearing);
        }
        static ImpactCue read(FriendlyByteBuf b){
            int origin=b.m_130242_(),seed=b.m_130242_(),room=b.m_130242_(),node=b.m_130242_();
            int index=b.m_130242_();
            if(index<0||index>=ImpactKind.values().length)throw new IllegalArgumentException("Invalid impact kind");
            return new ImpactCue(origin,seed,room,node,ImpactKind.values()[index],b.m_130242_());
        }
    }
    private static final ArrayDeque<ImpactCue> impacts=new ArrayDeque<>();
    public static ImpactCue pollImpact(){return impacts.poll();}
    public static void clearImpacts(){impacts.clear();}
    static void impact(ServerPlayer p,ImpactCue cue){
        if(channel!=null)channel.send(PacketDistributor.PLAYER.with(()->p),cue);
    }
    // A cosmetic receipt, never a pickup request. The wallet already belongs to the server.
    private static final ArrayDeque<HarvestCue> harvests=new ArrayDeque<>();
    public static HarvestCue pollHarvest(){return harvests.poll();}
    static void harvest(ServerPlayer p,HarvestCue cue){
        if(channel!=null)channel.send(PacketDistributor.PLAYER.with(()->p),cue);
    }
    public record HarvestCue(double x,double y,double z,int origin,int seed,int tier,int gold,int xp){
        public HarvestCue{
            if(!Double.isFinite(x)||!Double.isFinite(y)||!Double.isFinite(z)||
               Math.abs(x)>30000000||Math.abs(z)>30000000||Math.abs(y)>4096||
               tier<0||tier>=Arena.TIERS||gold<0||gold>65535||xp<0||xp>65535||gold+xp==0)
                throw new IllegalArgumentException("Invalid harvest receipt");
        }
        void encode(FriendlyByteBuf b){
            Burst.writePosition(b,x);Burst.writePosition(b,y);Burst.writePosition(b,z);
            b.m_130130_(origin);b.m_130130_(seed);b.m_130130_(tier);
            b.m_130130_(gold);b.m_130130_(xp);
        }
        static HarvestCue read(FriendlyByteBuf b){
            return new HarvestCue(Burst.readPosition(b),Burst.readPosition(b),Burst.readPosition(b),
                b.m_130242_(),b.m_130242_(),b.m_130242_(),b.m_130242_(),b.m_130242_());
        }
    }
    public static Burst pollBurst(){return drops.poll();}
    /** Owner-only visual receipt. Source coordinates denote the feet or chest base. */
    public record Burst(double x,double y,double z,List<ItemStack> items,int origin,int seed,int tier,
                        int gold,int potions,int smith,int magic,int relic){
        public Burst(int x,int y,int z,List<ItemStack> items){
            this(x+.5,y,z+.5,items,0,0,0,0,0,0,0,0);
        }
        public Burst {
            if(!Double.isFinite(x)||!Double.isFinite(y)||!Double.isFinite(z)||
               Math.abs(x)>30000000||Math.abs(z)>30000000||Math.abs(y)>4096||
               tier<0||tier>=Arena.TIERS||items.size()>27||relic<0||relic>Relics.values().length||
               gold<0||gold>65535||potions<0||potions>65535||smith<0||smith>65535||magic<0||magic>65535)
                throw new IllegalArgumentException("Invalid loot receipt");
            items=List.copyOf(items);
        }
        private static void writePosition(FriendlyByteBuf b,double value){
            long bits=Double.doubleToLongBits(value);
            b.m_130130_((int)(bits>>>32));b.m_130130_((int)bits);
        }
        private static double readPosition(FriendlyByteBuf b){
            return Double.longBitsToDouble(((long)b.m_130242_()<<32)|(b.m_130242_()&0xffffffffL));
        }
        void encode(FriendlyByteBuf b){
            writePosition(b,x);writePosition(b,y);writePosition(b,z);
            b.m_130130_(origin);b.m_130130_(seed);b.m_130130_(tier);
            b.m_130130_(gold);b.m_130130_(potions);b.m_130130_(smith);b.m_130130_(magic);b.m_130130_(relic);
            b.m_130130_(items.size());
            for(ItemStack stack:items)b.m_130055_(stack);
        }
        static Burst read(FriendlyByteBuf b){
            double x=readPosition(b),y=readPosition(b),z=readPosition(b);
            int origin=b.m_130242_(),seed=b.m_130242_(),tier=b.m_130242_();
            int gold=b.m_130242_(),potions=b.m_130242_(),smith=b.m_130242_(),magic=b.m_130242_(),relic=b.m_130242_();
            int n=b.m_130242_();
            if(n<0||n>27)throw new IllegalArgumentException("Invalid loot count");
            ArrayList<ItemStack> items=new ArrayList<>(n);
            for(int i=0;i<n;i++)items.add(b.m_130267_());
            return new Burst(x,y,z,items,origin,seed,tier,gold,potions,smith,magic,relic);
        }
    }
    public static final int PICK=0, REROLL=3, POTION=4, SHOCK=5, DASH=6, FOCUS=7, CYCLE=8, AUTO=9, SELECT=10, HUNT=11, RESERVE=12, REFORGE=13, STANCE=14;
    public static final int SHOP=65536, STYLE=65537, PATH=65538;
    public static final int[] PRICES={8,16,24,0};
    // Five bits per timer, rounded up to 0.2 s. Quantize before Frame.equals so the
    // passive timers alone do not force a full HUD packet on every server tick.
    public record Passives(int first,int last){
        public static final Passives EMPTY=new Passives(0,0);
        private static final Formation[] ALL=Formation.values();
        private static int sample(int ticks){return Math.min(31,(Math.max(0,ticks)+3)/4);}
        static Passives snapshot(FormationEffects fx,Kit k,long now){
            if(k.formations==0)return EMPTY;
            int a=0,b=0;
            for(var f:ALL)if(f.rank(k.formations)>0){
                int i=f.ordinal(),value=sample(fx.remaining(f,k,now));
                if(i<6)a|=value<<(5*i);else b|=value<<(5*(i-6));
            }
            b|=sample(fx.fusionRemaining(now))<<10;
            return a==0&&b==0?EMPTY:new Passives(a,b);
        }
        public int ticks(Formation f){
            int i=f.ordinal();
            return 4*((i<6?first>>>(5*i):last>>>(5*(i-6)))&31);
        }
        public int fusionTicks(){return 4*((last>>>10)&31);}
    }
    public record Frame(int room,int phase,int coins,int potions,int relics,int offer,
                        int target,int life,int maximum,int dash,int shock,int kills,int origin,int springs,int vaults,int side,int smith,int magic,CombatStats stats,Skill.Panel skills,int runes,int meter,int hunt,int sigils,int formations,Passives passives,int seed,int node,int visited){
        public Atlas atlas(){return seed==0?null:Atlas.generate(seed,room/3);}
        public boolean atEntry(){return room==0&&node==Moon.SOUTH&&phase==Journey.Phase.READY.ordinal()&&Moon.series(seed);}
        // Consumables were removed in the water campaign. Preserve the
        // original field order for legacy layouts and use the slot for waves.
        public int endless(){return Moon.series(seed)?Math.max(0,potions):0;}
        public Frame route(int seed,int node,int visited){
            return new Frame(room,phase,coins,potions,relics,offer,target,life,maximum,dash,shock,kills,origin,springs,vaults,side,smith,magic,stats,skills,runes,meter,hunt,sigils,formations,passives,seed,node,visited);
        }
        public Frame(int room,int phase,int coins,int potions,int relics,int offer,
                        int target,int life,int maximum,int dash,int shock,int kills,int origin,int springs,int vaults,int side,int smith,int magic,CombatStats stats,Skill.Panel skills,int runes,int meter,int hunt,int sigils,int formations,Passives passives){
            this(room,phase,coins,potions,relics,offer,target,life,maximum,dash,shock,kills,origin,springs,vaults,side,smith,magic,stats,skills,runes,meter,hunt,sigils,formations,passives,0,0,0);
        }
        public Frame(int room,int phase,int coins,int potions,int relics,int offer,int target,int life,int maximum,int dash,
                     int shock,int kills,int origin,int springs,int vaults,int side,int smith,int magic,CombatStats stats,Skill.Panel skills,int runes,int meter,int hunt,int sigils,int formations){
            this(room,phase,coins,potions,relics,offer,target,life,maximum,dash,shock,kills,origin,springs,vaults,side,smith,magic,stats,skills,runes,meter,hunt,sigils,formations,Passives.EMPTY);
        }
        public Frame(int room,int phase,int coins,int potions,int relics,int offer,int target,int life,int maximum,int dash,
                     int shock,int kills,int origin,int springs,int vaults,int side,int smith,int magic,CombatStats stats,Skill.Panel skills,int runes,int meter,int hunt,int sigils){
            this(room,phase,coins,potions,relics,offer,target,life,maximum,dash,shock,kills,origin,springs,vaults,side,smith,magic,stats,skills,runes,meter,hunt,sigils,0);
        }
        public Frame(int room,int phase,int coins,int potions,int relics,int offer,int target,int life,int maximum,int dash,
                     int shock,int kills,int origin,int springs,int vaults,int side,int smith,int magic,CombatStats stats,Skill.Panel skills,int runes,int meter,int hunt){
            this(room,phase,coins,potions,relics,offer,target,life,maximum,dash,shock,kills,origin,springs,vaults,side,smith,magic,stats,skills,runes,meter,hunt,0);
        }
        public Frame(int room,int phase,int coins,int potions,int relics,int offer,int target,int life,int maximum,int dash,
                     int shock,int kills,int origin,int springs,int vaults,int side,int smith,int magic,CombatStats stats,Skill.Panel skills,int runes,int meter){
            this(room,phase,coins,potions,relics,offer,target,life,maximum,dash,shock,kills,origin,springs,vaults,side,smith,magic,stats,skills,runes,meter,-1);
        }
        public Frame(int room,int phase,int coins,int potions,int relics,int offer,int target,int life,int maximum,int dash,
                     int shock,int kills,int origin,int springs,int vaults,int side,int smith,int magic,CombatStats stats,Skill.Panel skills){
            this(room,phase,coins,potions,relics,offer,target,life,maximum,dash,shock,kills,origin,springs,vaults,side,smith,magic,stats,skills,0,0);
        }
        public Frame(int room,int phase,int coins,int potions,int relics,int offer,int target,int life,int maximum,int dash,
                     int shock,int kills,int origin,int springs,int vaults,int side,int smith,int magic,CombatStats stats){
            this(room,phase,coins,potions,relics,offer,target,life,maximum,dash,shock,kills,origin,springs,vaults,side,smith,magic,stats,Skill.Panel.EMPTY);
        }
        public Frame(int room,int phase,int coins,int potions,int relics,int offer,int target,int life,int maximum,int dash,
                     int shock,int kills,int origin,int springs,int vaults,int side,int smith,int magic){
            this(room,phase,coins,potions,relics,offer,target,life,maximum,dash,shock,kills,origin,springs,vaults,side,smith,magic,CombatStats.EMPTY);
        }
        public Frame(int room,int phase,int coins,int potions,int relics,int offer,int target,int life,int maximum,int dash,
                     int shock,int kills,int origin,int springs,int vaults){
            this(room,phase,coins,potions,relics,offer,target,life,maximum,dash,shock,kills,origin,springs,vaults,0,0,0);
        }
        void encode(FriendlyByteBuf b){
            for(int x:new int[]{room,phase,coins,potions,relics,offer,target,life,maximum,dash,shock,kills,origin,springs,vaults,side,smith,magic})
                b.m_130130_(x);
            stats.encode(b);skills.encode(b);b.m_130130_(runes);b.m_130130_(meter);b.m_130130_(hunt);b.m_130130_(sigils);b.m_130130_(formations);
            b.m_130130_(passives.first());b.m_130130_(passives.last());
            b.m_130130_(seed);b.m_130130_(node);b.m_130130_(visited);
        }
        static Frame read(FriendlyByteBuf b){
            return new Frame(b.m_130242_(),b.m_130242_(),b.m_130242_(),b.m_130242_(),
                b.m_130242_(),b.m_130242_(),b.m_130242_(),b.m_130242_(),b.m_130242_(),
                b.m_130242_(),b.m_130242_(),b.m_130242_(),b.m_130242_(),b.m_130242_(),b.m_130242_(),b.m_130242_(),b.m_130242_(),b.m_130242_(),CombatStats.read(b),Skill.Panel.read(b),b.m_130242_(),b.m_130242_(),b.m_130242_(),b.m_130242_(),b.m_130242_(),new Passives(b.m_130242_(),b.m_130242_()),b.m_130242_(),b.m_130242_(),b.m_130242_());
        }
    }
    public record Action(int key,int argument){
        void encode(FriendlyByteBuf b){b.m_130130_(key);b.m_130130_(argument);}
        static Action read(FriendlyByteBuf b){return new Action(b.m_130242_(),b.m_130242_());}
    }
    private static volatile Tactics.Sheet readySheet;
    private static boolean waiting;
    public static boolean waiting(){return waiting;}
    public static void resetSheets(){readySheet=null;waiting=false;}
    public static Tactics.Sheet takeSheet(){var s=readySheet;readySheet=null;return s;}
    static void present(ServerPlayer p,Tactics.Sheet sheet){channel.send(PacketDistributor.PLAYER.with(()->p),sheet);}
    public static void decide(int action,int token,int value){
        if(channel!=null)channel.sendToServer(new Tactics.Decision(action,token,value));
    }
    static void register(){
        channel=NetworkRegistry.newSimpleChannel(new ResourceLocation("embercrypt","vault"),()->"33","33"::equals,"33"::equals);
        channel.registerMessage(11,Lights.class,Lights::encode,Lights::read,(msg,handle)->{
            var ctx=handle.get();
            ctx.enqueueWork(()->{
                if(lights.size()>=2)lights.removeFirst();
                lights.addLast(msg);
            });
            ctx.setPacketHandled(true);
        },Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        channel.registerMessage(10,ImpactCue.class,ImpactCue::encode,ImpactCue::read,(msg,handle)->{
            var ctx=handle.get();
            ctx.enqueueWork(()->{
                if(impacts.size()>=6)impacts.removeFirst();
                impacts.addLast(msg);
            });
            ctx.setPacketHandled(true);
        },Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        channel.registerMessage(9,HarvestCue.class,HarvestCue::encode,HarvestCue::read,(msg,handle)->{
            var ctx=handle.get();
            ctx.enqueueWork(()->{
                if(harvests.size()>=48)harvests.removeFirst();
                harvests.addLast(msg);
            });
            ctx.setPacketHandled(true);
        },Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        channel.registerMessage(7,Tactics.Sheet.class,Tactics.Sheet::encode,Tactics.Sheet::read,(msg,handle)->{
            var ctx=handle.get();
            ctx.enqueueWork(()->{readySheet=msg;waiting=msg.mode()==Tactics.WAIT;});
            ctx.setPacketHandled(true);
        },Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        channel.registerMessage(8,Tactics.Decision.class,Tactics.Decision::encode,Tactics.Decision::read,(msg,handle)->{
            var ctx=handle.get();ServerPlayer p=ctx.getSender();
            if(p!=null)ctx.enqueueWork(()->Departure.decide(p,msg));
            ctx.setPacketHandled(true);
        },Optional.of(NetworkDirection.PLAY_TO_SERVER));
        channel.registerMessage(6,Water.class,Water::encode,Water::read,(msg,handle)->{
            var ctx=handle.get();
            ctx.enqueueWork(()->water=msg);
            ctx.setPacketHandled(true);
        },Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        channel.registerMessage(4,PassageCue.class,PassageCue::encode,PassageCue::read,(msg,handle)->{
            var ctx=handle.get();
            ctx.enqueueWork(()->{
                if(cues.size()>=16)cues.removeFirst();
                cues.addLast(msg);
            });
            ctx.setPacketHandled(true);
        },Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        channel.registerMessage(5,Covered.class,Covered::encode,Covered::read,(msg,handle)->{
            var ctx=handle.get();
            ServerPlayer p=ctx.getSender();
            if(p!=null)ctx.enqueueWork(()->Passage.covered(p,msg.token()));
            ctx.setPacketHandled(true);
        },Optional.of(NetworkDirection.PLAY_TO_SERVER));
        channel.registerMessage(3,Battle.class,Battle::encode,Battle::read,(msg,handle)->{
            var ctx=handle.get();
            ctx.enqueueWork(()->{battle=msg;});
            ctx.setPacketHandled(true);
        },Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        channel.registerMessage(0,Frame.class,Frame::encode,Frame::read,(msg,handle)->{
            var ctx=handle.get();
            ctx.enqueueWork(()->{latest=msg;if(msg.phase()!=Journey.Phase.COMPLETE.ordinal())waiting=false;});
            ctx.setPacketHandled(true);
        },Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        channel.registerMessage(2,Burst.class,Burst::encode,Burst::read,(msg,handle)->{
            var ctx=handle.get();
            ctx.enqueueWork(()->{if(drops.size()<32)drops.addLast(msg);});
            ctx.setPacketHandled(true);
        },Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        channel.registerMessage(1,Action.class,Action::encode,Action::read,(msg,handle)->{
            var ctx=handle.get();
            ServerPlayer p=ctx.getSender();
            if(p!=null)ctx.enqueueWork(()->{Raid.action(p,msg);});
            ctx.setPacketHandled(true);
        },Optional.of(NetworkDirection.PLAY_TO_SERVER));
    }
    static void burst(ServerPlayer p,Burst event){channel.send(PacketDistributor.PLAYER.with(()->p),event);}
    static void warn(ServerPlayer p,Battle state){channel.send(PacketDistributor.PLAYER.with(()->p),state);}
    static void sync(ServerPlayer p,Frame state){channel.send(PacketDistributor.PLAYER.with(()->p),state);}
    public static void act(int key,int arg){channel.sendToServer(new Action(key,arg));}
}
