package io.embercrypt;

import java.util.*;
import static io.embercrypt.Battle.Move.*;
import io.embercrypt.Battle.Move;
import static io.embercrypt.Bestiary.Rank.*;
import static java.lang.Math.*;

/** The ordinal is persisted as ec_duel_N on the entity. Never reorder or insert entries. */
enum Bestiary {
    GARDEN(BOSS,"樱庭守将","husk","iron_sword",94,.116,2.45,
        line(CLEAVE,THRUST),line(BLOOM,THRUST,CLEAVE)),
    ICE(BOSS,"霜晶猎手","stray","bow",136,.108,5.5,
        line(SHARD,FROST),line(PETALS,FROST,SHARD)),
    SMITH(BOSS,"铸庭监工","vindicator","iron_axe",178,.119,2.6,
        line(FORGE,HAMMER),line(SCORCH,HAMMER,FORGE)),
    MOONSHOT(BOSS,"月白神射","skeleton","bow",220,.115,5.5,
        line(MOON,STAR),line(ECLIPSE,STAR,MOON)),
    CORE(BOSS,"熔心石王","ravager","",290,.128,3.1,
        line(BREAK,QUAKE),line(RIFT,QUAKE,BREAK)),
    SEA(BOSS,"潮汐领主","drowned","trident",332,.127,2.7,
        line(WAVE,TIDE),line(WHIRL,TIDE,WAVE)),
    JUDGE(BOSS,"沙海执刑者","wither_skeleton","golden_sword",402,.146,2.45,
        line(SAND,SCYTHE),line(MIRAGE,SCYTHE,SAND)),
    KING(BOSS,"星蚀之王","ravager","",520,.137,3.1,
        line(NOVA,BREAK,QUAKE),line(AXIS,NIGHT,WHIRL),line(SKY,AXIS,NIGHT,MIRAGE,QUAKE)),

    DUELIST(ELITE,"断锋剑客","vindicator","iron_sword",66,.141,2.35,line(THRUST,CUT),line(CLEAVE,PIKE,CUT)),
    SNIPER(ELITE,"寒星哨卫","stray","bow",62,.117,5.5,line(BOLT,RUNE),line(PETALS,SHARD)),
    CINDER(ELITE,"灰烬行刑官","wither_skeleton","stone_axe",74,.123,2.5,line(FORGE,WARD),line(SCORCH,HAMMER)),
    ORACLE(ELITE,"掠影祭司","husk","blaze_rod",68,.125,4.5,line(STAR,RUNE),line(WHIRL,FROST)),

    BLADE(GUARD,"巡刃","husk","iron_sword",30,.122,2.3,line(CUT,PIKE)),
    ARCHER(GUARD,"长弓","skeleton","bow",23,.097,6.5,line(BOLT)),
    LANCER(GUARD,"戟卫","drowned","trident",33,.130,3.7,line(PIKE,CUT)),
    SEER(GUARD,"咒师","stray","amethyst_shard",25,.099,5.7,line(RUNE)),
    MAUL(GUARD,"锤卫","vindicator","stone_axe",38,.108,2.55,line(WARD,CUT)),
    REAPER(GUARD,"猎镰","wither_skeleton","golden_sword",35,.133,2.4,line(CUT,THRUST)),

    // 18–25: the second boss for each tier. Both final bosses have three phases.
    BROOD(BOSS,"棘冠蛛母","spider","",98,.149,2.6,
        line(WEB,FANGS),line(FANGS,WEB,THRUST)),
    URSA(BOSS,"白霜兽王","polar_bear","",144,.132,3.05,
        line(CLAW,WARD),line(AVALANCHE,CLAW,FROST)),
    KILN(BOSS,"灰烬司炉","blaze","",170,.118,4.5,
        line(CINDERS,BELLOWS),line(BELLOWS,FORGE,CINDERS)),
    MIRROR(BOSS,"镜月巫后","evoker","amethyst_shard",218,.117,5.1,
        line(PRISM,MOON),line(MIRRORS,PRISM,STAR)),
    DUKE(BOSS,"黑曜公爵","piglin_brute","golden_axe",275,.145,2.35,
        line(AXE,THRUST),line(FAULT,AXE,SCORCH)),
    DEEP(BOSS,"深潮祭主","witch","",310,.125,5.2,
        line(RIPPLE,WAVE),line(BRINE,RIPPLE,WHIRL)),
    LION(BOSS,"赤沙狮王","hoglin","",419,.156,2.8,
        line(TUSKS,ROAR),line(ROAR,SAND,TUSKS)),
    WEAVER(BOSS,"虚空织命者","illusioner","bow",503,.139,5.3,
        line(LOOM,SHARD,PRISM),line(MIRRORS,LOOM,BRINE),line(VOID_EYE,LOOM,NOVA,PRISM,SKY)),

    ANVIL(ELITE,"铸铁巨卫","iron_golem","",78,.115,2.7,
        line(WARD,PIKE),line(FAULT,HAMMER,CLAW)),
    RANGER(ELITE,"追猎弩手","pillager","crossbow",64,.124,5.8,
        line(BOLT,SHARD),line(PRISM,MOON,ECLIPSE)),
    BOAR(ELITE,"裂牙战兽","zoglin","",74,.157,2.8,
        line(TUSKS,CUT),line(FANGS,TUSKS,QUAKE)),
    WRAITH(ELITE,"夜幕剑灵","vex","iron_sword",64,.17,2.2,
        line(CLEAVE,RUNE),line(MIRRORS,THRUST,BLOOM)),

    // Hall fighters use single footprints so two enemies can wind up together.
    SPINNER(GUARD,"织网蛛","cave_spider","",22,.158,2.1,line(RUNE,CUT)),
    HOUND(GUARD,"霜牙狼","wolf","",29,.18,2.05,line(CUT,WARD)),
    BOWMAN(GUARD,"游弩手","pillager","crossbow",26,.124,6.4,line(PIKE,BOLT)),
    COAL(GUARD,"炭火灵","blaze","",23,.102,5.3,line(RUNE,BELLOWS)),
    IMP(GUARD,"飞刃鬼","vex","iron_sword",23,.167,1.9,line(PIKE,CUT,WARD)),
    BRASS(GUARD,"铜甲兵","piglin","golden_sword",38,.12,2.55,line(THRUST,CUT)),
    LOST(GUARD,"腐金卫","zombified_piglin","golden_axe",39,.118,2.3,line(WARD,PIKE)),
    MITE(GUARD,"裂隙螨","endermite","",21,.181,1.85,line(WARD,RUNE)),
    BREWER(GUARD,"潮咒婆","witch","",24,.116,5.1,line(RUNE,STAR)),
    BURROW(GUARD,"掘沙虫","silverfish","",22,.176,1.8,line(PIKE,WARD)),
    WARDEN(GUARD,"遗城卫","zombie","stone_sword",36,.111,2.6,line(CUT,WARD,PIKE)),
    HERALD(GUARD,"引星使","evoker","end_rod",28,.117,5.5,line(BOLT,STAR,RUNE)),

    LOCKKEEPER(ELITE,"镇闸统领","vindicator","iron_axe",72,.126,2.55,
        line(PIKE,WARD),line(THRUST,WHIRL,CUT)),
    LUNAR(BOSS,"沉月君主","drowned","trident",176,.115,4.5,
        line(MOON,WHIRL,SURGE),line(ECLIPSE,RUNE,SURGE));

    enum Rank { GUARD, ELITE, BOSS }
    private static final Bestiary[] ALL=values();
    private static final Bestiary[] ORIGINAL={GARDEN,ICE,SMITH,MOONSHOT,CORE,SEA,JUDGE,KING};
    private static final Bestiary[] RIVALS={BROOD,URSA,KILN,MIRROR,DUKE,DEEP,LION,WEAVER};
    private static final Bestiary[] HEAVIES={ANVIL,BOAR};
    private static final Bestiary[] HUNTERS={SNIPER,DUELIST,RANGER,ORACLE,CINDER,WRAITH};
    private static final Bestiary[][][] PACKS={
        {{SPINNER,ARCHER},{BLADE,SPINNER},{WARDEN,BOWMAN}},
        {{HOUND,SEER},{LANCER,HOUND},{HOUND,BOWMAN}},
        {{MAUL,COAL},{BRASS,COAL},{LOST,MAUL}},
        {{IMP,BOWMAN,HERALD},{ARCHER,BLADE,IMP},{SEER,SPINNER,BOWMAN}},
        {{LOST,REAPER},{BRASS,MAUL},{COAL,WARDEN}},
        {{LANCER,BREWER,SPINNER},{WARDEN,LANCER,BREWER},{SEER,BREWER,HOUND}},
        {{BURROW,BRASS,BOWMAN},{REAPER,BLADE,BURROW},{MAUL,LOST,BOWMAN}},
        {{MITE,IMP,HERALD},{REAPER,HERALD,MITE},{LANCER,SEER,IMP}}
    };
    final Rank rank;
    final String label,body,weapon;
    final int base;
    final double speed,stop;
    final Move[][] patterns;
    private static Move[] line(Move... moves){return moves;}
    Bestiary(Rank rank,String label,String body,String weapon,int base,double speed,double stop,Move[]... patterns){
        this.rank=rank;this.label=label;this.body=body;this.weapon=weapon;this.base=base;
        this.speed=speed;this.stop=stop;this.patterns=patterns;
    }
    boolean leader(){return rank!=GUARD;}
    boolean skirmish(){return this==BOWMAN||this==RANGER||this==HERALD||this==BREWER;}
    boolean wide(){return switch(body){
        case "spider","iron_golem","ravager","zoglin","hoglin","polar_bear" -> true;
        default -> false;
    };}
    String title(){return label;}
    static String leaderName(int id){return id>=0&&id<ALL.length&&ALL[id].leader()?ALL[id].label:"";}
    int health(int tier){return base+switch(rank){case BOSS->0;case ELITE->tier*26;case GUARD->tier*6;};}
    int phase(float hp,float maxHp){
        if(maxHp<=0||!leader())return 1;
        if(patterns.length==3)return hp<=maxHp*.30f?3:hp<=maxHp*.65f?2:1;
        return hp<=maxHp*.5f?2:1;
    }
    Move pattern(int phase,int step,boolean surge){
        var moves=patterns[phase-1];
        // The last slot is reserved for the live sluice. Closing it restores the normal rotation.
        if(this==LUNAR)return moves[surge?moves.length-1:floorMod(step,moves.length-1)];
        return moves[floorMod(step,moves.length)];
    }
    Move pursuit(){
        return switch(this){
            case GARDEN,DUELIST,REAPER,BRASS -> THRUST;
            case SMITH,CINDER -> FORGE;
            case CORE -> BREAK;
            case KING -> NOVA;
            case SEA,ORACLE -> WHIRL;
            case JUDGE -> SAND;
            case BLADE,LANCER,LOST,WARDEN -> PIKE;
            case BROOD -> WEB;
            case URSA -> AVALANCHE;
            case KILN -> CINDERS;
            case MIRROR,RANGER -> PRISM;
            case DUKE,ANVIL -> FAULT;
            case DEEP -> RIPPLE;
            case LION,BOAR -> TUSKS;
            case WEAVER -> LOOM;
            case WRAITH -> MIRRORS;
            case MAUL,COAL,SPINNER,IMP,HOUND,MITE,BREWER,BURROW,LOCKKEEPER,LUNAR -> RUNE;
            default -> BOLT;
        };
    }
    // Successive replay pairs rotate which four tiers have new bosses. The second
    // run of each pair always shows the other eight. No frame or preview rolls RNG.
    static Bestiary boss(int tier,int origin,boolean alternate){
        int run=floorDiv(-origin,1024);
        int bit=floorMod(tier+(run/2)*3,8);
        boolean rival=((0b10101001>>>bit)&1)!=0;
        return (rival^((run&1)!=0)^alternate?RIVALS:ORIGINAL)[tier];
    }
    static boolean wideHunt(int tier){return tier==0||tier==1||tier==3;}
    static List<Bestiary> party(int room,int origin,int side){
        Branch role=Branch.at(room,side,origin);
        if(!role.fight()||room%3==1&&side==0)return List.of();
        int tier=room/3,run=floorDiv(-origin,1024);
        return switch(role){
            case BOSS -> List.of(boss(tier,origin,false));
            case HUNT -> {
                // Keep a clear firing lane even on old saves with a narrow west balcony.
                // Every route has at least one of these three open hunt courts.
                int light=0;
                boolean assigned=false;
                for(int n=1;n<=room;n+=3){
                    if(Branch.at(n,-1,origin)!=Branch.HUNT&&Branch.at(n,1,origin)!=Branch.HUNT)continue;
                    boolean heavy=!assigned&&wideHunt(n/3);
                    if(n==room){
                        if(heavy)yield List.of(HEAVIES[floorMod(run+run/2,2)]);
                        yield List.of(HUNTERS[floorMod(3*run+run/2+light,HUNTERS.length)]);
                    }
                    if(heavy)assigned=true;
                    else light++;
                }
                throw new IllegalStateException("Missing hunt");
            }
            default -> List.of(PACKS[tier][floorMod(run,PACKS[tier].length)]);
        };
    }
    // New expeditions occupy twice the old Z span. Keep the paired boss
    // rotation in sync with the guide without changing the physical origin tag.
    static Bestiary mapBoss(Atlas map,int origin,boolean alternate){
        if(Moon.city(map)&&map.tier()==Moon.TIER)return LUNAR;
        return boss(map.tier(),origin/2,alternate);
    }
    // Keep the seeded opening pair/trio, then add a small second line. Every
    // body arrives at the start, so split arrows and ricochets have targets.
    private static final Bestiary[][] DOCK_SUPPORT={
        {MITE},{SPINNER},{BLADE,IMP},{HOUND},{BURROW,BREWER},{IMP},{SEER,MITE},{SPINNER,COAL}
    };
    private static final Bestiary[][] SLUICE_PATROLS={
        {LANCER,BREWER,SPINNER}, {ARCHER,WARDEN,HOUND},
        {LANCER,BREWER,IMP}, {ARCHER,WARDEN,HOUND,SEER},
        {LANCER,BREWER,BURROW,COAL}, {ARCHER,WARDEN,SPINNER,REAPER},
        {LANCER,BREWER,MITE,MAUL}, {ARCHER,WARDEN,IMP,HERALD}
    };
    private static final Bestiary[] ESCORTS={MITE,HOUND,ARCHER,IMP,COAL,LANCER,BURROW,SEER};
    static List<Bestiary> mapParty(Atlas map,int origin,Branch role){
        if(Moon.series(map.seed())){
            int tier=map.tier();
            return switch(role){
                case HALL -> {
                    var patrol=new ArrayList<>(party(tier*3,origin/2,0));
                    Collections.addAll(patrol,DOCK_SUPPORT[tier]);
                    yield List.copyOf(patrol);
                }
                case HUNT -> List.of(SLUICE_PATROLS[tier]);
                case BOSS -> {
                    var chief=mapBoss(map,origin,false);
                    yield switch(tier){
                        case 3 -> List.of(chief,SPINNER);
                        case 5 -> List.of(chief,WARDEN);
                        default -> List.of(chief);
                    };
                }
                default -> List.of();
            };
        }
        if(Moon.city(map))return switch(role){
            case HALL -> List.of(WARDEN,BOWMAN);
            case HUNT -> List.of(LANCER,BREWER);
            case BOSS -> List.of(LUNAR);
            default -> List.of();
        };
        int t=map.tier();
        return switch(role){
            case HALL -> party(t*3,origin/2,0);
            case BOSS -> List.of(mapBoss(map,origin,false));
            case HUNT -> {
                // Assign both broad opponents to spacious arenas only. The other
                // six floors each get one distinct light opponent in a seeded order.
                int skip=floorMod(map.seed(),3),heavy=0,light=0;
                for(int i=0,wide=0;i<=t;i++){
                    if(wideHunt(i)&&wide++!=skip)heavy++;
                    else light++;
                }
                boolean bulky=wideHunt(t)&&(t==3?2:t)!=skip;
                yield List.of(bulky?HEAVIES[floorMod(heavy-1+map.seed()%2,HEAVIES.length)]:
                        HUNTERS[floorMod(light-1+map.seed()%6,HUNTERS.length)]);
            }
            default -> List.of();
        };
    }
    static List<Bestiary> party(Journey run){
        if(run.inEndless())return run.endurance.party(run);
        if(Moon.city(run.atlas())&&Moon.gate(run.node())&&Moon.gates(run.visited())>0
                &&Moon.first(run.visited())!=run.node()){
            if(!run.modern())return List.of(LOCKKEEPER);
            int tier=run.atlas().tier();
            Bestiary captain=tier==Moon.TIER?LOCKKEEPER:HUNTERS[floorMod(run.seed()+tier,HUNTERS.length)];
            return List.of(captain,ESCORTS[tier]);
        }
        return run.atlas()==null?party(run.id(),run.origin,run.side()):mapParty(run.atlas(),run.origin,run.role());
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
        return placed(room,origin,room%3==1?side*Arena.ISLE:0,origin+Arena.center(room),slot,level);
    }
    String placed(int room,int origin,int x,int z,int slot,net.minecraft.server.level.ServerLevel level){
        return placed(room,origin,x,z,slot,level,health(room/3),false);
    }
    String placed(int room,int origin,int x,int z,int slot,net.minecraft.server.level.ServerLevel level,int hp,boolean endless){
        if(leader())z-=2;
        // The gate mouths at z = +/-6 must be clear for either approach.
        // Original hall slots and every legacy formation keep their offsets.
        else switch(slot){
            case 0 -> {x-=3;z-=3;}
            case 1 -> {x+=3;z-=3;}
            case 2 -> {if(room%3==1){x-=3;z+=3;}else z-=6;}
            case 3 -> {if(room%3==1){x+=3;z+=3;}else{x-=5;z++;}}
            case 4 -> {x+=5;z++;}
            default -> throw new IllegalArgumentException("Unexpected guard slot "+slot);
        }
        String mode=endless?"\"ec_endless\",":"";
        String color=leader()?"gold":stop>=5?"aqua":"white";
        String gear=weapon.isEmpty()?"":",HandItems:[{id:\"minecraft:"+weapon+"\",Count:1b},{}],HandDropChances:[0f,0f]";
        String extra=switch(body){
            case "hoglin","piglin","piglin_brute" -> ",IsImmuneToZombification:1b";
            case "iron_golem" -> ",PlayerCreated:0b";
            default -> "";
        };
        // Live vanilla mobs supply the models. All voluntary attacks are telegraphed.
        return "summon minecraft:"+body+" "+(x+.5)+" "+FoeMotion.spawnY(level,room,x,z,wide())+" "+(z+.5)+
            " {NoAI:1b,NoGravity:1b,PersistenceRequired:1b,CanPickUpLoot:0b,DeathLootTable:\"minecraft:empty\","+
            "Tags:["+mode+"\"ec_guard_"+room+"\",\"ec_duel_"+ordinal()+"\",\"ec_run_"+origin+"\"],"+
            "CustomName:'{\"text\":\""+title()+"\",\"color\":\""+color+"\"}',CustomNameVisible:"+(leader()?0:1)+"b,"+
            "Attributes:[{Name:\"minecraft:generic.max_health\",Base:"+hp+"d},"+
            "{Name:\"minecraft:generic.knockback_resistance\",Base:1d}],Health:"+hp+"f"+gear+extra+"}";
    }
}
