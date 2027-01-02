import java.nio.file.*;
import java.util.jar.*;
import jdk.internal.org.objectweb.asm.*;
import jdk.internal.org.objectweb.asm.tree.*;
import static jdk.internal.org.objectweb.asm.Opcodes.*;

/** Keep caller descriptors and the original shop implementation intact. */
public final class PatchPanels {
    static final String C="io/embercrypt/client/";
    static final String G="Lnet/minecraft/client/gui/GuiGraphics;";
    static final String MARKET="("+G+"IIIILio/embercrypt/FireView;)V";
    static MethodNode get(ClassNode c,String name,String desc) {
        var targets=c.methods.stream().filter(m->m.name.equals(name)&&m.desc.equals(desc)&&(m.access&ACC_STATIC)!=0).toList();
        if(targets.size()!=1)throw new IllegalArgumentException(c.name+" "+name);
        return targets.get(0);
    }
    static void patch(JarFile jar, Path out, String owner) throws Exception {
        String key=C+owner+".class";
        var in=new ClassReader(jar.getInputStream(jar.getJarEntry(key)));
        ClassNode cn=new ClassNode();
        in.accept(cn,0);
        {
            MethodNode icon=get(cn,"icon","("+G+"IIII)V");
            var prefix=new InsnList();
            prefix.add(new VarInsnNode(ILOAD,1));
            prefix.add(new MethodInsnNode(INVOKESTATIC,C+"IconFallback","resolve","(I)I",false));
            prefix.add(new VarInsnNode(ISTORE,1));
            icon.instructions.insert(prefix);
        }
        var writer=new ClassWriter(in,0);
        cn.accept(writer);
        Files.createDirectories(out.resolve(C));
        Files.write(out.resolve(key),writer.toByteArray());
    }
    public static void main(String[] args) throws Exception {
        try (var jar=new JarFile(args[0])) {

            patch(jar,Path.of(args[1]),"CollectionBook");
        }
    }
}
