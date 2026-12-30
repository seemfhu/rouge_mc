package io.embercrypt;

import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import java.util.*;
import static io.embercrypt.Arena.*;
import static java.lang.Math.abs;

@Mod("embercrypt")
@Mod.EventBusSubscriber(modid="embercrypt")
public final class EmberCrypt {
    private static final ResourceKey<Level> VAULT=ResourceKey.m_135785_(Registries.f_256858_,new ResourceLocation("embercrypt","vault"));
    private static final Map<ServerLevel,Journey> RUNS=new WeakHashMap<>();
    private static final String KEY="embercrypt.home.";
    public EmberCrypt(){
        VaultBlocks.register();
        MoonKey.register();
        VaultNet.register();
    }
    static boolean vault(Level level){return level!=null&&VAULT.equals(level.m_46472_());}
    static Journey session(ServerLevel level){
        return RUNS.computeIfAbsent(level,l->new VaultWorld(l).restore());
    }
    static Journey current(ServerLevel level){return RUNS.get(level);}
    @SubscribeEvent
    public static void started(net.minecraftforge.event.server.ServerStartedEvent event){
        var server=event.getServer();
        // A save-wide rule, including vanilla equipment, XP and other dimensions.
        new VaultWorld(server.m_129783_()).run("gamerule keepInventory true");
        var level=server.m_129880_(VAULT);
        if(level!=null)VaultWorld.initialize(level);
    }
    @SubscribeEvent
    public static void register(RegisterCommandsEvent event){
        event.getDispatcher().register(Commands.m_82127_("ember")
            .then(Commands.m_82127_("enter").executes(EmberCrypt::enter))
            .then(Commands.m_82127_("leave").executes(EmberCrypt::leave))
            .then(Commands.m_82127_("status").executes(ctx->{
                var p=ctx.getSource().m_81375_();
                say(p,"2.6.1  ·  星灯引渡  ·  "+(Criticals.present(p)?"神化暴击":"地牢暴击")+"  ·  "+NumberRules.ensure());
                var provider=SkillBook.provider();
                say(p,provider!=null&&provider.lightningReady()?"铁魔法连锁闪电可用":"连锁闪电使用地牢雷伤");
                if(vault(p.m_284548_())&&session(p.m_284548_()).modern()){
                    var raid=Raid.of(p);
                    say(p,CritTrace.status(p,raid));
                    say(p,raid.dive.style.spellReport());
                    say(p,raid.dive.style.combos.report());
                }
                say(p,(Weapon.Books.TYPE!=null?"铁魔法法术书已接入":"未检测到铁魔法法术书")+"  ·  B 切换自动移动");
                return 1;
            }))
            .then(Commands.m_82127_("relight").executes(ctx->{
                var p=ctx.getSource().m_81375_();
                var level=p.m_284548_();
                if(!vault(level))return 0;
                var run=session(level);
                if(run.phase()==Journey.Phase.COMBAT){
                    tip(p,"请先清场，再更新本层地纹。");return 0;
                }
                int n=run.atlas()==null?new VaultWorld(level,run.origin).relight(run.id()):0;
                tip(p,n==0?"本层没有需要更新的旧地砖":"本层已翻新 "+n+" 块地砖。");
                return n;
            }))
            .then(Commands.m_82127_("again").executes(EmberCrypt::again))
            .then(Commands.m_82127_("rescue").executes(EmberCrypt::rescue))
            .executes(ctx->{
                say(ctx.getSource().m_81375_(),"/ember enter 进入  ·  /ember status 模组检测  ·  /ember rescue 回到房间  ·  /ember leave 离开");
                return 1;
            }));
    }
    static void say(ServerPlayer p,String s){p.m_213846_(Component.m_237113_("§6[烬石地牢] §r"+s));}
    static void tip(ServerPlayer p,String s){p.m_5661_(Component.m_237113_(s),true);}
    private static void travel(ServerPlayer p,ServerLevel level,double x,double y,double z,float yaw,float pitch){
        p.f_19789_=0;
        p.m_20334_(0,0,0);
        p.m_8999_(level,x,y,z,yaw,pitch);
    }
    static void land(ServerPlayer p,ServerLevel level,int id){
        place(p,level,session(level),id,180f,8f);
    }
    private static void place(ServerPlayer p,ServerLevel level,Journey run,int id,float yaw,float pitch){
        int x=run.x(),z=run.z()+(run.atEntry()?MoonCity.ENTRY_Z:run.pending()?16:5);
        new VaultWorld(level,run).ensureLanding(id,x,z);
        var step=Ground.read(level,x,height(id),z+run.origin);
        travel(p,level,x+.5,height(id)+1.08+step.rise(),run.origin+z+.5,yaw,pitch);
        if(run.atEntry()&&p.m_284548_()==level)run.travel.landed(p);
    }
    /** Preserve the heading at a same-dimension gate. Never carry a fall, dash
     * or uncapped knockback onto a new floor. The destination is always the pad. */
    static void ascend(ServerPlayer p,ServerLevel level,Journey run){
        double dx=0,dz=0;
        try{
            var velocity=p.m_20184_();
            if(velocity!=null){
                double speed=Math.hypot(velocity.f_82479_,velocity.f_82481_);
                if(Double.isFinite(speed)&&speed>.0001){
                    double scale=Math.min(1,.28/speed);
                    dx=velocity.f_82479_*scale;dz=velocity.f_82481_*scale;
                }
            }
        }catch(NoSuchMethodError unavailable){ /* Retain the stationary landing on incompatible mappings. */ }
        place(p,level,run,run.id(),p.m_146908_(),p.m_146909_());
        if(dx!=0||dz!=0){
            p.m_20334_(dx,0,dz);
            p.f_19864_=true; // send the restored horizontal velocity after the position packet
        }
    }
    private static int enter(CommandContext<CommandSourceStack> context)throws CommandSyntaxException{
        return enter(context.getSource().m_81375_());
    }
    static int enter(ServerPlayer p){
        var server=p.m_284548_().m_7654_();
        if(p.m_284548_()!=server.m_129783_()||p.m_20159_()||!p.m_6084_()){
            say(p,"请先回到主世界并离开坐骑。");return 0;
        }
        var dest=server.m_129880_(VAULT);
        if(dest==null){
            say(p,"维度未加载，请确认安装版本并用新世界测试。");return 0;
        }
        if(VaultNet.online()){
            if(Passage.travelling(p)||TidePrize.pending(p))return 0;
            return Departure.request(p,dest)?1:0;
        }
        return finishEntry(p)==null?0:1;
    }
    static Journey finishEntry(ServerPlayer p){
        var source=p.m_284548_();var server=source.m_7654_();
        if(source!=server.m_129783_()||!p.m_6084_()||p.m_20159_())return null;
        var dest=server.m_129880_(VAULT);
        if(dest==null)return null;
        NumberRules.ensure();
        var run=session(dest);
        if(run.modern()&&(run.defeated||run.inEndless()||run.phase()==Journey.Phase.COMPLETE)){
            if(dest.m_6907_().stream().anyMatch(Raid::valid)){
                say(p,"队友仍在挑战，待本局结束后重新进入。");return null;
            }
            int next=run.origin-Atlas.EXPEDITION;
            if(next< -29000000){say(p,"路线已到达世界边界。");return null;}
            Passage.cancelFloor(run);
            run=new VaultWorld(dest,next).startWater(run.seed());
            RUNS.put(dest,run);
        }
        // Remember the position at actual departure, not while a player may
        // still be falling or moving during the opening shot.
        double x=p.m_20185_(),y=p.m_20186_(),z=p.m_20189_();
        float yaw=p.m_146908_(),pitch=p.m_146909_();
        land(p,dest,run.checkpoint());
        if(p.m_284548_()!=dest)return null;
        var home=p.getPersistentData();
        home.m_128347_(KEY+"x",x);home.m_128347_(KEY+"y",y);
        home.m_128347_(KEY+"z",z);home.m_128347_(KEY+"yaw",yaw);
        home.m_128347_(KEY+"pitch",pitch);
        if(!run.modern())tip(p,"§6"+run.title());
        return run;
    }
    private static int again(CommandContext<CommandSourceStack> context)throws CommandSyntaxException{
        var p=context.getSource().m_81375_();var level=p.m_284548_();
        if(!Raid.valid(p)||Passage.travelling(p))return 0;
        var old=session(level);
        if(VaultNet.online()&&old.modern()&&old.phase()==Journey.Phase.COMPLETE)
            return leave(p);
        if(old.phase()!=Journey.Phase.COMPLETE||level.m_6907_().size()!=1||p.f_36096_!=p.f_36095_){
            say(p,"通关后，独自在地牢内并关闭物品栏才能开始下一局。");return 0;
        }
        int origin=old.origin-Atlas.EXPEDITION;
        if(origin< -29000000){say(p,"路线已到达世界边界。");return 0;}
        if(VaultNet.online()){
            if(Passage.replaying(old))return 0;
            Passage.replayGate(old,List.of(p));
            return 1;
        }
        // A separate stretch of void preserves every previous chest and platform.
        var port=new VaultWorld(level,origin);
        RUNS.put(level,old.modern()?port.startWater(old.seed()):port.start(old.seed()));
        Raid.reset(p);land(p,level,0);
        tip(p,"新一局已开启。祝福重置，背包保留。");return 1;
    }
    static void afterRespawn(ServerPlayer p,VaultNet.PassageCue cue){
        var server=p.m_284548_().m_7654_();
        if(!VaultNet.online()||p.m_284548_()!=server.m_129783_())return;
        var run=current(server.m_129880_(VAULT));
        // The personal failure cue can outlive a teammate's final boss kill.
        if(run==null||!run.modern()||run.origin!=cue.origin())return;
        VaultNet.present(p,new Tactics.Sheet(cue.room()/3+1,Tactics.FALLEN,run.origin,List.of(),List.of(),
                Collections.nCopies(5,net.minecraft.world.item.ItemStack.f_41583_),List.of(),0));
    }
    static Journey restart(ServerLevel level,Journey old){
        if(current(level)!=old||old.phase()!=Journey.Phase.COMPLETE||old.origin-Atlas.EXPEDITION< -29000000)return null;
        var port=new VaultWorld(level,old.origin-Atlas.EXPEDITION);
        var next=old.modern()?port.startWater(old.seed()):port.start(old.seed());
        RUNS.put(level,next);
        return next;
    }
    private static int rescue(CommandContext<CommandSourceStack> context)throws CommandSyntaxException{
        var p=context.getSource().m_81375_();var level=p.m_284548_();
        if(!level.m_46472_().equals(VAULT))return 0;
        Passage.cancel(p);
        land(p,level,session(level).checkpoint());return 1;
    }
    private static int leave(CommandContext<CommandSourceStack> context)throws CommandSyntaxException{
        return leave(context.getSource().m_81375_());
    }
    static int leave(ServerPlayer p){
        Departure.clear(p);
        if(Passage.cancelEntry(p))return 1;
        if(!vault(p.m_284548_())||!p.m_6084_()||Passage.travelling(p))return 0;
        Passage.cancel(p);
        var run=session(p.m_284548_());
        if(VaultNet.online()&&(run.inEndless()||run.phase()==Journey.Phase.COMPLETE))
            return Passage.victory(p,run)?1:0;
        return finishExit(p)?1:0;
    }
    static boolean finishExit(ServerPlayer p){
        var level=p.m_284548_();
        if(!vault(level)||!p.m_6084_())return false;
        var home=p.getPersistentData();var world=level.m_7654_().m_129783_();
        if(home.m_128441_(KEY+"x")){
            travel(p,world,home.m_128459_(KEY+"x"),home.m_128459_(KEY+"y"),home.m_128459_(KEY+"z"),
                (float)home.m_128459_(KEY+"yaw"),(float)home.m_128459_(KEY+"pitch"));
        }else{
            var spawn=world.m_220360_();
            travel(p,world,spawn.m_123341_()+.5,spawn.m_123342_()+1,spawn.m_123343_()+.5,0,0);
        }
        if(p.m_284548_()!=world)return false;
        for(String s:List.of("x","y","z","yaw","pitch"))home.m_128473_(KEY+s);
        say(p,"已返回主世界。");return true;
    }
    @SubscribeEvent
    public static void levelTick(TickEvent.LevelTickEvent event){
        if(event.phase!=TickEvent.Phase.END||!(event.level instanceof ServerLevel level))return;
        Passage.tickTravel(level);
        if(!vault(level))return;
        if(Departure.tryReplay(level))return;
        Treasure.closeLids(level);
        if(level.m_6907_().isEmpty()){
            var paused=RUNS.get(level);
            if(paused!=null){paused.encounter.reset();Passage.cancelFloor(paused);}
            return;
        }
        Journey run=session(level);
        if(run.modern())for(var p:level.m_6907_())if(Raid.valid(p))p.m_36324_().m_38707_(20,1f);
        if(Passage.revealing(run))return;
        if(!run.modern())Treasure.lightCrossing(level,run);
        int id=run.id(),floor=height(id);boolean inside=false,near=false;
        VaultWorld port=new VaultWorld(level,run);
        if(Moon.city(run.atlas())){run.travel.tick(level,run,port);return;}
        var team=List.copyOf(level.m_6907_());
        boolean allChosen=true;
        for(ServerPlayer p:team){
            if(!Raid.valid(p))continue;
            double px=p.m_20185_()-.5,z=p.m_20189_()-(run.origin+run.z()+.5);
            if(p.m_20186_()<floor+.55||abs(z)>500){
                Passage.cancel(p);
                land(p,level,run.checkpoint());allChosen=false;continue;
            }
            if(run.pending()&&abs(abs(px)-ISLE)<7.9&&z<=7.7&&z>=-8.8)run.select(port,px<0?-1:1);
            double x=abs(px-run.x());
            boolean here=run.phase()==Journey.Phase.COMBAT&&run.atlas()!=null?Encounter.inCourt(run,p):
                    !run.pending()&&x<=8.4&&z<=3.6&&z>=-8.8&&p.m_20186_()<floor+9;
            Raid raid=Raid.of(p);
            if(run.phase()==Journey.Phase.READY||run.phase()==Journey.Phase.OPEN)raid.kit.offerPath();
            boolean chosen=raid.update(p,run,x<=10&&abs(z)<12||inCourt(id,px-run.x(),z));
            if(here&&chosen)inside=true;
            allChosen&=chosen;
            if(chosen&&(id%3==0?atExit(x,z):x<=2.9&&z<=-4.5&&z>=-10.5))near=true;
        }
        // A leading player must not move the shared node while a later player
        // still has a hand to resolve. In particular, don't skip a queued second choice.
        if(allChosen&&run.phase()==Journey.Phase.OPEN&&run.atlas()!=null)
            for(ServerPlayer p:team)if(Raid.valid(p)&&run.arrive(port,p.m_20185_()-.5,p.m_20189_()-run.origin-.5))return;
        run.encounter.tick(level,run,port);
        run.tick(port,inside&&(allChosen||run.phase()==Journey.Phase.COMBAT),Passage.gate(level,run,near&&allChosen));
        if(id!=run.id()&&id%3==2)Passage.landGroup(level,run);
    }
}
