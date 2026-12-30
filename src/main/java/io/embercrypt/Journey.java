package io.embercrypt;

import static io.embercrypt.Arena.*;

/** Eight independent tiers. One room from each pair can be activated in a run. */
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
        default void visit(int room,boolean arrive){}
    }
    final Encounter encounter=new Encounter();
    private int room,age,side;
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
    public int x(){return side*ISLE;}
    public boolean pending(){return room%3==1&&side==0;}
    public Branch role(){return Branch.at(room,side,origin);}
    public int checkpoint(){return room;}
    public Phase phase(){return phase;}
    public boolean select(Port port,int direction){
        if(!pending()||phase!=Phase.READY||Math.abs(direction)!=1)return false;
        side=direction;port.select(room,side);port.save(room,phase);
        port.message("§6"+role().title+"  §f"+role().info);
        return true;
    }
    private void switchTo(Phase p,Port world){
        encounter.reset();age=0;phase=p;world.save(room,p);
    }
    public void tick(Port world,boolean inside,boolean atDoor){
        switch(phase){
            case READY -> {
                if(inside&&!pending()){
                    if(role().fight()){
                        world.spawn(room);
                        world.message(room==0?"§6避开红区  §f警示线变白时即将命中  ·  走到区外或躲到柱后":
                            title(room)+"  §f"+(room%3==0?"前厅守卫":Bestiary.party(room,origin,side).get(0).title())+"已现身");
                        switchTo(Phase.COMBAT,world);
                    }else{
                        world.visit(room,true);world.chime(room);switchTo(Phase.OPEN,world);
                    }
                }
            }
            case COMBAT -> {
                if(age>=10&&age%5==0&&inside&&!world.alive(room)){
                    world.chime(room);
                    if(room==COUNT-1){
                        world.message("§6终庭首领已败！  §f/ember again 再来一局，/ember leave 返回");
                        switchTo(Phase.COMPLETE,world);
                    }else{
                        world.message(room%3==0?"§6前厅已清空  §f选择第二间，踏入门厅后锁定路线":
                            room%3==2?"§6本层已清空  §f选择秘宝，踏上升降台":"§6精英已败  §f领取额外秘宝");
                        switchTo(Phase.OPEN,world);
                    }
                }
            }
            // RISE is reserved for pre-0.7 saves. No new session writes it.
            case OPEN, RISE -> {
                if((atDoor||phase==Phase.RISE)&&room<COUNT-1){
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
