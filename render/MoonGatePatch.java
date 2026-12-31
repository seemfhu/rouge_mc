import jdk.internal.org.objectweb.asm.*;
import jdk.internal.org.objectweb.asm.tree.*;
import static jdk.internal.org.objectweb.asm.Opcodes.*;
import java.util.zip.ZipFile;
import java.nio.file.*;

/** Keep TideWindow's world-space origin, depth, culling, and GL state restoration.
 * Its previously open-only draw now also runs in the sealed exit encounter.
 * The shader sees the actual latch separately; no progression data is changed. */
public final class MoonGatePatch {
    static final String PKG="io/embercrypt/client/", FRAME="io/embercrypt/VaultNet$Frame";
    static final String GATE=PKG+"MoonGate";
    static void patch(String jar,String out) throws Exception {
        String path=PKG+"TideWindow.class";
        Path edited=Path.of(out,path);
        try(var z=new ZipFile(jar)){
            var r=new ClassReader(Files.exists(edited) ? Files.readAllBytes(edited)
                    : z.getInputStream(z.getEntry(path)).readAllBytes());
            var c=new ClassNode(); r.accept(c,0);
            int edits=0;
            for(var m:c.methods){
                var l=m.instructions;
                if(m.name.equals("active")){
                    // Other guards (seed, tier, exit room, node, quality, clouds)
                    // stay in the original method. No branch targets in the slice.
                    AbstractInsnNode first=null,last=null;
                    for(var n:l.toArray())if(n instanceof MethodInsnNode a){
                        if(a.owner.equals(FRAME) && a.name.equals("phase"))first=n;
                        if(a.owner.equals("io/embercrypt/Moon") && a.name.equals("cleared"))last=n;
                    }
                    if(first==null || last==null || last.getNext().getOpcode()!=IFEQ)
                        throw new IllegalStateException("Unknown gate predicate");
                    for(var n=first;n!=last;){
                        if(n==null || n instanceof FrameNode)throw new IllegalStateException("Gate flow changed");
                        var next=n.getNext();l.remove(n);n=next;
                    }
                    l.set(last,new MethodInsnNode(INVOKESTATIC,GATE,"visible","(L"+FRAME+";)Z",false));
                    edits++;
                }else if(m.name.equals("prepare")){
                    for(var n:l.toArray())if(n instanceof MethodInsnNode a && a.name.equals("resource") &&
                            a.owner.equals(PKG+"PortalSurface") && n.getPrevious() instanceof LdcInsnNode file &&
                            "tidewindow.frag".equals(file.cst)){
                        l.insert(n,new MethodInsnNode(INVOKESTATIC,PKG+"Tides","paint","(Ljava/lang/String;)Ljava/lang/String;",false));
                        edits++;
                    }
                    for(var n:l.toArray())if(n instanceof LdcInsnNode a && "Time".equals(a.cst)){
                        a.cst="Ferry";edits++;
                    }
                }else if(m.name.equals("draw")){
                    for(var n:l.toArray())if(n instanceof MethodInsnNode a && a.owner.equals("org/lwjgl/opengl/GL33C")){
                        if(a.name.equals("glUniform1f") && a.desc.equals("(IF)V")){
                            l.insertBefore(n,new VarInsnNode(ALOAD,2));
                            l.set(n,new MethodInsnNode(INVOKESTATIC,GATE,"bind","(IFL"+FRAME+";)V",false));
                            edits++;
                        }else if(a.name.equals("glDrawArrays") && n.getPrevious() instanceof IntInsnNode q && q.operand==6){
                            // 2 planes, 12 links x (4 inner/outer panels, 2 end caps,
                            // 2 front facets), 28 upwelling droplets. One draw.
                            l.set(q,new IntInsnNode(SIPUSH,6*(2+12*8+28)));
                            edits++;
                        }
                    }
                }else if(m.name.equals("logout")){
                    l.insert(new MethodInsnNode(INVOKESTATIC,GATE,"reset","()V",false));edits++;
                }
            }
            if(edits!=6)throw new IllegalStateException("TideWindow layout changed: "+edits);
            var w=new ClassWriter(r,ClassWriter.COMPUTE_MAXS);c.accept(w);
            Files.createDirectories(edited.getParent());Files.write(edited,w.toByteArray());
        }
    }
}
