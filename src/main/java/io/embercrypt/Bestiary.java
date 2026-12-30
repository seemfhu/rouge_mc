package io.embercrypt;

import java.util.*;
import static io.embercrypt.Battle.Move.*;
import io.embercrypt.Battle.Move;
import static java.lang.Math.*;

/** IDs are written to persistent entity tags. Append new profiles, never reorder them. */
enum Bestiary {
    GARDEN("husk","iron_sword",94,.116,2.45,
        line(CLEAVE,THRUST),line(BLOOM,THRUST,CLEAVE)),
    ICE("stray","bow",136,.108,5.5,
        line(SHARD,FROST),line(PETALS,FROST,SHARD)),
    SMITH("vindicator","iron_axe",178,.119,2.6,
        line(FORGE,HAMMER),line(SCORCH,HAMMER,FORGE)),
    MOONSHOT("skeleton","bow",220,.115,5.5,
        line(MOON,STAR),line(ECLIPSE,STAR,MOON)),
    CORE("ravager","",290,.128,3.1,
        line(BREAK,QUAKE),line(RIFT,QUAKE,BREAK)),
    SEA("drowned","trident",332,.127,2.7,
        line(WAVE,TIDE),line(WHIRL,TIDE,WAVE)),
    JUDGE("wither_skeleton","golden_sword",402,.146,2.45,
        line(SAND,SCYTHE),line(MIRAGE,SCYTHE,SAND)),
    KING("ravager","",520,.137,3.1,
        line(NOVA,BREAK,QUAKE),line(AXIS,NIGHT,WHIRL),line(SKY,AXIS,NIGHT,MIRAGE,QUAKE)),

    DUELIST("vindicator","iron_sword",66,.141,2.35,line(THRUST,CUT),line(CLEAVE,PIKE,CUT)),
    SNIPER("stray","bow",62,.117,5.5,line(BOLT,RUNE),line(PETALS,SHARD)),
    CINDER("wither_skeleton","stone_axe",74,.123,2.5,line(FORGE,WARD),line(SCORCH,HAMMER)),
    ORACLE("husk","blaze_rod",68,.125,4.5,line(STAR,RUNE),line(WHIRL,FROST)),

    BLADE("husk","iron_sword",30,.122,2.3,line(CUT,PIKE)),
    ARCHER("skeleton","bow",23,.097,6.5,line(BOLT)),
    LANCER("drowned","trident",33,.130,3.7,line(PIKE,CUT)),
    SEER("stray","amethyst_shard",25,.099,5.7,line(RUNE)),
    MAUL("vindicator","stone_axe",38,.108,2.55,line(WARD,CUT)),
    REAPER("wither_skeleton","golden_sword",35,.133,2.4,line(CUT,THRUST));

    private static final String[] GUARDS={"巡刃","长弓","戟卫","咒师","锤卫","猎镰"};
    private static final Bestiary[] ALL=values();
    private static final Bestiary[][] ROOMS={
        {BLADE,ARCHER},{LANCER,SEER},{MAUL,LANCER},{ARCHER,BLADE,SEER},
        {MAUL,REAPER},{LANCER,SEER,ARCHER},{REAPER,BLADE,MAUL},{REAPER,SEER,LANCER}
    };
    final String body,weapon;
    final int base;
    final double speed,stop;
    final Move[][] patterns;
    private static Move[] line(Move... moves){return moves;}
    Bestiary(String body,String weapon,int base,double speed,double stop,Move[]... patterns){
        this.body=body;this.weapon=weapon;this.base=base;
        this.speed=speed;this.stop=stop;this.patterns=patterns;
    }
    boolean leader(){return ordinal()<12;}
    boolean wide(){return body.equals("ravager");}
    String title(){return leader()?Battle.name(ordinal()):GUARDS[ordinal()-12];}
    int health(int tier){
        return base+(ordinal()<8?0:leader()?tier*26:tier*6);
    }
    int phase(float hp,float maxHp){
        if(maxHp<=0||!leader())return 1;
        if(this==KING)return hp<=maxHp*.30f?3:hp<=maxHp*.65f?2:1;
        return hp<=maxHp*.5f?2:1;
    }
    Move pattern(int phase,int step){
        var moves=patterns[phase-1];
        return moves[floorMod(step,moves.length)];
    }
    Move pursuit(){
        return switch(this){
            case GARDEN,DUELIST,REAPER -> THRUST;
            case SMITH,CINDER -> FORGE;
            case CORE -> BREAK;
            case KING -> NOVA;
            case SEA,ORACLE -> WHIRL;
            case JUDGE -> SAND;
            case BLADE,LANCER -> PIKE;
            case MAUL -> RUNE;
            default -> BOLT;
        };
    }
    static List<Bestiary> party(int room,int origin,int side){
        Branch role=Branch.at(room,side,origin);
        if(!role.fight()||room%3==1&&side==0)return List.of();
        int tier=room/3;
        return switch(role){
            case BOSS -> List.of(ALL[tier]);
            case HUNT -> {
                // A run has four hunt branches. Rotate by visit opportunity, not floor.
                int slot=-origin/1024;
                for(int n=1;n<room;n+=3)
                    if(Branch.at(n,-1,origin)==Branch.HUNT||Branch.at(n,1,origin)==Branch.HUNT)slot++;
                yield List.of(ALL[8+floorMod(slot,4)]);
            }
            default -> List.of(ROOMS[tier]);
        };
    }
    static Bestiary identify(Set<String> tags){
        for(String s:tags)if(s.startsWith("ec_duel_")){
            try{
                int id=Integer.parseInt(s.substring(8));
                if(id>=0&&id<ALL.length)return ALL[id];
            }catch(NumberFormatException ignored){}
        }
        return null;
    }
    String summon(int room,int origin,int side,int slot,net.minecraft.server.level.ServerLevel level){
        int x=room%3==1?side*Arena.ISLE:0,z=origin+Arena.center(room);
        if(leader())z-=2;
        else{x+=slot==0?-3:slot==1?3:0;z-=slot==2?6:3;}
        int hp=health(room/3);
        String color=leader()?"gold":this==ARCHER||this==SEER?"aqua":"white";
        String gear=weapon.isEmpty()?"":",HandItems:[{id:\"minecraft:"+weapon+"\",Count:1b},{}],HandDropChances:[0f,0f]";
        // Scripted movement and attacks replace native contact damage and random projectiles.
        return "summon minecraft:"+body+" "+(x+.5)+" "+FoeMotion.spawnY(level,room,x,z,wide())+" "+(z+.5)+
            " {NoAI:1b,NoGravity:1b,PersistenceRequired:1b,CanPickUpLoot:0b,"+
            "Tags:[\"ec_guard_"+room+"\",\"ec_duel_"+ordinal()+"\",\"ec_run_"+origin+"\"],"+
            "CustomName:'{\"text\":\""+title()+"\",\"color\":\""+color+"\"}',CustomNameVisible:"+(leader()?0:1)+"b,"+
            "Attributes:[{Name:\"minecraft:generic.max_health\",Base:"+hp+"d},"+
            "{Name:\"minecraft:generic.knockback_resistance\",Base:1d}],Health:"+hp+"f"+gear+"}";
    }
}
