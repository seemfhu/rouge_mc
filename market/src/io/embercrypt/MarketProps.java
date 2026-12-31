package io.embercrypt;

import java.math.BigDecimal;
import java.util.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;

/** Shared server-side scenery. The markers have no AI or hitboxes. Display
 * blocks never write to the level's terrain. No inventory exists to loot. */
final class MarketProps {
    private final int origin, base, y;
    private final String group;
    private final List<MarketPlan.Site> sites;
    private int visible, wait, previous;
    private boolean initialized;

    MarketProps(Atlas a,int origin) {
        this.origin=origin;
        this.base=origin+(a.tier()<3 ? Expedition.center(a) : a.node(6).z());
        this.y=MarketPlan.level(a);
        this.sites=MarketPlan.sites(a);
        this.group="ec_market_"+Integer.toUnsignedString(origin,36)+"_"+a.tier();
    }

    private static String coord(double value) {
        // Negative world offsets can be large enough for scientific notation.
        return BigDecimal.valueOf(value).toPlainString();
    }

    private void discard(ServerLevel level,String tag,int x,int z,int radius) {
        AABB bounds=new AABB(x-radius,y-2,z-radius,x+radius+1,y+6,z+radius+1);
        for (Entity e:level.m_45976_(Entity.class,bounds)) {
            if (e.m_19880_().contains(tag)) e.m_146870_();
        }
    }

    void clear(ServerLevel level) {
        discard(level,group,0,base,64);
        visible=previous=wait=0;
        initialized=false;
    }

    void update(ServerLevel level,VaultWorld w,List<ServerPlayer> team,int mask) {
        if (!initialized) {
            // Clear residual props after restoring a saved expedition.
            discard(level,group,0,base,64);
            initialized=true;
        }
        if (mask==previous && wait-->0) return;
        wait=5;
        previous=mask;
        for (var s:sites) {
            int z=s.z()+origin,x=s.x(),bit=s.bit();
            boolean shown=(visible & bit)!=0;
            double radius=shown?30:22;
            boolean close=false;
            for (ServerPlayer p:team) {
                double dx=p.m_20185_()-x-.5,dz=p.m_20189_()-z-.5;
                if (dx*dx+dz*dz<radius*radius) { close=true;break; }
            }
            boolean show=close && (mask & bit)!=0;
            if (show==shown) continue;
            String tag=group+"_"+s.id();
            discard(level,tag,x,z,3);
            if (show) {
                new Model(w,x,y,z,group,tag).create(s);
                visible|=bit;
            } else {
                visible&=~bit;
                if (s.chest() && close && (mask&bit)==0) {
                    String at=(x+.5)+" "+coord(y+.5)+" "+coord(z+.5);
                    w.run("particle minecraft:wax_on "+at+" 0.36 0.32 0.36 0.2 22 normal");
                    w.run("execute positioned "+at+" run playsound minecraft:block.chest.open block @a[distance=..12] ~ ~ ~ 0.7 1.2");
                }
            }
        }
    }

    private static final class Model {
        private final VaultWorld world;
        private final int x,y,z;
        private final String common;

        Model(VaultWorld w,int x,int y,int z,String group,String tag) {
            this.world=w;this.x=x;this.y=y;this.z=z;
            common="NoGravity:1b,Invulnerable:1b,Silent:1b,Tags:[\""+group+"\",\""+tag+"\"]";
        }
        void create(MarketPlan.Site spot) {
            if (spot.chest()) {
                chest(spot.id().equals("2h"));
                return;
            }
            switch (spot.id()) {
                case "5a" -> shrine();
                case "2k" -> pedestal("waxed_cut_copper","lantern",1.3);
                case "4a" -> pedestal("amethyst_block","amethyst_shard",1.13);
                case "4g" -> pedestal("dark_prismarine","end_crystal",1.28);
                case "2i" -> merchant(0x3968a6,"blue_wool","iron_pickaxe","lantern");
                case "3h" -> merchant(0xd7edff,"white_wool","honey_bottle","poppy");
                case "3j" -> merchant(0x992838,"black_wool","iron_sword","spyglass");
                case "4c" -> merchant(0x9c323c,"red_wool","iron_axe","copper_ingot");
                case "4d" -> merchant(0x6145ae,"purple_wool","enchanted_book","echo_shard");
                case "2j","3i" -> merchant(0x3968a6,"blue_wool","book","gold_ingot");
                default -> merchant(0x187e74,"cyan_wool","emerald","map");
            }
            // Keep the cue on the walkable cell, not floating over the vendor.
            double u=spot.u()-spot.x(),v=spot.v()-spot.z();
            box("light_blue_stained_glass",u+.10,.012,v+.10,.80,.014,.80);
        }
        void summon(String kind,double dx,double dy,double dz,String data) {
            world.run("summon minecraft:"+kind+" "+coord(x+dx)+" "+coord(y+dy)+" "+coord(z+dz)
                    +" {"+common+","+data+"}");
        }
        static String scale(double a,double b,double c) {
            return "transformation:{translation:[0f,0f,0f],left_rotation:[0f,0f,0f,1f],"
                    +"right_rotation:[0f,0f,0f,1f],scale:["+a+"f,"+b+"f,"+c+"f]}";
        }
        void box(String block,double dx,double dy,double dz,double a,double b,double c) {
            summon("block_display",dx,dy,dz,"block_state:{Name:\"minecraft:"+block+"\"},"+scale(a,b,c));
        }
        static String stack(String id) {
            return "{id:\"minecraft:"+id+"\",Count:1b}";
        }
        static String dye(String slot,int tint) {
            return "{id:\"minecraft:leather_"+slot+"\",Count:1b,tag:{display:{color:"+tint+"}}}";
        }
        void item(String id,double dy,double size) {
            summon("item_display",.5,dy,.5,"billboard:\"center\",item_display:\"none\",item:"+stack(id)+","+scale(size,size,size));
        }
        void merchant(int coat,String fabric,String main,String off) {
            summon("armor_stand",.5,0,.5,"Marker:1b,NoBasePlate:1b,ShowArms:1b,DisabledSlots:4144959,"
                    +"Rotation:[-42f,0f],Pose:{RightArm:[-33f,0f,6f],LeftArm:[-26f,0f,-7f]},"
                    +"ArmorItems:["+dye("boots",0x4b2e21)+","+dye("leggings",0x24334b)+","
                    +dye("chestplate",coat)+","+stack("player_head")+"],HandItems:[" + stack(main)+","+stack(off)+"]");
            box("yellow_wool",.01,1.91,.01,.98,.075,.98);
            box(fabric,.17,1.98,.17,.66,.20,.66);
        }
        void chest(boolean signal) {
            String wood=signal?"warped_planks":"spruce_planks";
            box(wood,.04,.03,.12,.92,.53,.76);
            box("dark_oak_planks",.02,.54,.1,.96,.08,.80);
            box(wood,.04,.62,.12,.92,.23,.76);
            box("gold_block",.40,.44,.865,.2,.26,.068);
            box("gold_block",.14,.05,.108,.08,.816,.784);
            box("gold_block",.78,.05,.108,.08,.816,.784);
        }
        void pedestal(String tile,String token,double h) {
            box("polished_blackstone_bricks",.08,0,.08,.84,.13,.84);
            box(tile,.16,.13,.16,.68,.53,.68);
            box("gold_block",.09,.66,.09,.82,.1,.82);
            box("sea_lantern",.16,.76,.16,.68,.07,.68);
            item(token,h,.57);
        }
        void shrine() {
            box("dark_prismarine",-.15,0,-.15,1.30,.22,1.30);
            box("gold_block",-.06,.22,-.06,1.12,.1,1.12);
            box("sea_lantern",0,.32,0,1,.1,1);
            box("calcite",.04,.42,.10,.92,.38,.80);
            box("smooth_quartz",.13,.80,.20,.74,.66,.60);
            box("gold_block",.12,1.46,.19,.76,.09,.62);
            box("quartz_pillar",.2,1.55,.22,.6,.5,.56);
            box("calcite",.24,2.05,.25,.52,.56,.50);
            box("gold_block",.19,2.56,.19,.62,.1,.62);
            box("sea_lantern",.39,1.87,.8,.22,.22,.22);
            for (double side:new double[]{-1,1}) {
                box("calcite",.37+side*.40,1.56,.37,.26,.29,.62);
                box("smooth_quartz",.33+side*.69,1.33,.07,.34,.88,.22);
                box("calcite",.35+side*.91,1.74,.07,.30,.87,.22);
                box("gold_block",.38+side*.83,2.63,.08,.24,.16,.16);
                box("ochre_froglight",.40+side*.60,2.83,.08,.20,.16,.16);
            }
            box("gold_block",.1,3.02,.08,.8,.14,.16);
        }
    }
}
