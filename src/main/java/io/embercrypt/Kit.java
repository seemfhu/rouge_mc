package io.embercrypt;

import net.minecraft.nbt.CompoundTag;
import java.util.random.RandomGenerator;
import static io.embercrypt.Relics.*;

/** Player-specific run ledger. Reward and choice bits are committed before the next frame. */
final class Kit {
    final Blessings blessings=new Blessings();
    private static final String[] DELAY_KEYS=java.util.Arrays.stream(Skill.values())
            .map(s->"delay_"+s.name()).toArray(String[]::new);
    int gold,potions=2,relics,kills,chests,vaults,springs,awards,offer,shock,dash,attack;
    int services,smith,magic,runes,runeRooms,sigils,sigilRooms;
    int formations,formationRooms;
    // The service template is reused across rows. Its reward bits belong to the
    // actual visited node. A fresh tier cannot return to a previous tier's loot.
    private int atlasTier,activeBit;
    private int moonNode=-1,moonVisited;
    void bind(Journey run){
        // Bind even if two sites share one template or the clear occurred without moving.
        moonNode=Moon.city(run.atlas())?run.node():-1;
        moonVisited=run.visited();
        activeBit=run.atlas()==null?0:1<<run.node();
        if(activeBit==0||atlasTier==run.atlas().tier()+1)return;
        atlasTier=run.atlas().tier()+1;
        services=runeRooms=sigilRooms=chests=vaults=springs=0;
        save();
    }
    private int bit(int room){return activeBit!=0?activeBit:1<<room;}
    Discipline path=Discipline.NONE;
    int talent,learned,studyRooms;
    Spec major=Spec.NONE,minor=Spec.NONE;
    boolean awakened;
    int specRooms;
    final int[] delays=new int[DELAY_KEYS.length];
    boolean attuned;
    Doctrine style=Doctrine.NONE;
    Skill skill=Skill.SHOCK,reserve;
    boolean automatic,hunt,reforged;
    boolean canStrike=true;
    private int talentFloors;
    private final CompoundTag data;
    Kit(CompoundTag data){
        this.data=data;
        if(data==null)return;
        atlasTier=read("atlasTier");
        reforged=read("reforged")==1;
        talentFloors=read("talentFloors");
        runes=read("runes")&0xfff;runeRooms=read("runeRooms");
        sigils=read("sigils")&(Sigil.MASK|Sigil.SCAR);sigilRooms=read("sigilRooms");
        formations=read("formations")&Formation.MASK;formationRooms=read("formationRooms");
        attuned=read("attuned")!=0;
        // Before paths, every player could switch freely between the original eight spells.
        boolean legacy=!data.m_128441_("path")&&(data.m_128441_("skill")||data.m_128441_("style")||
                data.m_128441_("formations")||data.m_128441_("runes")||data.m_128441_("relics"));
        path=Discipline.at(read("path")-1);
        // Exclusive spells are reconstructed from valid choices, never from a stray learned bit.
        learned=legacy?Skill.NATIVE_MASK:read("learned")&Skill.ALL&~Skill.SPEC_MASK;
        studyRooms=read("studyRooms");
        for(int i=0;i<delays.length;i++)delays[i]=Math.max(0,read(DELAY_KEYS[i]));
        int saved=read("skill");
        skill=Skill.read(saved);
        int second=read("reserve")-1;
        if(second>=0&&second<Skill.ORDER.size())reserve=Skill.read(second);
        if(path==Discipline.NONE){
            if(skill.exclusive())skill=Skill.SHOCK;
            if(reserve!=null&&reserve.exclusive())reserve=null;
        }else{
            talent=Math.max(1,Math.min(3,read("talent")));
            learned|=path.starter.bit()|Skill.SHOCK.bit();
            Spec primary=Spec.read(read("major"));
            if(primary!=Spec.NONE&&primary.path==path){
                major=primary;awakened=read("awakened")==1;specRooms=read("specRooms");
                learned|=major.spell.bit();
                Spec secondary=Spec.read(read("minor"));
                if(!awakened&&secondary!=Spec.NONE&&secondary.path!=path){
                    minor=secondary;learned|=minor.spell.bit();
                }
            }
            if((learned&skill.bit())==0)skill=path.starter;
            if(reserve!=null&&(learned&reserve.bit())==0)reserve=null;
            attuned=true;
        }
        if(reserve==skill||reserve==Skill.HEAL||skill==Skill.HEAL)reserve=null;
        automatic=read("skillAuto")==1&&skill.ordinal()==saved&&skill!=Skill.HEAL;
        style=Doctrine.from(read("style"));
        services=read("services");smith=read("smith");magic=read("magic");
        gold=read("gold");kills=read("kills");relics=read("relics");offer=read("offer");
        if(Spec.draft(offer)&&!validSpec(offer))offer=0;
        // Re-deal an obsolete, unclaimed 0.20 hand as a hall upgrade, keeping equipped spells.
        if(Study.draft(offer)&&(reserve!=null||skill==Skill.HEAL))offer=0;
        chests=read("chests");vaults=read("vaults");springs=read("springs");awards=read("awards");
        if(data.m_128441_("potions"))potions=read("potions");
        shock=read("shock");dash=read("dash");attack=read("attack");
    }
    int read(String k){return data.m_128451_(k);}
    void save(){
        if(data==null)return;
        data.m_128405_("atlasTier",atlasTier);
        data.m_128405_("reforged",reforged?1:0);
        data.m_128405_("talentFloors",talentFloors);
        data.m_128405_("path",path.ordinal());data.m_128405_("talent",talent);
        data.m_128405_("learned",learned);data.m_128405_("studyRooms",studyRooms);
        data.m_128405_("major",major.ordinal());data.m_128405_("minor",minor.ordinal());
        data.m_128405_("awakened",awakened?1:0);data.m_128405_("specRooms",specRooms);
        for(int i=0;i<delays.length;i++)if(delays[i]!=read(DELAY_KEYS[i]))data.m_128405_(DELAY_KEYS[i],delays[i]);
        data.m_128405_("formations",formations);data.m_128405_("formationRooms",formationRooms);
        data.m_128405_("sigils",sigils);data.m_128405_("sigilRooms",sigilRooms);data.m_128405_("attuned",attuned?1:0);
        data.m_128405_("runes",runes);data.m_128405_("runeRooms",runeRooms);
        data.m_128405_("reserve",reserve==null?0:reserve.ordinal()+1);
        data.m_128405_("skill",skill.ordinal());data.m_128405_("skillAuto",automatic?1:0);
        data.m_128405_("style",style.ordinal());
        data.m_128405_("services",services);data.m_128405_("smith",smith);data.m_128405_("magic",magic);
        data.m_128405_("gold",gold);data.m_128405_("kills",kills);data.m_128405_("relics",relics);
        data.m_128405_("potions",potions);data.m_128405_("offer",offer);
        data.m_128405_("vaults",vaults);data.m_128405_("springs",springs);
        data.m_128405_("chests",chests);data.m_128405_("awards",awards);
        data.m_128405_("shock",shock);data.m_128405_("dash",dash);data.m_128405_("attack",attack);
    }
    boolean has(Relics r){return r.owned(relics);}
    boolean chest(int id){
        if(id<0||id>=Arena.COUNT||(chests&(1<<id))!=0)return false;
        chests|=1<<id;gold+=7;potions++;save();return true;
    }
    boolean vault(int id){
        if(id<0||id>=Arena.COUNT-1||(vaults&(1<<id))!=0)return false;
        vaults|=1<<id;gold+=12;save();return true;
    }
    boolean spring(int id){
        if(id<0||id>=Arena.COUNT-1||(springs&(1<<id))!=0)return false;
        springs|=1<<id;potions++;save();return true;
    }
    boolean kill(RandomGenerator rng){
        gold+=2+rng.nextInt(2)+(has(LUCK)?2:0)+RelicSet.GOLD.level(relics);kills++;if(has(STEP))dash=0;save();
        return has(PACT)&&kills%3==0;
    }
    boolean service(int room,Branch branch,RandomGenerator rng){
        // The walks and sluices reuse WELL and HUNT for terrain and enemy selection only.
        if(moonNode>=0&&(moonNode!=Moon.MARKET||branch!=Branch.SHOP))return false;
        if(room<0||room>=Arena.COUNT||room%3!=1||offer!=0||(services&bit(room))!=0||branch==Branch.HALL||branch==Branch.BOSS)return false;
        services|=bit(room);
        switch(branch){
            case CAMP -> potions+=2;
            case FORGE -> smith+=2;
            case SHOP -> offer=VaultNet.SHOP;
            case STORM, WELL -> magic++;
            case ARCHIVE -> gold+=8;
            case BARGAIN -> {}
            case HUNT -> {gold+=10;offer=Relics.draw(this,0,rng);}
            default -> throw new IllegalArgumentException();
        }
        save();return true;
    }
    boolean trade(int key,RandomGenerator rng){
        if(offer!=VaultNet.SHOP||key<0||key>3)return false;
        int cost=VaultNet.PRICES[key];
        if(gold<cost)return false;
        int draft=key==2?Relics.draw(this,0,rng):0;
        if(key==2&&draft==0)return false;
        gold-=cost;
        if(key==0)potions+=3;
        if(key==1)smith++;
        offer=draft;save();return true;
    }
    boolean offerStyle(){
        if(style!=Doctrine.NONE||offer!=0)return false;
        offer=VaultNet.STYLE;save();return true;
    }
    boolean chooseStyle(int slot){
        if(slot<0||slot>2||offer!=VaultNet.STYLE||style!=Doctrine.NONE)return false;
        style=Doctrine.from(slot+1);offer=0;save();return true;
    }
    boolean offerPath(){
        if(path!=Discipline.NONE||offer!=0)return false;
        offer=VaultNet.PATH;save();return true;
    }
    Discipline pickPath(int slot){
        Discipline choice=Discipline.at(slot);
        if(offer!=VaultNet.PATH||path!=Discipline.NONE||choice==Discipline.NONE)return Discipline.NONE;
        path=choice;talent=1;attuned=true;
        if(learned==0){skill=path.starter;reserve=null;}
        learned|=path.starter.bit()|Skill.SHOCK.bit();
        offer=0;save();return choice;
    }
    private void learn(Skill active){
        learned|=active.bit();
        if(reserve==null&&active!=skill&&skill!=Skill.HEAL&&active!=Skill.HEAL)reserve=active;
    }
    private boolean canSpec(int room){
        if(path==Discipline.NONE||room<3||room>=Arena.COUNT||room%3!=0)return false;
        // A returning player can catch up in a later hall, but never twice in the same hall.
        if((specRooms>>>room)!=0||awakened||minor!=Spec.NONE)return false;
        return major==Spec.NONE||room>=12;
    }
    private boolean validSpec(int cards){
        int room=Spec.room(cards);
        if(!Spec.draft(cards)||!canSpec(room))return false;
        Spec a=Spec.card(cards,0),b=Spec.card(cards,1),c=Spec.card(cards,2);
        if(Spec.preview(room,a,b,c)!=cards||a==Spec.NONE||b==Spec.NONE||a==b)return false;
        if(major==Spec.NONE)return a.path==path&&b.path==path&&c==Spec.NONE;
        return a==major&&a.path==path&&c!=Spec.NONE&&b.path!=c.path&&b.path!=path&&c.path!=path;
    }
    boolean offerSpec(int room,RandomGenerator rng){
        if(offer!=0||!canSpec(room))return false;
        int cards=Spec.draw(room,this,rng);
        if(!validSpec(cards)||Spec.room(cards)!=room)return false;
        offer=cards;save();return true;
    }
    Spec pickSpec(int slot){
        if(slot<0||slot>2||!validSpec(offer))return Spec.NONE;
        Spec choice=Spec.card(offer,slot);
        if(choice==Spec.NONE)return Spec.NONE;
        if(major==Spec.NONE){
            major=choice;learn(choice.spell);
        }else if(choice==major){
            awakened=true;talent=Math.min(3,talent+1);
        }else{
            minor=choice;learn(choice.spell);
        }
        specRooms|=1<<Spec.room(offer);offer=0;save();return choice;
    }
    void defaultStyle(){
        if(style==Doctrine.NONE&&path!=Discipline.NONE&&offer!=VaultNet.STYLE){
            style=path.doctrine();save();
        }
    }
    // One front-hall choice. Specialization beats ordinary growth on floors 2 and 5.
    // A full loadout never produces another active spell hand.
    void hall(int room,int enabled,RandomGenerator rng){
        if(offer!=0||path==Discipline.NONE||room<0||room>=Arena.COUNT||room%3!=0)return;
        int floor=room/3;
        if((floor==2||floor==5)&&(talentFloors&(1<<floor))==0){
            talentFloors|=1<<floor;talent=Math.min(3,talent+1);save();
        }
        if(((studyRooms|specRooms)&(1<<room))!=0||(runeRooms&bit(room))!=0)return;
        if(offerSpec(room,rng))return;
        if(studyRooms==0&&reserve==null&&offerStudy(room,enabled,rng))return;
        offerRune(room,Branch.HALL,rng);
    }
    private boolean canStudy(int room){
        return path!=Discipline.NONE&&reserve==null&&room>=0&&room<Arena.COUNT&&room%3==0&&(studyRooms&(1<<room))==0;
    }
    boolean offerStudy(int room,int enabled,RandomGenerator rng){
        if(offer!=0||studyRooms!=0||!canStudy(room))return false;
        int cards=Study.draw(room,this,enabled,rng);
        if(cards==0)return false;
        offer=cards;save();return true;
    }
    Study pickStudy(int slot){
        Study choice=Study.card(offer,slot);
        int room=Study.room(offer);
        if(choice==null||!canStudy(room))return null;
        if(choice==Study.TALENT){
            if(talent>=3)return null;
            talent++;
        }else{
            Skill active=choice.skill;
            if((learned&active.bit())!=0)return null;
            learn(active);
        }
        // A pending hand lives in offer until claimed. Mark the room only on a successful choice.
        studyRooms|=1<<room;offer=0;save();return choice;
    }
    boolean award(int room,RandomGenerator rng){
        if(room<0||room>=Arena.COUNT-1||room%3!=2||offer!=0||(awards&(1<<room))!=0)return false;
        if(moonNode>=0){
            if(moonNode!=Moon.BOSS||!Moon.cleared(moonVisited,Moon.BOSS))return false;
            // Victory and the one-sluice bounty share a single persisted claim.
            if(Moon.gates(moonVisited)==1)gold+=12;
        }
        awards|=1<<room;offer=Relics.draw(this,0,rng);save();return true;
    }
    boolean offerSigil(int room,Branch role,RandomGenerator rng){
        if(room<0||room>=Arena.COUNT||offer!=0||(sigilRooms&bit(room))!=0)return false;
        boolean blood=role==Branch.BARGAIN&&room%3==1;
        if(!blood&&(role!=Branch.BOSS||room%6!=5||room==Arena.COUNT-1))return false;
        int cards=Sigil.draw(room,this,blood,rng);
        if(cards==0)return false;
        sigilRooms|=bit(room);offer=cards;save();return true;
    }
    Sigil pickSigil(int index){
        Sigil s=Sigil.card(offer,index);
        if(s==null||s.owned(sigils))return null;
        if(Sigil.sacrifice(offer))sigils|=Sigil.SCAR;
        sigils|=1<<s.ordinal();offer=0;save();return s;
    }
    boolean has(Sigil s){return s.owned(sigils);}
    int crown(){return has(Sigil.MINT)?Math.min(3,gold/30):0;}
    int rankBonus(){return magic+Rune.MASTERY.rank(runes)+crown();}
    float shockPower(){return 13+5*rankBonus();}
    boolean offerRune(int room,Branch branch,RandomGenerator rng){
        if(room<0||room>=Arena.COUNT||offer!=0||style==Doctrine.NONE||(runeRooms&bit(room))!=0)return false;
        if(!(room%3==0&&branch==Branch.HALL||room%3==1&&(branch==Branch.STORM||branch==Branch.ARCHIVE)))return false;
        int draft=Rune.draw(room,this,0,rng);
        if(draft==0)return false;
        runeRooms|=bit(room);offer=draft;save();return true;
    }
    Rune pickRune(int slot){
        Rune choice=Rune.card(offer,slot);
        if(choice==null||choice.rank(runes)>=3)return null;
        runes=choice.raise(runes);offer=0;save();return choice;
    }
    boolean offerFormation(int room,RandomGenerator rng){
        if(room<0||room>=Arena.COUNT||room%3!=1||offer!=0||(formationRooms&(1<<room))!=0)return false;
        int cards;
        if(moonNode>=0){
            if(!Moon.gate(moonNode)||!Moon.cleared(moonVisited,moonNode)||Moon.first(moonVisited)!=moonNode)return false;
            cards=Formation.sluice(room,this,moonNode==Moon.WEST?Formation.WINGS:Formation.STAR,rng);
        }else cards=Spec.favor(this,room,Formation.draw(room,formations,0,rng));
        if(cards==0)return false;
        formationRooms|=1<<room;offer=cards;save();return true;
    }
    Formation pickFormation(int slot){
        Formation f=Formation.card(offer,slot);
        if(f==null||f.rank(formations)>=3)return null;
        formations=f.raise(formations);offer=0;save();return f;
    }
    boolean reroll(RandomGenerator rng){
        if(offer==VaultNet.PATH||Study.draft(offer)||Spec.draft(offer))return false;
        if(Formation.draft(offer)){
            if(gold<8||Formation.refreshed(offer))return false;
            int cards=Formation.draw(Formation.room(offer),formations,offer,rng);
            if(cards==0)return false;
            gold-=8;offer=cards;save();return true;
        }
        if(Sigil.draft(offer))return false;
        if(Rune.draft(offer)){
            if(gold<8||Rune.refreshed(offer))return false;
            int next=Rune.draw(Rune.room(offer),runes,offer,rng);
            if(next==0)return false;
            gold-=8;offer=next;save();return true;
        }
        if(gold<8||offer==0||offer==VaultNet.SHOP||offer==VaultNet.STYLE)return false;
        int next=Relics.draw(this,offer,rng);
        if(next==0)return false;
        gold-=8;offer=next;save();return true;
    }
    Relics pick(int slot){
        Relics r=Relics.choice(offer,slot);
        if(r==null||has(r))return null;
        relics|=r.bit();offer=0;save();return r;
    }
    void step(){
        if(attack>0)tick("attack",--attack);
        if(shock>0)tick("shock",--shock);
        if(dash>0)tick("dash",--dash);
        for(int i=0;i<delays.length;i++)if(delays[i]>0)tick(DELAY_KEYS[i],--delays[i]);
    }
    private void tick(String key,int value){if(data!=null)data.m_128405_(key,value);}
    double radius(){return 4;}
    int shockTime(){return Math.max(30,100-magic*15);}
    int dashTime(){int base=(has(VOID)?24:36)-6*RelicSet.WIND.level(relics);return has(Sigil.GALE)?Math.round(base*.8f):base;}
}
