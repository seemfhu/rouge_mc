import java.io.*;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;
import java.util.zip.*;
import jdk.internal.org.objectweb.asm.*;
import jdk.internal.org.objectweb.asm.commons.ClassRemapper;
import jdk.internal.org.objectweb.asm.commons.Remapper;
import jdk.internal.org.objectweb.asm.tree.*;
import static jdk.internal.org.objectweb.asm.Opcodes.*;

/** Optional offline build from a supplied Skywake 0.10.0. Only the isolated
 * render graph is included. No second mod, item registration or travel code. */
public final class ShipKit {
    static final String CLIENT="io/embercrypt/client/",OUT=CLIENT+"sail/",SRC="dev/skywake/";
    static final String HASH="307009bb5a21ff9793798516aa79648897fda27c83adedf8da4e1c36dfda9680";
    static final List<String> SCENE=List.of("Projection","Deck","Rules","Quality","Quality$Mode","Quality$Tier",
            "NightSea","NightSea$Part","NightSea$Target");
    static final Remapper move=new Remapper(){
        public String map(String name){return name.startsWith(SRC)?OUT+name.substring(SRC.length()):name;}
        public Object mapValue(Object o){
            if(o instanceof String s)return s.replace("/assets/skywake/","/assets/ember_sail/");
            return super.mapValue(o);
        }
    };
    static byte[] read(ZipFile z,String key)throws Exception{
        try(var stream=z.getInputStream(Objects.requireNonNull(z.getEntry(key),key))){return stream.readAllBytes();}
    }
    static ClassNode parse(byte[] bytes){
        ClassNode n=new ClassNode();new ClassReader(bytes).accept(n,ClassReader.SKIP_DEBUG);return n;
    }
    static byte[] encode(ClassNode n,boolean relocate){
        ClassWriter cw=new ClassWriter(ClassWriter.COMPUTE_MAXS);
        n.accept(relocate?new ClassRemapper(cw,move):cw);
        return cw.toByteArray();
    }
    static MethodNode method(ClassNode n,String name){
        return n.methods.stream().filter(m->m.name.equals(name)).findFirst().orElseThrow();
    }
    // The statue uses an external model layer from Wishing Fountain. Neither
    // that model nor the third-party skin is part of the supplied ship.
    static void withoutStatue(ClassNode n){
        var list=method(n,"load").instructions;
        AbstractInsnNode start=null,end=null;
        for(var i:list){
            if(i instanceof TypeInsnNode t&&i.getOpcode()==NEW&&t.desc.equals(SRC+"NightSea$Part"))start=i;
            if(i instanceof MethodInsnNode m&&m.owner.equals(SRC+"FountainView")&&m.name.equals("load"))end=i;
        }
        if(start==null||end==null||list.indexOf(start)>=list.indexOf(end))throw new IllegalStateException("Scene format");
        var after=end.getNext();
        while(start!=after){var next=start.getNext();list.remove(start);start=next;}
        var draw=method(n,"draw").instructions;
        for(var i:draw.toArray())if(i instanceof MethodInsnNode m&&m.owner.equals(SRC+"FountainView")&&m.name.equals("texture"))
            draw.set(i,new InsnNode(ICONST_0));
    }
    static void put(ZipOutputStream out,String name,byte[] bytes)throws Exception{
        var e=new ZipEntry(name);e.setTime(1704067200000L);
        out.putNextEntry(e);out.write(bytes);out.closeEntry();
    }
    public static void main(String[] args)throws Exception{
        var source=Path.of(args[1]);
        var hash=HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(source)));
        if(!hash.equals(HASH))throw new IOException("Expected the supported Skywake 0.10.0 build");
        try(var base=new ZipFile(args[0]);var sky=new ZipFile(args[1]);
                var out=new ZipOutputStream(new BufferedOutputStream(Files.newOutputStream(Path.of(args[2]))))){
            out.setLevel(9);
            for(var entry:Collections.list(base.entries())){
                String name=entry.getName();byte[] data=read(base,name);
                if(name.equals(CLIENT+"SkywakeFilm.class")){
                    var n=parse(data);var factory=method(n,"openReturn");
                    // Leave the external mod, busy checks and error path alone.
                    // Only change the absent-mod return from null to the local bridge.
                    boolean installed=false;
                    for(var ins:factory.instructions.toArray())if(ins.getOpcode()==ACONST_NULL){
                        factory.instructions.set(ins,new MethodInsnNode(INVOKESTATIC,CLIENT+"VoyageLoader","open",factory.desc,false));
                        installed=true;break;
                    }
                    if(!installed)throw new IllegalStateException("Unknown film factory");
                    for(var i:method(n,"sound").instructions)if(i instanceof LdcInsnNode l&&"skywake".equals(l.cst))l.cst="ember_sail";
                    data=encode(n,false);
                }
                if(name.equals("README.md"))data=("本地内置版含 Skywake 0.10.0 的夜航渲染资源。未安装完整模组时省略许愿喷泉雕像。\n\n"+new String(data,java.nio.charset.StandardCharsets.UTF_8)).getBytes(java.nio.charset.StandardCharsets.UTF_8);
                put(out,name,data);
            }
            put(out,CLIENT+"VoyageLoader.class",Files.readAllBytes(Path.of(args[3],CLIENT+"VoyageLoader.class")));
            for(var cls:SCENE){
                var n=parse(read(sky,SRC+cls+".class"));
                if(cls.equals("NightSea"))withoutStatue(n);
                put(out,OUT+cls+".class",encode(n,true));
            }
            for(var entry:Collections.list(sky.entries())){
                String name=entry.getName();
                if(!name.matches("assets/skywake/(sea/night[.]bin|shaders/[a-z]+[.](frag|vert)|sounds[.]json|sounds/(waves|sail|guide)[.]ogg)"))continue;
                byte[] data=read(sky,name);
                if(name.endsWith("sounds.json"))data=new String(data).replace("skywake:","ember_sail:").getBytes();
                put(out,name.replace("assets/skywake/","assets/ember_sail/"),data);
            }
            put(out,"META-INF/EmberCrypt-Skywake.txt",("Skywake 0.10.0 | All Rights Reserved\nLocal visual integration from a supplied archive. SHA-256 "+HASH+"\n").getBytes());
        }
    }
}
