package io.embercrypt;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraftforge.fml.ModList;
import static java.lang.Math.*;

/** Per-player dungeon skill slot. The optional provider owns all native spell costs. */
final class SkillBook {
    private static final System.Logger LOG=System.getLogger("EmberCrypt");
    private static final class Provider {
        static final boolean INSTALLED=ModList.get().isLoaded("irons_spellbooks");
        static final MagicSchool INSTANCE=load();
        private static MagicSchool load(){
            if(!INSTALLED)return null;
            try{return new IronSchool();}
            catch(LinkageError|RuntimeException ex){
                LOG.log(System.Logger.Level.WARNING,"Iron spell bridge unavailable, keeping shock",ex);
                return null;
            }
        }
    }
    final RuneEffects effects=new RuneEffects();
    private final MagicSchool school;
    private static final int DUNGEON=(Skill.ALL&~Skill.NATIVE_MASK)|Skill.FIRE.bit()|Skill.ICE.bit()|Skill.ARCANE.bit();
    private int mask=1,errors;
    private boolean nextReserve;
    private final String[] reasons=new String[Skill.values().length];
    private final long[] retryAt=new long[Skill.values().length];
    private long refreshAt=Long.MIN_VALUE,attemptAt=Long.MIN_VALUE,readyAt=Long.MIN_VALUE;
    static MagicSchool provider(){return Provider.INSTANCE;}
    SkillBook(){this(provider());}
    SkillBook(MagicSchool school){this.school=school;}
    private void failed(Skill s,long now,Throwable e){
        if((errors&s.bit())==0)LOG.log(System.Logger.Level.WARNING,"EmberCrypt / Iron spell failed: "+s.path,e);
        reasons[s.ordinal()]="异常 "+e.getClass().getSimpleName();
        mask&=~s.bit();errors|=s.bit();retryAt[s.ordinal()]=now+200;
    }
    private Skill.Status status(){
        if(school==null)return Provider.INSTALLED?Skill.Status.ERROR:Skill.Status.OFF;
        if(mask==1)return errors!=0?Skill.Status.ERROR:Skill.Status.EMPTY;
        if(!school.projectiles())return Skill.Status.BASIC;
        return mask==Skill.NATIVE_MASK?Skill.Status.READY:Skill.Status.PARTIAL;
    }
    private void scan(long now){
        if(school==null||now<refreshAt)return;
        refreshAt=now+40;
        for(Skill s:Skill.values()){
            if(s==Skill.SHOCK||s.direct()||now<retryAt[s.ordinal()])continue;
            try{
                reasons[s.ordinal()]=school.unavailable(s);
                if(reasons[s.ordinal()]==null)mask|=s.bit();
                else mask&=~s.bit();
                errors&=~s.bit();
            }catch(LinkageError|RuntimeException e){failed(s,now,e);}
        }
    }
    void report(ServerPlayer p){
        scan(p.m_284548_().m_46467_());
        StringBuilder list=new StringBuilder();
        for(Skill s:Skill.ORDER)if(s!=Skill.SHOCK&&!s.direct()){
            if((mask&s.bit())!=0)list.append(" §a").append(s.title);
            else{
                String reason=reasons[s.ordinal()];
                list.append(" §7").append(s.title).append("(").append(reason==null?"不可用":reason).append(")");
            }
        }
        EmberCrypt.say(p,"0.21.0  ·  "+status().title+"  "+(Integer.bitCount(mask)-1)+"/7  ·  地牢主动 6 + 专属 8  ·  "+
            (Criticals.present(p)?"神化暴击":"地牢暴击")+"  ·  "+NumberRules.ensure());
        if(Provider.INSTALLED)EmberCrypt.say(p,list.toString());
        EmberCrypt.say(p,"地牢弹体  ·  "+(school==null?"地牢元素":school.formations())+"  ·  I → 2 查看技能与组合");
        if(status()==Skill.Status.ERROR||errors!=0||status()==Skill.Status.BASIC)
            EmberCrypt.say(p,"请查看 logs/latest.log 中的 EmberCrypt 警告。");
        EmberCrypt.say(p,"B 自动战斗  ·  O 查看双槽和重铸  ·  I 查看联动。");
    }
    int pool(ServerPlayer p){
        scan(p.m_284548_().m_46467_());
        return (mask|DUNGEON)&~Skill.SPEC_MASK;
    }
    private int lastPool,lastOrigin,lastForge;
    private Kit lastKit;
    private Skill lastMain,lastSecond;
    private Spec lastMajor,lastMinor;
    // Cache the stable hand. Client sync runs every tick, card selection need not.
    int hand(ServerPlayer p,Kit k,int origin){
        if(k.reforged)return Reforge.SPENT;
        if(k.path==Discipline.NONE||k.reserve==null&&k.skill!=Skill.HEAL)return 0;
        int enabled=pool(p);
        if(lastKit!=k||origin!=lastOrigin||enabled!=lastPool||lastMain!=k.skill||lastSecond!=k.reserve||
                lastMajor!=k.major||lastMinor!=k.minor){
            lastKit=k;lastPool=enabled;lastOrigin=origin;lastMain=k.skill;lastSecond=k.reserve;
            lastMajor=k.major;lastMinor=k.minor;lastForge=Reforge.options(k,enabled,origin);
        }
        return lastForge;
    }
    private int usable(Kit kit){
        return kit.path==Discipline.NONE?mask:((mask|DUNGEON)&kit.learned)|Skill.SHOCK.bit();
    }
    private boolean direct(Skill s){
        return s.direct()||((mask&s.bit())==0&&(DUNGEON&s.bit())!=0);
    }
    private void available(ServerPlayer p,Kit kit,long now){
        scan(now);
        if(kit.path==Discipline.NONE&&kit.offer!=VaultNet.PATH&&!kit.attuned&&kit.skill==Skill.SHOCK&&!kit.automatic&&mask!=1){
            for(Skill first:Skill.ORDER)if(first.missile()&&(mask&first.bit())!=0){
                kit.skill=first;kit.attuned=true;kit.save();break;
            }
        }
        if((usable(kit)&kit.skill.bit())==0){
            kit.skill=kit.path==Discipline.NONE?Skill.SHOCK:kit.path.starter;
            if(kit.reserve==kit.skill)kit.reserve=null;
            kit.automatic=false;kit.save();
            EmberCrypt.tip(p,"原技能不可用，已恢复"+kit.skill.title+"。输入 /ember status 查原因。");
        }
        if(kit.reserve!=null&&((usable(kit)&kit.reserve.bit())==0||kit.reserve==kit.skill)){
            kit.reserve=kit.path==Discipline.NONE?null:kit.skill!=kit.path.signature?kit.path.signature:kit.path.starter;
            if(kit.reserve!=null)kit.learned|=kit.reserve.bit();
            nextReserve=false;kit.save();
        }
    }
    void reserve(ServerPlayer p,Kit kit,int argument){
        available(p,kit,p.m_284548_().m_46467_());
        int id=argument&255;
        if(kit.offer!=0||id>=Skill.ORDER.size()||kit.skill==Skill.HEAL||
                argument>>>8!=kit.skill.ordinal()||(usable(kit)&(1<<id))==0)return;
        Skill chosen=Skill.read(id);
        if(chosen==Skill.HEAL)return;
        kit.reserve=chosen==kit.skill||chosen==kit.reserve?null:chosen;
        nextReserve=false;kit.attuned=true;kit.save();
        EmberCrypt.tip(p,kit.reserve==null?"已清空副法术":"§b"+kit.skill.title+"  ⇄  "+kit.reserve.title+"   §fB 自动战斗");
    }
    private void primary(Kit k,Skill choice){
        if(choice==k.reserve)k.reserve=k.skill;
        if(choice==Skill.HEAL)k.reserve=null;
        k.skill=choice;k.attuned=true;nextReserve=false;k.save();
    }
    void select(ServerPlayer p,Kit kit,int argument){
        int id=argument&255;
        if(id>=Skill.values().length||kit.offer!=0)return;
        available(p,kit,p.m_284548_().m_46467_());
        if((argument>>>8)!=kit.skill.ordinal())return;
        Skill choice=Skill.read(id);
        if((usable(kit)&choice.bit())==0){
            EmberCrypt.tip(p,"该法术尚未学会或暂不可用。");return;
        }
        if(kit.skill!=choice)kit.automatic=false;
        primary(kit,choice);
        EmberCrypt.tip(p,"§b"+choice.title+(kit.automatic||kit.hunt&&choice!=Skill.HEAL?"  §a自动施放":"  §f右键或 K 施放"));
    }
    private int rank(Journey run,Kit kit){return 1+run.id()/3+kit.rankBonus();}
    private Skill.Panel read(ServerPlayer p,Journey run,Kit kit,long now){
        available(p,kit,now);
        return inspect(p,run,kit,now,kit.skill);
    }
    private Skill.Panel inspect(ServerPlayer p,Journey run,Kit kit,long now,Skill requested){
        int wait=now<readyAt?(int)min(8,readyAt-now):0;
        if(direct(requested))return new Skill.Panel(requested,usable(kit),rank(run,kit),-1,0,
                max(wait,kit.delays[requested.ordinal()]),kit.automatic,false,status(),kit.reserve).loadout(kit,effects.stars.charges());
        if(requested!=Skill.SHOCK){
            boolean secondary=requested==kit.reserve;
            try{
                var info=school.inspect(p,requested,rank(run,kit));
                if(info!=null)return new Skill.Panel(requested,usable(kit),info.rank(),info.mana(),info.cost(),
                    max(wait,info.remaining()),kit.automatic,info.casting(),status(),kit.reserve).loadout(kit,effects.stars.charges());
                reasons[requested.ordinal()]=school.unavailable(requested);
                mask&=~requested.bit();
            }catch(LinkageError|RuntimeException ex){failed(requested,now,ex);}
            available(p,kit,now);
            if(kit.path!=Discipline.NONE&&direct(requested))return inspect(p,run,kit,now,requested);
            if(secondary)return null;
        }
        return new Skill.Panel(Skill.SHOCK,usable(kit),1+kit.rankBonus(),-1,0,max(kit.shock,wait),kit.automatic,false,status(),kit.reserve).loadout(kit,effects.stars.charges());
    }
    void change(ServerPlayer p,Kit kit,boolean toggle){
        available(p,kit,p.m_284548_().m_46467_());
        if(toggle){
            if(kit.skill==Skill.HEAL){EmberCrypt.tip(p,"治疗仅手动施放，避免误用法力。");return;}
            kit.automatic=!kit.automatic;
        }else{
            if(usable(kit)==1){EmberCrypt.tip(p,"仅震击可用，按 O 查看法术。");return;}
            kit.automatic=false;primary(kit,kit.skill.next(usable(kit)));
        }
        kit.save();
        if(kit.hunt&&kit.skill!=Skill.HEAL){
            EmberCrypt.tip(p,"追击中自动施法，停止追击后"+(kit.automatic?"继续自动施法":"恢复手动施法"));
            return;
        }
        EmberCrypt.tip(p,"§b"+kit.skill.title+(kit.automatic?"  §a自动施放":"  §f手动施放"));
    }
    Skill.Panel tick(ServerPlayer p,Journey run,Kit kit,Combat combat){
        long now=p.m_284548_().m_46467_();
        effects.tick(p,run,kit,school);
        var panel=read(p,run,kit,now);
        if((panel.automatic()||kit.hunt)&&now>=attemptAt&&run.phase()==Journey.Phase.COMBAT&&panel.skill()!=Skill.HEAL){
            var second=kit.reserve==null?null:inspect(p,run,kit,now,kit.reserve);
            boolean alternate=nextReserve&&second!=null;
            var use=alternate?second:panel;
            boolean done=cast(p,run,kit,combat,use,true,now);
            // A native veto or startup error must not spend a second spell in the same tick.
            if(!done&&second!=null&&now>=attemptAt){
                use=alternate?panel:second;
                done=cast(p,run,kit,combat,use,true,now);
            }
            attemptAt=max(attemptAt,now+4);
            if(done){
                nextReserve=use.skill()==kit.skill&&kit.reserve!=null;
                if(kit.reserve!=null)attemptAt=readyAt=now+8;
                return read(p,run,kit,now);
            }
        }
        return panel;
    }
    void manual(ServerPlayer p,Journey run,Kit kit,Combat combat,int expected){
        long now=p.m_284548_().m_46467_();
        var s=read(p,run,kit,now);
        if(expected==s.skill().ordinal())cast(p,run,kit,combat,s,false,now);
    }
    private boolean cast(ServerPlayer p,Journey run,Kit kit,Combat combat,Skill.Panel panel,boolean auto,long now){
        if(!Raid.valid(p)||p.m_6117_()||p.f_36096_!=p.f_36095_||kit.offer!=0||panel.cooldown()>0||panel.busy())return false;
        if(panel.skill()==Skill.HEAL){
            if(auto||p.m_21223_()>=p.m_21233_())return false;
        }else if(run.phase()!=Journey.Phase.COMBAT)return false;
        if(panel.skill()==Skill.SHOCK)return shock(p,run,kit);
        if(panel.low()&&!p.m_7500_()){
            if(!auto)EmberCrypt.tip(p,"法力不足");
            return false;
        }
        Mob target=null;
        if(panel.skill().missile()){
            target=combat.spellTarget(p,run);
            if(target==null){
                if(!auto)EmberCrypt.tip(p,"14 格内没有可见的本房守卫。");
                return false;
            }
        }
        if(direct(panel.skill())){
            if(!effects.stars.cast(p,run,kit,panel.skill(),target))return false;
            kit.delays[panel.skill().ordinal()]=panel.skill().delay();
            kit.save();readyAt=attemptAt=now+8;
            return true;
        }
        try{
            if(!school.start(p,panel.skill(),rank(run,kit),target,run)){
                attemptAt=now+20;
                if(!auto)EmberCrypt.tip(p,"铁魔法未开始施放，请检查法力与施法条件。");
                return false;
            }
        }catch(LinkageError|RuntimeException ex){
            attemptAt=now+20;failed(panel.skill(),now,ex);available(p,kit,now);return false;
        }
        readyAt=now+8;attemptAt=readyAt;
        return true;
    }
    private boolean shock(ServerPlayer p,Journey run,Kit k){
        var targets=Raid.guards(p,run.id(),k.radius());
        if(targets.isEmpty())return false;
        k.shock=k.shockTime();k.save();
        var source=Elements.source(p,Skill.SHOCK);
        if(school==null||!school.tremor(p,k.radius()))for(int i=0;i<32;i++){
            double a=2*PI*i/32;
            p.m_284548_().m_8767_(ParticleTypes.f_175830_,p.m_20185_()+k.radius()*sin(a),p.m_20186_()+.4,
                    p.m_20189_()+k.radius()*cos(a),3,.08,.22,.08,.02);
        }
        float power=k.shockPower();
        effects.launch(p,run,k.runes,Skill.SHOCK,targets.get(0).m_19879_(),power,k.radius());
        Mob first=null;
        for(Mob m:targets)if(m.m_6469_(source,power)&&first==null)first=m;
        if(first!=null)effects.impact(p,run,k.runes,Skill.SHOCK,first,power);
        return true;
    }
}
