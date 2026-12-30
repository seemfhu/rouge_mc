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
    private static final ResourceLocation WATER=new ResourceLocation("embercrypt","water_v2");
    // Seed a separate ledger on server start. Do not touch the old campaign data or generate
    // any terrain until someone enters. Layout 9 is always a water campaign.
    static CompoundTag waterRecord(ServerLevel level){
        return level.m_7654_().m_129897_().m_78044_(WATER);
    }
    static void initialize(ServerLevel level){
        var storage=level.m_7654_().m_129897_();
        if(storage.m_78044_(WATER).m_128451_("layout")==9)return;
        var old=storage.m_78044_(STORE);
        int first=old.m_128441_("room")?Math.min(0,old.m_128451_("origin"))-Atlas.EXPEDITION:0;
        var tag=new CompoundTag();
        tag.m_128405_("layout",9);tag.m_128405_("origin",first);
        storage.m_78046_(WATER,tag);
    }
    Journey startWater(int previous){
        int next;
        do{next=0x82ed0000|java.util.concurrent.ThreadLocalRandom.current().nextInt(65536);}while(next==previous);
        session=Journey.mapped(origin,next,0,0,1,Journey.Phase.READY);
        floor(0);save(0,Journey.Phase.READY);return session;
    }
    private static final Map<String,BlockState> STATES=new HashMap<>();
    private int origin,side;
    private Journey session;
    VaultWorld(ServerLevel level,Journey run){
        this(level,run.origin,run.side());this.session=run;
    }
    private boolean mapped(){return session!=null&&session.atlas()!=null;}
    @Override public int newSeed(){
        return session==null?0:randomSeed();
    }
    private static int randomSeed(){return java.util.concurrent.ThreadLocalRandom.current().nextInt(1,Integer.MAX_VALUE);}
    Journey start(int previousSeed){
        int seed;
        do{seed=randomSeed();}while(seed==previousSeed);
        session=Journey.mapped(origin,seed,0,0,1,Journey.Phase.READY);
        floor(0);save(0,Journey.Phase.READY);
        return session;
    }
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
        int deck=height(mapped()?session.id():atZ(z));
        level.m_7731_(new BlockPos(x,y+deck-Y,z+origin),state(id),2);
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
        if(mapped()){
            var map=session.atlas();
            if(Moon.city(map)){
                cells(MoonCity.build(map));
                cells(MoonCity.seal(map,Moon.SOUTH,true));
                cells(MoonCity.shutters(map,true));
                return;
            }
            for(var node:map.nodes()){
                for(Column c:Arena.chamber(node))settle(c);
            }
            for(Column c:Causeways.build(map))settle(c);
            return;
        }
        room(first);completeFloor(first);
    }
    private void cells(List<Cell> cells){
        for(var b:cells)block(b.x(),b.y(),b.z(),b.block());
    }
    @Override public void district(Journey run,boolean clear){
        cells(MoonCity.seal(run.atlas(),run.node(),!clear));
        if(clear&&run.node()==Moon.SOUTH)cells(MoonCity.entrySeal(run.atlas(),false));
        if(clear&&Moon.gate(run.node())){
            if(Moon.gates(run.visited())==1)cells(MoonCity.shutters(run.atlas(),false));
            run.lifting=run.node();run.plank=0;
            var n=run.current();
            run("execute positioned "+n.x()+" "+(height(n.room())+1)+" "+(n.z()+origin)+
                " run playsound minecraft:block.piston.extend block @a[distance=..42] ~ ~ ~ 0.75 0.65");
        }
    }
    void lift(){
        int gate=session.lifting;
        if(gate<0)return;
        var a=session.atlas();var n=a.node(gate);
        int end=MoonCity.span(a,gate);
        for(int j=0;j<2&&session.plank<end;j++){
            int index=session.plank++;
            cells(MoonCity.segment(a,gate,index));
            int x=n.x()+Integer.signum(-n.x())*(11+index);
            level.m_8767_(net.minecraft.core.particles.ParticleTypes.f_123804_,x+.5,
                height(n.room())+2.2,origin+n.z()+.5,6,.25,.3,1.25,.035);
        }
        if(session.plank==end){session.lifting=-1;chime(n.room());}
    }
    // A load during the sub-second lift finishes it idempotently. Restoring a
    // district must never re-run the basin generator or reset personal rewards.
    private void restoreCity(){
        Atlas a=session.atlas();
        for(int g:new int[]{Moon.WEST,Moon.EAST})if(Moon.cleared(session.visited(),g))
            for(int i=0;i<MoonCity.span(a,g);i++)cells(MoonCity.segment(a,g,i));
        for(int n:new int[]{Moon.SOUTH,Moon.WEST,Moon.EAST,Moon.BOSS})
            cells(MoonCity.seal(a,n,n==session.node()&&session.phase()!=Journey.Phase.OPEN&&session.phase()!=Journey.Phase.COMPLETE));
        if(Moon.gates(session.visited())==0)cells(MoonCity.shutters(a,true));
        if(MoonCity.hasEntry(a)){
            // Repair only the small extension in an existing first-floor save.
            cells(MoonCity.entry(a));
            if(session.node()==Moon.SOUTH&&session.phase()==Journey.Phase.COMBAT)
                cells(MoonCity.entrySeal(a,true));
        }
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
    // Containers are visual landmarks only. Rewards come from the personal run ledger.
    public void finish(int id){}
    private void archway(Atlas.Node n,int offset,boolean open){
        for(int i=-1;i<=1;i++)for(int y=1;y<=3;y++)
            block(n.x()+i,Y+y,n.z()+offset,open?"air":"purple_stained_glass");
    }
    @Override public void doors(Atlas.Node from,int selected){
        if(selected<0)archway(from,-9,true);
        for(int index:from.exits())archway(session.atlas().node(index),9,selected<0||selected==index);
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
    public void visit(int id,boolean arrive){
        if(mapped()&&session.modern())return;
        Branch role=mapped()?session.role():Branch.at(id,side,origin);
        if(role.fight())return;
        int x=mapped()?session.x()+2:Visitor.x(side),y=height(id)+1,z=mapped()?origin+session.z()+1:Visitor.z(id,origin);
        var area=new net.minecraft.world.phys.AABB(x-16,y-4,z-16,x+17,y+5,z+17);
        boolean found=false;
        for(var m:level.m_45976_(net.minecraft.world.entity.Mob.class,area)){
            var tags=m.m_19880_();
            if(!tags.contains("ec_visitor_"+id)||!tags.contains("ec_run_"+origin))continue;
            if(!arrive||found)m.m_146870_();
            found=true;
        }
        if(!arrive||found)return;
        var support=Ground.read(level,x,y-1,z);
        if(support.walkable())run(Visitor.at(role).placed(id,origin,x,z,support.rise()));
    }
    public void spawn(int id){
        if(mapped()&&session.atEntry())cells(MoonCity.entrySeal(session.atlas(),true));
        int slot=0;
        if(mapped()){
            for(var kind:Bestiary.party(session)){
                String cmd=session.inEndless()
                    ?kind.placed(id,origin,session.x(),origin+session.z(),slot++,level,session.endurance.base(kind),true)
                    :kind.placed(id,origin,session.x(),origin+session.z(),slot++,level);
                if(Moon.city(session.atlas()))cmd=cmd.replace("Tags:[","Tags:[\"ec_node_"+session.node()+"\",");
                run(cmd);
            }
            return;
        }
        for(var kind:Bestiary.party(id,origin,side))run(kind.summon(id,origin,side,slot++,level));
    }
    void cue(net.minecraft.world.entity.Mob m,String sound,double pitch){
        run("execute positioned "+m.m_20185_()+" "+m.m_20186_()+" "+m.m_20189_()
            +" run playsound minecraft:"+sound+" hostile @a[distance=..28] ~ ~ ~ 0.85 "+pitch);
    }
    public boolean alive(int room){
        String site=mapped()&&Moon.city(session.atlas())?",tag=ec_node_"+session.node()+",tag=ec_run_"+origin:"";
        return run("execute positioned "+(mapped()?session.x():side*ISLE)+" "+(height(room)+1)+" "+(origin+(mapped()?session.z():center(room)))+" if entity @e[tag=ec_guard_"+room+site+",distance=..32,limit=1]")>0;
    }
    public void message(String s){
        for(var p:level.m_6907_())EmberCrypt.tip(p,s);
    }
    public void chime(int id){
        run("execute positioned "+(mapped()?session.x():side*ISLE)+" "+(height(id)+2)+" "+(origin+(mapped()?session.z():center(id))-8)+" run playsound minecraft:block.amethyst_block.chime master @a[distance=..36] ~ ~ ~ 1.3 0.85");
    }
    public void save(int id,Journey.Phase phase){
        var tag=new CompoundTag();
        if(mapped()){
            tag.m_128405_("seed",session.seed());tag.m_128405_("node",session.node());
            tag.m_128405_("visited",session.visited());
        }
        tag.m_128405_("layout",mapped()?(Moon.city(session.atlas())?8:7):6);tag.m_128405_("side",id%3==1?side:0);
        tag.m_128405_("origin",origin);tag.m_128405_("room",id);tag.m_128405_("phase",phase.ordinal());
        boolean water=mapped()&&session.modern();
        if(water){
            tag.m_128405_("layout",9);
            tag.m_128405_("defeated",session.defeated?1:0);
            session.endurance.save(tag);
        }
        level.m_7654_().m_129897_().m_78046_(water?WATER:STORE,tag);
    }
    public Journey restore(){
        NumberRules.ensure();
        var storage=level.m_7654_().m_129897_();
        var tag=storage.m_78044_(WATER);
        if(tag.m_128451_("layout")!=9)tag=storage.m_78044_(STORE);
        if(!tag.m_128441_("room")){
            if(tag.m_128451_("layout")!=9)return start(0);
            origin=tag.m_128451_("origin");return startWater(0);
        }
        origin=tag.m_128451_("origin");
        int id=Math.max(0,Math.min(COUNT-1,tag.m_128451_("room")));
        var modes=Journey.Phase.values();
        Journey.Phase mode=modes[Math.floorMod(tag.m_128451_("phase"),modes.length)];
        int layout=tag.m_128451_("layout");
        if(layout==7||layout==8||layout==9){
            int seed=tag.m_128451_("seed"),at=tag.m_128451_("node"),seen=tag.m_128451_("visited");
            var graph=Atlas.generate(seed,id/3);
            if((layout>=8)!=Moon.city(graph)||layout==9&&!Moon.series(seed)||seed==0||at<0||at>=graph.nodes().size()||graph.node(at).room()!=id)
                throw new IllegalStateException("EmberCrypt: invalid expedition map. Restore the saved world backup.");
            session=Journey.mapped(origin,seed,id/3,at,seen,mode);
            if(layout==9)session.endurance.restore(session,tag);
            session.defeated=layout==9&&mode!=Journey.Phase.COMPLETE&&session.endless()==0&&tag.m_128451_("defeated")==1;
            if(layout>=8&&!session.defeated)restoreCity();
            return session;
        }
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
