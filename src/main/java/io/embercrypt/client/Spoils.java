package io.embercrypt.client;

import io.embercrypt.VaultNet;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.item.ItemEntity;
import java.util.*;
import static java.lang.Math.*;

/** Local, non-pickable item models. Server inventory transfer is already complete. */
final class Spoils {
    private record Flight(ItemEntity item,double x,double y,double z,double dx,double dz,int delay,int start){}
    private static final ArrayList<Flight> flights=new ArrayList<>();
    private static ClientLevel world;
    private static int time,id=-1750000000;

    static void tick(boolean inside){
        var mc=Minecraft.m_91087_();
        ClientLevel next=inside?mc.f_91073_:null;
        if(next!=world||mc.f_91074_==null){
            for(var f:flights)f.item.m_146870_();
            flights.clear();world=next;
        }
        if(world==null||mc.f_91074_==null)return;
        time++;
        VaultNet.Burst b;
        while((b=VaultNet.pollBurst())!=null){
            double x=b.x()+.5,y=b.y()+.96,z=b.z()+.5;
            if(hypot(mc.f_91074_.m_20185_()-x,mc.f_91074_.m_20189_()-z)>20)continue;
            int i=0,n=b.items().size();
            for(var stack:b.items()){
                if(stack.m_41619_()||flights.size()>=48)continue;
                double a=(i+.25)*2*PI/n,rad=.82+(i%3)*.16;
                var item=new ItemEntity(world,x,y,z,stack,0,0,0);
                item.m_32062_();item.m_20242_(true);
                do{if(++id>=-1700000000)id=-1750000000;}while(world.m_6815_(id)!=null);
                item.m_20234_(id);
                world.m_104627_(id,item);
                flights.add(new Flight(item,x,y,z,cos(a)*rad,sin(a)*rad,i%4,time));
                i++;
            }
        }
        for(var it=flights.iterator();it.hasNext();){
            Flight f=it.next();
            double t=max(0,(time-f.start-f.delay)/15.);
            if(t>=1||!f.item.m_6084_()){
                f.item.m_146870_();it.remove();continue;
            }
            double fan=sin(PI*pow(t,.78)),pull=max(0,(t-.37)/.63);
            pull=pull*pull*(3-2*pull);
            var p=mc.f_91074_;
            f.item.m_20334_(0,0,0);
            f.item.m_6034_(f.x+f.dx*fan+(p.m_20185_()-f.x)*pull,
                f.y+(1.55+.09*f.delay)*sin(PI*t)+(p.m_20186_()+.72-f.y)*pull,
                f.z+f.dz*fan+(p.m_20189_()-f.z)*pull);
        }
    }
}
