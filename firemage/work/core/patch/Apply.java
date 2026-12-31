import java.util.*;
import java.util.jar.*;
import java.nio.file.*;
import jdk.internal.org.objectweb.asm.*;
import jdk.internal.org.objectweb.asm.tree.*;
import static jdk.internal.org.objectweb.asm.Opcodes.*;

/** Offline integration against the verified 2.9.1 Forge binary. No runtime transformer. */
public class Apply {
    static final String ROOT="io/embercrypt/", FIRE=ROOT+"FireBuild", B=ROOT+"Blessings", HOOK=ROOT+"FireHooks", VIEW=ROOT+"FireView",
        P="Lnet/minecraft/server/level/ServerPlayer;", J="L"+ROOT+"Journey;", K="L"+ROOT+"Kit;", CHANNEL="Lnet/minecraftforge/network/simple/SimpleChannel;";
    static MethodNode get(ClassNode cls,String name){
        var methods=cls.methods.stream().filter(m->m.name.equals(name)).toList();
        if(methods.size()!=1)throw new IllegalStateException(cls.name+"."+name+" matched "+methods.size());
        return methods.get(0);
    }
    static MethodInsnNode call(String c,String m,String desc){return new MethodInsnNode(INVOKESTATIC,c,m,desc,false);}
    static void patch(Map<String, ClassNode> c){
        ClassNode base=c.get(B);
        base.access&=~ACC_FINAL;
        for(FieldNode f:base.fields)
            if(Set.of("xp","coins","clears","picks","refund","refreshes","premium","data","ranks","serial","hand","offers").contains(f.name))
                f.access&=~ACC_PRIVATE;
        int changed=0;
        for(var m:c.get(ROOT+"Kit").methods)if(m.name.equals("<init>"))for(var n:m.instructions){
            if(n instanceof TypeInsnNode t&&t.desc.equals(B)&&t.getOpcode()==NEW){t.desc=FIRE;changed++;}
            if(n instanceof MethodInsnNode i&&i.name.equals("<init>")&&i.owner.equals(B)){i.owner=FIRE;changed++;}
        }
        if(changed!=2)throw new IllegalStateException("Kit constructor mismatch");
        var vault=c.get(ROOT+"VaultNet");
        int protocol=0;
        for(var m:vault.methods)for(var n:m.instructions)if(n instanceof LdcInsnNode l&&"37".equals(l.cst)){l.cst="43";protocol++;}
        if(protocol!=3)throw new IllegalStateException("Unexpected protocol "+protocol);
        // Show the XP remaining within this level, while preserving unspent awards in the ledger.
        for(var m:c.get(ROOT+"client/WaterHud").methods)for(var n:m.instructions.toArray())
            if(n instanceof MethodInsnNode i&&i.owner.equals(ROOT+"VaultNet$Water")&&i.name.equals("xp")){
                InsnList after=new InsnList();after.add(new InsnNode(ICONST_5));after.add(new InsnNode(IREM));
                m.instructions.insert(i,after);
            }
        MethodNode register=get(vault,"register");
        var add=new InsnList();
        add.add(new FieldInsnNode(GETSTATIC,vault.name,"channel",CHANNEL));
        add.add(call(VIEW,"register","("+CHANNEL+")V"));
        register.instructions.insertBefore(register.instructions.getLast(),add);
        get(vault,"clear").instructions.insert(call(VIEW,"reset","()V"));
        var flow=get(c.get(ROOT+"client/TacticalFlow"),"tick");
        var poses=new InsnList();
        poses.add(new VarInsnNode(ALOAD,0));poses.add(new VarInsnNode(ILOAD,1));
        poses.add(call(ROOT+"client/FireCastPlayer","tick",flow.desc));
        flow.instructions.insert(poses);
        get(c.get(ROOT+"client/FloorTide"),"logout").instructions.insert(call(ROOT+"client/FireCastPlayer","reset","()V"));
        for(var method:c.get(ROOT+"Loadout").methods)for(var n:method.instructions.toArray())
            if(n instanceof MethodInsnNode i&&i.owner.equals(ROOT+"Weapon$Power")&&i.name.equals("multiplier"))
                method.instructions.set(i,call(HOOK,"book",i.desc));
        var dive=c.get(ROOT+"Dive");
        for(var f:dive.fields)if(f.name.equals("kit")||f.name.equals("panel"))f.access&=~ACC_PRIVATE;
        MethodNode old=get(dive,"action");
        old.name="legacyAction";
        var action=new MethodNode(0,"action",old.desc,null,null);
        for(int i=0;i<3;i++)action.instructions.add(new VarInsnNode(ALOAD,i));
        action.instructions.add(call(HOOK,"action","(L"+dive.name+";"+old.desc.substring(1)));
        action.instructions.add(new InsnNode(RETURN));dive.methods.add(action);
        var onKill=new InsnList();
        onKill.add(new VarInsnNode(ALOAD,0));onKill.add(new VarInsnNode(ALOAD,1));
        onKill.add(call(HOOK,"onKill","(L"+dive.name+";"+P+")V"));
        get(dive,"kill").instructions.insert(onKill);
        MethodNode prepare=get(dive,"prepare");
        var begin=new InsnList();
        for(int i=0;i<3;i++)begin.add(new VarInsnNode(ALOAD,i));
        begin.add(call(HOOK,"prepare","(L"+dive.name+";"+P+J+")V"));
        prepare.instructions.insert(begin);
        MethodNode tick=get(dive,"tick");
        int combat=0;
        for(var n:tick.instructions.toArray())if(n instanceof MethodInsnNode i){
            if(i.owner.equals(ROOT+"Combat")&&i.name.equals("tick")){
                tick.instructions.set(i,call(HOOK,"attack","(L"+ROOT+"Combat;"+P+J+K+")L"+ROOT+"Combat$State;"));combat++;
            }
            if(i.owner.equals(ROOT+"Awakening")&&i.name.equals("tick")){
                tick.instructions.set(i,call(HOOK,"start","(L"+ROOT+"Awakening;"+P+J+")V"));combat++;
            }
        }
        if(combat!=2)throw new IllegalStateException("Combat call mismatch");
        var end=new InsnList();for(int i=0;i<3;i++)end.add(new VarInsnNode(ALOAD,i));
        end.add(new VarInsnNode(ILOAD,4));
        end.add(call(HOOK,"sync","(L"+dive.name+";"+P+J+"Z)V"));
        tick.instructions.insertBefore(tick.instructions.getLast(),end);
        var raid=c.get(ROOT+"Raid");
        MethodNode apply=get(raid,"apply");
        var attrs=new InsnList();attrs.add(new VarInsnNode(ALOAD,0));attrs.add(new VarInsnNode(ALOAD,1));attrs.add(new VarInsnNode(ILOAD,2));
        attrs.add(call(HOOK,"attributes","(L"+raid.name+";"+P+"Z)V"));
        apply.instructions.insert(attrs);
    }
    static byte[] bytes(ClassNode node){
        var out=new ClassWriter(ClassWriter.COMPUTE_MAXS);node.accept(out);return out.toByteArray();
    }
    static boolean baseName(String path){return path.endsWith("3.1.0-render.4-Forge-1.20.1.jar");}
    public static void main(String[] args)throws Exception{
        Map<String,ClassNode> classes=new HashMap<>();
        try(JarFile base=new JarFile(args[0])){
            for(var entry:Collections.list(base.entries())){
                if(!entry.getName().endsWith(".class"))continue;
                ClassNode node=new ClassNode();
                try(var in=base.getInputStream(entry)){new ClassReader(in).accept(node,0);}
                classes.put(node.name,node);
            }
        }
        Map<String,byte[]> before=new HashMap<>();
        classes.forEach((k,v)->before.put(k,bytes(v)));
        if(!baseName(args[0]))patch(classes);
        for(int i=2;i<args.length;i++)Class.forName(args[i]).getDeclaredMethod("patch",Map.class).invoke(null,classes);
        for(var c:classes.values()){
            byte[] content=bytes(c);
            if(Arrays.equals(before.get(c.name),content))continue;
            var path=Path.of(args[1],c.name+".class");
            Files.createDirectories(path.getParent());Files.write(path,content);
            System.out.println("Linked "+c.name);
        }
    }
}
