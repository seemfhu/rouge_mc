package io.embercrypt;

import static io.embercrypt.Arena.*;
import java.util.*;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;

/** Forge 47 runtime (SRG) names are used directly. No game classes are distributed. */
final class VaultWorld implements Journey.Port {
    private final ServerLevel level;
    private final CommandSourceStack source;
    private static final ResourceLocation STORE=new ResourceLocation("embercrypt","expedition");
    private static final Map<String,BlockState> STATES=new HashMap<>();
    private int origin,side;
    VaultWorld(ServerLevel level,int origin,int side){
        this(level,origin);this.side=side;
    }
    VaultWorld(ServerLevel level){this(level,0);}
    VaultWorld(ServerLevel level,int origin){
        this.origin=origin;
        this.level=level;
        source=level.m_7654_().m_129893_().m_81327_(level).m_81324_();
    }
    int run(String cmd){
        return level.m_7654_().m_129892_().m_230957_(source,cmd);
    }
    private static BlockState state(String s){
        return STATES.computeIfAbsent(s,key->{
            if(key.startsWith(Atelier.NS))return VaultBlocks.state(key);
            boolean hang=key.equals("pendant");
            BlockState b=BuiltInRegistries.f_256975_.m_7745_(new ResourceLocation("minecraft",hang?"lantern":key)).m_49966_();
            if(hang)return b.m_61124_(net.minecraft.world.level.block.state.properties.BlockStateProperties.f_61435_,true);
            if(key.endsWith("_leaves"))return b.m_61124_(net.minecraft.world.level.block.state.properties.BlockStateProperties.f_61447_,true);
            return b;
        });
    }
    private void block(int x,int y,int z,String id){
        level.m_7731_(new BlockPos(x,y+height(atZ(z))-Y,z+origin),state(id),2);
    }
    /** Opt-in upgrade of only the four 7x7 deck centres. Skip edited or absent
     * blocks, inventories, boundaries, generated lights and every other Y level.
     * Registry block states are canonical and the old mosaic only used defaults. */
    int relight(int room){
        int changed=0,first=room-room%3;
        for(int id=first;id<first+3;id++){
            for(int dir:id%3==1?new int[]{-1,1}:new int[]{0}){
                Branch role=Branch.at(id,dir,origin);
                for(int x=-3;x<=3;x++)for(int z=-3;z<=3;z++){
                    String original=Arena.originalCourt(id,role,x,z);
                    String target=Atelier.court(id,role,x,z,original);
                    if(!target.startsWith(Atelier.NS))continue;
                    BlockPos spot=new BlockPos(dir*ISLE+x,height(id),origin+center(id)+z);
                    var existing=level.m_8055_(spot);
                    if(existing.m_60795_()||existing!=state(original)||level.m_7702_(spot)!=null)continue;
                    if(level.m_7731_(spot,state(target),2))changed++;
                }
            }
        }
        return changed;
    }
    public void settle(Column c){
        for(Cell b:c.blocks())if(!b.block().equals("pendant"))block(b.x(),b.y(),b.z(),b.block());
        for(Cell b:c.blocks())if(b.block().equals("pendant"))block(b.x(),b.y(),b.z(),b.block());
    }
    // Both wings, their treasure islands and the boss room exist before the first fight.
    // Only gates change when traversing a tier. Never restock an already built room.
    public void floor(int first){
        if(first<0||first>=COUNT||first%3!=0)throw new IllegalArgumentException("Expected tier entrance");
        room(first);completeFloor(first);
    }
    private void completeFloor(int built){
        for(int n=built;n%3!=2;n++){
            for(Column c:Arena.bridge(n))settle(c);
            room(n+1);
        }
    }
    private void room(int id){
        for(Column c:Arena.room(id,origin))settle(c);
        finish(id);
    }
    public void finish(int id){
        String[] contents=id==0?
            new String[]{"iron_sword 1","iron_axe 1","bow 1","arrow 48","shield 1","iron_chestplate 1","bread 12"}:
            new String[]{"bread 4","gold_ingot 2","arrow 12",id%3==2?"golden_apple 1":"cooked_beef 2"};
        if(id%3==1){
            for(int i:new int[]{-1,1})stock(i*ISLE-3,center(id)+5,contents);
        }else stock(-3,center(id)+5,contents);
        if(id%3!=0){
            String[] prizes={"iron_boots","experience_bottle","iron_leggings","golden_carrot","iron_helmet","diamond_sword",
                "experience_bottle","golden_apple","diamond_boots","emerald","diamond_helmet","diamond_leggings","diamond_chestplate","enchanted_golden_apple",
                "amethyst_shard","diamond_axe","golden_apple","prismarine_crystals","diamond","golden_carrot",
                "emerald","diamond_sword","enchanted_golden_apple"};
            stock(ISLE,center(id-1)-16,new String[]{prizes[id-1]+" 1","gold_ingot 3","cooked_beef 3"});
        }
    }
    private void stock(int x,int z,String[] contents){
        for(int i=0;i<contents.length;i++)
            run("item replace block "+x+" "+(height(atZ(z))+1)+" "+(z+origin)+" container."+i+" with minecraft:"+contents[i]);
    }
    public void select(int id,int chosen){
        side=chosen;
        for(int dx=-1;dx<=1;dx++)for(int h=1;h<=3;h++)
            block(-side*ISLE+dx,Y+h,center(id)+9,"purple_stained_glass");
    }
    public void seal(int id,boolean open){
        for(int gate=-1;gate<=1;gate++){
            if(id%3!=0&&gate!=0)continue;
            int x=gate*9+(id%3==1?side*ISLE:0),z=center(id)+arch(gate);
            for(int i=-1;i<=1;i++)for(int y=1;y<=3;y++)
                block(x+(gate==0?i:0),Y+y,z+(gate==0?0:i),open?"air":"purple_stained_glass");
            block(x,Y+4,z,open?hue(gate):"amethyst_block");
        }
    }
    public void spawn(int id){
        int z=origin+center(id);
        int[][] slots={{-3,-3},{3,-3},{0,-6},{-6,0},{6,0},{0,-2}};
        String[] roster={"zombie","stray","husk","skeleton","wither_skeleton","drowned","husk","wither_skeleton"};
        String[] leaders={"husk","stray","vindicator","skeleton","ravager","drowned","wither_skeleton","ravager"};
        String[] names={"樱庭守将","霜晶猎手","铸庭监工","月白神射","熔心石王","潮汐领主","沙海执刑者","星蚀之王"};
        int tier=id/3;
        boolean finale=id==COUNT-1;
        boolean hunt=id%3==1;
        int count=Math.min(slots.length,finale?5:id==14?3:hunt?3+id/6:2+id/4);
        int x=id%3==1?side*ISLE:0;
        for(int i=0;i<count;i++){
            boolean boss=i==0&&(id%3==2||hunt);
            String type=boss?(hunt?"vindicator":leaders[tier]):i==0||i==3?roster[tier]:i==2&&id>4?"skeleton":"zombie";
            int health=hunt?36+id*2:finale?225:48+id*3+tier*tier*3;
            String name=hunt?"巡猎者":names[tier];
            String extra=boss?",CustomName:'{\"text\":\""+name+"\",\"color\":\"gold\"}',CustomNameVisible:1b,Attributes:[{Name:\"minecraft:generic.max_health\",Base:"+health+"d}],Health:"+health+"f":"";
            if(type.equals("skeleton")||type.equals("stray"))extra+=",HandItems:[{id:\"minecraft:bow\",Count:1b},{}]";
            if(type.equals("wither_skeleton"))extra+=",HandItems:[{id:\"minecraft:stone_sword\",Count:1b},{}]";
            if(type.equals("vindicator"))extra+=",HandItems:[{id:\"minecraft:iron_axe\",Count:1b},{}]";
            if(type.equals("drowned"))extra+=",HandItems:[{id:\"minecraft:iron_sword\",Count:1b},{}]";
            run("summon minecraft:"+type+" "+(x+slots[i][0]+.5)+" "+(height(id)+1)+" "+(z+slots[i][1]+.5)+
                " {PersistenceRequired:1b,CanPickUpLoot:0b,Tags:[\"ec_guard_"+id+"\"]"+extra+"}");
        }
    }
    public boolean alive(int room){
        return run("execute positioned "+(side*ISLE)+" "+(height(room)+1)+" "+(origin+center(room))+" if entity @e[tag=ec_guard_"+room+",distance=..32,limit=1]")>0;
    }
    public void message(String s){
        for(var p:level.m_6907_())EmberCrypt.tip(p,s);
    }
    public void chime(int id){
        run("execute positioned "+(side*ISLE)+" "+(height(id)+2)+" "+(origin+center(id)-8)+" run playsound minecraft:block.amethyst_block.chime master @a[distance=..36] ~ ~ ~ 1.3 0.85");
    }
    public void save(int id,Journey.Phase phase){
        var tag=new CompoundTag();
        tag.m_128405_("layout",6);tag.m_128405_("side",id%3==1?side:0);
        tag.m_128405_("origin",origin);tag.m_128405_("room",id);tag.m_128405_("phase",phase.ordinal());
        level.m_7654_().m_129897_().m_78046_(STORE,tag);
    }
    public Journey restore(){
        NumberRules.ensure();
        var tag=level.m_7654_().m_129897_().m_78044_(STORE);
        if(!tag.m_128441_("room")){
            floor(0);save(0,Journey.Phase.READY);
            return new Journey(0,Journey.Phase.READY);
        }
        origin=tag.m_128451_("origin");
        int id=Math.max(0,Math.min(COUNT-1,tag.m_128451_("room")));
        var modes=Journey.Phase.values();
        Journey.Phase mode=modes[Math.floorMod(tag.m_128451_("phase"),modes.length)];
        int layout=tag.m_128451_("layout");
        // The former last boss is now the fifth gate. Keep the arena, rewards and position.
        boolean extend=layout<6&&id==14&&mode==Journey.Phase.COMPLETE;
        if(extend)mode=Journey.Phase.OPEN;
        if(layout<4){
            level.m_7654_().m_129897_().m_78046_(new ResourceLocation("embercrypt","pre_fork_route"),tag);
            origin-=512;
            if(mode==Journey.Phase.RISE&&id<COUNT-1){id++;mode=Journey.Phase.READY;}
            if(mode==Journey.Phase.COMBAT)mode=Journey.Phase.READY;
            int first=id-id%3;
            floor(first);
            if(id>first)seal(first,true);
            if(id>first+1||id%3==1&&mode==Journey.Phase.OPEN){
                select(first+1,-1);
                if(id>first+1){seal(first+1,true);side=0;}
            }
            save(id,mode);
        }else{
            side=id%3==1?Integer.signum(tag.m_128451_("side")):0;
            if(layout==4||mode==Journey.Phase.RISE){
                removeRemnants();
                if(layout==4)completeFloor(id);
                if(mode==Journey.Phase.RISE&&id<COUNT-1){
                    if(id%3==2)floor(id+1);
                    else seal(id,true);
                    side=0;id++;mode=Journey.Phase.READY;
                }
                save(id,mode);
            }
        }
        if(layout>=4&&layout<6)save(id,mode);
        return new Journey(id,mode,origin,side);
    }
    public void removeRemnants(){
        run("kill @e[type=minecraft:block_display,tag=ec_rise,distance=0..]");
    }
    public void ensureLanding(int id,int x,int z){
        BlockPos pad=new BlockPos(x,height(id),z+origin);
        if(level.m_8055_(pad).m_60795_())block(x,Y,z,"stone_bricks");
    }
}
