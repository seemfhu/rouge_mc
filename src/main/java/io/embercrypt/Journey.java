package io.embercrypt;

import java.util.*;
import static io.embercrypt.Arena.*;

/** Five independent tiers. One room from each pair can be activated in a run. */
public final class Journey {
    public enum Phase { READY, COMBAT, OPEN, RISE, COMPLETE }
    public interface Port {
        void room(int id);
        void spawn(int id);
        boolean alive(int id);
        void seal(int id,boolean open);
        void show(Column c);
        void fly(int group);
        void settle(Column c);
        void remove(int group);
        void finish(int id);
        void save(int room,Phase phase);
        void message(String text);
        void chime(int id);
        default void select(int room,int side){}
    }
    public static final int HOLD=3, ANIMATE=10, LAND=HOLD+ANIMATE+2, OPEN_AT=LAND+9;
    private int room,age,side;
    public final int origin;
    private Phase phase;
    private Map<Integer,List<Column>> waves=new HashMap<>();
    private int last;
    public Journey(int room,Phase phase){this(room,phase,0);}
    public Journey(int room,Phase phase,int origin){this(room,phase,origin,0);}
    public Journey(int room,Phase phase,int origin,int side){
        this.origin=origin;this.room=Math.max(0,Math.min(COUNT-1,room));this.phase=phase;
        this.side=room%3==1?Integer.signum(side):0;
        if(phase==Phase.RISE&&room<COUNT-1)prepare();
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
    private void prepare(){
        last=0;waves.clear();
        for(Column c:Arena.transition(room,origin)){
            waves.computeIfAbsent(c.launch(),k->new ArrayList<>()).add(c);
            last=Math.max(last,c.launch());
        }
    }
    private void switchTo(Phase p,Port world){age=0;phase=p;world.save(room,p);}
    public void tick(Port world,boolean inside,boolean atDoor){
        switch(phase){
            case READY -> {
                if(inside&&!pending()){
                    if(role().fight()){
                        world.spawn(room);
                        world.message(title(room)+"  §f"+role().title+"守卫已现身");
                        switchTo(Phase.COMBAT,world);
                    }else{
                        world.chime(room);switchTo(Phase.OPEN,world);
                    }
                }
            }
            case COMBAT -> {
                if(age>=40&&age%10==0&&inside&&!world.alive(room)){
                    world.chime(room);
                    if(room==COUNT-1){
                        world.message("§6熔心石王已败！  §f/ember again 再来一局，/ember leave 返回");
                        switchTo(Phase.COMPLETE,world);
                    }else{
                        world.message(room%3==0?"§6前厅已清空  §f选择第二间，踏入门厅后锁定路线":
                            room%3==2?"§6本层已清空  §f选择秘宝，踏上升降台":"§6精英已败  §f领取额外秘宝");
                        switchTo(Phase.OPEN,world);
                    }
                }
            }
            case OPEN -> {
                if(atDoor){
                    prepare();world.message(room%3==2?"§b下一层正在升起":"§b虚空浮桥正在升起");
                    switchTo(Phase.RISE,world);return;
                }
            }
            case RISE -> {
                for(Column c:waves.getOrDefault(age,List.of()))world.show(c);
                if(waves.containsKey(age-HOLD))world.fly(age-HOLD);
                if(waves.containsKey(age-LAND)){
                    int group=age-LAND;
                    for(Column c:waves.get(group))world.settle(c);
                    world.remove(group);
                }
                if(age==OPEN_AT&&room%3!=2){world.seal(room,true);world.chime(room);}
                if(age>last+LAND){
                    world.finish(room+1);room++;side=0;waves.clear();
                    world.message("§6"+title(room)+(pending()?"  §f选择一侧的门厅":"   §f走入大厅开始挑战"));
                    switchTo(Phase.READY,world);
                }
            }
            case COMPLETE -> {return;}
        }
        age++;
    }
}
