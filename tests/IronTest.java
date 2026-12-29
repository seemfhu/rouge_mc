package io.embercrypt;
import io.redspace.ironsspellbooks.api.events.SpellOnCastEvent;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.registry.SpellRegistry;
import io.redspace.ironsspellbooks.capabilities.magic.CooldownInstance;
import net.minecraftforge.common.MinecraftForge;
import static io.embercrypt.CombatTest.*;

public class IronTest {
    private static IronSchool school;
    static class Caster extends User{
        float aim;
        public void m_146922_(float value){aim=value;}
    }
    public static void main(String[] args)throws Exception{
        MinecraftForge.EVENT_BUS=listener->school=(IronSchool)listener;
        RuntimeTest.main(args);new EmberCrypt();
        check(VaultKeys.CAMERA==295&&VaultKeys.DASH==88&&VaultKeys.REROLL==89,"avoid native spell bindings");
        var world=new CombatTest.Field();world.id=RuntimeTest.vault.id;
        var p=new Caster();p.place=world;p.x=.5;p.y=97;p.z=.5;
        var raid=Raid.of(p);var k=raid.kit;var book=raid.skills;var combat=raid.combat;
        var run=EmberCrypt.session(world);run.tick(new VaultWorld(world),true,false);
        var magic=MagicData.test;
        check(school!=null&&book.tick(p,run,k,combat).mask()==31,"attached all four spells");
        Raid.action(p,new VaultNet.Action(VaultNet.CYCLE,0));
        check(k.skill==Skill.FIRE&&!k.automatic,"selected firebolt");
        world.foe(1,2,0,false);world.foe(2,1,1,true);world.foe(3,16,0,true);
        book.manual(p,run,k,combat,1);check(magic.attempts==0,"LOS, room, range");
        var near=world.foe(4,2,0,true);var far=world.foe(5,-9,0,true);
        combat.focus(5,0,++world.time);
        var state=combat.tick(p,run,k);
        check(state.target()==far&&state.stats().focused()&&near.damage==6&&far.damage==0,"focused distant spell and close melee");
        k.magic=1;magic.mana=3;
        book.manual(p,run,k,combat,1);check(magic.attempts==0,"not enough mana");
        magic.mana=100;magic.busy=true;
        book.manual(p,run,k,combat,1);check(magic.attempts==0,"no interrupt");
        magic.busy=false;magic.veto=true;
        book.manual(p,run,k,combat,1);check(magic.attempts==1&&magic.starts==0&&magic.mana==100&&k.shock==0,"veto");
        magic.veto=false;magic.bonus=1;
        book.manual(p,run,k,combat,1);
        check(magic.starts==1&&magic.rank==3&&magic.mana==86&&magic.last.endsWith(":firebolt"),"native cost once + level");
        p.aim=0;school.aimAtRelease(new SpellOnCastEvent(p,magic.last));check(p.aim==90,"re-aim on release");
        p.aim=0;school.aimAtRelease(new SpellOnCastEvent(p,magic.last));check(p.aim==0,"no aim leak");
        magic.busy=false;world.time+=10;
        var cds=magic.getPlayerCooldowns().getSpellCooldowns();cds.put(magic.last,new CooldownInstance(17));
        book.change(p,k,true);check(k.automatic,"auto enabled");
        var panel=book.tick(p,run,k,combat);check(panel.cooldown()==17&&magic.starts==1,"real cooldown gate");
        cds.clear();world.time+=5;book.tick(p,run,k,combat);
        check(magic.starts==2,"auto when ready");
        magic.busy=false;book.change(p,k,false);check(k.skill==Skill.ICE&&!k.automatic,"cycle disables auto");
        book.manual(p,run,k,combat,2);check(magic.starts==2,"switch cannot skip shared recovery");
        world.time+=9;book.manual(p,run,k,combat,2);check(magic.last.endsWith(":icicle"),"ice");
        magic.busy=false;book.change(p,k,false);world.time+=9;
        book.manual(p,run,k,combat,3);check(magic.last.endsWith(":magic_missile"),"arcane");
        magic.busy=false;book.change(p,k,false);book.change(p,k,true);
        check(!k.automatic&&k.skill==Skill.HEAL,"manual heal only");
        world.time+=9;p.hp=20;book.manual(p,run,k,combat,4);check(magic.starts==4,"skip full HP");
        p.hp=8;book.manual(p,run,k,combat,4);check(magic.starts==5&&magic.last.endsWith(":heal"),"heal");
        magic.busy=false;book.change(p,k,false);
        SpellRegistry.test.get("irons_spellbooks:firebolt").enabled=false;
        world.time+=50;book.change(p,k,false);check(k.skill==Skill.ICE,"disabled spell skipped");
        panel=book.tick(p,new Journey(14,Journey.Phase.COMBAT),k,combat);check(panel.rank()==6,"floor scaling");
        SpellRegistry.test.remove("irons_spellbooks:icicle");
        panel=book.tick(p,run,k,combat);check(panel.skill()==Skill.SHOCK&&!panel.automatic(),"spell removed");
        System.out.println("Pass (Iron API doubles): four native starts, veto, mana, native cooldown, range, aim at release, healing, tiers, disabled spell.");
    }
}
