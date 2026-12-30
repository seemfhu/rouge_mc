package io.embercrypt.client;

import io.embercrypt.*;
import io.embercrypt.VaultNet.*;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import static io.embercrypt.client.WaterHudTest.check;

public class SpellLightsTest {
    private static long time;
    private static final Frame fight=WaterHudTest.frame(0,1,0);
    private static final int center=fight.origin()+fight.atlas().node(Moon.BOSS).z();
    private static final int deck=Arena.height(fight.room());
    private static final int a=LightRay.point(-31.75,2.25,-14),b=LightRay.point(-26.75,1,6);
    private static final LightRay shot=new LightRay(a,b,Tint.ARCANE,5,16);
    private static ArrayDeque<Lights> inbox;
    private static final float[] points=new float[32],colors=new float[32];
    private static void add(LightRay... rays){
        inbox.add(new Lights(fight.origin(),fight.seed(),fight.room(),fight.node(),List.of(rays)));
    }
    private static int sample(Frame f,float partial,int limit){
        return SpellLights.sample(f,partial,center,deck,limit,points,colors);
    }
    private static void near(float a,float b){check(Math.abs(a-b)<.001,a+" != "+b);}
    @SuppressWarnings("unchecked")
    public static void main(String[] args)throws Exception{
        var mc=Minecraft.m_91087_();
        mc.f_91073_=new ClientLevel(){public long m_46467_(){return time;}};
        mc.f_91074_=new LocalPlayer();
        var field=VaultNet.class.getDeclaredField("lights");
        field.setAccessible(true);inbox=(ArrayDeque<Lights>)field.get(null);
        for(float x:new float[]{-63,-.0625f,0,.125f,63})
            for(float y:new float[]{-31,-.75f,0,2.25f,31}){
                int pos=LightRay.point(x,y,-x);
                near(LightRay.x(pos),x);near(LightRay.y(pos),y);near(LightRay.z(pos),-x);
            }
        add(shot);
        check(sample(fight,0,8)==1,"book visible");
        near(points[0],-31.75f);near(points[1],2.25f);near(points[2],-14);near(points[3],4);
        time=2;
        check(sample(fight,.5f,8)==1,"intermediate frame");
        near(points[0],-29.25f);near(points[1],1.625f);near(points[2],-4);
        time=6;sample(fight,0,8);
        check(colors[3]>0&&colors[3]<.8f,"smooth flight tail");
        time=7;check(sample(fight,0,8)==0,"flight expired");
        var burst=new LightRay(a,a,Tint.FIRE,0,20);
        for(int k=0;k<3;k++)add(burst,burst,burst,burst);
        check(sample(fight,0,16)==8&&sample(fight,0,2)==2,"hard and reduced limits");
        for(float c:colors)check(c>=0&&c<=1,"normalized RGBA");
        check(colors[0]>colors[2],"fire tint");
        float gain=colors[3];
        for(int k=1;k<=8;k++){
            time++;sample(fight,0,8);
            check(colors[3]<gain,"pulse fades");gain=colors[3];
        }
        time++;check(sample(fight,0,8)==0,"pulse expired");
        for(var other:List.of(fight.route(fight.seed(),Moon.EAST,0),
                fight.route(fight.seed()+1,fight.node(),0),WaterHudTest.frame(0,2,0),WaterHudTest.frame(1,1,0))){
            add(shot);sample(fight,0,8);add(shot);
            check(sample(other,0,8)==0&&sample(fight,0,8)==0,"no cross-room or menu replay");
        }
        add(shot);sample(fight,0,8);add(shot);
        check(sample(fight,0,0)==0&&sample(fight,0,8)==0,"disabled drops live and queued lights");
        add(shot);SpellLights.clear();
        check(sample(fight,0,8)==0,"transition cleanup");
        System.out.println("Pass: local spell interpolation, bounded shader input, fading and scene isolation.");
    }
}
