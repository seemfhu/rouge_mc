package io.embercrypt;

import java.util.*;
import net.minecraft.network.FriendlyByteBuf;
import static java.lang.Math.*;
import static io.embercrypt.Battle.Shape.*;

/** Immutable, server-authored warnings. The client paints the same test used for impacts. */
public record Battle(int room,int origin,int side,int leader,int hp,int maxHp,int phase,
                     int recovery,List<Cast> casts) {
    public Battle {
        casts=List.copyOf(casts);
        if(casts.size()>3)throw new IllegalArgumentException("Too many danger zones");
    }
    public String name(){return Bestiary.leaderName(leader);}
    // Both sluice fights share the same room template. Reuse the otherwise empty
    // branch discriminator on this map so a late packet cannot mark the other gate.
    static int location(Journey run){return Moon.city(run.atlas())?run.node():run.side();}
    public boolean matches(VaultNet.Frame f){
        return f!=null&&room==f.room()&&origin==f.origin()
            &&side==(Moon.city(f.atlas())?f.node():f.side());
    }

    public enum Shape { DISC, RING, LANE, CONE, CROSS }
    public enum Move {
        CUT("裂刃","绕到背后",CONE,3.9,1.13,19,16,4.5),
        PIKE("贯刺","横向离开",LANE,7.5,.93,20,15,5),
        BOLT("狙击","横向离开",LANE,18,.85,26,17,5.5),
        RUNE("坠印","离开圆心",DISC,2.25,0,26,15,5.5),
        WARD("震地","远离守卫",DISC,3.5,0,23,18,5),
        CLEAVE("落樱斩","绕到背后",CONE,5.7,1.33,24,23,7),
        THRUST("穿云突","横向离开",LANE,15,1.35,22,20,7),
        BLOOM("樱吹雪","离开花瓣",DISC,2.15,0,29,26,8),
        SHARD("冰棱贯穿","横向离开",LANE,20,1.16,23,20,7.5),
        PETALS("霜羽三矢","绕后或钻缝",LANE,17,.76,28,24,8),
        FROST("寒晶绽放","贴近或退远",RING,8.4,2.65,30,25,8),
        HAMMER("熔炉重锤","拉开距离",DISC,4.15,0,29,27,9),
        FORGE("铁砧烙印","离开落点",DISC,2.75,0,23,19,7),
        SCORCH("炉火裂隙","躲进夹角",CROSS,12,1.35,26,24,8),
        MOON("月刃狙击","横向离开",LANE,21,1.5,21,18,7),
        ECLIPSE("月蚀双轨","移出双轨",LANE,21,1.08,26,23,8),
        STAR("落星十字","躲进夹角",CROSS,12,1.23,26,22,8),
        QUAKE("碎岩践踏","远离敌人",DISC,4.6,0,28,27,9.5),
        RIFT("地脉崩裂","贴近或退远",RING,11,3.2,31,23,9),
        BREAK("裂石冲锤","横向离开",LANE,18,1.85,25,23,8.5),
        TIDE("潮汐回卷","贴近或退远",RING,10.4,2.5,30,22,8),
        WAVE("怒涛横扫","绕到背后",CONE,7.2,1.48,25,21,8.5),
        WHIRL("暗流双涡","前后离开",DISC,2.55,0,23,21,8),
        SCYTHE("黄沙断首","绕到背后",CONE,5.2,1.95,23,19,9.5),
        SAND("金沙墓印","躲进夹角",CROSS,13,1.44,25,21,9),
        MIRAGE("蜃楼剑阵","穿过空隙",LANE,19,.97,25,24,8),
        NOVA("星核坠落","离开圆心",DISC,3.35,0,25,21,9.5),
        NIGHT("星蚀光轮","贴近或退远",RING,12.2,2.9,34,24,10),
        AXIS("终庭天轴","躲进夹角",CROSS,14,1.59,24,22,9.5),
        SKY("天幕三连","远离落点",DISC,2.5,0,26,27,10),

        // The first 30 indices also occur in 0.12 combat snapshots.
        WEB("棘网围猎","穿出三角",DISC,1.95,0,30,25,6.5),
        FANGS("剪牙","移至两侧",CONE,5.2,.74,25,21,7),
        CLAW("凛霜冰爪","钻进爪缝",LANE,7,.76,25,22,7.5),
        AVALANCHE("雪崩","向侧面跑",DISC,2.3,0,27,24,7.5),
        CINDERS("余火双环","离开火环",RING,5.4,3.25,29,22,8),
        BELLOWS("鼓风烈焰","绕到背后",CONE,6.8,1.02,27,25,8.5),
        PRISM("镜棱交错","横穿交点",LANE,18,1,24,21,8),
        MIRRORS("对镜","躲进夹角",CROSS,6,1.04,29,25,9),
        AXE("回旋斧","绕后或退远",CONE,4.9,2.15,31,27,9.5),
        FAULT("黑曜断层","离开双圆",DISC,2.55,0,26,22,8.5),
        RIPPLE("漩涡双环","移入环心",RING,5,2.5,28,24,8.5),
        BRINE("毒潮","穿入潮隙",LANE,16,.84,25,20,8),
        TUSKS("裂沙牙突","移出双轨",LANE,14,1.05,25,20,9),
        ROAR("沙海狮吼","钻入扇隙",CONE,6,.59,27,22,9),
        LOOM("天织","移入夹角",LANE,18,.8,29,22,9.5),
        VOID_EYE("虚空之眼","离开星心",CROSS,6,.95,31,26,10),
        SURGE("双带潮汐","走入中央水道",LANE,19,2,30,22,8);

        public final String title,hint;
        public final Shape shape;
        public final double reach,width;
        final int windup,rest;
        final float damage;
        Move(String title,String hint,Shape shape,double reach,double width,int windup,int rest,double damage){
            this.title=title;this.hint=hint;this.shape=shape;this.reach=reach;this.width=width;
            this.windup=windup;this.rest=rest;this.damage=(float)damage;
        }
    }
    public record Cast(int entity,Move move,double x,double z,double dx,double dz,int left,int total){
        public boolean contains(double worldX,double worldZ){
            double u=worldX-x,v=worldZ-z,d=u*u+v*v,along=u*dx+v*dz,across=abs(v*dx-u*dz);
            double r=move.reach,w=move.width;
            return switch(move.shape){
                case DISC -> d<=r*r;
                case RING -> d>=w*w&&d<=r*r;
                case LANE -> along>=0&&along<=r&&across<=w;
                case CROSS -> abs(along)<=r&&across<=w||abs(along)<=w&&across<=r;
                case CONE -> d<=r*r&&along>=sqrt(d)*cos(w);
            };
        }
        Cast countdown(int ticks){return new Cast(entity,move,x,z,dx,dz,ticks,total);}
    }

    // Keep exact doubles even after many replays have moved the origin far along -Z.
    private static void write(FriendlyByteBuf b,double d){
        long bits=Double.doubleToLongBits(d);
        b.m_130130_((int)(bits>>>32));b.m_130130_((int)bits);
    }
    private static double number(FriendlyByteBuf b){
        return Double.longBitsToDouble(((long)b.m_130242_()<<32)|(b.m_130242_()&0xffffffffL));
    }
    void encode(FriendlyByteBuf b){
        for(int n:new int[]{room,origin,side,leader,hp,maxHp,phase,recovery,casts.size()})b.m_130130_(n);
        for(Cast c:casts){
            b.m_130130_(c.entity);b.m_130130_(c.move.ordinal());
            write(b,c.x);write(b,c.z);write(b,c.dx);write(b,c.dz);
            b.m_130130_(c.left);b.m_130130_(c.total);
        }
    }
    static Battle read(FriendlyByteBuf b){
        int room=b.m_130242_(),origin=b.m_130242_(),side=b.m_130242_(),leader=b.m_130242_();
        int hp=b.m_130242_(),max=b.m_130242_(),phase=b.m_130242_(),rest=b.m_130242_(),n=b.m_130242_();
        if(n<0||n>3)throw new IllegalArgumentException("Invalid warning count");
        List<Cast> list=new ArrayList<>(n);
        for(int i=0;i<n;i++){
            int id=b.m_130242_(),move=b.m_130242_();
            if(move<0||move>=Move.values().length)throw new IllegalArgumentException("Unknown move");
            list.add(new Cast(id,Move.values()[move],number(b),number(b),number(b),number(b),
                b.m_130242_(),b.m_130242_()));
        }
        return new Battle(room,origin,side,leader,hp,max,phase,rest,list);
    }
}
