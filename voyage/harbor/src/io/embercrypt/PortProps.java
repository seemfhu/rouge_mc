package io.embercrypt;

import java.util.*;
import java.math.BigDecimal;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import static io.embercrypt.PortPlan.*;

/** Vanilla display entities and marker stands only. No AI, loot, collision,
 * containers or clients having to download a resource pack. Instantiate a
 * site when it enters the party's vicinity, not once per player/frame. */
final class PortProps {
    final PortPlan plan;
    final String group;
    private final int[] showing=new int[9];
    boolean found,dockBox;
    // Runs advance by -2048 Z. Brigadier doesn't accept scientific
    // notation even if the campaign has crossed the ten-million mark.
    private static String coord(double v){return BigDecimal.valueOf(v).toPlainString();}
    private boolean passage;
    private int check;
    PortProps(PortPlan p,int origin){
        plan=p;group="ec_port_"+Integer.toUnsignedString(origin,36);
        Arrays.fill(showing,-1);
    }
    private void discard(ServerLevel level,String tag,int x,int z,int radius){
        // Direct discard never invokes a death handler or drops display gear.
        var bounds=new AABB(x-radius,plan.level-3,z-radius,x+radius+1,plan.level+5,z+radius+1);
        for(var e:level.m_45976_(Entity.class,bounds))if(e.m_19880_().contains(tag))e.m_146870_();
    }
    void clear(ServerLevel level){
        discard(level,group,0,plan.base,64);
        Arrays.fill(showing,-1);
    }
    void update(ServerLevel level,VaultWorld w,List<ServerPlayer> team,boolean market,boolean koi,boolean fighting){
        if(check-->0)return;
        check=5;
        for(int i=1;i<=8;i++){
            Spot t=plan.spots[i];
            boolean close=false;
            double range=showing[i]>0?32:23;
            for(var p:team){
                if(t.propDistance(p.m_20185_(),p.m_20189_())<=range*range){close=true;break;}
            }
            if(!close&&showing[i]<1)continue;
            if(i==1&&market&&close&&!passage){
                String row=plan.gateX+" "+plan.level+" ";
                w.run("fill "+row+plan.gateZ+" "+row+(plan.gateZ+1)+" minecraft:air replace minecraft:dark_oak_planks");
                passage=true;
            }
            int kind=close?1:0;
            if(i==1&&(!market||plan.dock==0||dockBox))kind=0;
            if(i==4||i==5){
                kind=close&&plan.hidden==i&&!found?1:0;
                if(close&&i==5&&koi)kind|=2;
            }
            if(i==8&&close)kind=fighting?0:t==plan.pier?4:1;
            if(kind==showing[i])continue;
            int before=showing[i];showing[i]=kind;
            String tag=group+"_"+i;
            discard(level,tag,t.x(),t.z(),i==8?16:4);
            if(!close)continue;
            var model=new Model(w,t,group,tag,plan.level);
            if((before&1)==1&&before>0&&(kind&1)==0&&(i==1||i==4||i==5)){
                String at=(t.x()+.5)+" "+plan.level+" "+coord(t.z()+.5);
                w.run("particle minecraft:wax_on "+at+" 0.32 0.4 0.32 0.25 20 normal");
                w.run("execute positioned "+at+" run playsound minecraft:block.chest.open block @a[distance=..12] ~ ~ ~ 0.7 1.2");
            }
            if((kind&1)!=0)switch(i){
                case 1 -> {if(plan.dock==BOX)model.chest();else model.actor(plan.dock==FISHER?1:2);}
                case 2 -> model.actor(3);
                case 3 -> model.burner();
                case 4,5 -> model.chest();
                case 6 -> model.cat();
                case 7 -> model.board();
                case 8 -> model.actor(4);
            }
            if((kind&2)!=0)model.item("tropical_fish",.76,.48,.58);
            if(kind==4)model.mooring();
        }
    }
    private static final class Model {
        final VaultWorld w;
        final int x,y,z;
        final String common;
        Model(VaultWorld w,Spot pos,String group,String tag,int y){
            this.w=w;this.x=pos.x();this.z=pos.z();this.y=y;
            common="NoGravity:1b,Invulnerable:1b,Silent:1b,Tags:[\""+group+"\",\""+tag+"\"]";
        }
        private void summon(String kind,double dx,double dy,double dz,String data){
            w.run("summon minecraft:"+kind+" "+(x+dx)+" "+(y+dy)+" "+coord(z+dz)+" {"+common+","+data+"}");
        }
        private static String scale(double a,double b,double c){
            return "transformation:{translation:[0f,0f,0f],left_rotation:[0f,0f,0f,1f],"+
                "right_rotation:[0f,0f,0f,1f],scale:["+a+"f,"+b+"f,"+c+"f]}";
        }
        private void cube(String block,double dx,double dy,double dz,double a,double b,double c){
            summon("block_display",dx,dy,dz,"block_state:{Name:\"minecraft:"+block+"\"},"+scale(a,b,c));
        }
        private String stack(String id){return "{id:\"minecraft:"+id+"\",Count:1b}";}
        private String dye(String slot,int color){
            return "{id:\"minecraft:leather_"+slot+"\",Count:1b,tag:{display:{color:"+color+"}}}";
        }
        void item(String name,double dx,double height,double size){
            summon("item_display",dx,height,.5,"billboard:\"center\",item_display:\"none\",item:"+stack(name)+","+scale(size,size,size));
        }
        void actor(int role){
            int coat=switch(role){case 1->0x2e8f7d;case 2->0x3a55a2;case 3->0xffeee0;default->0x9e2731;};
            int skirt=role==3?0xaf1839:0x24304a;
            String tool=switch(role){case 1->"fishing_rod";case 2->"emerald";case 3->"paper";default->"spyglass";};
            String off=switch(role){case 1->"cod";case 2->"book";case 3->"cherry_sapling";default->"map";};
            summon("armor_stand",.5,0,.5,"Marker:1b,NoBasePlate:1b,ShowArms:1b,DisabledSlots:4144959,"+
                "Rotation:[-40f,0f],Pose:{RightArm:[-29f,4f,9f],LeftArm:[-23f,0f,-7f]},"+
                "ArmorItems:["+dye("boots",0x513323)+","+dye("leggings",skirt)+","+dye("chestplate",coat)+","+
                stack("player_head")+"],HandItems:["+stack(tool)+","+stack(off)+"]");
            if(role==3){
                cube("black_wool",.15,1.22,.15,.47,.8,.45);
                cube("red_wool",.21,1.78,.67,.19,.18,.16);
            }else{
                cube(role==1?"bamboo_planks":role==2?"blue_wool":"black_wool",0,1.91,0,1,.09,1);
                cube(role==1?"stripped_bamboo_block":role==2?"blue_wool":"black_wool",.19,2,.19,.62,.20,.62);
            }
            if(role==4)item("iron_sword",.5,2.68,.58);
        }
        void mooring(){
            cube("stripped_dark_oak_log",.3,0,.3,.4,1.05,.4);
            cube("waxed_cut_copper",.24,.7,.24,.52,.2,.52);
            cube("ochre_froglight",.27,1.05,.27,.46,.36,.46);
            item("dark_oak_boat",.5,1.99,1.1);
        }
        void chest(){
            // Chest display model with brass belt and clasp. Its removal is
            // the open animation; there is never a vanilla inventory to loot.
            cube("stripped_spruce_log",.04,.02,.14,.92,.55,.72);
            cube("dark_oak_planks",.02,.52,.12,.96,.08,.76);
            cube("spruce_planks",.04,.6,.14,.92,.21,.72);
            cube("gold_block",.42,.44,.84,.16,.25,.085);
        }
        void board(){
            cube("stripped_dark_oak_log",.34,.0,.29,.3,1.4,.28);
            cube("spruce_planks",-.14,.7,.2,1.28,1.03,.18);
            cube("dark_oak_planks",-.25,1.73,.1,1.5,.15,.42);
            item("writable_book",.5,1.28,.84);
        }
        void burner(){
            cube("polished_blackstone_bricks",.05,0,.05,.9,.54,.9);
            cube("gold_block",.13,.54,.13,.74,.1,.74);
            cube("cauldron",.12,.64,.12,.76,.69,.76);
            item("blaze_powder",.5,1.36,.51);
        }
        void cat(){
            cube("orange_terracotta",.29,0,.11,.42,.57,.49);
            cube("orange_wool",.2,.46,.39,.60,.47,.48);
            for(double x:new double[]{.22,.66}){
                cube("orange_terracotta",x,.92,.54,.12,.16,.19);
                cube("black_concrete",x+.02,.66,.86,.08,.10,.04);
                cube("white_terracotta",x-.02,.01,.43,.15,.11,.27);
            }
            cube("white_terracotta",.39,.51,.83,.22,.13,.09);
            cube("orange_wool",.56,.08,.07,.39,.11,.12);
        }
    }
}
