import java.util.Map;
import jdk.internal.org.objectweb.asm.tree.*;
import static jdk.internal.org.objectweb.asm.Opcodes.*;

/** Add one offline extension point to the existing async bake and one at shader preparation. */
public final class GlossPatch {
    private static final String CLIENT="io/embercrypt/client/";
    public static void patch(Map<String,ClassNode> classes) {
        ClassNode field=classes.get(CLIENT+"ShadeField"), pass=classes.get(CLIENT+"DepthCue");
        int taps=0;
        for(var m:field.methods) if(m.name.equals("tile") && m.desc.equals("(Ljava/nio/ByteBuffer;II)V")) {
            for(var n:m.instructions.toArray())if(n.getOpcode()==RETURN){
                InsnList l=new InsnList();
                l.add(new VarInsnNode(ALOAD,1));
                l.add(new VarInsnNode(ILOAD,2));
                l.add(new VarInsnNode(ILOAD,3));
                for(String name:new String[]{"volume","floors","water"}) {
                    l.add(new VarInsnNode(ALOAD,0));
                    l.add(new FieldInsnNode(GETFIELD,field.name,name,name.equals("floors")?"[F":"[B"));
                }
                l.add(new MethodInsnNode(INVOKESTATIC,CLIENT+"FireGloss","tile","(Ljava/nio/ByteBuffer;II[B[F[B)V",false));
                m.instructions.insertBefore(n,l);
                taps++;
            }
        }
        if(taps!=1)throw new IllegalArgumentException("Unexpected ShadeField.tile layout");
        int shaders=0;
        for(var m:pass.methods)if(m.name.equals("prepare"))for(var n:m.instructions.toArray()){
            if(n instanceof MethodInsnNode call && call.owner.equals(CLIENT+"PortalSurface") &&
               call.name.equals("resource") && call.getPrevious() instanceof LdcInsnNode path &&
               "depthcue.frag".equals(path.cst)){
                m.instructions.insert(n,new MethodInsnNode(INVOKESTATIC,CLIENT+"FireGloss","shader",call.desc,false));
                shaders++;
            }
        }
        if(shaders!=1)throw new IllegalArgumentException("Unexpected DepthCue.prepare layout");
    }
}
