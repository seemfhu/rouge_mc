package io.embercrypt;

import io.embercrypt.Battle.*;
import java.util.*;
import net.minecraft.commands.Commands;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.Holder;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.world.damagesource.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.CommandStorage;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.entity.living.*;
import static java.lang.Math.*;
import static io.embercrypt.Arena.*;
import static io.embercrypt.CombatTest.check;

public final class EncounterTest {
    static final class Buf extends FriendlyByteBuf{
        final ArrayDeque<Integer> values=new ArrayDeque<>();
        public FriendlyByteBuf m_130130_(int x){values.add(x);return this;}
        public int m_130242_(){return values.remove();}
    }
    static Battle roundTrip(Battle state){
        Buf buf=new Buf();state.encode(buf);var copy=Battle.read(buf);
        check(copy.equals(state)&&buf.values.isEmpty(),"lossless warning packet");
        return copy;
    }
    static final class World extends RuntimeTest.World{
        long time;
        List<ServerPlayer> players=new ArrayList<>();
        List<Mob> mobs=new ArrayList<>();
        List<String> commands=new ArrayList<>();
        static final BlockState FLOOR=new BlockState();
        static final BlockState AIR=new BlockState(){public boolean m_60795_(){return true;}};
        int height,offset,particles,raised;
        TierTest.Floor terrain;
        void build(int room,int origin){
            terrain=new TierTest.Floor();terrain.y=height;offset=origin;
            room(room,origin).forEach(terrain::build);
        }
        World(int room){
            id=RuntimeTest.vault.id;height=Arena.height(room);
        }
        public long m_46467_(){return time;}
        public BlockState m_8055_(BlockPos pos){
            return terrain==null?(pos.m_123342_()==height?FLOOR:AIR)
                :terrain.m_8055_(new BlockPos(pos.m_123341_(),pos.m_123342_(),pos.m_123343_()-offset));
        }
        public <T extends ParticleOptions> int m_8767_(T type,double x,double y,double z,int n,double a,double b,double c,double d){
            if(terrain!=null){
                var t=new Navigation.Tile((int)floor(x),(int)floor(z)-offset);
                var col=terrain.columns.get(t);
                check(col!=null&&col.walkable(),"no outline in the void or a wall");
                check(abs(y-(height+1.14+col.halfSteps()*.5))<1e-6,"outline follows step");
                particles++;
                if(col.halfSteps()>0)raised++;
            }
            return 1;
        }
        public List<ServerPlayer> m_6907_(){return players;}
        public <T extends Entity> List<T> m_45976_(Class<T> type,AABB box){return mobs.stream().map(type::cast).toList();}
        public MinecraftServer m_7654_(){return new RuntimeTest.Server(){
            public CommandStorage m_129897_(){return ReplayTest.storage;}
            public Commands m_129892_(){return new Commands(){
                public int m_230957_(CommandSourceStack src,String cmd){commands.add(cmd);return 1;}
            };}
        };}
    }
    static final class Hero extends RuntimeTest.Player {
        boolean creative,spectator;
        int hits;
        Mob attacker;
        Hero(World w,Journey r){
            place=w;x=r.x()+.5;y=height(r.id())+1;z=r.origin+center(r.id())+.5;w.players.add(this);
        }
        public boolean m_7500_(){return creative;}
        public boolean m_5833_(){return spectator;}
        public boolean m_6469_(DamageSource d,float amount){
            attacker=(Mob)d.m_7639_();
            String key=((Holder.Reference<?>)d.type).key.m_135782_().toString();
            check(key.equals("minecraft:mob_attack")&&amount>0&&amount<=14,"normal mob damage "+amount);
            hits++;return true;
        }
    }
    static final class Enemy extends Mob {
        final World level;final int id;final float maxHp;
        final Set<String> tags=new HashSet<>();
        double x,y,z;
        float hp;
        boolean sight=true;
        int swings;
        Enemy(World w,Journey r,Bestiary b){
            level=w;id=60+w.mobs.size();
            tags.add("ec_guard_"+r.id());tags.add("ec_duel_"+b.ordinal());tags.add("ec_run_"+r.origin);
            w.mobs.add(this);hp=maxHp=b.health(r.id()/3);
            x=r.x()+.5;y=height(r.id())+1;z=r.origin+center(r.id())-1.5;
        }
        public Set<String> m_19880_(){return tags;}
        public int m_19879_(){return id;}
        public World m_9236_(){return level;}
        public void m_6034_(double x,double y,double z){this.x=x;this.y=y;this.z=z;}
        public double m_20185_(){return x;}
        public double m_20186_(){return y;}
        public double m_20189_(){return z;}
        public boolean m_6084_(){return hp>0;}
        public float m_21223_(){return hp;}
        public float m_21233_(){return maxHp;}
        public boolean m_142582_(Entity e){return sight;}
        public void m_21011_(net.minecraft.world.InteractionHand h,boolean all){swings++;}
    }
    static final class Fight {
        World w;Journey r;VaultWorld port;Hero player;Enemy boss;
        Fight(int room,Bestiary b){this(room,b,-1024);}
        Fight(int room,Bestiary b,int origin){
            var dimension=RuntimeTest.vault.id;ReplayTest.load(6,room,origin,Journey.Phase.COMBAT,0);RuntimeTest.vault.id=dimension;
            w=new World(room);
            r=EmberCrypt.session(w);port=new VaultWorld(w,r.origin);
            player=new Hero(w,r);boss=new Enemy(w,r,b);
        }
        Battle step(){
            w.time++;r.encounter.tick(w,r,port);
            var result=r.encounter.view();
            r.encounter.tick(w,r,port);
            check(result==r.encounter.view(),"duplicate level tick must not advance state");
            return result;
        }
        Cast windup(){
            for(int i=0;i<120;i++){
                var b=step();
                if(b!=null&&!b.casts().isEmpty()){
                    var c=b.casts().get(0);
                    check(c.total()==c.left()&&c.left()>=17,"full warning");
                    return c;
                }
            }
            throw new AssertionError("missing windup");
        }
        void advance(int t){for(int i=0;i<t;i++)step();}
        float deal(){
            var hurt=new LivingHurtEvent(boss,new DamageSource(null,player),8);
            DamageRules.punish(hurt);return hurt.getAmount();
        }
    }
    static void court(boolean legacy){
        var fight=new Fight(14,Bestiary.CORE,0);
        var w=fight.w;
        w.build(14,fight.r.origin);
        if(legacy)w.terrain.columns.replaceAll((tile,c)->Terraces.raise(c,max(0,4-abs(tile.x())),14/3));
        var p=fight.player;
        double x=p.x,z=p.z;
        p.x=x+10;p.z=z+4;
        check(!Encounter.inCourt(fight.r,p),"actual side bridge is outside combat");
        p.x=x+11;p.z=z-4;p.y=w.height+4.2;
        check(Encounter.inCourt(fight.r,p),"jumping on raised bastion stays in court");
        p.x=x;p.z=z;p.y=w.height+2;
        double start=FoeMotion.spawnY(w,14,0,(int)floor(fight.boss.z),true);
        fight.port.spawn(14);
        check(w.commands.get(0).startsWith("summon minecraft:ravager ")&&start==w.height+(legacy?3:1)&&Double.parseDouble(w.commands.get(0).split(" ")[3])==start,
            "ravager summoned at deck height");
        fight.boss.y=start;
        var cast=fight.windup();
        fight.advance(cast.left());
        check(w.particles>0&&(w.raised>0)==legacy,"warning follows saved terrain");
    }
    static void duel(){
        var f=new Fight(2,Bestiary.GARDEN);
        var ally=new Hero(f.w,f.r);var spectator=new Hero(f.w,f.r);spectator.spectator=true;
        var creative=new Hero(f.w,f.r);creative.creative=true;
        var elsewhere=new Hero(f.w,f.r);elsewhere.x+=14;
        var cast=f.windup();
        check(cast.move()==Move.CLEAVE&&f.deal()==8,"first attack and no early bonus");
        f.player.z-=5;
        f.advance(cast.left()-1);
        var last=f.r.encounter.view().casts().get(0);
        check(last.equals(cast.countdown(1))&&ally.hits==0,"frozen geometry and no premature damage");
        var window=f.step();
        check(f.player.hits==0&&ally.hits==1&&ally.attacker==f.boss,"backstep and multiplayer targeting");
        check(spectator.hits+creative.hits+elsewhere.hits==0&&f.boss.swings==1,"excluded players");
        check(window.casts().isEmpty()&&window.recovery()==Move.CLEAVE.rest&&f.deal()==10,"punish bonus");
        f.advance(window.recovery());check(f.deal()==8,"punish ended");
        f.boss.hp=f.boss.maxHp*.5f;
        var next=f.windup();
        check(next.move()==Move.BLOOM&&f.r.encounter.view().casts().size()==3,"second phase");
        f.boss.sight=false;
        f.advance(next.left());check(ally.hits==1&&f.player.hits==0,"cover on impact");
        f.boss.sight=true;
        next=f.windup();f.boss.hp=0;f.advance(next.left()+2);
        check(ally.hits==1&&f.boss.swings==2&&f.r.encounter.view().casts().isEmpty(),"death cancels warning");
    }
    static void cancel(){
        var f=new Fight(23,Bestiary.KING);var a=f.windup();
        f.player.x+=14;
        var event=new LivingAttackEvent(f.boss,new DamageSource(null,f.player),5);
        DamageRules.protect(event);check(event.isCanceled(),"cannot snipe from bridge");
        f.step();check(f.r.encounter.view().casts().isEmpty(),"empty room clears cast");
        f.player.x-=14;
        f.w.time+=200;f.advance(10);
        check(f.player.hits==0,"no attack backlog on return");
        f.boss.hp*=.6f;
        var b=f.windup();check(f.r.encounter.view().phase()==2&&b.move()==Move.AXIS,"king phase 2");
        f.boss.hp=1;f.advance(b.left());
        check(f.player.hits==1,"cross intersection only hits once");
        var c=f.windup();check(f.r.encounter.view().phase()==3&&c.move()==Move.SKY,"king phase 3");
        var restored=new VaultWorld(f.w).restore();
        check(restored.phase()==Journey.Phase.COMBAT&&restored.encounter.view()==null,"no replay on restore");
        f.r=restored;f.advance(8);
        check(f.player.hits==1&&f.w.commands.stream().noneMatch(cmd->cmd.startsWith("summon")),"no resummon or instant hit");
        f.boss.tags.clear();f.boss.tags.add("ec_guard_23");f.advance(80);
        check(f.boss.swings==1&&f.player.hits==1,"legacy AI untouched");
        f.boss.tags.add("ec_duel_7");f.boss.tags.add("ec_run_0");f.advance(80);
        check(f.player.hits==1,"foreign run");
    }
    static void practice(){
        var f=new Fight(2,Bestiary.GARDEN);f.player.creative=true;
        var show=f.windup();f.advance(show.left());
        check(f.boss.swings==1&&f.player.hits==0,"creative rehearsal");
        f.player.creative=false;
        var death=new LivingDeathEvent(){
            public LivingEntity getEntity(){return f.boss;}
            public DamageSource getSource(){return new DamageSource(null,f.player);}
        };
        Raid.death(death);
        int credited=Raid.of(f.player).kit.gold;
        check(credited==10||credited==11,"boss kill plus eight gold");
    }
    static void rosters(){
        Set<Move> used=EnumSet.noneOf(Move.class);
        for(Bestiary b:Bestiary.values()){
            for(var pattern:b.patterns)Collections.addAll(used,pattern);
        }
        check(used.size()==Move.values().length,"no unreachable move");
        for(int run=0;run<40;run++){
            int origin=-512*run;
            Set<Bestiary> elites=EnumSet.noneOf(Bestiary.class);
            for(int room=0;room<COUNT;room++){
                for(int side:room%3==1?new int[]{-1,1}:new int[]{0}){
                    var party=Bestiary.party(room,origin,side);
                    var role=Branch.at(room,side,origin);
                    check(party.isEmpty()!=role.fight(),"peaceful branches stay empty");
                    if(role==Branch.HUNT)elites.add(party.get(0));
                    if(role==Branch.HALL)check(party.size()>=2&&party.size()<=3,"hall size");
                    if(role==Branch.HUNT||role==Branch.BOSS)
                        check(party.size()==1&&party.get(0).leader(),"duels only");
                    var w=new World(room);
                    new VaultWorld(w,origin,side).spawn(room);
                    check(w.commands.size()==party.size(),"summon count");
                    for(int n=0;n<party.size();n++){
                        var kind=party.get(n);var cmd=w.commands.get(n);
                        check(cmd.startsWith("summon minecraft:"+kind.body+" ")&&cmd.contains("NoAI:1b")
                            &&cmd.contains("ec_guard_"+room+"\"")&&cmd.contains("ec_run_"+origin+"\"")
                            &&cmd.contains("ec_duel_"+kind.ordinal()+"\"")
                            &&cmd.contains("Health:"+kind.health(room/3)+"f"),"spawn NBT");
                    }
                }
            }
            check(elites.size()==4,"one of each hunt per run");
        }
    }
    static void profiles(){
        for(int tier=0;tier<TIERS;tier++)for(boolean alternate:new boolean[]{false,true}){
            var kind=Bestiary.boss(tier,0,alternate);
            var f=new Fight(tier*3+2,kind);
            for(int stage=1;stage<=kind.patterns.length;stage++){
                f.boss.hp=stage==1?f.boss.maxHp:stage==2?f.boss.maxHp*.45f:f.boss.maxHp*.2f;
                for(var move:kind.patterns[stage-1]){
                    var c=f.windup();Battle state=roundTrip(f.r.encounter.view());
                    check(state.phase()==stage&&c.move()==move,kind+" "+move+" "+c.move());
                    int before=f.player.hits;
                    var initial=state.casts();
                    boolean unsafe=initial.stream().anyMatch(zone->zone.contains(f.player.x,f.player.z));
                    f.advance(c.left());
                    check(f.player.hits-before==(unsafe?1:0),"one impact per attack "+move);
                    check(f.r.encounter.view().recovery()>0,"recovery "+move);
                }
            }
        }
        var hall=new Fight(21,Bestiary.SEER);
        var second=new Enemy(hall.w,hall.r,Bestiary.LANCER);
        var third=new Enemy(hall.w,hall.r,Bestiary.REAPER);
        int max=0;
        for(int i=0;i<480;i++){
            Battle b=hall.step();max=max(max,b.casts().size());
            check(b.leader()<0&&b.recovery()==0,"no leader window in hall");
        }
        check(max==2&&min(min(hall.boss.swings,second.swings),third.swings)>2,"stagger the full party");
    }
    public static void main(String[] args)throws Exception{
        RuntimeTest.main(args);new EmberCrypt();
        rosters();duel();cancel();practice();profiles();court(false);court(true);
        System.out.println("Pass (test doubles): 40 routes with four distinct hunts each, sixteen boss scripts, overlapping hits, pause, reload, cover, co-op, locked telegraphs, stagger and punish windows.");
    }
}
