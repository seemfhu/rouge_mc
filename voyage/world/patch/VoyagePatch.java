import java.io.*;
import java.util.*;
import java.util.jar.*;
import java.nio.file.*;
import jdk.internal.org.objectweb.asm.*;
import jdk.internal.org.objectweb.asm.tree.*;
import static jdk.internal.org.objectweb.asm.Opcodes.*;

/** Pinned to the TideRise assembly. No runtime transformer or new mixin. */
public final class VoyagePatch {
    private static final String R="io/embercrypt/",J="L"+R+"Journey;",V=R+"Voyage",
        P="Lnet/minecraft/server/level/ServerPlayer;",L="Lnet/minecraft/server/level/ServerLevel;";
    static final Map<String,ClassNode> classes=new TreeMap<>();
    static MethodNode method(String owner,String name){
        var methods=classes.get(R+owner).methods.stream().filter(m->m.name.equals(name)).toList();
        if(methods.size()!=1)throw new IllegalStateException(owner+"."+name);
        return methods.get(0);
    }
    static MethodInsnNode call(String owner,String name,String desc){return new MethodInsnNode(INVOKESTATIC,owner,name,desc,false);}
    static VarInsnNode load(int n){return new VarInsnNode(ALOAD,n);}
    static void guard(MethodNode m,AbstractInsnNode... code){
        var p=new InsnList();var cont=new LabelNode();
        boolean branch=false;
        for(var node:code){
            if(node==null){branch=true;p.add(new JumpInsnNode(IFEQ,cont));}
            else p.add(node);
        }
        if(branch){p.add(cont);p.add(new FrameNode(F_SAME,0,null,0,null));}
        m.instructions.insert(p);
    }
    static void server(){
        var phase=classes.get(R+"Journey").fields.stream().filter(f->f.name.equals("phase")).findFirst().orElseThrow();
        phase.access&=~ACC_PRIVATE;
        method("Passage","group").access&=~ACC_PRIVATE;
        method("VaultWorld","cells").access&=~ACC_PRIVATE;
        guard(method("MoonParty","tick"),load(1),load(2),load(3),call(V,"tick","("+L+J+"L"+R+"VaultWorld;)Z"),null,new InsnNode(RETURN));
        for(var name:List.of("x","z"))
            guard(method("Journey",name),load(0),call(V,"detached","("+J+")Z"),null,load(0),
                    call(V,name,"("+J+")I"),new InsnNode(IRETURN));
        guard(method("Journey","role"),load(0),call(V,"side","("+J+")I"),null,
                new FieldInsnNode(GETSTATIC,R+"Branch","HUNT","L"+R+"Branch;"),new InsnNode(ARETURN));
        for(String name:List.of("eligible","settle")){
            boolean settle=name.equals("settle");
            var m=method(settle?"Dive":"FireHooks",name);
            if(settle)guard(m,load(2),call(V,"onIsland","("+J+")Z"),null,new InsnNode(RETURN));
            else guard(m,load(0),call(V,"onIsland","("+J+")Z"),null,new InsnNode(ICONST_0),new InsnNode(IRETURN));
        }
        for(var pair:List.of("Raid.reset","EmberCrypt.finishExit")){
            var p=pair.split("\\.");
            guard(method(p[0],p[1]),load(0),call(V,"release","("+P+")V"));
        }
        guard(method("FireHooks","action"),load(1),call(V,"voting","("+P+")Z"),null,new InsnNode(RETURN));
        for(var pair:List.of("Raid.change","Passage.logout")){
            var parts=pair.split("\\.");
            var m=method(parts[0],parts[1]);
            boolean hooked=false;
            for(var node:m.instructions.toArray())if(node instanceof VarInsnNode i&&i.getOpcode()==ASTORE&&i.var==1){
                var cleanup=new InsnList();cleanup.add(load(1));cleanup.add(call(V,"release","("+P+")V"));
                m.instructions.insert(i,cleanup);hooked=true;break;
            }
            if(!hooked)throw new AssertionError(pair);
        }
        // The first identify is inside Raid.death, after cancellation, server,
        // active combat and run/node guard checks, before the per-player loop.
        var death=method("Raid","death");boolean hookedDeath=false;
        for(var node:death.instructions.toArray())if(node instanceof MethodInsnNode i&&
               i.owner.equals(R+"Bestiary")&&i.name.equals("identify")){
            var event=new InsnList();event.add(load(3));event.add(load(1));
            event.add(call(V,"death","("+J+"Lnet/minecraft/world/entity/Mob;)V"));
            death.instructions.insertBefore(i,event);hookedDeath=true;break;
        }
        if(!hookedDeath)throw new AssertionError("guard death");
        int shifted=0;
        for(var m:List.of(method("FoeMotion$Court","<init>"),method("Raid","pursuit"),method("Encounter","inCourt"))){
            for(var node:m.instructions.toArray())if(node instanceof MethodInsnNode i&&i.owner.equals(R+"StormCourt")&&i.name.equals("arena")){
                i.owner=V;i.name="atSea";shifted++;
            }
        }
        if(shifted!=3)throw new AssertionError("court hooks "+shifted);
        int attacks=0;
        var step=method("Encounter","step");
        for(var node:step.instructions.toArray())if(node instanceof MethodInsnNode i&&i.owner.equals(R+"Bestiary")&&i.name.equals("pattern")){
            step.instructions.insertBefore(i,load(2));
            step.instructions.set(i,call(R+"Privateers","move","(L"+R+"Bestiary;IIZ"+J+")L"+R+"Battle$Move;"));attacks++;
        }
        if(attacks!=1)throw new AssertionError("attack hooks "+attacks);
        guard(method("FireView","register"),load(0),call(R+"PortWire","register","(Lnet/minecraftforge/network/simple/SimpleChannel;)V"));
        guard(method("FireView","reset"),call(R+"PortWire","reset","()V"));
        int protocol=0;
        for(var m:classes.get(R+"VaultNet").methods)for(var node:m.instructions)
            if(node instanceof LdcInsnNode i&&"44".equals(i.cst)){i.cst="45";protocol++;}
        if(protocol!=3)throw new AssertionError("protocol hooks "+protocol);
    }
    static byte[] emit(ClassNode c){
        var w=new ClassWriter(ClassWriter.COMPUTE_MAXS);c.accept(w);return w.toByteArray();
    }
    public static void main(String[] args)throws Exception{
        Map<String,byte[]> before=new HashMap<>();
        try(JarFile input=new JarFile(args[0])){
            for(var entry:Collections.list(input.entries())){
                if(!entry.getName().startsWith(R)||!entry.getName().endsWith(".class"))continue;
                var c=new ClassNode();
                try(var stream=input.getInputStream(entry)){new ClassReader(stream).accept(c,0);}
                classes.put(c.name,c);before.put(c.name,emit(c));
            }
        }
        server();VoyageReportPatch.patch(classes);HarborUiPatch.patch(classes);
        int written=0;
        for(var c:classes.values()){
            var b=emit(c);if(Arrays.equals(before.get(c.name),b))continue;
            var path=Path.of(args[1],c.name+".class");
            Files.createDirectories(path.getParent());Files.write(path,b);written++;
        }
        System.out.println("Binary hooks: "+written+" changed classes");
    }
}
