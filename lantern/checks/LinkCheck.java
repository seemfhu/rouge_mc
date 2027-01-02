import jdk.internal.org.objectweb.asm.*;
import jdk.internal.org.objectweb.asm.tree.*;
import java.nio.file.*;
import java.util.*;
import java.util.jar.*;
import static jdk.internal.org.objectweb.asm.Opcodes.*;

/** A stale name or method descriptor could pass a partial UI harness and
 * produce a NoSuchMethodError elsewhere in a live game. Check the full JAR. */
public final class LinkCheck {
    static Map<String,ClassNode> classes=new HashMap<>();
    static Set<String> missing=new TreeSet<>(),oldExternals=new TreeSet<>(),newExternals=new TreeSet<>();
    static int edges;
    static boolean has(String owner,String key,boolean method) {
        ClassNode c=classes.get(owner);
        if(c==null)return !owner.startsWith("io/embercrypt/");
        if(method&&c.methods.stream().anyMatch(m->(m.name+m.desc).equals(key)))return true;
        if(!method&&c.fields.stream().anyMatch(f->(f.name+f.desc).equals(key)))return true;
        if(key.startsWith("<init>"))return false;
        for(String i:c.interfaces)if(classes.containsKey(i)&&has(i,key,method))return true;
        if(classes.containsKey(c.superName))return has(c.superName,key,method);
        return !c.superName.equals("java/lang/Object");
    }
    static void ref(boolean original,String from,String owner,String name,String desc,boolean method){
        if(owner.startsWith("io/embercrypt/")){
            if(!original){
                edges++;
                if(!has(owner,name+desc,method))missing.add(from+" -> "+owner+"."+name+desc);
            }
        }else if(owner.startsWith("net/")||owner.startsWith("com/mojang/")){
            (original?oldExternals:newExternals).add(owner+"."+name+desc);
        }
    }
    static void scan(ClassNode c,boolean original){
        for(var m:c.methods)for(var ins:m.instructions.toArray()){
            if(ins instanceof MethodInsnNode n)ref(original,c.name,n.owner,n.name,n.desc,true);
            if(ins instanceof FieldInsnNode n)ref(original,c.name,n.owner,n.name,n.desc,false);
            if(ins instanceof InvokeDynamicInsnNode dyn)
                for(Object arg:dyn.bsmArgs)if(arg instanceof Handle h)ref(original,c.name,h.getOwner(),h.getName(),h.getDesc(),h.getTag()>=5);
        }
    }
    public static void main(String[] args)throws Exception{
        var changed=new HashSet<String>();
        try(var base=new JarFile(args[0]);var jar=new JarFile(args[1])){
            for(var e:Collections.list(jar.entries()))if(e.getName().endsWith(".class")&&e.getName().startsWith("io/embercrypt/")){
                String name=e.getName();byte[] b=jar.getInputStream(e).readAllBytes();
                ClassNode now=new ClassNode();new ClassReader(b).accept(now,ClassReader.SKIP_FRAMES|ClassReader.SKIP_DEBUG);
                classes.put(now.name,now);
                if(base.getJarEntry(name)!=null){
                    byte[] original=base.getInputStream(base.getJarEntry(name)).readAllBytes();
                    boolean same=Arrays.equals(original,b);ClassNode before=now;
                    if(!same){before=new ClassNode();new ClassReader(original).accept(before,ClassReader.SKIP_FRAMES|ClassReader.SKIP_DEBUG);}
                    scan(before,true);
                    if(same)continue;
                }
                changed.add(now.name);
            }
        }
        for(var c:classes.values())scan(c,false);
        newExternals.removeAll(oldExternals);
        if(!missing.isEmpty())throw new AssertionError("Missing internal references: "+missing.stream().limit(10).toList());
        System.out.println("PASS mod linkage: "+edges+" references, "+changed.size()+" changed classes. New external calls: "+newExternals);
    }
}
