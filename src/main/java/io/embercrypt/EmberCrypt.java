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
        VaultNet.register();
        // Install optional flight listeners before any saved chunk can load projectiles.
        SkillBook.provider();
    }
    static boolean vault(Level level){return level!=null&&VAULT.equals(level.m_46472_());}
    static Journey session(ServerLevel level){
        return RUNS.computeIfAbsent(level,l->new VaultWorld(l).restore());
    }
    @SubscribeEvent
    public static void register(RegisterCommandsEvent event){
        event.getDispatcher().register(Commands.m_82127_("ember")
            .then(Commands.m_82127_("enter").executes(EmberCrypt::enter))
            .then(Commands.m_82127_("leave").executes(EmberCrypt::leave))
            .then(Commands.m_82127_("status").executes(ctx->{
                var p=ctx.getSource().m_81375_();
                (vault(p.m_284548_())?Raid.of(p).skills:new SkillBook()).report(p);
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
        Journey run=session(level);
        int x=run.x(),z=run.z()+(run.pending()?16:5);
        new VaultWorld(level,run).ensureLanding(id,x,z);
        var step=Ground.read(level,x,height(id),z+run.origin);
        travel(p,level,x+.5,height(id)+1.08+step.rise(),run.origin+z+.5,180f,8f);
    }
    private static int enter(CommandContext<CommandSourceStack> context)throws CommandSyntaxException{
        var source=context.getSource();var p=source.m_81375_();var server=source.m_81377_();
        if(p.m_284548_()!=server.m_129783_()||p.m_20159_()){
            say(p,"请先回到主世界并离开坐骑。");return 0;
        }
        var dest=server.m_129880_(VAULT);
        if(dest==null){
            say(p,"维度未加载，请确认安装版本并用新世界测试。");return 0;
        }
        NumberRules.ensure();
        var home=p.getPersistentData();
        home.m_128347_(KEY+"x",p.m_20185_());home.m_128347_(KEY+"y",p.m_20186_());
        home.m_128347_(KEY+"z",p.m_20189_());home.m_128347_(KEY+"yaw",p.m_146908_());
        home.m_128347_(KEY+"pitch",p.m_146909_());
        var run=session(dest);
        land(p,dest,run.checkpoint());
        tip(p,"§6"+run.title()+"  §f左键移动  ·  I 图鉴  ·  B 自动战斗  ·  O 选术");
        return 1;
    }
    private static int again(CommandContext<CommandSourceStack> context)throws CommandSyntaxException{
        var p=context.getSource().m_81375_();var level=p.m_284548_();
        if(!Raid.valid(p))return 0;
        var old=session(level);
        if(old.phase()!=Journey.Phase.COMPLETE||level.m_6907_().size()!=1||p.f_36096_!=p.f_36095_){
            say(p,"通关后，独自在地牢内并关闭物品栏才能开始下一局。");return 0;
        }
        int origin=old.origin-Atlas.EXPEDITION;
        if(origin< -29000000){say(p,"路线已到达世界边界。");return 0;}
        // A separate stretch of void preserves every previous chest and platform.
        var port=new VaultWorld(level,origin);
        RUNS.put(level,port.start(old.seed()));
        Raid.reset(p);land(p,level,0);
        tip(p,"新一局已开启。战法、金币、药水和秘宝重新计算，原版背包保留。");return 1;
    }
    private static int rescue(CommandContext<CommandSourceStack> context)throws CommandSyntaxException{
        var p=context.getSource().m_81375_();var level=p.m_284548_();
        if(!level.m_46472_().equals(VAULT))return 0;
        land(p,level,session(level).checkpoint());return 1;
    }
    private static int leave(CommandContext<CommandSourceStack> context)throws CommandSyntaxException{
        var src=context.getSource();var p=src.m_81375_();
        if(!p.m_284548_().m_46472_().equals(VAULT))return 0;
        var home=p.getPersistentData();var world=src.m_81377_().m_129783_();
        if(home.m_128441_(KEY+"x")){
            travel(p,world,home.m_128459_(KEY+"x"),home.m_128459_(KEY+"y"),home.m_128459_(KEY+"z"),
                (float)home.m_128459_(KEY+"yaw"),(float)home.m_128459_(KEY+"pitch"));
            for(String s:List.of("x","y","z","yaw","pitch"))home.m_128473_(KEY+s);
        }else{
            var spawn=world.m_220360_();
            travel(p,world,spawn.m_123341_()+.5,spawn.m_123342_()+1,spawn.m_123343_()+.5,0,0);
        }
        say(p,"已返回主世界。");return 1;
    }
    @SubscribeEvent
    public static void levelTick(TickEvent.LevelTickEvent event){
        if(event.phase!=TickEvent.Phase.END||!(event.level instanceof ServerLevel level)
            ||!level.m_46472_().equals(VAULT))return;
        Treasure.closeLids(level);
        if(level.m_6907_().isEmpty()){
            var paused=RUNS.get(level);
            if(paused!=null)paused.encounter.reset();
            return;
        }
        Journey run=session(level);
        Treasure.lightCrossing(level,run);
        int id=run.id(),floor=height(id);boolean inside=false,near=false;
        VaultWorld port=new VaultWorld(level,run);
        for(ServerPlayer p:List.copyOf(level.m_6907_())){
            if(!Raid.valid(p))continue;
            double px=p.m_20185_()-.5,z=p.m_20189_()-(run.origin+run.z()+.5);
            if(p.m_20186_()<floor-6||abs(z)>500){
                land(p,level,run.checkpoint());continue;
            }
            if(run.pending()&&abs(abs(px)-ISLE)<7.9&&z<=7.7&&z>=-8.8)run.select(port,px<0?-1:1);
            double x=abs(px-run.x());
            boolean here=run.phase()==Journey.Phase.COMBAT&&run.atlas()!=null?Encounter.inCourt(run,p):
                    !run.pending()&&x<=8.4&&z<=3.6&&z>=-8.8&&p.m_20186_()<floor+9;
            Raid raid=Raid.of(p);
            if(run.phase()==Journey.Phase.READY||run.phase()==Journey.Phase.OPEN)raid.kit.offerPath();
            boolean chosen=raid.update(p,run,x<=10&&abs(z)<12||inCourt(id,px-run.x(),z));
            if(here&&chosen)inside=true;
            if(chosen&&run.arrive(port,px,z+run.z()))return;
            if(chosen&&(id%3==0?atExit(x,z):x<=2.9&&z<=-4.5&&z>=-10.5))near=true;
        }
        run.encounter.tick(level,run,port);
        run.tick(port,inside,near);
        if(id!=run.id()&&id%3==2){
            for(ServerPlayer p:List.copyOf(level.m_6907_()))if(Raid.valid(p))land(p,level,run.id());
        }
    }
}
