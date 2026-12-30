package io.embercrypt.client;

import io.embercrypt.Battle;
import io.embercrypt.Battle.Cast;
import io.embercrypt.Ground;
import io.embercrypt.Journey;
import io.embercrypt.Moon;
import io.embercrypt.Navigation.Camera;
import io.embercrypt.Navigation.Surface;
import io.embercrypt.VaultNet;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.level.Level;
import static io.embercrypt.client.CollectionBook.frame;
import static io.embercrypt.client.VaultHud.*;
import static java.lang.Math.*;

/** Orthographic footprints and the charge / punish window. Never advances the server clock. */
final class ThreatHud {
    private ThreatHud(){}
    private static final int HOT=0xffff7160, WARM=0xffffc16e, DARK=0xf50e1422;
    static Battle current(VaultNet.Frame f){
        Battle b=VaultNet.battle();
        if(b==null||f==null||f.offer()!=0||f.phase()!=Journey.Phase.COMBAT.ordinal())return null;
        return b.matches(f)?b:null;
    }
    private static boolean danger(Cast c){
        var p=Minecraft.m_91087_().f_91074_;
        return p!=null&&c.contains(p.m_20185_(),p.m_20189_());
    }
    // Camera translation and countdown do not change the footprint. A different
    // world position, floor or level can have completely different terrain.
    private record Key(Battle.Move move,double x,double z,double dx,double dz,int deck,
                       double span,double aspect,int w,int h){}
    private record Strip(int x,int y,int right,int bottom,boolean edge){}
    private static final LinkedHashMap<Key,List<Strip>> CACHE=new LinkedHashMap<>();
    private static WeakReference<Level> world=new WeakReference<>(null);

    /** A tile is read at most once while rasterizing a cast. Only strips survive the draw. */
    private static final class Heights {
        final int x0,z0,size,deck;
        final Surface[] tiles;
        Heights(Key k,double radius){
            int reach=(int)ceil(radius)+1;
            size=2*reach+1;
            x0=(int)floor(k.x)-reach;z0=(int)floor(k.z)-reach;deck=k.deck;
            tiles=new Surface[size*size];
        }
        boolean covered(Level level,Cast cast,double x,double z,double shift){
            if(level==null)return cast.contains(x,z); // Flat schematic in the offline plate.
            // A long, narrow lane occupies very little of its bounding box. Reject
            // empty rays before reading any world blocks, even on a cache miss.
            int first=0;
            while(first<=Surface.SUMMIT.steps&&!cast.contains(x+shift*first,z+shift*first))first++;
            // Test the near, high steps first. One half block shifts a ray equally
            // along X and Z in the vault's diagonal orthographic projection.
            for(int step=Surface.SUMMIT.steps;step>=first;step--){
                double px=x+shift*step,pz=z+shift*step;
                int tx=(int)floor(px),tz=(int)floor(pz);
                if(tx<x0||tz<z0||tx>=x0+size||tz>=z0+size)continue;
                int index=(tz-z0)*size+tx-x0;
                Surface tile=tiles[index];
                if(tile==null)tile=tiles[index]=Ground.read(level,tx,deck,tz);
                if(tile.steps==step)return step==first||cast.contains(px,pz);
                if(tile.steps>step)return false; // Vertical riser, not a floor.
            }
            return false;
        }
    }
    private static List<Strip> mask(Key k,Cast c,Level level){
        var hit=CACHE.get(k);
        if(hit!=null)return hit;
        // Sample the same containment predicate used to inflict damage. The raster
        // has a one-cell empty border and a fixed upper cost even at maximum zoom.
        double radius=hypot(k.move.reach,k.move.width);
        double rx=radius*k.w/(2*k.span*k.aspect);
        double ry=radius*k.h*sin(toRadians(io.embercrypt.Navigation.PITCH))/(2*k.span);
        int step=max(1,(int)ceil(max(rx/144,ry/80)));
        Camera local=new Camera(c.x(),0,c.z(),k.span,k.aspect);
        var heights=new Heights(k,radius);
        double shift=local.ray(0,0,.5).x()-c.x();
        int lift=(int)ceil(-local.project(c.x(),Surface.SUMMIT.rise(),c.z()).z()*k.h/(2*step));
        int below=(int)ceil(ry/step)+1,baseRow=below+lift;
        int cols=2*(int)ceil(rx/step)+3,rows=baseRow+below+1;
        boolean[] inside=new boolean[rows*cols];
        var across=local.ray(2d*step/k.w,0,0);
        double dx=across.x()-c.x(),dz=across.z()-c.z();
        for(int j=1;j<rows-1;j++){
            var mid=local.ray(0,(j-baseRow)*2d*step/k.h,0);
            for(int i=1;i<cols-1;i++){
                int u=i-cols/2;
                inside[j*cols+i]=heights.covered(level,c,mid.x()+u*dx,mid.z()+u*dz,shift);
            }
        }
        var strips=new ArrayList<Strip>();
        for(int j=1;j<rows-1;j++){
            int start=0,run=0,y=(j-baseRow)*step-step/2;
            for(int i=1;i<cols;i++){
                int p=j*cols+i;
                int color=!inside[p]?0:inside[p-1]&&inside[p+1]&&inside[p-cols]&&inside[p+cols]?1:2;
                if(color==run)continue;
                int x=(i-cols/2)*step-step/2;
                if(run!=0)strips.add(new Strip(start,y,x,y+step,run==2));
                start=x;run=color;
            }
        }
        if(CACHE.size()>=12)CACHE.remove(CACHE.keySet().iterator().next());
        CACHE.put(k,strips);
        return strips;
    }
    /** The only drawing intended to survive actor occlusion is the player's own
     * small anchor. Project interpolated feet without snapping X/Z to block centres. */
    record Foot(int x,int ground,int sole,int radius,int ticks){
        boolean risk(){return ticks!=Integer.MAX_VALUE;}
    }
    static Foot locate(Camera camera,int w,int h,double x,double z,double y,double plane,Battle battle){
        if(!Double.isFinite(plane)||plane>y+.65||y>plane+16)return null;
        var base=camera.project(x,plane,z);
        int px=sx(w,base.x()),py=sy(h,base.z());
        int r=max(6,min(28,(int)round(.59*h/(2*camera.halfHeight()))));
        int air=y-plane>.105?sy(h,camera.project(x,y,z).z()):py;
        int ticks=Integer.MAX_VALUE;
        if(battle!=null)for(var c:battle.casts())if(c.left()>0&&c.contains(x,z))ticks=min(ticks,c.left());
        return new Foot(px,py,air,r,ticks);
    }
    private static void diamond(GuiGraphics g,int x,int y,int r,int ink,boolean dashed){
        int ry=max(3,(int)round(r*sin(toRadians(io.embercrypt.Navigation.PITCH))));
        for(int j=-ry;j<=ry;j++){
            int from=(int)round(r*max(0,1-(abs(j)+.5)/ry));
            int to=(int)round(r*min(1,1-(abs(j)-.5)/ry));
            if(dashed&&abs(j)%4>=2&&abs(j)!=ry)continue;
            int span=to-from+1;
            box(g,x-to,y+j,span,1,ink);
            box(g,x+from,y+j,span,1,ink);
        }
    }
    private static void arrow(GuiGraphics g,Foot f,Camera camera,double x,double z){
        var target=VaultView.dodgeStep();
        if(target==null)return;
        var a=camera.project(x,0,z);
        var b=camera.project(target.x(),0,target.z());
        double dx=(b.x()-a.x())*camera.aspect(),dy=b.z()-a.z(),l=hypot(dx,dy);
        if(l<.0001)return;
        double u=dx/l,v=dy/l;
        for(int i=0;i<=5;i++)for(int side=-1;side<=1;side+=2){
            double length=f.radius+16-i;
            int ax=f.x+(int)round(u*length-v*side*i),ay=f.ground+(int)round(v*length+u*side*i);
            box(g,ax-1,ay-1,3,3,0xff092833);
        }
        for(int i=0;i<=5;i++)for(int side=-1;side<=1;side+=2){
            double length=f.radius+16-i;
            int ax=f.x+(int)round(u*length-v*side*i),ay=f.ground+(int)round(v*length+u*side*i);
            box(g,ax,ay,1,1,0xff87ffe6);
        }
    }
    static void paintFoot(GuiGraphics g,Foot f,Camera camera,double x,double z){
        int px=f.x,py=f.ground,r=f.radius;
        boolean hot=f.ticks<=4&&f.ticks%2==0;
        int ink=f.risk()?hot?0xffffefbc:0xffff8852:0xff81ffef;
        if(py-f.sole>=2){
            for(int j=py-1;j>f.sole;j-=4){
                box(g,px-1,j-1,3,2,0xc8081d32);
                box(g,px,j-1,1,2,0xefedffff);
            }
            diamond(g,px,f.sole,r-1,0xe6072233,true);
            diamond(g,px,f.sole,r,0xf6f8ffff,true);
        }
        int glow=f.risk()?0x69fd6435:0x5258f8ed;
        diamond(g,px,py,r+2,glow,false);
        diamond(g,px,py,r+1,0xe00a182a,false);
        diamond(g,px,py,r-1,0xe00a182a,false);
        diamond(g,px,py,r,ink,false);
        box(g,px-2,py-2,5,5,0xe808192a);
        box(g,px-1,py-1,3,3,ink);
        if(f.risk()){
            int n=hot?5:4;
            for(int side=-1;side<=1;side+=2)for(int i=0;i<n;i++){
                int ax=px+side*(r+3+i);
                box(g,ax,py-i-1,1,i*2+3,0xff461426);
                box(g,ax,py-i,1,i*2+1,ink);
            }
        }
        arrow(g,f,camera,x,z);
    }
    static void ground(GuiGraphics g,Camera camera,VaultNet.Frame f,float partial){
        Battle battle=current(f);
        if(!GroundSight.consumed(battle))ground(g,camera,f);
        if(f==null||f.offer()!=0||!Moon.series(f.seed())||FloorTide.active()
            ||f.phase()==Journey.Phase.COMPLETE.ordinal())return;
        var mc=Minecraft.m_91087_();
        if(mc.f_91074_==null||mc.f_91073_==null||!mc.f_91074_.m_6084_())return;
        var feet=mc.f_91074_.m_20318_(partial);
        double x=feet.f_82479_,z=feet.f_82481_;
        int deck=VaultView.ground()-1;
        double rise=GroundSight.rise(mc.f_91073_,(int)floor(x),deck,(int)floor(z));
        if(rise<0)return;
        var foot=locate(camera,g.m_280182_(),g.m_280206_(),x,z,feet.f_82480_,deck+1+rise,battle);
        if(foot!=null)g.m_286007_(() -> paintFoot(g,foot,camera,x,z));
    }
    static void ground(GuiGraphics g,Camera camera,VaultNet.Frame f){
        Battle b=current(f);
        if(b==null||b.casts().isEmpty()){CACHE.clear();return;}
        Level level=Minecraft.m_91087_().f_91073_;
        if(level!=world.get()){CACHE.clear();world=new WeakReference<>(level);}
        int deck=VaultView.ground()-1;
        int w=g.m_280182_(),h=g.m_280206_();
        if(w<1||h<1)return;
        // GuiGraphics.drawManaged batches all strips, including multi-zone attacks.
        g.m_286007_(() -> {
            for(Cast c:b.casts()){
                var p=camera.project(c.x(),deck+1,c.z());
                int cx=sx(w,p.x()),cy=sy(h,p.z());
                var key=new Key(c.move(),c.x(),c.z(),c.dx(),c.dz(),deck,camera.halfHeight(),camera.aspect(),w,h);
                boolean risk=danger(c);
                int alpha=42+38*charge(c,100)/100+(risk?16:0);
                int fill=(alpha<<24)|(risk?0xff3029:0xff8d23);
                int edge=c.left()<=4?0xfffff2c7:risk?0xf5ff5847:0xeaffbe61;
                for(Strip s:mask(key,c,level)){
                    int x=max(0,cx+s.x),y=max(0,cy+s.y);
                    box(g,x,y,min(w,cx+s.right)-x,min(h,cy+s.bottom)-y,s.edge?edge:fill);
                }
            }
        });
    }
    private static int charge(Cast c,int size){
        return size-size*max(0,min(c.left(),c.total()))/max(1,c.total());
    }
    private static String seconds(int ticks){
        int tenths=(ticks+1)/2;
        return (tenths/10)+"."+(tenths%10)+"s";
    }
    private static int textWidth(String text){
        int width=0;
        for(int i=0;i<text.length();i++)width+=text.charAt(i)>255?9:6;
        return width;
    }
    private static void middle(GuiGraphics g,int x,int y,String text,int color){
        label(g,x-textWidth(text)/2,y,text,color);
    }
    /** Place the nameplate between the existing corner widgets. On compact windows
     * the attack hint moves below them, clear of the relic rail and resonance meter. */
    static void panel(GuiGraphics g,int w,VaultNet.Frame f){
        Battle b=current(f);
        if(b==null||w<300)return;
        Cast next=null;
        int best=Integer.MAX_VALUE;
        for(Cast c:b.casts()){
            int score=c.left()+(danger(c)?0:1000);
            if(score<best){next=c;best=score;}
        }
        int wide=min(188,w-262),x=(w-wide+14)/2;
        boolean boss=b.leader()>=0&&b.maxHp()>0,compact=wide<132;
        if(boss){
            String phase=switch(b.phase()){case 3->"第三阶段";case 2->"第二阶段";default->"第一阶段";};
            frame(g,x,5,wide,compact?34:18,DARK,0xff875642);
            if(compact){
                String name=b.name();
                if(textWidth(name)>wide-2)name=name.substring(name.length()-3);
                middle(g,x+wide/2,9,name,WHITE);
                middle(g,x+wide/2,26,phase,GOLD);
            }else{
                label(g,x+6,8,b.name(),WHITE);
                label(g,x+wide-6-textWidth(phase),8,phase,GOLD);
                if(Moon.city(f.atlas())&&f.node()==Moon.BOSS){
                    boolean calm=Moon.gates(f.visited())==2;
                    middle(g,x+wide/2,8,calm?"潮已退":"有潮汐",calm?MINT:WARM);
                }
            }
            int full=wide-8,y=compact?20:18;
            int hp=(int)ceil(full*min(1,max(0,b.hp()/(double)b.maxHp())));
            box(g,x+4,y,full,3,0xff512632);
            box(g,x+4,y,hp,3,0xffdb4753);
            box(g,x+4,y,hp,1,0xffff9779);
        }
        if(next==null&&(!boss||b.recovery()<=0))return;
        int y=boss?23:5;
        if(compact){
            int right=f.meter()>0?w-124:w-8;
            wide=min(160,right-48);
            x=min(right-wide,(w-wide)/2);y=42;
        }
        if(next==null){
            frame(g,x,y,wide,16,0xf009292a,0xff419688);
            middle(g,x+wide/2,y+4,"反击 +25%   "+seconds(b.recovery()),MINT);
            return;
        }
        int hue=danger(next)?HOT:WARM;
        frame(g,x,y,wide,16,DARK,next.move()==Battle.Move.SURGE?0xff69bed9:0xff764337);
        String title=next.move().title,hint=next.move().hint;
        int hintWidth=textWidth(hint);
        if(textWidth(title)+hintWidth+17<=wide){
            label(g,x+6,y+3,title,hue);
            label(g,x+wide-6-hintWidth,y+3,hint,WHITE);
        }else middle(g,x+wide/2,y+3,hint,WHITE);
        box(g,x+4,y+13,wide-8,2,0xff4c3034);
        box(g,x+4,y+13,charge(next,wide-8),2,hue);
    }
}
