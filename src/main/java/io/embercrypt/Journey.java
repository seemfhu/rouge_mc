package io.embercrypt;

import static io.embercrypt.Arena.*;

/** Committed path through a seeded floor. The legacy fork remains for pre-atlas saves. */
public final class Journey {
    public enum Phase { READY, COMBAT, OPEN, RISE, COMPLETE }
    public interface Port {
        void floor(int first);
        void spawn(int id);
        boolean alive(int id);
        void seal(int id,boolean open);
        void save(int room,Phase phase);
        void message(String text);
        void chime(int id);
        default void select(int room,int side){}
        default void doors(Atlas.Node from,int selected){}
        default int newSeed(){return 0;}
        default void visit(int room,boolean arrive){}
        default void district(Journey run,boolean clear){}
    }
    final Encounter encounter=new Encounter();
    final Endless endurance=new Endless();
    boolean atEntry(){return room==0&&node==Moon.SOUTH&&phase==Phase.READY&&MoonCity.hasEntry(plan);}
    public int endless(){return endurance.floor();}
    public boolean inEndless(){return endless()>0&&phase!=Phase.COMPLETE;}
    public int endlessCleared(){return Math.max(0,endless()-1);}
    private int room,age,side;
    private Atlas plan;
    private int node,visited;
    int lifting=-1,plank;
    final MoonParty travel=new MoonParty();
    private boolean released;
    private java.util.List<Causeways.Bonus> bonuses=java.util.List.of();
    public Atlas atlas(){return plan;}
    boolean defeated;
    boolean modern(){return Moon.series(seed());}
    public int seed(){return plan==null?0:plan.seed();}
    public int node(){return node;}
    public int visited(){return visited;}
    public Atlas.Node current(){return plan.node(node);}
    public int z(){return plan==null?center(room):current().z();}
    java.util.List<Causeways.Bonus> bonuses(){return bonuses;}
    private void install(Atlas map,int at,int seen){
        plan=map;lifting=-1;travel.reset();node=at;visited=seen|(1<<at);
        room=current().room();side=0;released=false;
        bonuses=Moon.city(map)?java.util.List.of():Causeways.bonuses(map);
    }
    static Journey mapped(int origin,int seed,int tier,int at,int seen,Phase phase){
        Journey run=new Journey(tier*3,phase,origin);
        run.install(Atlas.generate(seed,tier),at,seen);
        return run;
    }
    // A cleared district is a checkpoint, never another spawn. Walking into a
    // new district is validated on the server, independently of the minimap.
    private boolean district(Port port,double px,double pz){
        if(phase!=Phase.OPEN||node==Moon.BOSS||!Moon.cleared(visited,node))return false;
        for(var dest:plan.nodes()){
            int target=dest.index();
            if(target==node||!Moon.within(dest,px,pz)||Moon.route(plan,node,target,visited).isEmpty())continue;
            if(!role().fight())port.visit(room,false);
            node=target;room=dest.room();visited|=1<<node;
            if(Moon.cleared(visited,node)){
                if(!role().fight())port.visit(room,true);
                switchTo(Phase.OPEN,port);
            }else if(!role().fight()){
                port.visit(room,true);port.chime(room);
                visited=Moon.mark(visited,node);switchTo(Phase.OPEN,port);
            }else{
                switchTo(Phase.READY,port);
                port.district(this,false);
            }
            return true;
        }
        return false;
    }
    /** Unlock only successors of the current node. Anyone can choose by entering.
     * No client packet can set a node, skip a row, or grant a reward. */
    boolean arrive(Port port,double px,double pz){
        if(Moon.city(plan))return district(port,px,pz);
        if(plan==null||phase!=Phase.OPEN||current().exits().isEmpty())return false;
        if(!released){port.doors(current(),-1);released=true;}
        for(int index:current().exits()){
            var next=plan.node(index);
            double dz=pz-next.z();
            if(Math.abs(px-next.x())>7.9||dz>7.7||dz< -8.8)continue;
            if(!role().fight())port.visit(room,false);
            port.doors(current(),index);
            node=index;room=next.room();visited|=1<<node;released=false;
            switchTo(Phase.READY,port);
            port.message("§6"+role().title+"  §f"+role().info);
            return true;
        }
        return false;
    }
    public final int origin;
    private Phase phase;
    public Journey(int room,Phase phase){this(room,phase,0);}
    public Journey(int room,Phase phase,int origin){this(room,phase,origin,0);}
    public Journey(int room,Phase phase,int origin,int side){
        this.origin=origin;this.room=Math.max(0,Math.min(COUNT-1,room));this.phase=phase;
        this.side=room%3==1?Integer.signum(side):0;
    }
    public int id(){return room;}
    public int side(){return side;}
    public int x(){return plan==null?side*ISLE:current().x();}
    public boolean pending(){return plan==null&&room%3==1&&side==0;}
    public Branch role(){return plan==null?Branch.at(room,side,origin):current().role();}
    public String title(){
        if(endless()>0)return "无尽挑战  ·  第 "+endless()+" 层  ·  湖心王庭";
        if(Moon.city(plan))return "第 "+(plan.tier()+1)+" 层  ·  沉月水城  ·  "+Moon.name(node);
        return plan==null?Arena.title(room):"第 "+(plan.tier()+1)+" 层  ·  "+theme(plan.tier())+
                "  ·  "+(current().row()+1)+" / "+plan.rows();
    }
    public int checkpoint(){return room;}
    public Phase phase(){return phase;}
    public boolean select(Port port,int direction){
        if(!pending()||phase!=Phase.READY||Math.abs(direction)!=1)return false;
        side=direction;port.select(room,side);port.save(room,phase);
        port.message("§6"+role().title+"  §f"+role().info);
        return true;
    }
    void switchTo(Phase p,Port world){
        encounter.reset();age=0;phase=p;world.save(room,p);
    }
    public void tick(Port world,boolean inside,boolean atDoor){
        if(inEndless()){
            endurance.tick(this,world,inside,age++);
            return;
        }
        switch(phase){
            case READY -> {
                if(inside&&!pending()){
                    if(role().fight()){
                        world.spawn(room);
                        world.message(room==0?"§6避开红区  §f警示线变白时即将命中  ·  走到区外或躲到柱后":
                            title()+"  §f"+(room%3==0?"前厅守卫":Bestiary.party(this).get(0).title())+"已现身");
                        switchTo(Phase.COMBAT,world);
                    }else{
                        world.visit(room,true);world.chime(room);switchTo(Phase.OPEN,world);
                    }
                }
            }
            case COMBAT -> {
                if(age>=10&&age%5==0&&inside&&!world.alive(room)){
                    world.chime(room);
                    if(Moon.city(plan)){
                        visited=Moon.mark(visited,node);
                        if(modern()&&room==COUNT-1){
                            // A fallen member blocks new entries, not the survivors' victory.
                            defeated=false;
                            switchTo(Phase.COMPLETE,world);world.district(this,true);return;
                        }
                        switchTo(Phase.OPEN,world);
                        world.district(this,true);
                        if(!modern())world.message(switch(node){
                            case Moon.SOUTH -> "§b沉月水城  §f沿东西两岸探索，开启任意一闸可入王庭";
                            case Moon.BOSS -> Moon.gates(visited)==1?"§6单闸制胜  §f额外 12 金币 · 领取秘宝后升层":"§b湖心归静  §f领取秘宝后升层";
                            default -> Moon.gates(visited)==1?"§b石桥升起  §f保留潮汐可获 12 金，也可再开一闸消潮":"§b两闸齐开  §f潮汐已封印，前往湖心王庭";
                        });
                    }else if(room==COUNT-1){
                        world.message("§6终庭首领已败！  §f/ember again 再来一局，/ember leave 返回");
                        switchTo(Phase.COMPLETE,world);
                    }else{
                        world.message(plan!=null&&room%3==0?"§6前厅已清空  §f领取奖励后选择路线，进入下一间时锁定":room%3==0?"§6前厅已清空  §f选择第二间，踏入门厅后锁定路线":
                            room%3==2?"§6本层已清空  §f领完奖励后前往升降台":"§6精英已败  §f领取额外秘宝");
                        switchTo(Phase.OPEN,world);
                    }
                }
            }
            // RISE is reserved for pre-0.7 saves. No new session writes it.
            case OPEN, RISE -> {
                if(plan!=null&&room%3!=2)return;
                if((atDoor||phase==Phase.RISE)&&room<COUNT-1){
                    if(room%3==2){
                        int nextSeed=plan==null?world.newSeed():seed();
                        if(nextSeed!=0){
                            int tier=room/3+1;
                            int key=modern()?nextSeed:tier==Moon.TIER?Moon.seed(nextSeed):Math.abs(nextSeed);
                            install(Atlas.generate(key,tier),0,1);
                            world.floor(room);world.chime(room);
                            switchTo(Phase.READY,world);return;
                        }
                    }
                    if(!role().fight())world.visit(room,false);
                    if(room%3==2)world.floor(room+1);
                    else world.seal(room,true);
                    world.chime(room);
                    room++;side=0;
                    switchTo(Phase.READY,world);
                }
            }
            case COMPLETE -> {return;}
        }
        age++;
    }
}
