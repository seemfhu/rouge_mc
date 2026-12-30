package io.embercrypt;

import java.util.*;
import static io.embercrypt.CombatTest.check;
import static io.embercrypt.Formation.*;
import static io.embercrypt.FormationEffects.Missile;
import static io.embercrypt.FusionTest.ArenaSpy;

/** ArenaSpy rejects spellbook inspection, normal casts and auxiliary bolts. */
public class PassiveTest {
    static final Set<Formation> CONDITIONAL=EnumSet.of(STAR,RAIN,NEEDLE,HUNT,WINGS);
    static Missile type(Formation f){
        return switch(f){
            case STAR -> Missile.COMET;
            case RAIN -> Missile.ARROW;
            case LANCE -> Missile.LANCE_BOLT;
            case SLASH -> Missile.BLADE;
            case NEEDLE -> Missile.THORN;
            case HUNT -> Missile.SEEKER;
            case WINGS -> Missile.ICE;
            case DAWN -> Missile.LIGHT;
        };
    }
    static void intervals(){
        for(int rank=1;rank<=3;rank++)for(Formation f:values()){
            int full=switch(f){
                case LANCE -> (5-rank)*20;
                case RAIN,SLASH -> 60;
                case HUNT -> 100;
                default -> 80;
            };
            int min=switch(f){
                case STAR,WINGS -> 40;
                case RAIN -> 20;
                case NEEDLE -> 30;
                case HUNT -> 10;
                default -> full;
            };
            check(f.cooldown(rank)==full&&f.minimum(rank)==min,"cooldown table "+f+" "+rank);
        }
    }
    static void automatic(){
        Set<Integer> starts=new TreeSet<>();
        for(Formation f:values()){
            var s=new ArenaSpy(f);
            s.kit.hunt=true;
            s.kit.shock=17;
            s.kit.skill=Skill.HEAL;
            int first=-1,cd=f.cooldown(1),count=f==LANCE?1:f.amount(1);
            for(int t=0;t<=44;t++){
                s.tick(t);
                if(!s.events.isEmpty()){first=t;break;}
            }
            check(first>=0,"automatic without a primary cast "+f);
            if(CONDITIONAL.contains(f))starts.add(first);
            else check(first==0,"innate timer "+f);
            for(int dt=0;dt<cd;dt++){
                if(dt>0)s.tick(first+dt);
                check(s.effects.stars.remaining(f,s.kit,first+dt)==cd-dt,"countdown "+f+" "+dt);
            }
            check(s.events.size()==count&&s.events.stream().allMatch(e->e.shot().type()==type(f)),"one volley "+f);
            if(f==HUNT){
                var e=s.events.get(0);
                check(e.shot().from().x()==s.player.x&&e.shot().from().z()==s.player.z&&e.shot().vx()>0,
                    "idle magic arrow originates at owner");
            }
            s.tick(first+cd);
            check(s.events.size()==count+1&&s.kit.shock==17&&s.kit.skill==Skill.HEAL,"recast independent of active slot "+f);
        }
        check(starts.equals(Set.of(20,26,32,38,44)),"stagger five automatic openings "+starts);
    }
    static void trigger(ArenaSpy s,Formation f){
        var stars=s.effects.stars;
        switch(f){
            case STAR -> stars.impact(s.player,s.run,s.kit,s.a);
            case WINGS -> stars.release(s.player,s.run,s.kit,1);
            case HUNT -> stars.kill(s.player,s.run,s.kit,s.a);
            case RAIN,NEEDLE -> {
                int n=f==RAIN?2:3;
                for(int i=0;i<n;i++)stars.strike(s.player,s.run,s.kit,s.a);
            }
            default -> throw new AssertionError(f);
        }
    }
    static void triggered(){
        for(Formation f:CONDITIONAL){
            var s=new ArenaSpy(f);
            var stars=s.effects.stars;
            s.kit.automatic=true; // G alone does not opt into combat assistance.
            for(int t=0;t<120;t++)s.tick(t);
            check(s.events.isEmpty()&&stars.remaining(f,s.kit,120)==0,"manual mode requires event "+f);
            int min=f.minimum(1),cd=f.cooldown(1),count=f.amount(1);
            s.field.time=120;
            trigger(s,f);trigger(s,f);
            check(stars.remaining(f,s.kit,120)==min&&stars.pending()==count,"manual cooldown "+f);
            s.kit.hunt=true;
            for(int t=120;t<120+min;t++)s.tick(t);
            trigger(s,f);
            check(stars.pending()==0&&s.events.size()==count,"early event blocked "+f);
            int proc=120+min;
            s.field.time=proc;
            trigger(s,f);trigger(s,f);
            check(stars.pending()==count&&stars.remaining(f,s.kit,proc)==cd,"event restarts automatic timer "+f);
            for(int t=proc;t<proc+cd;t++){
                if(t==proc+1)s.kit.hunt=false;
                if(t==proc+min)s.kit.hunt=true;
                s.tick(t);
                if(t==proc+1)check(stars.remaining(f,s.kit,t)==min-1,"toggle retains minimum "+f);
                if(t==proc+min)check(stars.remaining(f,s.kit,t)==cd-min,"toggle retains automatic timer "+f);
            }
            check(s.events.size()==2*count,"replaced previous automatic cast "+f);
            s.tick(proc+cd);
            trigger(s,f);
            for(int t=proc+cd+1;t<=proc+cd+8;t++)s.tick(t);
            check(s.events.size()==3*count,"automatic and event cannot double fire "+f);
            int simultaneous=proc+2*cd;
            s.field.time=simultaneous;
            trigger(s,f);
            for(int t=simultaneous;t<=simultaneous+8;t++)s.tick(t);
            check(s.events.size()==4*count,"event before timer check cannot double fire "+f);
        }
    }
    static void availability(){
        var s=new ArenaSpy(HUNT);
        s.kit.hunt=true;s.a.visible=s.b.visible=false;
        for(int t=0;t<80;t++)s.tick(t);
        check(s.events.isEmpty()&&s.effects.stars.remaining(HUNT,s.kit,79)==0,"no cooldown spent without target");
        s.b.visible=true;
        for(int t=80;t<85;t++)s.tick(t);
        check(s.events.size()==1&&s.events.get(0).target()==2,"resume only on visible enemy");

        var bridge=new ArenaSpy(LANCE);
        bridge.kit.hunt=true;bridge.tick(0);
        bridge.player.x=10.5;bridge.tick(1);
        check(bridge.effects.stars.remaining(LANCE,bridge.kit,1)==79,"leaving court does not refresh cooldown");
        bridge.tick(80);check(bridge.events.size()==1,"no cast from bridge");
        bridge.player.x=.5;bridge.tick(81);check(bridge.events.size()==2,"ready on reentry");
        var combo=new ArenaSpy(STAR,RAIN,LANCE);
        combo.kit.hunt=true;
        var stars=combo.effects.stars;
        for(int t=0;t<12;t++){
            combo.tick(t);
            check(stars.fusionRemaining(t)==12-t,"first combination countdown");
        }
        combo.tick(12);
        check(stars.fusionRemaining(12)==100&&stars.pending()>0,"rotation cooldown");
        stars.tick(combo.player,new Journey(0,Journey.Phase.OPEN),combo.kit,combo);
        check(stars.pending()==0&&stars.fusionRemaining(12)==0,"ended room discards combo and queue");
        for(Formation f:values())check(stars.remaining(f,combo.kit,12)==0,"outside combat "+f);
    }
    static void sync(){
        var s=new ArenaSpy(values());
        s.kit.hunt=true;
        for(int t=0;t<=180;t++){
            s.tick(t);
            var fx=s.effects.stars;
            var packed=VaultNet.Passives.snapshot(fx,s.kit,t);
            for(var f:values()){
                int exact=fx.remaining(f,s.kit,t);
                check(packed.ticks(f)==(exact+3)/4*4,"HUD clock "+f+" "+t);
            }
            check(packed.fusionTicks()==(fx.fusionRemaining(t)+3)/4*4,"HUD combo clock");
        }
        s.kit.offer=1;s.tick(181);
        check(VaultNet.Passives.snapshot(s.effects.stars,s.kit,181).equals(VaultNet.Passives.EMPTY),"no stale timers");
    }
    public static void main(String[] args)throws Exception{
        RuntimeTest.main(args);new EmberCrypt();
        intervals();automatic();triggered();availability();sync();
        System.out.println("Pass (offline): eight passive timers, staggered opening, free recasts, five early triggers, shared cooldowns, mode changes, visibility, fusion cooldown, nine packed timers and cleanup.");
    }
}
