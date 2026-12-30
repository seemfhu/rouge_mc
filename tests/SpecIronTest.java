package io.embercrypt;

import java.util.*;
import io.embercrypt.FormationIronTest.Guard;
import io.embercrypt.FormationIronTest.Scene;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.entity.spells.AbstractMagicProjectile;
import io.redspace.ironsspellbooks.entity.spells.comet.Comet;
import io.redspace.ironsspellbooks.entity.spells.fire_arrow.FireArrowProjectile;
import io.redspace.ironsspellbooks.entity.spells.firebolt.FireboltProjectile;
import io.redspace.ironsspellbooks.entity.spells.ice_block.IceBlockProjectile;
import io.redspace.ironsspellbooks.entity.spells.icicle.IcicleProjectile;
import io.redspace.ironsspellbooks.entity.spells.magic_arrow.MagicArrowProjectile;
import io.redspace.ironsspellbooks.entity.spells.poison_arrow.PoisonArrow;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import static io.embercrypt.CombatTest.*;
import static java.lang.Math.*;

/** Exercise the specialization scheduler and the optional Iron adapter in the same recording world. */
public final class SpecIronTest {
    private static void setUp(String[] args)throws Exception{
        MinecraftForge.EVENT_BUS=l->FormationIronTest.listener=(IronSchoolHooks)l;
        RuntimeTest.main(args);new EmberCrypt();
        MagicData.test.busy=true;MagicData.test.mana=0;
    }
    private static Scene equipped(Spec spec){
        var s=new Scene(-3,6);
        var k=s.kit;
        k.major=spec;k.minor=Spec.NONE;k.awakened=false;k.path=spec.path;
        k.skill=spec.spell;k.learned=Skill.ALL;k.reserve=null;k.talent=1;
        return s;
    }
    private static void cast(Scene s){
        check(s.fx.stars.cast(s.p,s.run,s.kit,s.kit.skill,s.far),"accepted "+s.kit.skill);
    }
    private static void advance(Scene s,int ticks){
        for(int i=0;i<ticks;i++)s.tick(s.world.time+1);
    }
    private static void hit(Scene s,AbstractMagicProjectile q){
        var src=IronTest.from(q);
        FormationIronTest.listener.impact(new LivingDamageEvent(s.wrong,src,q.getDamage()));
        FormationIronTest.listener.impact(new LivingDamageEvent(s.far,src,0));
        FormationIronTest.listener.impact(new LivingDamageEvent(s.far,src,q.getDamage()));
        FormationIronTest.listener.impact(new LivingDamageEvent(s.close,src,q.getDamage()));
    }
    private static boolean aimedAt(AbstractMagicProjectile q,Guard target){
        var v=q.direction;
        double dx=target.m_20185_()-q.x,dy=(target.m_20186_()+target.m_20188_())*.5-q.y,dz=target.m_20189_()-q.z;
        double dot=dx*v.f_82479_+dy*v.f_82480_+dz*v.f_82481_;
        double lengths=hypot(hypot(dx,dz),dy)*hypot(hypot(v.f_82479_,v.f_82481_),v.f_82480_);
        return dot>0&&abs(dot-lengths)<.00001;
    }
    private record Volley(Class<? extends AbstractMagicProjectile> type,int count,float damage,float speed,
                          float radius,boolean tracking){}
    private static Volley expected(Spec spec){
        return switch(spec){
            case BRAND -> new Volley(FireArrowProjectile.class,2,7,2,2.25f,false);
            case PYRE -> new Volley(FireArrowProjectile.class,3,6,2,2.6f,false);
            case RIFT -> new Volley(MagicArrowProjectile.class,4,4,1.65f,0,true);
            case ORBIT -> new Volley(Comet.class,3,6,1.45f,2.75f,false);
            case THORN -> new Volley(PoisonArrow.class,3,5,1.95f,0,false);
            case GROVE -> new Volley(PoisonArrow.class,4,4,1.95f,0,true);
            case RIME -> new Volley(IcicleProjectile.class,5,3.5f,1.45f,0,false);
            case HAIL -> new Volley(IceBlockProjectile.class,3,7.5f,0,0,false);
            case NONE -> throw new AssertionError(spec);
        };
    }
    private static void volley(Spec spec,boolean alone){
        var s=equipped(spec);
        var targets=new ArrayList<Guard>();
        targets.add(s.far);
        if(alone)s.world.guards.remove(s.close);
        else{
            targets.add(s.close);
            targets.add(new Guard(s.world,4,3){public double m_20189_(){return 4;}});
        }
        cast(s);
        check(s.world.shots.isEmpty(),"scheduled for next tick");
        advance(s,20);
        var shots=s.world.shots;
        var expected=expected(spec);
        check(shots.size()==expected.count,spec+" count "+shots.size());
        Set<Guard> seen=new HashSet<>();
        Set<Double> angles=new HashSet<>();
        for(var q:shots){
            check(!q.removed&&q.m_19749_()==s.p&&expected.type.isInstance(q)&&q.noGravity,spec+" owned projectile");
            var v=q.direction;
            approx((float)hypot(hypot(v.f_82479_,v.f_82481_),v.f_82480_),expected.speed);
            approx(q.getDamage(),expected.damage);
            if(expected.radius>0)approx(q.radius,expected.radius);
            check(q.tracking==(expected.tracking?s.far:null),spec+" tracking");
            if(spec==Spec.THORN||spec==Spec.HAIL){
                var target=targets.stream().filter(g->q instanceof IceBlockProjectile b?b.target==g:aimedAt(q,g))
                    .findFirst().orElseThrow(()->new AssertionError(spec+" missing target"));
                if(seen.isEmpty())check(target==s.far,spec+" honors selected target first");
                seen.add(target);
                if(q instanceof IceBlockProjectile block)check(block.airTime==6&&q.x==target.m_20185_()&&q.y==target.m_20186_()+3.5
                    &&q.z==target.m_20189_(),"hail follows assigned target");
            }else{
                check(aimedAt(q,s.far),spec+" inward flight");
                if(spec==Spec.PYRE||spec==Spec.ORBIT||spec==Spec.GROVE)
                    check(q.y>s.far.m_20188_()&&v.f_82480_<0,spec+" descends");
                angles.add(atan2(q.z-s.far.m_20189_(),q.x-s.far.m_20185_()));
            }
        }
        switch(spec){
            case THORN,HAIL -> check(seen.size()==targets.size(),spec+" spreads across available targets");
            case BRAND,RIME -> check(shots.stream().anyMatch(q->q.z<s.p.z)&&shots.stream().anyMatch(q->q.z>s.p.z),
                spec+" both sides of player");
            case PYRE,RIFT,ORBIT,GROVE -> check(angles.size()==expected.count,spec+" distinct angles");
        }
        if(spec==Spec.GROVE){
            s.p.hp=9;
            for(int i=1;i<shots.size();i++)hit(s,shots.get(i));
            approx(s.p.hp,9);
            hit(s,shots.get(0));
            approx(s.p.hp,10);
        }
        approx(s.far.damage,0);approx(s.close.damage,0);approx(s.wrong.damage,0);
        s.finish();
    }
    private static void pyre(){
        var s=equipped(Spec.PYRE);
        s.kit.runes=Rune.SIPHON.raise(0);
        s.p.hp=8;
        for(int round=1;round<=2;round++){
            cast(s);advance(s,20);
            var shots=s.world.shots;
            check(shots.size()==round*3,"three fire arrows per cast");
            int first=shots.size()-3;
            hit(s,shots.get(first+1));hit(s,shots.get(first+2));
            check(s.p.hp==7+round&&s.fx.stars.pending()==0,"secondary arrows never grant primary hits");
            hit(s,shots.get(first));
            approx(s.p.hp,8+round);
            advance(s,10);
            if(round==1)check(shots.size()==3&&s.fx.stars.charges()!=0,"one cast cannot fill Pyre");
        }
        var sparks=s.world.shots.stream().filter(q->q instanceof FireboltProjectile).toList();
        check(sparks.size()==2&&s.world.shots.size()==8,"two primary hits grant two sparks");
        for(var q:sparks)hit(s,q);
        advance(s,45);
        check(s.world.shots.size()==8&&s.fx.stars.charges()==0,"bonus shots cannot recharge Pyre");
        s.finish();
    }
    private static void copies(Spec spec){
        var s=equipped(spec);
        for(int i=0;i<4;i++)new Guard(s.world,5+i,7+i);
        for(int i=0;i<3;i++)s.kit.runes=Rune.ECHO.raise(Rune.SPLIT.raise(s.kit.runes));
        s.kit.sigils=(1<<Sigil.PRISM.ordinal())|(1<<Sigil.MIRROR.ordinal());
        cast(s);
        int roots=0,splits=0,echoes=0,peak=0;
        var shots=s.world.shots;
        for(int tick=1;tick<=80;tick++){
            int before=shots.size();
            int active=(int)shots.stream().filter(q->!q.removed).count();
            s.tick(tick);
            for(int i=before;i<shots.size();i++){
                var q=shots.get(i);
                check(q.m_19749_()==s.p&&q.getClass()==shots.get(0).getClass(),spec+" copy family and owner");
                float ratio=q.getDamage()/shots.get(0).getDamage();
                if(abs(ratio-1)<.001)roots++;
                else{
                    check(active<18,"copies reserve six slots for roots");
                    if(abs(ratio-.75f)<.001)splits++;
                    else{approx(ratio,.45f);check(tick>=13,"no early echoes");echoes++;}
                }
                peak=max(peak,++active);
            }
        }
        check(peak<=24&&s.fx.stars.pending()==0,"bounded native volley");
        if(spec==Spec.BRAND)check(roots==2&&splits==8&&echoes==8,"four splits and four echoes per root");
        else check(roots==5&&peak>=18&&splits>0&&echoes>0&&splits+echoes<40,"ice fan hits the copy ceiling");
        s.finish();
    }
    public static void main(String[] args)throws Exception{
        setUp(args);
        for(var spec:Spec.values())if(spec!=Spec.NONE)volley(spec,false);
        volley(Spec.THORN,true);volley(Spec.HAIL,true);
        pyre();copies(Spec.BRAND);copies(Spec.RIME);
        System.out.println("Pass (Iron API doubles): eight specialization volleys, target spread, homing, radii, Grove healing, Pyre trigger, split and echo limits.");
    }
}
