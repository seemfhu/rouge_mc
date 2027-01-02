import java.nio.file.*;
import java.util.jar.*;
import jdk.internal.org.objectweb.asm.*;
import jdk.internal.org.objectweb.asm.tree.*;
import static jdk.internal.org.objectweb.asm.Opcodes.*;

public final class PatchDive {
    private static final String PKG = "io/embercrypt/";
    private static final String TARGET = PKG + "Dive.class";
    private static final String TICK = "(Lnet/minecraft/server/level/ServerPlayer;Lio/embercrypt/Journey;Lio/embercrypt/Raid;Z)V";
    private static final String WATER = "(IIIIZLjava/util/List;Ljava/util/List;Ljava/util/List;I)V";
    public static void main(String[] args) throws Exception {
        ClassReader in;
        try (var jar = new JarFile(args[0])) {
            if (jar.getEntry(PKG+"WaterPrice.class")!=null) throw new IllegalArgumentException("already patched");
            in = new ClassReader(jar.getInputStream(jar.getJarEntry(TARGET)));
        }
        ClassNode cn = new ClassNode();
        in.accept(cn,0);
        int matches=0;
        for (var m : cn.methods) {
            if (!m.name.equals("tick") || !m.desc.equals(TICK)) continue;
            for (var node : m.instructions.toArray()) {
                if (!(node instanceof MethodInsnNode c) || c.getOpcode()!=INVOKESPECIAL ||
                    !c.owner.equals(PKG+"VaultNet$Water") || !c.name.equals("<init>") || !c.desc.equals(WATER)) continue;
                var before = node.getPrevious();
                while (before != null && before.getOpcode()<0) before=before.getPrevious();
                if (!(before instanceof MethodInsnNode p) || p.getOpcode()!=INVOKEVIRTUAL ||
                    !p.owner.equals(PKG+"Blessings") || !p.name.equals("refreshPrice") || !p.desc.equals("()I"))
                    throw new IllegalArgumentException("unrecognized price source, no output");
                // int -> int, same stack depth and local variables. Existing frames are valid.
                m.instructions.insertBefore(node, new MethodInsnNode(INVOKESTATIC,PKG+"WaterPrice","legacy","(I)I",false));
                matches++;
            }
        }
        if (matches!=1) throw new IllegalArgumentException("unexpected number of projection sites: "+matches);
        var out = new ClassWriter(in,0);
        cn.accept(out);
        var path=Path.of(args[1],TARGET);
        Files.createDirectories(path.getParent());
        Files.write(path,out.toByteArray());
        System.out.println("One legacy Water price site adapted; FireBuild/FireView/VaultNet.Water unchanged");
    }
}
