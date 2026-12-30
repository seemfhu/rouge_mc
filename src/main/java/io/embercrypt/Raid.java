package io.embercrypt;

import static io.embercrypt.Arena.*;
import static io.embercrypt.Relics.*;
import static java.lang.Math.*;
import java.util.*;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** The run is shared, but each participant has their own coins, rewards, and targeting. */
@Mod.EventBusSubscriber(modid="embercrypt")
public final class Raid {
    private static final Map<ServerPlayer,Raid> PLAYERS=new WeakHashMap<>();
    private static final UUID SCAR_ID=UUID.fromString("6d661969-a70c-4794-9d06-490aed3567ab");
    private static final UUID HASTE_ID=UUID.fromString("342c2ca5-c6b0-4481-9231-5cb305a0c503");
    private static final UUID HEART_ID=UUID.fromString("f2530e66-83af-4e7e-ba47-0001514f37e4");
    private static final UUID SPEED_ID=UUID.fromString("06dc4685-90fd-46c3-b8bd-0e9009a92421");
    private static final String PERSIST="PlayerPersisted";
    final Kit kit;
    final CritTrace.Meter feedback=new CritTrace.Meter();
    final Dive dive;
    private static final String CAMPAIGN="embercrypt_water_v2";
    final Combat combat=new Combat();
    final SkillBook skills;
    private final Treasure treasure=new Treasure();
    private VaultNet.Frame last;
    private long lastAction=Long.MIN_VALUE;
    private final int origin;
    private Raid(ServerPlayer p){
        origin=EmberCrypt.session(p.m_284548_()).origin;
        CompoundTag root=p.getPersistentData();
        CompoundTag keep=root.m_128469_(PERSIST);
        if(EmberCrypt.session(p.m_284548_()).modern()){
            var data=keep.m_128469_(CAMPAIGN);
            if(!data.m_128441_("origin")||data.m_128451_("origin")!=origin)data=new CompoundTag();
            data.m_128405_("origin",origin);
            keep.m_128365_(CAMPAIGN,data);root.m_128365_(PERSIST,keep);
            skills=new SkillBook(null);kit=new Kit(null);dive=new Dive(p,kit,data,origin);return;
        }
        dive=null;skills=new SkillBook();
        CompoundTag data=keep.m_128469_("embercrypt");
        // An old route moves by exactly one band on migration. Keep its personal ledger.
        boolean legacy=data.m_128441_("origin")&&!data.m_128441_("layout")&&data.m_128451_("origin")==origin+512;
        if(data.m_128451_("origin")!=origin&&!legacy)data=new CompoundTag();
        data.m_128405_("layout",4);
        data.m_128405_("origin",origin);
        keep.m_128365_("embercrypt",data);
        root.m_128365_(PERSIST,keep);
        kit=new Kit(data);
        // A single session switch now controls travel, casts and pursuit together.
        kit.hunt=kit.path!=Discipline.NONE;
        kit.automatic=false;
    }
    static Raid of(ServerPlayer p){return PLAYERS.computeIfAbsent(p,Raid::new);}
    static void reset(ServerPlayer p){
        var r=PLAYERS.remove(p);
        if(r!=null){if(r.dive!=null)r.dive.gear.release(p);r.apply(p,false);}
    }
    private static void bonus(ServerPlayer p,Attribute a,UUID id,double value,AttributeModifier.Operation op,boolean enable){
        var attr=p.m_21051_(a);if(attr==null)return;
        var current=attr.m_22111_(id);
        if(enable&&current!=null&&current.m_22218_()!=value){attr.m_22120_(id);current=null;}
        boolean present=current!=null;
        if(enable&&!present)attr.m_22118_(new AttributeModifier(id,"EmberCrypt",value,op));
        if(!enable&&present)attr.m_22120_(id);
    }
    // 2.5 times the ordinary player walking attribute. The effective value
    // includes equipment, sprinting and effects. Divide out our own transient
    // multiplier before comparing, or the bonus would flicker every tick.
    private static final double TRAVEL_MIN=.25;
    static void travelSpeed(ServerPlayer p,boolean travel){
        var speed=p.m_21051_(Attributes.f_22279_);
        if(speed==null)return;
        var current=speed.m_22111_(SPEED_ID);
        if(!travel){
            if(current!=null)speed.m_22120_(SPEED_ID);
            return;
        }
        double effective=p.m_21133_(Attributes.f_22279_);
        double natural=current==null?effective:effective/(1+current.m_22218_());
        // A zero multiplier represents immobilization and cannot be scaled.
        double amount=natural>0&&natural<TRAVEL_MIN?TRAVEL_MIN/natural-1:0;
        if(!Double.isFinite(amount))amount=0;
        if(current!=null){
            if(amount>0&&Math.abs(effective-TRAVEL_MIN)<1e-8)return;
            speed.m_22120_(SPEED_ID);
        }
        if(amount>0)speed.m_22118_(new AttributeModifier(SPEED_ID,"EmberCrypt travel",amount,
            AttributeModifier.Operation.MULTIPLY_TOTAL));
    }
    private void apply(ServerPlayer p,boolean active){
        Criticals.apply(p,kit,active);
        if(dive!=null){
            int hp=kit.blessings.rank(Blessings.Card.HEART);
            int haste=kit.blessings.rank(Blessings.Card.HASTE);
            bonus(p,Attributes.f_22276_,HEART_ID,4*hp,AttributeModifier.Operation.ADDITION,active&&hp>0);
            bonus(p,Attributes.f_22283_,HASTE_ID,1/(1-.08*haste)-1,AttributeModifier.Operation.MULTIPLY_TOTAL,active&&haste>0);
            var run=EmberCrypt.current(p.m_284548_());
            travelSpeed(p,active&&run!=null&&run.phase()!=Journey.Phase.COMBAT);
            if(!active&&p.m_21223_()>p.m_21233_())p.m_21153_(p.m_21233_());
            return;
        }
        bonus(p,Attributes.f_22276_,SCAR_ID,-2,AttributeModifier.Operation.ADDITION,active&&(kit.sigils&Sigil.SCAR)!=0);
        bonus(p,Attributes.f_22283_,HASTE_ID,.28,AttributeModifier.Operation.MULTIPLY_TOTAL,active&&kit.has(FEATHER));
        bonus(p,Attributes.f_22276_,HEART_ID,4,AttributeModifier.Operation.ADDITION,active&&kit.has(HEART));
        bonus(p,Attributes.f_22279_,SPEED_ID,.18,AttributeModifier.Operation.MULTIPLY_TOTAL,active&&kit.has(VOID));
        if(!active&&p.m_21223_()>p.m_21233_())p.m_21153_(p.m_21233_());
    }
    @SubscribeEvent public static void change(PlayerEvent.PlayerChangedDimensionEvent e){
        if(e.getEntity() instanceof ServerPlayer p&&!EmberCrypt.vault(p.m_284548_())){
            Raid r=PLAYERS.remove(p);
            if(r!=null){if(r.dive!=null)r.dive.gear.release(p);r.apply(p,false);}
        }
    }
    @SubscribeEvent(priority=net.minecraftforge.eventbus.api.EventPriority.LOWEST)
    public static void defeat(LivingDeathEvent e){
        if(e.isCanceled()||!(e.getEntity() instanceof ServerPlayer p)||!EmberCrypt.vault(p.m_284548_()))return;
        var level=p.m_284548_();
        var run=EmberCrypt.session(level);
        if(!run.modern()&&!Passage.extracting(p))return;
        if(Passage.extracting(p)||run.inEndless()||run.phase()==Journey.Phase.COMPLETE){
            e.setCanceled(true);
            p.m_21153_(p.m_21233_());
            if(run.inEndless())Endless.withdraw(p,run);
            return;
        }
        reset(p);
        p.getPersistentData().m_128469_(PERSIST).m_128473_(CAMPAIGN);
        // Keep the shared floor for surviving teammates. Once empty, the next
        // entry starts from scratch even if the server restarted after death.
        run.defeated=true;
        new VaultWorld(level,run).save(run.id(),run.phase());
    }
    void echo(ServerPlayer p,Mob m,Weapon weapon,float damage){
        if(dive!=null&&damage>0)dive.echo(m,weapon);
    }
    @SubscribeEvent(priority=net.minecraftforge.eventbus.api.EventPriority.LOWEST)
    public static void death(LivingDeathEvent e){
        if(e.isCanceled()||!(e.getEntity() instanceof Mob m)||
                !(m.m_9236_() instanceof net.minecraft.server.level.ServerLevel level)||!EmberCrypt.vault(level))return;
        var run=EmberCrypt.session(level);
        if(run.modern()){
            // Fire ticks and other delayed damage can lose their owner. The party
            // earned this defeat if and only if the guard belongs to its live court.
            if(run.phase()!=Journey.Phase.COMBAT||!Encounter.tagged(m,run))return;
            var foe=Bestiary.identify(m.m_19880_());
            if(run.inEndless()&&m.m_19880_().contains("ec_endless")&&foe!=null)
                run.endurance.killed(run,new VaultWorld(level,run));
            for(var member:level.m_6907_())
                if(valid(member)&&!Passage.travelling(member))of(member).dive.kill(member,run,m,foe);
            return;
        }
        if(!(e.getSource().m_7639_() instanceof ServerPlayer p)||p.m_284548_()!=level)return;
        boolean city=Moon.city(run.atlas());
        if(city&&!Encounter.tagged(m,run))return;
        if(run.phase()==Journey.Phase.COMBAT&&m.m_19880_().contains("ec_guard_"+run.id())){
            var r=of(p);var k=r.kit;
            r.skills.effects.stars.kill(p,run,k,m);
            if(k.has(Sigil.ASH))r.skills.effects.burst(p,run,m,8+run.id()/3,Skill.FIRE);
            // Keep the leader bonus and kill roll together, separate from chained kills.
            var before=Rewards.before(k);
            var foe=Bestiary.identify(m.m_19880_());
            if(foe!=null&&foe.leader()&&Encounter.tagged(m,run)&&!(city&&Moon.gate(run.node())))
                k.gold+=run.id()%3==2?8:5;
            int heal=k.kill(ThreadLocalRandom.current())?2:0;
            before.send(p,run,k,m);
            if(k.kills%3==0)heal+=2*RelicSet.BLOOM.level(k.relics);
            if(heal>0)p.m_5634_(heal);
        }
    }
    static boolean valid(ServerPlayer p){
        return p.m_6084_()&&!p.m_5833_()&&!p.m_20159_()&&EmberCrypt.vault(p.m_284548_())&&!Passage.foreignReturn(p);
    }
    static List<Mob> guards(ServerPlayer p,int room,double range){
        double x=p.m_20185_(),y=p.m_20186_(),z=p.m_20189_();
        var box=new AABB(x-range,y-3,z-range,x+range,y+4,z+range);
        String tag="ec_guard_"+room;
        Journey run=EmberCrypt.current(p.m_284548_());
        boolean city=run!=null&&Moon.city(run.atlas());
        List<Mob> result=new ArrayList<>();
        for(Mob m:p.m_284548_().m_45976_(Mob.class,box)){
            if(m.m_6084_()&&m.m_19880_().contains(tag)&&(!city||Encounter.tagged(m,run))
                    &&p.m_20280_(m)<=range*range&&p.m_142582_(m))result.add(m);
        }
        result.sort(Comparator.comparingDouble(p::m_20280_));
        return result;
    }
    private long scanAt;
    private int prey,preyRoom=-1,preyNode=-1;
    // The client never supplies a chase target. A blocked guard may be pursued but
    // remains ineligible for actual damage until the regular sight and range checks pass.
    int pursuit(ServerPlayer p,Journey run,Mob visible){
        if(!kit.hunt)return -1;
        if(run.phase()!=Journey.Phase.COMBAT||kit.offer!=0)return 0;
        if(visible!=null)return visible.m_19879_();
        long now=p.m_284548_().m_46467_();
        if(preyRoom!=run.id()||preyNode!=run.node()||now>=scanAt){
            preyRoom=run.id();preyNode=run.node();scanAt=now+5;prey=0;
            double x=run.x()+.5,y=height(run.id())+1,z=run.origin+run.z()+.5,best=32*32;
            String tag="ec_guard_"+run.id();
            var box=new AABB(x-14,y-3,z-14,x+14,y+5,z+14);
            for(Mob m:p.m_284548_().m_45976_(Mob.class,box)){
                if(!m.m_6084_()||!m.m_19880_().contains(tag)||Moon.city(run.atlas())&&!Encounter.tagged(m,run))continue;
                double d=p.m_20280_(m);
                if(d<best){prey=m.m_19879_();best=d;}
            }
        }
        return prey;
    }
    void water(ServerPlayer p,Journey run,boolean ready){
        // The victory choice may continue this exact build into the arena.
        apply(p,true);dive.tick(p,run,this,ready);
    }
    boolean update(ServerPlayer p,Journey run,boolean nearby){
        if(dive!=null){
            boolean ready=dive.prepare(p,run);
            water(p,run,ready);return ready;
        }
        kit.bind(run);
        // In co-op another player can advance while a teammate is still choosing.
        if((Study.draft(kit.offer)&&Study.room(kit.offer)!=run.id())||
                (Spec.draft(kit.offer)&&Spec.room(kit.offer)!=run.id())){
            kit.offer=0;kit.save();
        }
        kit.defaultStyle();kit.step();apply(p,true);
        // Let old saves collect pending services, shops and boss offers first.
        boolean city=Moon.city(run.atlas());
        // Everyone in the party earns a cleared sluice or boss reward. Only customers
        // near the market get a shop dialog, and walks never grant a service.
        boolean party=city&&(Moon.gate(run.node())||run.node()==Moon.BOSS);
        if((nearby||party)&&run.phase()==Journey.Phase.OPEN){
            if(run.id()%3==2&&kit.offer==0){
                var before=Rewards.before(kit);
                int room=run.id();
                if((kit.awards&(1<<room))==0){
                    if(kit.offerSigil(room,Branch.BOSS,ThreadLocalRandom.current())){
                        kit.awards|=1<<room;kit.save();
                    }else if(kit.award(room,ThreadLocalRandom.current()))before.send(p,run,kit,p);
                }
            }
            if(run.id()%3==1&&kit.offer==0){
                var before=Rewards.before(kit);
                if(kit.service(run.id(),run.role(),ThreadLocalRandom.current())){
                    before.send(p,run,kit,p);
                    if(run.role()==Branch.CAMP||run.role()==Branch.WELL)p.m_5634_(p.m_21233_());
                    EmberCrypt.tip(p,"§6"+run.role().title+"  §f"+run.role().info);
                }
            }
            var rng=ThreadLocalRandom.current();
            if(kit.path==Discipline.NONE){
                kit.offerStyle(); // legacy, before choosing an origin
                if(run.role()==Branch.HALL)kit.offerRune(run.id(),run.role(),rng);
            }
            if(run.role()==Branch.HALL)kit.hall(run.id(),skills.pool(p),rng);
            if(run.id()%3==1){
                kit.offerRune(run.id(),run.role(),rng);
                kit.offerSigil(run.id(),run.role(),rng);
                // Offer the floor passive in a quiet room when possible. Never lose
                // it on routes composed entirely of shops, elites and altars.
                boolean last=run.atlas()==null||run.current().row()==run.atlas().rows()-2;
                if(city||last||run.role()==Branch.CAMP||run.role()==Branch.WELL||run.role()==Branch.FORGE)
                    kit.offerFormation(run.id(),rng);
            }
        }
        treasure.visit(p,run,kit);
        var state=combat.tick(p,run,kit);
        var panel=skills.tick(p,run,kit,combat).options(skills.hand(p,kit,origin));
        Mob target=state.target();
        var frame=new VaultNet.Frame(run.id(),run.phase().ordinal(),kit.gold,kit.potions,kit.relics,kit.offer,
            target==null?0:target.m_19879_(),target==null?0:(int)ceil(target.m_21223_()),
            target==null?0:(int)ceil(target.m_21233_()),kit.dash,kit.shock,kit.kills,run.origin,kit.springs,kit.vaults,run.side(),kit.smith,kit.magic,state.stats(),panel,kit.runes,skills.effects.meter(p.m_284548_().m_46467_()),pursuit(p,run,target),kit.sigils,kit.formations,
            VaultNet.Passives.snapshot(skills.effects.stars,kit,p.m_284548_().m_46467_()),run.seed(),run.node(),run.visited());
        if(!frame.equals(last)||p.m_284548_().m_46467_()%40==0){
            VaultNet.sync(p,frame);last=frame;
        }
        return kit.offer==0;
    }
    static void action(ServerPlayer p,VaultNet.Action msg){
        if(!valid(p)||Passage.travelling(p)||p.f_36096_!=p.f_36095_)return;
        var level=p.m_284548_();
        Raid r=of(p);Kit k=r.kit;
        long now=level.m_46467_();
        if(r.dive!=null){
            if(now==r.lastAction||Passage.revealing(EmberCrypt.session(level)))return;
            r.lastAction=now;r.dive.action(p,msg);return;
        }
        if(msg.key()==VaultNet.HUNT){
            if(msg.argument()==0||msg.argument()==1&&k.offer==0){
                k.hunt=msg.argument()==1;k.automatic=false;
            }
            return;
        }
        if(msg.key()==VaultNet.FOCUS){
            Journey run=EmberCrypt.session(level);
            if(k.offer==0&&run.phase()==Journey.Phase.COMBAT)r.combat.focus(msg.argument(),run.id(),now);
            return;
        }
        if(now==r.lastAction)return;
        r.lastAction=now;
        if(k.offer!=0){
            if(msg.argument()!=k.offer)return;
            if(k.offer==VaultNet.PATH){
                var path=k.pickPath(msg.key());
                if(path!=Discipline.NONE){
                    k.hunt=true;k.automatic=false;k.defaultStyle();k.save();
                    EmberCrypt.tip(p,"§6"+path.title+"  ·  "+path.talent+"   §f"+path.detail);
                }
                return;
            }
            if(Spec.draft(k.offer)){
                Journey run=EmberCrypt.session(level);
                if(run.phase()!=Journey.Phase.OPEN||run.role()!=Branch.HALL||Spec.room(k.offer)!=run.id())return;
                Spec choice=k.pickSpec(msg.key());
                if(choice==Spec.NONE)return;
                if(k.awakened)EmberCrypt.tip(p,"§6觉醒 · "+choice.title+"  §f"+choice.upgrade);
                else EmberCrypt.tip(p,(choice==k.major?"§6专精":"§b兼修")+" · "+choice.title+
                        "  §f"+(choice.spell==k.reserve?choice.spell.title+" 已装入副槽":choice.effect));
                return;
            }
            if(Study.draft(k.offer)){
                Journey run=EmberCrypt.session(level);
                if(run.phase()!=Journey.Phase.OPEN||Study.room(k.offer)!=run.id())return;
                Study card=k.pickStudy(msg.key());
                if(card==Study.TALENT)EmberCrypt.tip(p,"§6"+k.path.talent+" "+k.talent+" 级  §f"+k.path.rankText(k.talent));
                else if(card!=null)EmberCrypt.tip(p,"§b习得 "+card.skill.title+"  §f"+(card.skill==k.reserve?
                        "已装入副槽  "+Discipline.link(k.skill,k.reserve):"按 O 查看双槽"));
                return;
            }
            if(Formation.draft(k.offer)){
                if(msg.key()==VaultNet.REROLL){
                    if(!k.reroll(ThreadLocalRandom.current()))EmberCrypt.tip(p,"被动技能可重抽一次，需要 8 金币。");
                }else{
                    int before=k.formations;
                    Formation f=k.pickFormation(msg.key());
                    if(f!=null){
                        var unlocks=Fusion.unlockedBy(f,before);
                        String info="§f"+f.benefit(f.rank(k.formations))+"  ·  I → 2 查看技能";
                        if(!unlocks.isEmpty()){
                            Fusion first=unlocks.get(0);
                            info=(first.triple()?"§d三重组合 · ":"§6双重组合 · ")+first.title+
                                (unlocks.size()>1?" 等 "+unlocks.size()+" 种":"")+"  §fI → 2 查看";
                        }
                        EmberCrypt.tip(p,"§b"+f.title+" "+f.rank(k.formations)+" 级  "+info);
                    }
                }
                return;
            }
            if(Sigil.draft(k.offer)){
                var s=k.pickSigil(msg.key());
                if(s!=null){
                    r.apply(p,true);
                    if(p.m_21223_()>p.m_21233_())p.m_21153_(p.m_21233_());
                    EmberCrypt.tip(p,"§6契印 · "+s.title+"  §f"+s.first+"  "+s.second);
                }
                return;
            }
            if(Rune.draft(k.offer)){
                if(msg.key()==VaultNet.REROLL){
                    if(!k.reroll(ThreadLocalRandom.current()))EmberCrypt.tip(p,"每次强化可重抽一次，需要 8 金币。");
                }else{
                    Rune rune=k.pickRune(msg.key());
                    if(rune!=null)EmberCrypt.tip(p,"§b"+rune.title+" "+rune.rank(k.runes)+" 级   §f"+rune.benefit(rune.rank(k.runes)));
                }
                return;
            }
            if(k.offer==VaultNet.STYLE){
                if(k.chooseStyle(msg.key()))EmberCrypt.tip(p,"§6本局战法 · "+k.style.title+"  §f"+k.style.detail);
                return;
            }
            if(k.offer==VaultNet.SHOP){
                var before=Rewards.before(k);
                if(!k.trade(msg.key(),ThreadLocalRandom.current()))EmberCrypt.tip(p,"金币不足，可选择离开。");
                else if(msg.key()<3){
                    before.send(p,EmberCrypt.session(level),k,p);
                    EmberCrypt.tip(p,"已成交。");
                }
                return;
            }
            if(msg.key()==VaultNet.REROLL){
                if(!k.reroll(ThreadLocalRandom.current()))EmberCrypt.tip(p,"重抽需要 8 金币");
                return;
            }
            var before=Rewards.before(k);
            Relics relic=k.pick(msg.key());
            if(relic==null)return;
            before.send(p,EmberCrypt.session(level),k,p);
            r.apply(p,true);p.m_5634_(relic==HEART?p.m_21233_():2);
            RelicSet set=RelicSet.of(relic);
            EmberCrypt.tip(p,"§6获得「"+relic.name+"」  §f"+(set.level(k.relics)>0?
                set.title+" "+set.count(k.relics)+" 件生效":relic.detail));
            return;
        }
        switch(msg.key()){
            case VaultNet.POTION -> {
                if(k.potions<=0||p.m_21223_()>=p.m_21233_())return;
                k.potions--;p.m_5634_(k.has(BREW)?12:8);
            }
            case VaultNet.SHOCK -> {
                var current=EmberCrypt.session(level);
                if(!k.hunt&&k.path!=Discipline.NONE&&current.phase()==Journey.Phase.COMBAT&&msg.argument()==k.skill.ordinal())
                    r.combat.manualSwing(now);
                r.skills.manual(p,current,k,r.combat,msg.argument());return;
            }
            case VaultNet.REFORGE,VaultNet.STANCE -> {
                var run=EmberCrypt.session(level);
                if(k.path==Discipline.NONE||run.phase()!=Journey.Phase.OPEN&&run.phase()!=Journey.Phase.READY)return;
                if(msg.key()==VaultNet.STANCE){
                    Doctrine style=Doctrine.from(msg.argument());
                    if(style==Doctrine.NONE||style==k.style)return;
                    k.style=style;k.save();r.apply(p,true);
                    EmberCrypt.tip(p,"§6战法 · "+style.title+"  §f"+style.detail);
                }else if(Reforge.apply(k,r.skills.pool(p),r.origin,msg.argument())){
                    EmberCrypt.tip(p,"§6重铸完成  §f"+k.skill.title+(k.reserve==null?"":" · "+k.reserve.title));
                }
                return;
            }
            case VaultNet.RESERVE -> {if(k.path==Discipline.NONE)r.skills.reserve(p,k,msg.argument());return;}
            case VaultNet.SELECT -> {if(k.path==Discipline.NONE)r.skills.select(p,k,msg.argument());return;}
            case VaultNet.CYCLE,VaultNet.AUTO -> {
                if(k.path==Discipline.NONE&&msg.argument()==k.skill.ordinal())r.skills.change(p,k,msg.key()==VaultNet.AUTO);
                return;
            }
            case VaultNet.DASH -> {
                if(k.dash>0||!p.m_20096_()||msg.argument()<0||msg.argument()>=360)return;
                double a=toRadians(msg.argument()),x=-sin(a),z=cos(a);
                int deck=height(EmberCrypt.session(level).id());
                // A physical impulse, never a teleport. Require a solid approach.
                var start=new Navigation.Point(p.m_20185_(),p.m_20189_()).tile();
                var cache=new HashMap<Navigation.Tile,Navigation.Surface>();
                Navigation.Grid grid=q->cache.computeIfAbsent(q,k0->Ground.read(level,k0.x(),deck,k0.z()));
                for(int j=1;j<=10;j++){
                    var next=new Navigation.Point(p.m_20185_()+x*j*.3,p.m_20189_()+z*j*.3).tile();
                    if(!Navigation.permitted(start,next,grid))return;
                    start=next;
                }
                k.dash=k.dashTime();
                if(k.has(Sigil.GALE))r.skills.effects.step(p,EmberCrypt.session(level),Sigil.GALE.power(k));
                p.m_20334_(x*1.18,.04,z*1.18);p.f_19864_=true;
                level.m_8767_(ParticleTypes.f_123745_,p.m_20185_(),p.m_20186_()+.3,p.m_20189_(),16,.32,.18,.32,.05);
            }
            default -> {return;}
        }
        k.save();
    }
}
