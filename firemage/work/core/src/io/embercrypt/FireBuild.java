package io.embercrypt;

import java.util.*;
import java.util.random.RandomGenerator;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;

/** Per-player state. Reuses the campaign's authoritative wallet, XP and one-shot station flags. */
public final class FireBuild extends Blessings {
    public int form,charge;
    public boolean awake,recovering;
    public float reserve=-1,crit,critDmg=1.5f;
    public transient Object combatCache,manaCache;
    public final int[] timers=new int[6];
    final int[] levels=new int[FireCard.COUNT];
    int[] cards={};
    int pending=-1;
    boolean shopping,wounded,fighting;
    boolean autoDraft=true,deferred,queued,chain,preferencesLoaded;
    private static final String MUTE="embercrypt_manual_draft";
    private int nonce=ThreadLocalRandom.current().nextInt(1,1<<30);
    float bookBonus;
    int lastOffer=Integer.MIN_VALUE,lastToken,lastPlace=-1;
    long ticked=Long.MIN_VALUE;
    private static final Card[] PASS={Card.CHANCE,Card.CRIT,Card.HEART,Card.MEND};
    public int lv(int index){return index>=0&&index<levels.length?levels[index]:0;}
    public int range(){return FireRates.reach(recovering?0:form,levels);}
    @Override int rank(Card card){
        if(data==null)return super.rank(card);
        for(int i=0;i<PASS.length;i++)if(PASS[i]==card)return lv(i);
        return 0;
    }
    @Override int critChance(){return lv(0)*8+20*lv(20);}
    @Override int critDamage(){return lv(1)*25;}
    @Override float power(){return 1;}
    @Override void equip(Weapon type,int slots){activate(type);book(slots);}
    @Override void focus(float factor,Skill unused){bookBonus=Math.max(0,factor-1);}
    @Override int token(){return shopping||cards.length>0&&!deferred?nonce:0;}
    @Override int level(){return picks+1+Math.max(0,clears)+Math.max(0,xp)/GOAL;}
    int waiting(){return Math.max(0,refund)+Math.max(0,clears)+Math.max(0,xp)/GOAL;}
    void preferences(ServerPlayer player,boolean write){
        if(player==null||(!write&&preferencesLoaded))return;
        CompoundTag root=player.getPersistentData();
        if(root==null)return;
        CompoundTag persistent=root.m_128469_("PlayerPersisted");
        if(write){
            persistent.m_128405_(MUTE,autoDraft?0:1);
            root.m_128365_("PlayerPersisted",persistent);
        }else if(persistent.m_128441_(MUTE)){
            autoDraft=persistent.m_128451_(MUTE)==0;
        }
        preferencesLoaded=true;
    }
    // A request from a live encounter is honoured before the next room starts.
    // No card ever interrupts an active fight or freezes another player's attack.
    boolean queue(int key){
        if(key!=nonce||shopping||waiting()==0||token()!=0)return false;
        queued=!queued;commit();return true;
    }
    int ticket(){return nonce;}
    private void commit(){
        nonce=nonce>=Integer.MAX_VALUE-1?1:nonce+1;
        save();
    }
    static int[] resonanceIds(int[] lev){
        int[] result=new int[3];int count=0;
        for(int i=14;i<=19&&count<3;i++)if(lev[i]>0)result[count++]=i;
        return Arrays.copyOf(result,count);
    }
    boolean allowed(int id){
        if(id<0||id>=levels.length)return false;
        if(id==3&&lv(3)==3)return wounded;
        if(lv(id)>=FireCard.cap(id))return false;
        if(id==7)return resonanceIds(levels).length>0;
        if(id>=8&&id<=13)return form!=0;
        if(id==20)return awake&&lv(0)==5;
        return true;
    }
    private static boolean contains(int[] a,int id){for(int c:a)if(c==id)return true;return false;}
    private int[] draw(RandomGenerator rng){
        ArrayList<Integer> pool=new ArrayList<>(),back=new ArrayList<>();
        for(int i=0;i<levels.length;i++)if(allowed(i))(contains(cards,i)?back:pool).add(i);
        int[] out=new int[Math.min(3,pool.size()+back.size())];
        for(int slot=0;slot<out.length;slot++){
            if(pool.isEmpty()){pool.addAll(back);back.clear();}
            // Newly unlocked capstone gets one guaranteed appearance. Prefer a form talent every hand.
            if(slot==0&&pool.remove(Integer.valueOf(20))){out[slot]=20;continue;}
            ArrayList<Integer> match=new ArrayList<>();
            for(int id:pool){
                if(switch(slot){
                    case 0->form!=0?id>=9&&id<=13:FireCard.resonance(id);
                    case 1->id<9;
                    default->false;
                })match.add(id);
            }
            List<Integer> options=match.isEmpty()?pool:match;
            out[slot]=options.get(rng.nextInt(options.size()));
            pool.remove(Integer.valueOf(out[slot]));
        }
        return out;
    }
    @Override void draft(RandomGenerator rng){
        if(shopping||weapon()!=Weapon.SPELL||waiting()==0)return;
        if(queued){
            queued=false;deferred=false;chain=true;
            if(cards.length>0){commit();return;}
        }
        if(cards.length!=0)return;
        cards=draw(rng);
        if(cards.length==0)return;
        premium=refund==0&&clears>0;
        deferred=!autoDraft&&!chain;
        pending=-1;refreshes=0;commit();
    }
    @Override int refreshPrice(){
        if(shopping||pending!=-1||cards.length==0)return 0;
        for(int i=0;i<levels.length;i++)if(allowed(i)&&!contains(cards,i))return 6+4*refreshes;
        return 0;
    }
    // Legacy packet paths cannot spend gold or choose cards.
    @Override boolean refresh(int key,RandomGenerator rng){return false;}
    @Override boolean choose(int key,int slot){return false;}
    private boolean acquire(int id,int replace,ServerPlayer p){
        boolean full=id==3&&lv(3)==3;
        if(!contains(cards,id)||!allowed(id)&&!full)return false;
        if(FireCard.resonance(id)&&lv(id)==0&&resonanceIds(levels).length==3){
            if(replace<0){pending=id;commit();return true;}
            if(!FireCard.resonance(replace)||lv(replace)==0)return false;
            levels[replace]=0;timers[replace-14]=0;
        }
        if(full){if(p!=null)p.m_5634_(p.m_21233_());}
        else levels[id]=Math.min(FireCard.cap(id),lv(id)+(premium?2:1));
        if(refund>0)refund--;else{if(premium)clears--;else xp-=GOAL;picks++;}
        if(waiting()==0)chain=false;
        deferred=false;pending=-1;cards=new int[0];premium=false;refreshes=0;commit();return true;
    }
    boolean act(int code,int ticket,boolean near,ServerPlayer p,RandomGenerator random){
        if(ticket!=nonce||weapon()!=Weapon.SPELL)return false;
        if(code==17&&!shopping){
            autoDraft=!autoDraft;
            if(!autoDraft)chain=false;
            preferences(p,true);commit();return true;
        }
        if(shopping){
            if(code==5){shopping=false;commit();return true;}
            if(!near)return false;
            if(code==10){
                if(awake||form==0||coins<FireCard.AWAKEN)return false;
                coins-=FireCard.AWAKEN;awake=true;
            }else if(code>=6&&code<=9){
                int price=form==0?FireCard.MASTERY:FireCard.REFORGE;
                if(coins<price||form==code-5)return false;
                coins-=price;form=code-5;charge=0;recovering=false;
                combatCache=null;
            }else return false;
            commit();return true;
        }
        if(code==15&&cards.length>0&&!deferred){
            deferred=true;chain=false;queued=false;commit();return true;
        }
        if(code==16&&waiting()>0&&(deferred||cards.length==0)){
            queued=false;deferred=false;chain=true;
            if(cards.length==0)draft(random);else commit();
            return true;
        }
        if(cards.length==0||deferred){
            if(code!=4||!near)return false;
            shopping=true;commit();return true;
        }
        if(pending>=0){
            if(code==14){pending=-1;commit();return true;}
            if(code<11||code>13)return false;
            int[] equipped=resonanceIds(levels);
            if(code-11>=equipped.length)return false;
            return acquire(pending,equipped[code-11],p);
        }
        if(code==3){
            int price=refreshPrice();
            if(price==0||coins<price)return false;
            int[] next=draw(random);
            coins-=price;refreshes++;cards=next;commit();return true;
        }
        return code>=0&&code<cards.length&&acquire(cards[code],-1,p);
    }
    private int readFire(String name){return data.m_128451_("fire3_"+name);}
    private void writeFire(String name,int value){data.m_128405_("fire3_"+name,value);}
    @Override void bind(CompoundTag tag){
        super.bind(tag);
        boolean migration=!tag.m_128441_("fire3_schema");
        if(migration){
            // Only map the four shared effects. Convert previous ranks into real replacement offers.
            for(int i=0;i<PASS.length;i++)levels[i]=super.rank(PASS[i]);
            for(var c:ALL)if(!Arrays.asList(PASS).contains(c))refund=Math.min(80,refund+super.rank(c));
            coins=Math.min(1000000,coins+30);
        }else{
            form=FireCard.valid(readFire("form"));awake=form!=0&&readFire("awake")==1;
            int equipped=0;
            for(int i=0;i<levels.length;i++){
                int n=Math.max(0,Math.min(FireCard.cap(i),readFire("lv"+i)));
                if(FireCard.resonance(i)&&n>0&&++equipped>3)n=0;
                if(i==20&&(!awake||lv(0)<5)||i>=9&&i<=13&&form==0)n=0;
                levels[i]=n;
            }
            reserve=readFire("mana")<0?-1:Math.min(200,readFire("mana")/1000f);
            recovering=readFire("recovering")==1;
            for(int i=0;i<6;i++)timers[i]=Math.min(200,Math.max(0,readFire("timer"+i)));
            int count=Math.max(0,Math.min(3,readFire("n")));
            int[] restored=new int[count];int good=0;
            for(int i=0;i<count;i++){
                int id=readFire("card"+i);
                if((allowed(id)||id==3)&&!contains(Arrays.copyOf(restored,good),id))restored[good++]=id;
            }
            if(refund>0||clears>0||xp>=GOAL)cards=Arrays.copyOf(restored,good);
        }
        Arrays.fill(ranks,0);
        hand=0;offers=List.of();
        autoDraft=readFire("manual")==0;
        deferred=cards.length!=0&&readFire("defer")==1;
        queued=waiting()>0&&readFire("queued")==1;
        chain=waiting()>0&&!deferred&&readFire("chain")==1;
        // An elite clear earned while a normal draft was parked belongs to the NEXT hand.
        premium=cards.length>0&&refund==0&&clears>0&&(premium||xp<GOAL);
        int replacement=readFire("swap")-1;
        pending=FireCard.resonance(replacement)&&lv(replacement)==0&&contains(cards,replacement)
            &&resonanceIds(levels).length==3?replacement:-1;
        save();
    }
    void checkpoint(){
        if(data==null)return;
        writeFire("mana",reserve<0?-1:Math.round(reserve*1000));
        writeFire("recovering",recovering?1:0);
        for(int i=0;i<6;i++)writeFire("timer"+i,timers[i]);
    }
    @Override void save(){
        if(data==null)return;
        super.save();writeFire("schema",1);writeFire("form",form);writeFire("awake",awake?1:0);
        for(int i=0;i<levels.length;i++)writeFire("lv"+i,lv(i));
        writeFire("n",cards.length);
        writeFire("manual",autoDraft?0:1);writeFire("defer",deferred?1:0);
        writeFire("queued",queued?1:0);writeFire("chain",chain?1:0);
        writeFire("swap",pending+1);
        for(int i=0;i<cards.length;i++)writeFire("card"+i,cards[i]);
        checkpoint();
    }
}
