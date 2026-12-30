package io.embercrypt;

import java.util.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import static io.embercrypt.CombatTest.*;
import static io.embercrypt.Formation.*;
import static io.embercrypt.FormationEffects.*;

/** Record what the production scheduler actually dispatches, independent of the optional provider. */
public class FusionTest {
    record Event(long tick,int target,Shot shot){}
    static final class Guard extends RapidTest.Guard {
        Guard(int id,Field field,double x){super(id,field,x);}
        boolean shield;
        public double m_20188_(){return 98.6;}
        public float m_21223_(){return shield?100:100-damage;}
    }
    static final class ArenaSpy implements MagicSchool {
        final Field field=new Field();
        final User player=new User(){ public double m_20188_(){return 98.65;} };
        final List<Event> events=new ArrayList<>();
        final Kit kit;
        final RuneEffects effects;
        final Journey run;
        final Guard a,b;
        ArenaSpy(Formation... stars){
            field.id=RuntimeTest.vault.id;
            player.place=field;player.x=player.z=.5;player.y=97;
            Raid raid=Raid.of(player);
            kit=raid.kit;effects=raid.skills.effects;
            run=EmberCrypt.session(field);run.tick(new VaultWorld(field),true,false);
            a=new Guard(1,field,2);b=new Guard(2,field,6);
            for(Formation f:stars)kit.formations=f.raise(kit.formations);
        }
        public Dispatch conjure(ServerPlayer p,Journey journey,Mob target,Shot s){
            double v=Math.sqrt(s.vx()*s.vx()+s.vy()*s.vy()+s.vz()*s.vz());
            check(p==player&&journey==run&&s.damage()>0&&Math.abs(v-s.type().speed)<1e-6,"power and velocity");
            check(!s.copy()||s.hops()==0,"copies must not chain");
            events.add(new Event(field.time,target.m_19879_(),s));
            return Dispatch.SENT;
        }
        public Info inspect(ServerPlayer p,Skill s,int base){throw new AssertionError();}
        public String unavailable(Skill s){throw new AssertionError();}
        public boolean start(ServerPlayer p,Skill s,int base,Mob m,Journey j){throw new AssertionError();}
        public void bolt(ServerPlayer p,Skill s,Mob m,float d,Journey j){throw new AssertionError();}
        void triggers(){
            var stars=effects.stars;
            stars.release(player,run,kit,1);stars.impact(player,run,kit,a);
            stars.kill(player,run,kit,a);
            for(int i=0;i<3;i++)stars.strike(player,run,kit,a);
        }
        void tick(int t){
            int before=events.size();field.time=t;
            effects.tick(player,run,kit,this);
            check(events.size()-before<=4&&effects.stars.pending()<=80,"queue limits");
        }
        String sequence(int start){
            var result=new StringJoiner(" ");
            for(Event e:events)if(e.tick>=start&&e.tick<=start+10&&!e.shot.copy())
                result.add((e.tick-start)+":"+e.shot.type());
            // The independent three-second blade also goes out at tick 120.
            if(start==112&&SLASH.rank(kit.formations)>0){
                check(result.toString().endsWith(" 8:BLADE"),"automatic blade continues during fusion");
                return result.toString().replaceFirst(" 8:BLADE$","");
            }
            return result.toString();
        }
    }
    static List<String> volleys(Formation... parts){
        var s=new ArenaSpy(parts);
        s.triggers();
        for(int t=0;t<12;t++)s.tick(t);
        var result=new ArrayList<String>();
        for(Event e:s.events)result.add(e.tick+":"+e.shot.type());
        return result;
    }
    static void pairs(){
        for(var f:Fusion.values())if(!f.triple()){
            var first=f.parts.get(0);var second=f.parts.get(1);
            var added=volleys(first,second);
            for(String shot:volleys(first))check(added.remove(shot),"lost first volley "+f);
            for(String shot:volleys(second))check(added.remove(shot),"lost partner volley "+f);
            int start=switch(first){case LANCE,SLASH,DAWN -> 0;case HUNT -> 2;default -> 1;};
            for(int i=0;i<f.count;i++)check(added.remove((start+4+2*i)+":"+f.bonus),"wrong bonus "+f);
            check(added.isEmpty(),"repeated bonus "+f);
        }
    }
    static String pattern(Fusion f){
        return switch(f){
            case TEMPEST -> "0:COMET 3:COMET 7:CHAIN";
            case GALE -> "0:BLADE 1:BLADE 4:LANCE_BOLT 6:LANCE_BOLT 8:LANCE_BOLT";
            case CAGE -> "0:THORN 1:THORN 2:THORN 3:THORN 5:ORB";
            case MOON -> "0:BLADE 2:BLADE 4:BLADE 6:SKULL";
            case TOMB -> "0:ICE 1:ICE 2:ICE 3:ICE 6:SKULL";
            case BOW -> "0:SEEKER 1:SEEKER 2:SEEKER 4:LIGHT 6:LIGHT";
            case HALO -> "0:LIGHT 2:LIGHT 4:LIGHT 5:COMET 8:COMET";
            case CORONA -> "0:ARROW 2:ARROW 4:ARROW 6:ARROW 8:ARROW 10:ARROW 10:LIGHT";
            default -> throw new AssertionError();
        };
    }
    static void triples(){
        for(var f:Fusion.TRIPLES){
            var s=new ArenaSpy(f.parts.toArray(Formation[]::new));
            for(int t=0;t<=122;t++)s.tick(t);
            for(int start:new int[]{12,112})
                check(s.sequence(start).equals(pattern(f)),f+" at "+start+" "+s.sequence(start));
        }
        var s=new ArenaSpy(STAR,RAIN,LANCE,SLASH);
        for(int t=0;t<=222;t++)s.tick(t);
        check(s.sequence(12).equals(pattern(Fusion.TEMPEST))&&s.sequence(112).equals(pattern(Fusion.GALE))
            &&s.sequence(212).equals(pattern(Fusion.TEMPEST)),"rotation");
        var idle=new ArenaSpy(STAR,RAIN,LANCE);
        idle.a.visible=idle.b.visible=false;
        for(int t=0;t<30;t++)idle.tick(t);
        check(idle.events.isEmpty(),"no target");
        idle.b.visible=true;
        for(int t=30;t<41;t++)idle.tick(t);
        check(idle.events.stream().anyMatch(e->e.tick==30&&e.shot.type()==Missile.COMET&&e.target==2),"resume on sight");
    }
    static int runes(){return Rune.SPLIT.raise(Rune.CHAIN.raise(Rune.ECHO.raise(0)));}
    static void modifiers(){
        var s=new ArenaSpy(STAR,RAIN,LANCE);
        s.kit.runes=runes();
        for(int t=0;t<=36;t++)s.tick(t);
        var roots=s.events.stream().filter(e->e.tick>=12&&!e.shot.copy()).toList();
        check(roots.size()==3&&s.events.size()==18,"spear + pair + fusion, one split and echo per root");
        for(Event root:roots){
            check(root.target==1&&root.shot.hops()==1,"triad chain");
            for(int delay:new int[]{1,12}){
                Event copy=s.events.stream().filter(e->e.tick==root.tick+delay&&e.shot.copy()
                    &&e.shot.type()==root.shot.type()&&e.target==(delay==1?2:1)).findFirst().orElseThrow();
                approx(copy.shot.damage(),root.shot.damage()*(delay==1?.55f:.45f));
            }
        }
        var fallback=new ArenaSpy(LANCE);
        fallback.kit.runes=runes();
        for(int t=0;t<30;t++){
            fallback.field.time=t;
            fallback.effects.tick(fallback.player,fallback.run,fallback.kit,null);
        }
        approx(fallback.a.damage,4.4f+4.8f);approx(fallback.b.damage,8+3.6f);
        check(fallback.a.hits.size()==2&&fallback.b.hits.size()==2,"standalone chain and echoes");
        var shielded=new ArenaSpy(LANCE);
        shielded.b.shield=true;
        shielded.kit.runes=Rune.CHAIN.raise(0);
        shielded.effects.tick(shielded.player,shielded.run,shielded.kit,null);
        check(shielded.effects.pending()==0,"no chain from a completely absorbed fallback hit");
        var seals=new ArenaSpy(LANCE);
        new Guard(3,seals.field,4);
        seals.kit.runes=runes();
        seals.kit.sigils=(1<<Sigil.PRISM.ordinal())|(1<<Sigil.MIRROR.ordinal())|(1<<Sigil.ARC.ordinal());
        for(int t=0;t<=36;t++)seals.tick(t);
        check(seals.events.size()==5&&seals.events.get(0).shot.hops()==2,"three sigils stack");
        check(seals.events.get(1).target!=seals.events.get(2).target,"separate split targets");
        for(int i=1;i<=2;i++)approx(seals.events.get(i).shot.damage(),6);
        for(int i=1;i<=2;i++){
            var echo=seals.events.get(i+2);
            check(echo.tick==12*i&&echo.target==2,"mirror timing");
            approx(echo.shot.damage(),3.6f);
        }
    }
    static void saturation(){
        var s=new ArenaSpy();
        s.kit.formations=Formation.MASK;s.kit.runes=0xfff;s.kit.sigils=Sigil.MASK;
        for(int i=3;i<=10;i++)new Guard(i,s.field,i+3);
        for(int t=0;t<240;t++){s.field.time=t;s.triggers();s.tick(t);}
        check(s.events.size()>800&&s.effects.stars.pending()>0,"saturated queue");
        s.kit.offer=1;s.tick(240);
        check(s.effects.stars.pending()==0,"cancel queued effects");
    }
    public static void main(String[] args)throws Exception{
        RuntimeTest.main(args);new EmberCrypt();
        pairs();triples();modifiers();saturation();
        System.out.println("Pass (offline): 16 bonus volleys, eight timed fusion patterns, rotation, sight, split and echo targets, chain, fallback damage and 240 ticks of queue saturation.");
    }
}
