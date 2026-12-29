package io.embercrypt;

import net.minecraft.nbt.CompoundTag;
import java.util.random.RandomGenerator;
import static io.embercrypt.Relics.*;

/** Player-specific run ledger. Reward and choice bits are committed before the next frame. */
final class Kit {
    int gold,potions=2,relics,kills,chests,vaults,springs,awards,offer,shock,dash,attack;
    int services,smith,magic,runes,runeRooms,sigils,sigilRooms;
    int formations,formationRooms;
    boolean attuned;
    Doctrine style=Doctrine.NONE;
    Skill skill=Skill.SHOCK,reserve;
    boolean automatic,hunt; // hunt only lasts until the player leaves
    private final CompoundTag data;
    Kit(CompoundTag data){
        this.data=data;
        if(data==null)return;
        runes=read("runes")&0xfff;runeRooms=read("runeRooms");
        sigils=read("sigils")&(Sigil.MASK|Sigil.SCAR);sigilRooms=read("sigilRooms");
        formations=read("formations")&Formation.MASK;formationRooms=read("formationRooms");
        attuned=read("attuned")!=0;
        int saved=read("skill");
        skill=Skill.read(saved);
        int second=read("reserve")-1;
        if(second>=0&&second<Skill.ORDER.size())reserve=Skill.read(second);
        if(reserve==skill||reserve==Skill.HEAL||skill==Skill.HEAL)reserve=null;
        automatic=read("skillAuto")==1&&skill.ordinal()==saved&&skill!=Skill.HEAL;
        style=Doctrine.from(read("style"));
        services=read("services");smith=read("smith");magic=read("magic");
        gold=read("gold");kills=read("kills");relics=read("relics");offer=read("offer");
        chests=read("chests");vaults=read("vaults");springs=read("springs");awards=read("awards");
        if(data.m_128441_("potions"))potions=read("potions");
        shock=read("shock");dash=read("dash");attack=read("attack");
    }
    int read(String k){return data.m_128451_(k);}
    void save(){
        if(data==null)return;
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
        if(room<0||room>=Arena.COUNT||room%3!=1||offer!=0||(services&(1<<room))!=0||branch==Branch.HALL||branch==Branch.BOSS)return false;
        services|=1<<room;
        switch(branch){
            case CAMP -> potions+=2;
            case FORGE -> smith+=2;
            case SHOP -> offer=VaultNet.SHOP;
            case STORM, WELL -> magic++;
            case ARCHIVE -> gold+=8;
            case BARGAIN -> {}
            case HUNT -> {gold+=10;offer=Relics.draw(relics,0,rng);}
            default -> throw new IllegalArgumentException();
        }
        save();return true;
    }
    boolean trade(int key,RandomGenerator rng){
        if(offer!=VaultNet.SHOP||key<0||key>3)return false;
        int cost=VaultNet.PRICES[key];
        if(gold<cost)return false;
        int draft=key==2?Relics.draw(relics,0,rng):0;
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
    boolean award(int room,RandomGenerator rng){
        if(room<0||room>=Arena.COUNT-1||room%3!=2||offer!=0||(awards&(1<<room))!=0)return false;
        awards|=1<<room;offer=Relics.draw(relics,0,rng);save();return true;
    }
    boolean offerSigil(int room,Branch role,RandomGenerator rng){
        if(room<0||room>=Arena.COUNT||offer!=0||(sigilRooms&(1<<room))!=0)return false;
        boolean blood=role==Branch.BARGAIN&&room%3==1;
        if(!blood&&(role!=Branch.BOSS||room%6!=5||room==Arena.COUNT-1))return false;
        int cards=Sigil.draw(room,sigils,blood,rng);
        if(cards==0)return false;
        sigilRooms|=1<<room;offer=cards;save();return true;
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
    float shockPower(){return (13+5*rankBonus())*(has(THUNDER)?1.5f:1);}
    boolean offerRune(int room,Branch branch,RandomGenerator rng){
        if(room<0||room>=Arena.COUNT||offer!=0||style==Doctrine.NONE||(runeRooms&(1<<room))!=0)return false;
        if(!(room%3==0&&branch==Branch.HALL||room%3==1&&(branch==Branch.STORM||branch==Branch.ARCHIVE)))return false;
        int draft=Rune.draw(room,runes,0,rng);
        if(draft==0)return false;
        runeRooms|=1<<room;offer=draft;save();return true;
    }
    Rune pickRune(int slot){
        Rune choice=Rune.card(offer,slot);
        if(choice==null||choice.rank(runes)>=3)return null;
        runes=choice.raise(runes);offer=0;save();return choice;
    }
    boolean offerFormation(int room,RandomGenerator rng){
        if(room<0||room>=Arena.COUNT||room%3!=1||offer!=0||(formationRooms&(1<<room))!=0)return false;
        int cards=Formation.draw(room,formations,0,rng);
        if(cards==0)return false;
        formationRooms|=1<<room;offer=cards;save();return true;
    }
    Formation pickFormation(int slot){
        Formation f=Formation.card(offer,slot);
        if(f==null||f.rank(formations)>=3)return null;
        formations=f.raise(formations);offer=0;save();return f;
    }
    boolean reroll(RandomGenerator rng){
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
        gold-=8;offer=Relics.draw(relics,offer,rng);save();return true;
    }
    Relics pick(int slot){
        Relics r=Relics.choice(offer,slot);
        if(r==null||has(r))return null;
        relics|=r.bit();offer=0;save();return r;
    }
    void step(){
        if(attack+shock+dash==0)return;
        if(attack>0)attack--;
        if(shock>0)shock--;
        if(dash>0)dash--;
        save();
    }
    double radius(){return has(THUNDER)?6:4;}
    int shockTime(){return Math.max(30,(has(CORE)?70:100)-magic*15-10*RelicSet.STORM.level(relics));}
    int dashTime(){int base=(has(VOID)?24:36)-6*RelicSet.WIND.level(relics);return has(Sigil.GALE)?Math.round(base*.8f):base;}
}
