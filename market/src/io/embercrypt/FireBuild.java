package io.embercrypt;

import java.util.*;
import java.util.random.RandomGenerator;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;

/** Per-player state. Reuses the campaign's authoritative wallet, XP and one-shot station flags. */
public final class FireBuild extends Blessings {
    final FireLedger ledger=new FireLedger();
    final MarketBook market=new MarketBook();
    final PortBook port=new PortBook();
    int orbCrit;
    public int form,charge;
    public boolean awake,recovering;
    public float reserve=-1,crit,critDmg=1.5f;
    public transient Object combatCache,manaCache;
    public final int[] timers=new int[8];
    final int[] levels=new int[FireCard.COUNT];
    int[] cards={};
    int pending=-1,progress,mode,ritual;
    private int banked,station=-1,marksUsed,giftsUsed,parked,bonus,defeats;
    private boolean later;
    // Keep the paid reroll price and exact elite choices while normal levels remain playable.
    private int[] held={};
    private int heldRolls;
    float recycled;
    static final int NORMAL=1, ELITE=2, ASCEND=3, SHOP=4, CEREMONY=5;
    boolean etched(){return station>=0&&(marksUsed&(1<<station))!=0;}
    boolean prayed(){return station>=0&&(giftsUsed&(1<<station))!=0;}
    int insights(){return clears;}
    void stationId(int id){station=id>=0&&id<31?id:-1;}
    boolean ascension(){return form==0&&progress>=5;}
    private boolean ordinary(){return xp>=GOAL||refund>0||bonus>0;}
    private void record(int id){
        if(form==0&&FireCard.spell(id))progress=Math.min(5,progress+1);
    }
    private void endBatch(){
        if(!ordinary()&&clears<=banked&&(!ascension()||later))chain=false;
    }
    void advanceRitual(){
        if(mode==CEREMONY&&--ritual<=0){mode=0;ritual=0;endBatch();commit();}
    }
    void killBonus(ServerPlayer p){
        if(lv(28)>0&&++defeats>=10){defeats=0;p.m_5634_(p.m_21233_()*.08f);}
    }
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
    private int allCrit(){return lv(0)*8+10*lv(24)+(form==1?20*lv(20):0);}
    @Override int critChance(){return orbCrit==0?allCrit():Math.min(100,allCrit()+orbCrit);}
    @Override int critDamage(){return lv(1)*25+30*lv(24)+(orbCrit==0?0:Math.max(0,allCrit()+orbCrit-100)*3/2);}
    @Override float power(){return 1;}
    @Override void equip(Weapon type,int slots){activate(type);book(slots);}
    @Override void focus(float factor,Skill unused){bookBonus=Math.max(0,factor-1);}
    @Override int token(){return mode!=0?nonce:0;}
    @Override int level(){return picks+1+Math.max(0,clears)+Math.max(0,xp)/GOAL;}
    int waiting(){return Math.max(0,refund)+Math.max(0,clears)+Math.max(0,xp)/GOAL+bonus+(ascension()?1:0);}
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
    void commit(){
        nonce=nonce>=Integer.MAX_VALUE-1?1:nonce+1;
        save();
    }
    static int[] resonanceIds(int[] lev){
        int[] result=new int[3];int count=0;
        for(int i:FireCard.ECHOES)if(lev[i]>0&&count<3)result[count++]=i;
        return Arrays.copyOf(result,count);
    }
    boolean allowed(int id){
        if(FireCard.base(id))return lv(id)<FireCard.cap(id)||id==3&&wounded;
        return FireCard.talent(id)&&form!=0&&lv(id)==0;
    }
    private static boolean contains(int[] a,int id){for(int c:a)if(c==id)return true;return false;}
    private int[] pool(int kind){return kind==ELITE?FireCard.TALENTS:FireCard.BASE;}
    private int[] draw(int kind,RandomGenerator rng){
        ArrayList<Integer> fresh=new ArrayList<>(),seen=new ArrayList<>();
        for(int id:pool(kind))if(allowed(id))(contains(cards,id)?seen:fresh).add(id);
        int slots=kind==NORMAL&&port.extra?4:3;
        int[] out=new int[Math.min(slots,fresh.size()+seen.size())];
        for(int slot=0;slot<out.length;slot++){
            var choices=fresh.isEmpty()?seen:fresh;
            // If possible, always offer a source of progress without forcing the pick.
            if(slot==0&&kind==NORMAL&&form==0&&progress<5){
                var spell=choices.stream().filter(FireCard::spell).toList();
                if(spell.isEmpty()&&!seen.isEmpty()&&out.length>1){
                    choices=seen;spell=seen.stream().filter(FireCard::spell).toList();
                    if(spell.isEmpty())choices=fresh.isEmpty()?seen:fresh;
                }
                if(!spell.isEmpty()){
                    out[slot]=spell.get(rng.nextInt(spell.size()));choices.remove(Integer.valueOf(out[slot]));continue;
                }
            }
            out[slot]=choices.remove(rng.nextInt(choices.size()));
        }
        if(kind==NORMAL)market.guarantee(this,out);
        return out;
    }
    // A postponed hand keeps its cards and paid reroll counter when a lucky slip
    // is drawn. Only fill vacant slots with valid offers, never reroll the rest.
    private void repairOrdinary(RandomGenerator rng){
        if(parked!=NORMAL)return;
        int[] next=new int[port.extra?4:3];
        int size=0;
        for(int id:cards)if(allowed(id)&&size<next.length)next[size++]=id;
        if(size<next.length){
            var extra=new ArrayList<Integer>();
            for(int id:FireCard.BASE)if(allowed(id)&&!contains(cards,id))extra.add(id);
            while(!extra.isEmpty()&&size<next.length)next[size++]=extra.remove(rng.nextInt(extra.size()));
        }
        cards=Arrays.copyOf(next,size);
    }
    boolean offering(int id,ServerPlayer p,RandomGenerator rng){
        if(!FireCard.base(id)||!allowed(id))return false;
        if(id==3&&lv(id)==3){
            p.m_5634_(p.m_21233_());
            wounded=p.m_21223_()<p.m_21233_();
        }else levels[id]++;
        record(id);
        repairOrdinary(rng);
        return true;
    }
    private boolean show(RandomGenerator rng,boolean manual){
        if(mode!=0)return false;
        if(ascension()&&(!later||manual)){
            mode=ASCEND;
        }else{
            // An unclaimed elite can be banked independently of an ordinary hand.
            repairOrdinary(rng);
            if(parked==NORMAL&&cards.length==0)clearHand();
            if(parked==0){
                int type=clears>banked?ELITE:ordinary()?NORMAL:manual&&clears>0?ELITE:0;
                if(type==0)return false;
                cards=draw(type,rng);
                if(type==NORMAL&&cards.length==0){
                    if(clears==0||!manual)return false;
                    type=ELITE;cards=draw(type,rng);
                }
                parked=type;refreshes=0;
                if(type==ELITE&&held.length>0){
                    cards=held;refreshes=heldRolls;held=new int[0];heldRolls=0;
                }
            }
            mode=parked;
        }
        premium=mode==ELITE;deferred=false;queued=false;return true;
    }
    @Override void draft(RandomGenerator rng){
        if(mode!=0||weapon()!=Weapon.SPELL||waiting()==0)return;
        boolean requested=queued;
        if(queued){queued=false;deferred=false;chain=true;commit();}
        if(deferred)return;
        if(!autoDraft&&!chain){deferred=true;commit();return;}
        if(show(rng,requested))commit();
    }
    @Override void singleGateBonus(){
        market.freeElite=true;
        super.singleGateBonus();
    }
    @Override int refreshPrice(){
        if(parked==0||mode==SHOP||mode==ASCEND||cards.length==0)return 0;
        for(int id:pool(parked))if(allowed(id)&&!contains(cards,id))
            return (parked==NORMAL&&port.free>0||parked==ELITE&&market.freeElite)?-1:6+4*refreshes;
        return 0;
    }
    @Override boolean refresh(int key,RandomGenerator rng){return false;}
    @Override boolean choose(int key,int slot){return false;}
    private void clearHand(){parked=0;cards=new int[0];refreshes=0;premium=false;}
    private void finish(){
        clearHand();mode=0;deferred=false;queued=false;
        endBatch();
        commit();
    }
    private void consumeElite(){clears--;banked=Math.min(banked,clears);picks++;}
    private boolean acquire(int slot,ServerPlayer p){
        if(slot<0||slot>=cards.length||mode!=parked)return false;
        int id=cards[slot];
        if(!allowed(id)||!contains(pool(mode),id))return false;
        if(mode==ELITE){
            if(clears<=0)return false;
            consumeElite();
        }else{
            if(!ordinary())return false;
            port.extra=false;
            if(refund>0)refund--;else if(bonus>0)bonus--;else{xp-=GOAL;picks++;}
        }
        if(id==3&&lv(id)==3){
            if(p!=null)p.m_5634_(p.m_21233_());
        }else levels[id]++;
        awake=lv(21)>0;record(id);finish();return true;
    }
    private boolean changeForm(int next,boolean promote){
        int cost=FireCard.forgePrice(form,next);
        if(cost<0||coins<cost||promote!=ascension()||!promote&&form==0)return false;
        if(!promote){
            // A reforged talent returns to the pool as one already counted insight.
            // Reduce picks too so rebuy/reforge cycles never grant extra levels.
            for(int id:FireCard.TALENTS)if(lv(id)>0){
                levels[id]=0;clears++;picks=Math.max(0,picks-1);
            }
            if(parked==ELITE)clearHand();
        }
        form=next;coins-=cost;ledger.spend(1,cost);progress=5;awake=false;charge=0;recovering=false;
        banked=0;held=new int[0];heldRolls=0;combatCache=null;later=false;
        if(promote){mode=CEREMONY;ritual=30;deferred=false;}
        commit();return true;
    }
    private boolean buy(int id,int replace){
        if(!FireCard.resonance(id)&&!FireCard.gift(id)&&!FireCard.mark(id))return false;
        int cost=FireCard.price(id);
        if(coins<cost||lv(id)>=FireCard.cap(id)||!FireCard.ready(form,levels,id))return false;
        if(FireCard.mark(id)){
            if(station<0||etched())return false;
            marksUsed|=1<<station;
        }else if(FireCard.gift(id)){
            if(station<0||prayed())return false;
            giftsUsed|=1<<station;
        }else if(lv(id)==0&&resonanceIds(levels).length>=3){
            if(replace<0){pending=id;commit();return true;}
            if(!FireCard.resonance(replace)||lv(replace)==0)return false;
            levels[replace]=0;timers[FireCard.timer(replace)]=0;
        }
        levels[id]++;coins-=cost;ledger.spend(FireCard.resonance(id)?0:1,cost);record(id);pending=-1;commit();return true;
    }
    boolean act(int code,int ticket,boolean near,ServerPlayer p,RandomGenerator random){
        if(ticket!=nonce||weapon()!=Weapon.SPELL||mode==CEREMONY)return false;
        if(code==17&&!shopping){
            autoDraft=!autoDraft;if(!autoDraft)chain=false;
            preferences(p,true);commit();return true;
        }
        if(mode==SHOP){
            if(code==5){market.desk=0;shopping=false;mode=0;pending=-1;commit();return true;}
            if(!near)return false;
            if(pending>=0){
                if(code==14){pending=-1;commit();return true;}
                if(code<11||code>13)return false;
                int[] equipped=resonanceIds(levels);
                return code-11<equipped.length&&buy(pending,equipped[code-11]);
            }
            if(code>=6&&code<=9)return changeForm(code-5,false);
            return code>=20&&code<20+FireCard.COUNT&&buy(code-20,-1);
        }
        if(mode==0){
            if(code==4&&near){
                shopping=true;mode=SHOP;pending=-1;commit();return true;
            }
            if(code==16&&waiting()>0&&show(random,true)){chain=true;commit();return true;}
            return false;
        }
        if(mode==ELITE&&(code==19||code==15)){
            banked=clears;
            if(form!=0){held=cards;heldRolls=refreshes;}
            finish();
            return true;
        }
        if(code==15){
            if(mode==ASCEND){later=true;mode=0;endBatch();commit();return true;}
            deferred=true;chain=false;queued=false;mode=0;commit();return true;
        }
        if(mode==ASCEND)return code>=6&&code<=9&&changeForm(code-5,true);
        if(mode==ELITE&&code==18&&clears>0){consumeElite();bonus+=2;finish();return true;}
        if(code==3){
            int price=refreshPrice();
            if(price==0||coins<price)return false;
            int[] next=draw(parked,random);
            if(price==-1){if(parked==ELITE)market.freeElite=false;else port.free--;}
            else{coins-=price;ledger.spend(2,price);refreshes++;}
            cards=next;commit();return true;
        }
        if(code==10)return mode==NORMAL&&port.extra&&acquire(3,p);
        return code>=0&&code<=2&&acquire(code,p);
    }
    private int readFire(String name){return data.m_128451_("fire3_"+name);}
    private int read(String name,int cap){return Math.max(0,Math.min(cap,readFire(name)));}
    private void writeFire(String name,int value){data.m_128405_("fire3_"+name,value);}
    private void migrate304(){
        // Keep the larger merged rank. The overlap was paid for, so return it
        // as fresh choices. Removed status-only echoes get a replacement budget.
        int oldWater=read("lv5",5),oldSpeed=read("lv8",5);
        bonus+=Math.min(levels[4],oldWater)+Math.min(levels[7],oldSpeed);
        levels[4]=Math.max(levels[4],oldWater);levels[7]=Math.max(levels[7],oldSpeed);
        coins=Math.min(1000000,coins+20*(levels[18]+levels[19]));
        levels[18]=levels[19]=0;timers[4]=timers[5]=0;
        if(form>0){
            levels[21]=read("awake",1);
            for(int i=9;i<=13;i++)bonus+=Math.max(0,read("lv"+i,3)-1);
        }
        // Legacy saves had no purchase history; count only recoverable ranks.
        for(int id:new int[]{4,5,6,7,8,15,16,17,18,19})progress+=read("lv"+id,5);
        progress=Math.min(5,progress);
    }
    @Override void bind(CompoundTag tag){
        ledger.load(tag);port.load(tag);market.load(tag);orbCrit=0;
        super.bind(tag);
        Arrays.fill(levels,0);Arrays.fill(timers,0);
        mode=ritual=parked=progress=bonus=defeats=banked=marksUsed=giftsUsed=0;
        station=pending=-1;cards=new int[0];form=0;charge=0;reserve=-1;recycled=0;
        held=new int[0];heldRolls=0;
        shopping=awake=later=deferred=queued=chain=recovering=false;
        manaCache=combatCache=null;nonce=ThreadLocalRandom.current().nextInt(1,1<<30);
        int schema=readFire("schema");
        if(schema==0){
            for(int i=0;i<PASS.length;i++)levels[i]=super.rank(PASS[i]);
            for(var c:ALL)if(!Arrays.asList(PASS).contains(c))refund=Math.min(80,refund+super.rank(c));
            coins=Math.min(1000000,coins+30);
        }else{
            form=FireCard.valid(readFire("form"));
            int equipped=0;
            for(int i=0;i<(schema==1?21:levels.length);i++){
                int n=read("lv"+i,FireCard.cap(i));
                if(FireCard.resonance(i)&&n>0&&++equipped>3)n=0;
                if(FireCard.talent(i)&&form==0)n=0;
                levels[i]=n;
            }
            reserve=readFire("mana")<0?-1:read("mana",200000)/1000f;
            recovering=form>0&&readFire("recovering")==1;
            for(int i=0;i<timers.length;i++)timers[i]=read("timer"+i,600);
            if(schema==1)migrate304();
            else{
                progress=read("progress",5);bonus=read("bonus",100000);
                banked=read("banked",Math.max(0,clears));later=read("later",1)==1;
                if(form!=0&&banked>0){
                    held=java.util.stream.IntStream.range(0,read("held",3)).map(i->readFire("keep"+i))
                        .filter(i->FireCard.talent(i)&&allowed(i)).distinct().toArray();
                    heldRolls=read("heldRolls",10000);
                }
                marksUsed=readFire("marks");giftsUsed=readFire("gifts");
                defeats=read("defeats",9);recycled=read("cycle",99999)/1000f;
            }
            if(form!=0)progress=5;
            if(lv(29)>0)levels[32]=0;
            awake=lv(21)>0;
            int kind=schema==1?NORMAL:read("parked",2);
            if(kind==NORMAL&&ordinary()||kind==ELITE&&clears>0&&form!=0){
                int[] choices=new int[kind==NORMAL&&port.extra?4:3];int good=0;
                for(int i=0;i<read("n",choices.length);i++){
                    int id=readFire("card"+i);
                    if(schema==1)id=id==5?4:id==8?7:id;
                    if(contains(pool(kind),id)&&(allowed(id)||id==3)&&!contains(Arrays.copyOf(choices,good),id))
                        choices[good++]=id;
                }
                if(good>0){cards=Arrays.copyOf(choices,good);parked=kind;}
            }
        }
        Arrays.fill(ranks,0);hand=0;offers=List.of();premium=false;
        autoDraft=readFire("manual")==0;
        deferred=waiting()>0&&readFire("defer")==1;
        queued=waiting()>0&&readFire("queued")==1;
        chain=waiting()>0&&!deferred&&readFire("chain")==1;
        if(parked==0)refreshes=0;
        save();
    }
    void checkpoint(){
        if(data==null)return;
        ledger.save(data);
        writeFire("mana",reserve<0?-1:Math.round(reserve*1000));
        writeFire("recovering",recovering?1:0);
        writeFire("cycle",Math.round(recycled*1000));writeFire("defeats",defeats);
        for(int i=0;i<timers.length;i++)writeFire("timer"+i,timers[i]);
    }
    @Override void save(){
        if(data==null)return;
        super.save();port.save(data);market.save(data);writeFire("schema",2);writeFire("form",form);writeFire("awake",0);
        for(int i=0;i<levels.length;i++)writeFire("lv"+i,lv(i));
        writeFire("progress",progress);writeFire("banked",banked);writeFire("bonus",bonus);
        writeFire("marks",marksUsed);writeFire("gifts",giftsUsed);writeFire("later",later?1:0);
        writeFire("held",held.length);writeFire("heldRolls",heldRolls);
        for(int i=0;i<held.length;i++)writeFire("keep"+i,held[i]);
        writeFire("n",cards.length);writeFire("parked",parked);
        writeFire("manual",autoDraft?0:1);writeFire("defer",deferred?1:0);
        writeFire("queued",queued?1:0);writeFire("chain",chain?1:0);
        writeFire("swap",0);
        for(int i=0;i<cards.length;i++)writeFire("card"+i,cards[i]);
        checkpoint();
    }
}

