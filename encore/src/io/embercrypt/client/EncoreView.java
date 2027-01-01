package io.embercrypt.client;

import com.mojang.blaze3d.platform.Window;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.Input;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.*;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid="embercrypt",value=Dist.CLIENT)
public final class EncoreView {
    public static final float PITCH=36;
    private static final double SIN=Math.sin(Math.toRadians(PITCH)), COS=Math.cos(Math.toRadians(PITCH));
    private static ClientLevel world;
    static double focusX, focusZ, u, v, targetX, targetZ;
    private static float overview;
    private static boolean wide, dragging;
    static boolean walking;
    static int ticks=-1;
    static boolean light=true;
    private static boolean pointerMoved;

    public static boolean active() {
        ClientLevel level=Minecraft.m_91087_().f_91073_;
        return level!=null && "embercrypt:encore".equals(level.m_46472_().m_135782_().toString());
    }
    private static double clamp(double x,double low,double high){return Math.max(low,Math.min(high,x));}
    static double ease(double x){x=clamp(x,0,1);return x*x*(3-2*x);}
    public static float height(float aspect) {
        // 60 horizontal blocks on 20:9. Very wide windows preserve headroom.
        float close=Math.max(27f,60f/aspect);
        return (float)(close+(Math.max(104,156/aspect)-close)*ease(overview));
    }
    public static Vec3 eye(Entity e,float partial) {
        Vec3 p=e.m_20318_(partial);
        double x=p.f_82479_-.5,z=p.f_82481_-.5;
        double opening=ease(overview), approach=ease((-z-4)/28)*ease((37-Math.abs(x))/17);
        double lead=6+approach*(clamp((z+54+11.65*COS/SIN)*.5,7,18.6)-6);
        focusX=x*(1-.34*approach)*(1-opening);
        focusZ=(z-lead)*(1-opening)-10.5*opening;
        double dist=42+opening*52;
        return new Vec3(.5+focusX,80+dist*SIN,.5+focusZ+dist*COS);
    }
    private static void clear(){
        walking=dragging=wide=pointerMoved=false;overview=0;ticks=-1;u=0;v=-.2;
    }
    @SubscribeEvent public static void tick(TickEvent.ClientTickEvent ev){
        if(ev.phase!=TickEvent.Phase.END)return;
        Minecraft mc=Minecraft.m_91087_();
        if(!active()||mc.f_91074_==null){
            if(world!=null){world=null;clear();}
            return;
        }
        if(world!=mc.f_91073_){world=mc.f_91073_;clear();}
        if(mc.f_91080_!=null||!mc.m_91302_()){walking=dragging=false;return;}
        if(mc.m_91104_())return;
        if(ticks>=0||mc.f_91074_.m_20189_()<=48.5)ticks++;
        overview=(float)clamp(overview+(wide?.045:-.045),0,1);
    }
    public static boolean pointer(double dx,double dy) {
        Minecraft mc=Minecraft.m_91087_();
        if(!active()||mc.f_91080_!=null||!mc.f_91067_.m_91600_())return false;
        Window w=mc.m_91268_();
        u=clamp(u+2*dx/Math.max(1,w.m_85441_()),-.99,.99);
        v=clamp(v+2*dy/Math.max(1,w.m_85442_()),-.99,.99);
        pointerMoved|=dx!=0||dy!=0;
        return true;
    }
    static void goal(double x,double z) {
        if(z>=48 && Math.abs(x)<4.45) {
            targetX=clamp(x,-3.7,3.7);targetZ=clamp(z,48,70.7);
        } else {
            double f=46.95/Math.max(46.95,Math.hypot(x,z));
            targetX=x*f;targetZ=z*f;
        }
        walking=true;
    }
    private static void select() {
        float aspect=VaultView.aspect(), hh=height(aspect)*.5f;
        goal(focusX+u*hh*aspect,focusZ+v*hh/SIN);
    }
    @SubscribeEvent public static void mouse(InputEvent.MouseButton.Pre ev) {
        Minecraft mc=Minecraft.m_91087_();
        if(!active()||mc.f_91080_!=null)return;
        if(ev.getButton()==0) {
            dragging=ev.getAction()!=0;
            if(dragging)select();
            ev.setCanceled(true);
        }else if(ev.getButton()==1){dragging=walking=false;ev.setCanceled(true);}
    }
    @SubscribeEvent public static void move(MovementInputUpdateEvent ev){
        if(!active())return;
        Minecraft mc=Minecraft.m_91087_();
        LocalPlayer p=mc.f_91074_;
        if(p==null || mc.f_91080_!=null)return;
        Input input=ev.getInput();
        double x=p.m_20185_()-.5,z=p.m_20189_()-.5;
        double dx=-input.f_108566_,dz=-input.f_108567_;
        if(dx!=0||dz!=0){walking=dragging=false;}
        else if(walking||dragging){
            if(dragging)select();
            double tx=targetX,tz=targetZ;
            if(z>46.35&&tz<46.35){tx=0;tz=45;}
            if(tz>47 && (z<43 || (z<46.3 && Math.abs(x)>3.45))){tx=0;tz=45;}
            dx=tx-x;dz=tz-z;
            if(Math.hypot(dx,dz)<.23){walking=false;return;}
        } else return;
        p.m_146922_((float)Math.toDegrees(Math.atan2(-dx,dz)));
        p.m_146926_(0);
        input.f_108567_=(float)Math.min(1,Math.hypot(dx,dz)*1.8);
        input.f_108566_=0;
    }
    @SubscribeEvent public static void key(InputEvent.Key ev){
        if(!active()||Minecraft.m_91087_().f_91080_!=null||ev.getAction()!=1)return;
        if(ev.getKey()==86){wide=!wide;walking=dragging=false;}
        if(ev.getKey()==297)light=!light; // F8
    }
    @SubscribeEvent public static void hand(RenderHandEvent ev){if(active())ev.setCanceled(true);}
    @SubscribeEvent public static void hide(RenderGuiOverlayEvent.Pre ev){
        if(!active())return;
        var id=ev.getOverlay().id();
        if(VanillaGuiOverlay.HOTBAR.id().equals(id)||VanillaGuiOverlay.CROSSHAIR.id().equals(id)||
           VanillaGuiOverlay.PLAYER_HEALTH.id().equals(id)||VanillaGuiOverlay.FOOD_LEVEL.id().equals(id)||
           VanillaGuiOverlay.ARMOR_LEVEL.id().equals(id)||VanillaGuiOverlay.EXPERIENCE_BAR.id().equals(id)||
           VanillaGuiOverlay.ITEM_NAME.id().equals(id))ev.setCanceled(true);
    }
    @SubscribeEvent public static void hud(RenderGuiEvent.Post ev){
        Minecraft mc=Minecraft.m_91087_();
        if(!active()||mc.f_91080_!=null)return;
        GuiGraphics gui=ev.getGuiGraphics();
        if(ticks<90||wide) {
            gui.m_280488_(mc.f_91062_,"雨幕安可   /   "+(wide?"V 回到跟随":"V 全景")+"    /encore leave 离开",9,9,0xfff4d59e);
        }
        if(pointerMoved||dragging){
            int x=(int)((u+1)*gui.m_280182_()*.5),y=(int)((v+1)*gui.m_280206_()*.5);
            for(int j=-3;j<=3;j++) {
                int l=3-Math.abs(j);
                gui.m_280509_(x+j,y-l,x+j+1,y-l+1,0xff9cfff9);
                gui.m_280509_(x+j,y+l,x+j+1,y+l+1,0xff9cfff9);
            }
        }
    }
}
