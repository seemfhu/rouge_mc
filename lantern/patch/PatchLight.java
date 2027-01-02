import java.nio.file.*;
import java.util.jar.*;
import java.util.*;
import jdk.internal.org.objectweb.asm.*;
import jdk.internal.org.objectweb.asm.tree.*;
import static jdk.internal.org.objectweb.asm.Opcodes.*;

/** Use the existing F9, F8 and terrain state. Reduced clouds use the engine's
 * compatibility renderer, never bypassing the cover, landing or reveal checks. */
public final class PatchLight {
    static final String PKG="io/embercrypt/client/";
    static void patch(JarFile file,Path output,String name,String... exposed)throws Exception{
        String path=PKG+name+".class";
        ClassReader reader=new ClassReader(file.getInputStream(file.getJarEntry(path)));
        ClassNode c=new ClassNode(); reader.accept(c,0);
        var remaining=new HashSet<>(List.of(exposed));
        for(var f:c.fields)if(remaining.remove(f.name))f.access&=~ACC_PRIVATE;
        for(var m:c.methods)if(remaining.remove(m.name))m.access&=~ACC_PRIVATE;
        if(!remaining.isEmpty())throw new IllegalStateException("Unknown fields "+remaining);
        if(name.equals("FloorTide")){
            int hooks=0;
            for(var m:c.methods)if(m.name.equals("render")||m.name.equals("hud")){
                for(var i:m.instructions.toArray())if(i instanceof FieldInsnNode f && f.getOpcode()==GETFIELD &&
                        f.owner.equals(PKG+"FloorTide$Clip")&&f.name.equals("compat")&&f.desc.equals("Z")){
                    var hook=new InsnList();
                    hook.add(new FieldInsnNode(GETSTATIC,PKG+"LanternSettings","lightClouds","Z"));
                    hook.add(new InsnNode(IOR));
                    m.instructions.insert(i,hook);hooks++;
                }
            }
            if(hooks!=2)throw new IllegalStateException("Unexpected cloud guards: "+hooks);
        }
        var cw=new ClassWriter(reader,ClassWriter.COMPUTE_MAXS);c.accept(cw);
        Files.createDirectories(output.resolve(PKG));Files.write(output.resolve(path),cw.toByteArray());
    }
    public static void main(String[] args)throws Exception{
        try(var jar=new JarFile(args[0])){
            var out=Path.of(args[1]);
            patch(jar,out,"VaultBloom","preset","unavailable","LABEL");
            patch(jar,out,"QuayRise","enabled","compatible");
            patch(jar,out,"FloorTide");
        }
    }
}
