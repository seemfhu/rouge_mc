package io.embercrypt.client;

import io.embercrypt.*;
import io.embercrypt.mixin.OffsetHook;
import net.minecraft.world.phys.Vec3;
import static io.embercrypt.client.VerticalEdge.require;

class FloorTide {
    static final class Clip { int mode,room,origin; float reveal; }
    static Clip clip;
    static boolean covered;
    static VaultNet.Frame view;
    static VaultNet.Frame scene() { return view; }
    static boolean pauseEffects() { return covered; }
}
class VaultView {
    static int ground() { return Arena.height(FloorTide.view.room()) + 1; }
}

public final class CameraHook {
    public static void main(String[] args) throws Exception {
        var op = new OffsetHook();
        var sim = new VerticalEdge(3,60);
        FloorTide.view = sim.frame(Journey.Phase.READY,0);
        var c = sim.camera(1,-1);
        var eye = new Vec3(c.x()+14.5,c.y()+16.0,c.z()+14.5);
        float x = (float)-eye.f_82479_, y = (float)(sim.y-eye.f_82480_), z = (float)(sim.z-eye.f_82481_);
        QuayRise.reset();
        FloorTide.covered = true;
        QuayRise.frame(c,eye.f_82479_,eye.f_82480_,eye.f_82481_);
        require(op.apply(x,y,z)==y,"offset through cloud cover");
        FloorTide.covered = false;
        var clip=FloorTide.clip=new FloorTide.Clip();
        clip.mode=2;
        clip.room=FloorTide.view.room();
        clip.origin=FloorTide.view.origin();
        clip.reveal=.1f;
        QuayRise.frame(c,eye.f_82479_,eye.f_82480_,eye.f_82481_);
        require(SoundFocus.locate(eye).f_82480_==c.y(),"audio focus");
        require(QuayRise.shift(1,sim.z+1)==0,"decal before offset");
        float dy=op.apply(x,y,z)-y;
        require(dy< -2 && Math.abs(QuayRise.shift(1,sim.z+1)-dy)<.0001,"handler/ground mismatch");
        require(Math.abs(op.apply(x,y+16,z)-(y+16)-dy)<.0001,"split section");
        require(op.apply(0,0,0)==0 && op.apply(x+1,y,z)==y,"unrelated uniform");
        require(QuayRise.summary().contains("terrain=landing") && QuayRise.summary().endsWith("/3/1/0"),
                "expected one displaced column: "+QuayRise.summary());
        clip.reveal=.95f;
        Thread.sleep(50);
        QuayRise.frame(c,eye.f_82479_,eye.f_82480_,eye.f_82481_);
        require(op.apply(x,y,z)-y>dy && QuayRise.summary().endsWith("/4/2/1"),"landing did not start");
        QuayRise.reset();
        require(op.apply(x,y,z)==y && SoundFocus.locate(eye)==eye,"reset");
        System.out.println("PASS packaged handler, cloud reveal, overlay sync, listener and trace counters");
    }
}
