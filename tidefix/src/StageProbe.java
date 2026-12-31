package io.embercrypt.client;

import java.io.IOException;
import net.minecraft.client.Minecraft;
import static org.lwjgl.opengl.GL33C.*;

/** Samples the existing target. Never binds, draws or reads pixels. */
final class StageProbe {
    private static final long[] last = new long[4];
    private static final String[] passState = {"-","-","-","-"};
    private static final String[] links = {"-","-","-"};
    private static final String[] names = {"storm","squall","tidewindow"};
    private static String gl = "-";
    private static int next;
    private StageProbe(){}

    static void check(int pass) {
        long now = System.nanoTime();
        if (last[pass] != 0 && now-last[pass] < 1_000_000_000L) return;
        last[pass] = now;
        try {
            if (!VaultView.active()) { passState[pass]="outside"; return; }
            if (FloorTide.pauseEffects()) { passState[pass]="veil"; return; }
            if ("-".equals(gl)) gl=glGetInteger(0x821B)+"."+glGetInteger(0x821C);
            passState[pass]=target();
            if (pass==0 && next<names.length) {
                int i=next++;
                links[i]=test(names[i]);
            }
        } catch (RuntimeException | LinkageError e) { passState[pass]="query-error"; }
    }

    private static String target() {
        var rt=Minecraft.m_91087_().m_91385_();
        if (rt==null || rt.f_83920_<=0) return "no-main-target";
        if (!rt.f_83919_) return "no-depth";
        if (glGetInteger(36010)!=rt.f_83920_) return "read-target-changed";
        if (glGetInteger(36006)!=rt.f_83920_) return "draw-target-changed";
        if (glGetInteger(32937)!=0) return "multisample";
        if (glIsEnabled(3089)) return "scissor";
        if (glIsEnabled(2960)) return "stencil";
        if (glGetInteger(34854)!=0) return "multiple-draw-buffers";
        if (glGetInteger(35055)!=0) return "unpack-buffer";
        int depth=rt.m_83980_();
        if (depth<=0) return "no-depth-id";
        if (glGetFramebufferAttachmentParameteri(36009,36096,36048)!=5890) return "depth-not-texture";
        if (glGetFramebufferAttachmentParameteri(36009,36096,36049)!=depth) return "foreign-depth";
        int[] v=new int[4];
        glGetIntegerv(2978,v);
        if (v[0]!=0 || v[1]!=0 || v[2]!=rt.f_83915_ || v[3]!=rt.f_83916_) return "viewport";
        return VaultView.projection()==null?"no-projection":"ok";
    }

    private static String test(String name) {
        int id=0;
        String step="read";
        try {
            String v=PortalSurface.resource(name+".vert"), f=PortalSurface.resource(name+".frag");
            if ("tidewindow".equals(name)) f=Tides.paint(f);
            step="compile-link";
            id=PortalSurface.link(v,f);
            return id>0?"ok":"no-program";
        } catch (IOException | RuntimeException | LinkageError e) {
            return step+"-failed";
        } finally {
            if(id>0) glDeleteProgram(id);
        }
    }

    static String summary() {
        return "GL="+gl+" targets[early,rain,portal,end]="+String.join(",",passState)
            +" link[storm,squall,tidewindow]="+String.join(",",links);
    }
}
