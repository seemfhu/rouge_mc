package io.embercrypt;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.CommandStorage;
import net.minecraftforge.event.TickEvent;
import static io.embercrypt.CombatTest.*;
import static io.embercrypt.FusionTest.ArenaSpy;
import static io.embercrypt.FormationEffects.Missile;
import static io.embercrypt.Discipline.Link;

/** Exercise the production scheduler and player spell controls without any Iron classes. */
public class BuildTest {
    /** Drive the same world session used by packets, including a co-op exit during a draft. */
    static void progression(){
        class Hall extends Field {
            final List<ServerPlayer> party=new ArrayList<>();
            public List<ServerPlayer> m_6907_(){return party;}
            void center(User player,int id){
                var run=EmberCrypt.session(this);
                check(run.id()==id,"join current hall");
                player.x=run.x()+.5;player.y=Arena.height(id)+1;player.z=run.origin+run.z()+.5;
            }
            User join(int id){
                var player=new User();player.place=this;center(player,id);party.add(player);return player;
            }
            void tick(){
                time++;
                var end=new TickEvent.LevelTickEvent();end.phase=TickEvent.Phase.END;end.level=this;
                EmberCrypt.levelTick(end);
            }
            void click(User player,int index,int offer){
                time++;Raid.action(player,new VaultNet.Action(index,offer));
            }
            void advance(User player,int hall){
                var run=EmberCrypt.session(this);
                var port=new VaultWorld(this,run);
                // The command fixture reports no live guards. Follow one real exit at each fork.
                for(int i=0;i<100&&(run.id()!=hall||run.phase()!=Journey.Phase.OPEN);i++){
                    if(run.phase()==Journey.Phase.OPEN&&!run.current().exits().isEmpty()){
                        var next=run.atlas().node(run.current().exits().get(0));
                        check(run.arrive(port,next.x(),next.z()+6),"enter connected branch");
                    }
                    run.tick(port,true,true);
                }
                check(run.id()==hall&&run.phase()==Journey.Phase.OPEN,"reach hall "+hall);
                center(player,hall);
            }
        }
        var world=new Hall();world.id=RuntimeTest.vault.id;
        var p=world.join(0);var run=EmberCrypt.session(world);var raid=Raid.of(p);var k=raid.kit;
        world.tick();
        check(run.phase()==Journey.Phase.READY&&k.offer==VaultNet.PATH,"opening pauses combat");
        world.click(p,3,VaultNet.STYLE);world.click(p,4,VaultNet.PATH);world.tick();
        check(k.path==Discipline.NONE&&k.offer==VaultNet.PATH&&run.phase()==Journey.Phase.READY,
                "stale and invalid path inputs rejected");
        world.click(p,3,VaultNet.PATH);world.tick();
        check(k.path==Discipline.ICE&&k.skill==Skill.ICE&&run.phase()==Journey.Phase.COMBAT,
                "fourth choice starts combat");
        for(int i=0;i<15&&run.phase()==Journey.Phase.COMBAT;i++)world.tick();
        check(run.phase()==Journey.Phase.OPEN&&!raid.update(p,run,true)&&k.offer==VaultNet.STYLE,
                "first victory grants doctrine first");
        world.click(p,0,VaultNet.PATH);
        check(k.style==Doctrine.NONE&&k.offer==VaultNet.STYLE,"replayed path cannot claim doctrine");
        world.click(p,0,VaultNet.STYLE);world.tick();
        int first=k.offer;
        check(Study.draft(first)&&Study.room(first)==0&&Study.card(first,0)==Study.GLACIER,"first study");
        world.click(p,0,VaultNet.STYLE);world.click(p,VaultNet.REROLL,first);
        check(k.offer==first&&k.studyRooms==0,"no stale claim or fourth study choice");
        world.click(p,0,first);
        check(k.reserve==Skill.GLACIER&&raid.update(p,run,true)&&k.runeRooms==0&&k.studyRooms==1,
                "first study replaces the hall rune");
        world.advance(p,3);world.tick();
        check(Rune.draft(k.offer)&&Rune.room(k.offer)==3,"second hall rune");
        world.click(p,1,first);check(Rune.draft(k.offer)&&k.runes==0,"stale study cannot claim rune");
        world.click(p,0,k.offer);
        int learnedRune=k.runes;
        check(learnedRune!=0&&k.runeRooms==1&&!raid.update(p,run,true)&&k.studyRooms==1&&Spec.draft(k.offer),"second hall spec after rune");
        int choice=k.offer;
        world.click(p,1,first);world.click(p,2,choice);world.click(p,3,choice);
        check(k.offer==choice&&k.major==Spec.NONE,"empty, reroll and stale requests rejected");
        world.click(p,1,choice);
        check(k.major==Spec.HAIL&&k.reserve==Skill.GLACIER&&raid.update(p,run,true),"select ice caster without displacing reserve");
        world.advance(p,6);
        var other=world.join(6);var teammate=Raid.of(other).kit;
        world.tick();
        int third=k.offer;
        check(Study.draft(third)&&Study.room(third)==6&&teammate.offer==VaultNet.PATH,"third hall and late join");
        world.click(p,1,first);check(k.offer==third&&k.talent==1,"previous study cannot upgrade talent");
        world.click(other,1,VaultNet.PATH);world.tick();
        world.click(other,0,VaultNet.STYLE);world.tick();
        int unclaimed=teammate.offer;
        check(Study.draft(unclaimed)&&Study.room(unclaimed)==6,"second player's pending hand");
        world.click(p,1,third);
        check(k.talent==2&&raid.update(p,run,true)&&k.runeRooms==0&&k.runes==learnedRune&&k.studyRooms==(1|(1<<6)),
                "third hall grants exactly one upgrade");
        check(Moon.city(run.atlas())&&Moon.cleared(run.visited(),Moon.SOUTH),"new third floor opens the quay");
        var exit=run.atlas().node(Moon.WALK_W);
        p.x=exit.x()+.5;p.z=run.origin+exit.z()+6.5;world.tick();
        check(run.node()==Moon.SOUTH&&teammate.offer==unclaimed,"quay waits for teammate's growth");
        world.click(other,1,unclaimed);world.tick();
        check(run.node()==Moon.SOUTH&&teammate.talent==2&&Spec.draft(teammate.offer),"also wait for catch-up spec");
        world.click(other,0,teammate.offer);
        world.center(p,6);world.tick();
        p.x=exit.x()+.5;p.z=run.origin+exit.z()+7.5;world.tick();
        check(run.node()==Moon.SOUTH,"outside the 6.8-block site threshold");
        p.z-=1;world.tick();
        check(run.node()==Moon.WALK_W&&teammate.offer==0&&teammate.major==Spec.RIFT,"party can now move on");
        world.tick();
        check(run.node()==Moon.WALK_W,"stationary teammate cannot bounce the party back");

        // An existing 0.19 floor keeps the original one-way graph and packet behavior.
        var oldTag=new RaidTest.Data();
        oldTag.m_128405_("layout",7);oldTag.m_128405_("room",6);oldTag.m_128405_("seed",77);
        oldTag.m_128405_("phase",Journey.Phase.OPEN.ordinal());oldTag.m_128405_("visited",1);
        ReplayTest.current=oldTag;
        var old=new Hall(){
            public MinecraftServer m_7654_(){
                return new RuntimeTest.Server(){public CommandStorage m_129897_(){return ReplayTest.storage;}};
            }
        };
        old.id=RuntimeTest.vault.id;
        var leader=old.join(6);var late=old.join(6);var otherKit=Raid.of(late).kit;
        var oldRun=EmberCrypt.session(old);
        check(!Moon.city(oldRun.atlas())&&oldRun.seed()==77,"keep a positive-seed third floor");
        old.tick();
        old.click(leader,0,VaultNet.PATH);old.click(late,0,VaultNet.PATH);
        old.tick();
        old.click(leader,0,VaultNet.STYLE);old.click(late,1,VaultNet.STYLE);old.tick();
        int pending=otherKit.offer;
        check(Study.draft(pending),"legacy hand");
        old.click(leader,0,Raid.of(leader).kit.offer);old.tick();
        old.click(leader,0,Raid.of(leader).kit.offer);old.tick();
        var next=oldRun.atlas().node(oldRun.current().exits().get(0));
        leader.x=next.x()+.5;leader.z=next.z()+6.5;old.tick();
        check(oldRun.id()==7&&otherKit.offer==pending,"legacy route still advances on first arrival");
        old.click(late,1,pending);
        check(otherKit.talent==1&&otherKit.studyRooms==0,"late claim rejected before next update");
        old.tick();
        check(otherKit.offer==0&&Raid.of(late).update(late,oldRun,false),"expired hand cannot block next room");
    }
    static ArenaSpy start(Discipline path,int rank){
        var s=new ArenaSpy();
        var k=s.kit;
        check(k.offerPath()&&k.pickPath(path.ordinal()-1)==path,"choose "+path);
        k.talent=rank;
        return s;
    }
    static void equip(Kit k,Skill main,Skill reserve){
        k.skill=main;k.reserve=reserve;k.learned|=main.bit();
        if(reserve!=null)k.learned|=reserve.bit();
    }
    static void spell(ArenaSpy s,Skill skill,int tick){
        s.field.time=tick;
        s.effects.stars.spellHit(s.player,s.run,s.kit,skill,s.a);
    }
    static void weapon(ArenaSpy s,Weapon weapon,int tick){
        s.field.time=tick;
        s.effects.stars.weaponHit(s.player,s.run,s.kit,s.a,weapon);
    }
    static void drain(ArenaSpy s,int start){
        for(int t=start;t<=start+20;t++)s.tick(t);
        check(s.effects.stars.pending()==0,"volley drained");
    }
    static void volley(ArenaSpy s,Missile type,int count){
        check(s.events.size()==count&&s.events.stream().allMatch(e->e.shot().type()==type&&
                e.shot().primary()==null),type+" talent x"+count);
        s.events.clear();
    }
    static void talents(){
        for(int rank=1;rank<=3;rank++){
            var fire=start(Discipline.FIRE,rank);
            var edge=new FusionTest.Guard(3,fire.field,fire.player.x+3+rank-.1);
            var far=new FusionTest.Guard(4,fire.field,fire.player.x+3+rank+.1);
            var rear=new FusionTest.Guard(5,fire.field,-1);
            weapon(fire,Weapon.AXE,0);weapon(fire,Weapon.SWORD,10);
            approx(fire.a.damage,0);
            weapon(fire,Weapon.SWORD,20);
            approx(fire.a.damage,4+2*rank);approx(edge.damage,4+2*rank);
            approx(far.damage,0);approx(rear.damage,0);

            var ice=start(Discipline.ICE,rank);
            weapon(ice,Weapon.SWORD,0);weapon(ice,Weapon.BOW,10);
            check(ice.effects.stars.pending()==0,"ice waits for three attacks");
            weapon(ice,Weapon.AXE,20);drain(ice,20);
            volley(ice,Missile.ICE,rank+1);

            var ender=start(Discipline.ENDER,rank);
            spell(ender,Skill.ARCANE,0);drain(ender,0);
            check(ender.events.stream().allMatch(e->e.shot().tracking()),"ender seekers track");
            volley(ender,Missile.SEEKER,rank);
            spell(ender,Skill.ARCANE,39);
            check(ender.effects.stars.pending()==0,"ender cooldown");
            spell(ender,Skill.ARCANE,40);drain(ender,40);
            volley(ender,Missile.SEEKER,rank);

            var nature=start(Discipline.NATURE,rank);
            spell(nature,Skill.POISON,0);spell(nature,Skill.POISON,10);
            approx(nature.player.hp,10);
            check(nature.effects.stars.pending()==0,"nature waits for three hits");
            spell(nature,Skill.POISON,20);drain(nature,20);
            approx(nature.player.hp,10+rank);volley(nature,Missile.VENOM,rank);
        }
    }
    static void pair(Skill a,Skill b,Link link,Missile... expected){
        check(Discipline.pair(a,b)==link&&Discipline.pair(b,a)==link,"symmetric "+link);
        // A weapon talent isolates the equipped pair, even for two spells from another school.
        var s=start(Discipline.FIRE,1);
        equip(s.kit,a,b);
        for(int turn=0;turn<2;turn++){
            int t=turn*60;
            spell(s,turn==0?a:b,t);spell(s,turn==0?b:a,t);
            drain(s,t);
            var pending=new ArrayList<>(List.of(expected));
            for(var e:s.events){
                var shot=e.shot();
                check(shot.primary()==null&&pending.remove(shot.type()),"unexpected "+link+" projectile");
                if(link==Link.NOVA||link==Link.SEED)check(shot.tracking(),"homing "+link);
                if(link==Link.VOID)check(shot.radius()>2.5f,"larger comet");
            }
            check(pending.isEmpty(),"missing "+link+" "+pending);
            approx(s.player.hp,link==Link.GARDEN?12+2*turn:10);
            s.events.clear();
            spell(s,b,t+59);
            check(s.effects.stars.pending()==0,"both slots share a 60-tick cooldown "+link);
        }
    }
    static void links(){
        pair(Skill.FIRE,Skill.FLARE,Link.INFERNO,Missile.FLAME,Missile.FLAME);
        pair(Skill.ARCANE,Skill.COMET,Link.VOID,Missile.COMET);
        pair(Skill.POISON,Skill.BLOOM,Link.GARDEN,Missile.VENOM,Missile.VENOM,Missile.VENOM);
        pair(Skill.ICE,Skill.GLACIER,Link.WINTER,Missile.FALL);
        pair(Skill.FIRE,Skill.COMET,Link.NOVA,Missile.FLAME);
        pair(Skill.BLOOM,Skill.FLARE,Link.SPORES,Missile.VENOM,Missile.VENOM,Missile.VENOM,Missile.VENOM);
        pair(Skill.FLARE,Skill.ICE,Link.MELT,Missile.ICE,Missile.FLAME);
        pair(Skill.ARCANE,Skill.POISON,Link.SEED,Missile.VENOM,Missile.VENOM);
        pair(Skill.GLACIER,Skill.COMET,Link.HAIL,Missile.ICE,Missile.COMET);
        pair(Skill.ICE,Skill.BLOOM,Link.BRIAR,Missile.ICE,Missile.VENOM);
        pair(Skill.CHAIN,Skill.FLARE,Link.STORM,Missile.CHAIN);
        check(Discipline.pair(Skill.FIRE,Skill.FIRE)==Link.NONE&&Discipline.pair(Skill.CHAIN,Skill.HEAL)==Link.NONE&&
                Discipline.pair(null,Skill.ICE)==Link.NONE,"no invalid pair");
    }
    static void active(){
        for(var skill:Skill.values())if(skill.direct()&&!skill.exclusive()){
            var s=start(Discipline.FIRE,1);
            check(!s.effects.stars.cast(s.player,s.run,s.kit,skill,s.a),"reject unlearned cast "+skill);
            s.kit.learned|=skill.bit();
            check(!s.effects.stars.cast(s.player,s.run,s.kit,skill,s.a),"reject unequipped cast "+skill);
            equip(s.kit,skill,null);
            s.kit.runes=FusionTest.runes();
            check(s.effects.stars.cast(s.player,s.run,s.kit,skill,s.a),"queue "+skill);
            s.tick(0);
            check(s.events.isEmpty(),"queued for next tick");
            for(int t=1;t<=40;t++)s.tick(t);
            check(!s.events.isEmpty()&&s.events.get(0).tick()==1&&s.events.get(0).shot().primary()==skill,
                    "first projectile belongs to "+skill);
            int roots=0;
            for(var e:s.events){
                var shot=e.shot();
                if(e!=s.events.get(0))check(shot.primary()==null,"nonrecursive "+skill);
                if(!shot.copy()){
                    roots++;check(shot.hops()>0,"chain bonus on "+skill);
                    if(skill==Skill.CHAIN)check(shot.connections()==4&&shot.reach()==6,"chain rune extends arc");
                }
            }
            check(roots==(skill==Skill.COMET?2:skill==Skill.BLOOM?4:1),"projectile count "+skill);
            check(s.events.size()==roots*3&&s.effects.stars.pending()==0,"one split and echo per root "+skill);
        }
    }
    static void confirmedHits(){
        var s=start(Discipline.FIRE,1);
        var stats=CombatStats.of(s.kit,Weapon.SWORD,6,2,0,false);
        var hit=DamageRules.Hit.roll(stats,s.kit,s.run,99);
        DamageRules.strike(s.player,s.a,hit);
        approx(s.a.damage,6);
        DamageRules.strike(s.player,s.a,hit);
        approx(s.a.damage,18);

        // A chain rune expands the existing victim list. Never add a second arc to a previous target.
        var lightning=start(Discipline.FIRE,1);
        equip(lightning.kit,Skill.CHAIN,null);
        lightning.kit.runes=Rune.CHAIN.raise(0);
        var third=new FusionTest.Guard(3,lightning.field,8);
        var fourth=new FusionTest.Guard(4,lightning.field,10);
        var fifth=new FusionTest.Guard(5,lightning.field,12);
        var bolt=Raid.of(lightning.player);
        bolt.skills.manual(lightning.player,lightning.run,lightning.kit,bolt.combat,Skill.CHAIN.ordinal());
        for(int t=1;t<=12;t++)tick(lightning,t);
        for(var victim:List.of(lightning.a,lightning.b,third,fourth))approx(victim.damage,8);
        approx(fifth.damage,0);
        check(lightning.effects.pending()==0,"no overlapping chain");

        // Four thorns, their splits and echoes together count as one confirmed primary.
        var garden=start(Discipline.NATURE,2);
        equip(garden.kit,Skill.BLOOM,Skill.POISON);
        garden.kit.runes=Rune.SIPHON.raise(FusionTest.runes());
        var raid=Raid.of(garden.player);
        raid.skills.manual(garden.player,garden.run,garden.kit,raid.combat,Skill.BLOOM.ordinal());
        for(int t=1;t<=40;t++)tick(garden,t);
        approx(garden.player.hp,13); // One siphon and the equipped pair's heal.
        check(garden.a.damage>0&&garden.b.damage>0,"fallback damage reaches both guards");
        check(garden.effects.stars.pending()==0&&garden.effects.pending()==0,"no feedback loop");
    }
    static Skill.Panel tick(ArenaSpy s,int t){
        var raid=Raid.of(s.player);
        s.field.time=t;
        if(t>0)s.kit.step();
        return raid.skills.tick(s.player,s.run,s.kit,raid.combat);
    }
    static int request(Kit k,Skill choice){return k.skill.ordinal()<<8|choice.ordinal();}
    static void controls(){
        var s=start(Discipline.FIRE,1);
        var k=s.kit;
        var raid=Raid.of(s.player);
        var book=raid.skills;
        var panel=tick(s,0);
        check(panel.mask()==k.learned&&panel.path()==k.path&&panel.talent()==1,"only learned skills available");
        int choice=request(k,Skill.FLARE);
        book.select(s.player,k,choice);book.reserve(s.player,k,choice);
        book.manual(s.player,s.run,k,raid.combat,Skill.FLARE.ordinal());
        check(k.skill==Skill.FIRE&&k.reserve==null&&s.effects.stars.pending()==0,"reject unlearned actions");
        k.learned|=Skill.FLARE.bit();book.reserve(s.player,k,choice);
        check(k.reserve==Skill.FLARE,"learned secondary");
        book.change(s.player,k,true);
        int first=Skill.FIRE.ordinal(),second=Skill.FLARE.ordinal();
        panel=tick(s,0);
        check(panel.automatic()&&k.delays[first]==Skill.FIRE.delay()&&k.delays[second]==0,"auto primary");
        approx(s.a.damage,0);
        for(int t=1;t<8;t++)tick(s,t);
        check(s.a.damage>0&&k.delays[second]==0,"fallback hit, no simultaneous cast");
        tick(s,8);
        check(k.delays[second]==Skill.FLARE.delay()&&k.delays[first]==Skill.FIRE.delay()-8,"alternate slots");
        book.change(s.player,k,true);book.select(s.player,k,choice);
        check(!k.automatic&&k.skill==Skill.FLARE&&k.reserve==Skill.FIRE,"swap without duplicates");
        for(int t=9;t<=20;t++)panel=tick(s,t);
        check(panel.cooldown()==Skill.FLARE.delay()-12,"cooldown follows spell");
        book.manual(s.player,s.run,k,raid.combat,second);
        check(s.effects.stars.pending()==0&&k.delays[second]==Skill.FLARE.delay()-12,"manual cannot bypass delay");
        k.hunt=true;
        for(int t=21;t<=40;t++)tick(s,t);
        check(k.delays[first]>0&&!k.automatic&&k.delays[second]==Skill.FLARE.delay()-32,"hunt casts ready reserve");
    }
    public static void main(String[] args)throws Exception{
        RuntimeTest.main(args);new EmberCrypt();
        progression();talents();links();active();confirmedHits();controls();
        System.out.println("Pass: four talents at three ranks, 11 spell links, shared and independent cooldowns, "+
                "active projectile modifiers, no recursive triggers, learned slots, automatic fallback combat, "+
                "opening choice, alternating hall rewards and co-op advancement.");
    }
}
