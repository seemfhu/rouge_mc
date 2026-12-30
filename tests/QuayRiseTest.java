package io.embercrypt.client;

import io.embercrypt.*;
import io.embercrypt.Navigation.Camera;
import static io.embercrypt.Journey.Phase.*;

/** Test the actual 16x16 offset table, independent of Mixin and GPU availability. */
public final class QuayRiseTest {
    private static void check(boolean ok,String what){if(!ok)throw new AssertionError(what);}
    private static VaultNet.Frame state(int tier,int origin,Journey.Phase phase){
        return new VaultNet.Frame(tier*3,phase.ordinal(),0,0,0,0,0,0,0,0,0,0,origin,0,0)
                .route(0x82ed2094,Moon.SOUTH,1);
    }
    private static void sweep(int tier,int origin){
        var table=new QuayRise.Window();
        var f=state(tier,origin,OPEN);
        int deck=Arena.height(f.room()),z=origin+f.atlas().node(Moon.BOSS).z();
        long now=1_000_000L;
        int starts=0,active=0;
        for(int i=0;i<=156;i++,now+=20_000_000L){
            double focus=-39+.5*i;
            var view=new Camera(focus,deck+2.16,z,9.5,16./9);
            boolean moving=table.prepare(f,view,now);
            if(i==0)check(!moving,"initial camera never animates");
            for(int x=-64;x<64;x+=16)for(int k=(z-53)&~15;k<=z+53;k+=16){
                float d=table.sample(x,deck&~15,k);
                check(d>=-3.51&&d<=0,"limited only to vertical lift");
                if(d>=0)continue;
                if(d== -3.5f)starts++;
                active++;
                check(moving&&Math.hypot(Math.max(0,Math.abs(x+8-focus)-8),Math.max(0,Math.abs(k+8-z)-8))>=7,"near-field protection");
                check(d==table.sample(x,(deck+9)&~15,k),"stacked sections move together");
                check(table.sample(x+.125,deck&~15,k)==0&&table.sample(x,0,k)==0,"non-grid and off-floor uniforms");
            }
        }
        check(active>50&&starts>0,"new columns ease up on a pan");
        for(int i=156;i>=0;i--)check(!table.prepare(f,new Camera(-39+.5*i,deck+2.16,z,9.5,16./9),now+=500_000_000L),"no replay on return");
        var combat=state(tier,origin,COMBAT);
        check(!table.prepare(combat,new Camera(45,deck+2,z-33,12,2),now),"combat never moves");
        check(!table.prepare(state(tier,origin-2048,OPEN),new Camera(45,deck+2,z-2081,12,2),now),"new expedition forgets previous offsets");
    }
    public static void main(String[] args)throws Exception{
        for(int i=0;i<8;i++)for(int origin:new int[]{0,-4096,-28_000_007})sweep(i,origin);
        Class.forName("io.embercrypt.mixin.VaultChunkOffset");
        check(QuayRise.offset(4,-6,4)==-6,"disabled by default");
        System.out.println("Pass: 24 orthographic sweeps, uniform alignment, multi-layer motion, distance, combat, return and reset.");
    }
}
