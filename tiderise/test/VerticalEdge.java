package io.embercrypt.client;

import io.embercrypt.*;

/** Edge motion, cloud reveal timing and interruption tests on real client offsets. */
public final class VerticalEdge {
    static final double K = Math.sqrt(.5), PITCH = Math.toRadians(Navigation.PITCH);
    static final double SIN = Math.sin(PITCH), COT = 1 / Math.tan(PITCH);
    final int deck, z, y, fps, floor;
    final VaultNet.Frame f;
    final QuayRise.Window w = new QuayRise.Window();
    long now;

    VerticalEdge(int floor, int fps) {
        this.floor = floor;
        this.fps = fps;
        f = frame(Journey.Phase.OPEN, 0);
        deck = Arena.height(f.room());
        z = Math.floorDiv(f.origin() + Expedition.center(f.atlas()), 16) * 16;
        y = deck & ~15;
    }

    VaultNet.Frame frame(Journey.Phase phase, int offer) {
        return new VaultNet.Frame(3 * floor, phase.ordinal(), 0,0,0,offer,0,0,0,0,0,0,
                floor == 1 ? 128 : -128,0,0).route(Moon.EXPEDITION | 372,0,0);
    }

    static void require(boolean ok, String reason) {
        if (!ok) throw new AssertionError(reason);
    }

    Navigation.Camera camera(double overlap, int sign) {
        double d = K * (-1.16 * COT + sign * (9.5 / SIN + 16 * K - overlap));
        return new Navigation.Camera(8-d, deck+2.16, z+8-d, 9.5, 2048./921);
    }

    float move(VaultNet.Frame frame, double overlap, int sign, float reveal) {
        var camera = camera(overlap,sign);
        w.prepare(frame,camera,now += Math.round(1e9/fps),reveal);
        float offset = w.sample(0,y,z);
        require(offset <= 0 && offset >= -2.50001f,"out of range");
        require(offset == w.sample(0,y+16,z),"split building");
        int x = (int)Math.floor(camera.x()/16)*16, nz = (int)Math.floor(camera.z()/16)*16;
        require(w.sample(x,y,nz)==0,"moved the camera column");
        return offset;
    }

    void pass(int sign, int speed) {
        float last = 0;
        int visible = 0;
        for (int i=0;i<fps*70/speed;i++) {
            double overlap = -52.+i*speed/(double)fps;
            float dy = move(f,overlap,sign,-1);
            if (overlap > -6) require(dy >= last, "visible column dipped");
            // The displayed deck, including the animated y displacement.
            if (overlap >= 0 && overlap+sign*dy*COT > 0 && dy > last && dy < -.01f) visible++;
            if (overlap >= 6) require(dy==0,"moving seam in safe area "+overlap+" "+dy+" "+sign+" "+fps+" "+floor);
            last = dy;
        }
        require(visible >= Math.max(1,fps/10),"no visible rise at "+floor+"/"+sign+"/"+fps+"/"+speed);
    }

    void land() {
        VaultNet.Frame ready = frame(Journey.Phase.READY,0);
        float last = -2.5f;
        for (int i=0;i<2*fps;i++) {
            float reveal = (float)i/(fps*.92f);
            float dy = move(ready,1,-1,reveal>1?-1:reveal);
            if (reveal < .70) require(dy == -2.5f, "rise consumed by clouds");
            require(dy >= last, "replayed arrival");
            last = dy;
        }
        require(last==0,"landing did not finish");
        for (int i=0;i<fps;i++) require(move(f,1,-1,-1)==0,"arrival restarted on OPEN");
        for (int i=0;i<fps;i++) require(move(f,1+Math.sin(i*.45),-1,-1)==0,"bounce");
    }

    void stop() {
        for (int i=0;i<4*fps;i++) move(f,-30.+28.*i/(4*fps),-1,-1);
        float last = move(f,-2,-1,-1);
        require(last< -1,"missing lowered upper edge");
        for (int i=0;i<fps;i++) {
            float dy = move(f,-2,-1,-1);
            require(dy>=last,"sag after stop");
            last = dy;
        }
        require(last==0, "hanging after stop");
    }

    void interrupt() {
        for (int i=0;i<3*fps;i++) move(f,-30.+31.*i/(3*fps),1,-1);
        float last = move(f,1,1,-1);
        require(last < -.1f, "did not start");
        for (VaultNet.Frame next : new VaultNet.Frame[]{frame(Journey.Phase.COMBAT,0),frame(Journey.Phase.OPEN,1),f}) {
            for (int i=0;i<fps;i++) {
                float dy=move(next,1,1,-1);
                require(dy>=last && dy-last < 1, "interruption pop");
                last=dy;
            }
            require(last==0,"not settled");
        }
    }

    public static void main(String[] args) {
        for (int fps : new int[]{15,30,60,144}) for(int floor=0;floor<5;floor++) {
            for (int sign : new int[]{-1,1}) for(int speed : new int[]{6,12})
                new VerticalEdge(floor,fps).pass(sign,speed);
            new VerticalEdge(floor,fps).land();
            new VerticalEdge(floor,fps).stop();
            new VerticalEdge(floor,fps).interrupt();
        }
        System.out.println("PASS 80 vertical entrances, 20 landings, 20 stops, 20 combat/offer transitions");
    }
}
