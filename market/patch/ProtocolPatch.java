import java.util.jar.JarFile;
import java.nio.file.*;
import jdk.internal.org.objectweb.asm.*;
import jdk.internal.org.objectweb.asm.tree.*;

/** Both ends must understand the extended PortWire snapshots and market actions. */
public final class ProtocolPatch {
    public static void main(String[] args)throws Exception{
        String path="io/embercrypt/VaultNet.class";
        var dest=Path.of(args[1],path);
        var c=new ClassNode();
        try(var jar=new JarFile(args[0])){
            new ClassReader(jar.getInputStream(jar.getJarEntry(path))).accept(c,0);
        }
        int guards=0;
        for(var m:c.methods)for(var node:m.instructions)
            if(node instanceof LdcInsnNode i&&"45".equals(i.cst)){i.cst="46";guards++;}
        if(guards!=3)throw new AssertionError("protocol hooks "+guards);
        var w=new ClassWriter(0);
        c.accept(w);
        Files.createDirectories(dest.getParent());
        Files.write(dest,w.toByteArray());
        System.out.println("PASS protocol 46, three version checks");
    }
}
