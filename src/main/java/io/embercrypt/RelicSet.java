package io.embercrypt;

import static io.embercrypt.Relics.*;

/** Purely derived from the server relic ledger. No separate persistent buffs to stack. */
public enum RelicSet {
    FORGE("余火锻造",0xffffa663,"普攻伤害 +15%","普攻伤害 +30%",EDGE,EMBER,FINISH),
    BLOOM("赤心花园",0xffff7493,"每杀 3 敌回复 2 点","每杀 3 敌回复 4 点",HEART,PACT,LEECH),
    WIND("逐风旅团",0xff6af0cc,"闪避冷却 −0.3 秒","闪避冷却 −0.6 秒",FEATHER,VOID,STEP),
    STORM("风暴之眼",0xff7bcaff,"震击冷却 −0.5 秒","震击冷却 −1 秒",THUNDER,CORE,FOCUS),
    GOLD("猎金盟约",0xffffd779,"每次击杀 +1 金币","每次击杀 +2 金币",LUCK,BREW,FANG);
    public final String title,pair,full;
    public final int color;
    public final java.util.List<Relics> pieces;
    private final int bits;
    RelicSet(String name,int color,String pair,String full,Relics a,Relics b,Relics c){
        title=name;this.color=color;this.pair=pair;this.full=full;
        pieces=java.util.List.of(a,b,c);bits=a.bit()|b.bit()|c.bit();
    }
    public int count(int relics){return Integer.bitCount(relics&bits);}
    public int level(int relics){return Math.max(0,count(relics)-1);}
    public static RelicSet of(Relics r){
        for(var set:values())if((set.bits&r.bit())!=0)return set;
        throw new IllegalArgumentException(r.name());
    }
}
