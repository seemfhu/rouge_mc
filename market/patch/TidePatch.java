import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.jar.JarFile;
import jdk.internal.org.objectweb.asm.*;
import jdk.internal.org.objectweb.asm.tree.*;
import static jdk.internal.org.objectweb.asm.Opcodes.*;

/** Overlay only the base classes that contain the cast call or stale hints.
 * The existing single-gate check, every-third-cast counter, hit loop and
 * battle protocol are deliberately left alone. Preserve any earlier patches. */
public final class TidePatch {
    private static final String ROOT="io/embercrypt/", CHOICE=ROOT+"TideChoice", CAST=ROOT+"Battle$Cast";
    private static final String LOCK="(ILio/embercrypt/Battle$Move;DDDDII)Ljava/util/List;";
    private static final Map<String,String> HINTS=Map.ofEntries(
        Map.entry("§6单闸制胜  §f额外 12 金币 · 领取秘宝后升层","§6单闸制胜  §f+5 经验 · 精英祝福免费刷新一次"),
        Map.entry("§b石桥升起  §f保留潮汐可获 12 金，也可再开一闸消潮","§b石桥升起  §f单闸胜利 +5 经验和一次精英免费刷新 · 双闸消潮"),
        Map.entry("单闸制胜 +12 金币  ·  双闸消潮","单闸 +5 经验和一次精英免费刷新 · 双闸消潮"),
        Map.entry("单闸每三招双带潮汐，走中央水道","每三招，单开西闸躲紫圈，单开东闸走中线"),
        Map.entry("+12金","+5经验"),
        Map.entry("单闸胜王 +12 金","单闸胜利 +5 经验"),
        Map.entry("双闸消潮 · 无额外金","精英免费刷新一次"),
        Map.entry("不再获得额外金币","无单闸奖励"),
        Map.entry("消潮 · 放弃额外金","消潮 · 无单闸奖励"),
        Map.entry("北市 · 行商补给","北市 · 铭刻与重铸"),
        Map.entry("限购一件 · 可离开","靠近摊位按 J")
    );

    private static void change(ClassNode type,int expected) {
        int edits=0;
        for (MethodNode method:type.methods) for (var insn:method.instructions.toArray()) {
            if(type.name.equals(ROOT+"Encounter") && method.name.equals("step") &&
                    insn instanceof MethodInsnNode call && call.owner.equals(ROOT+"Patterns") &&
                    call.name.equals("lock") && call.desc.equals(LOCK)) {
                if(!method.desc.startsWith("(Lnet/minecraft/server/level/ServerLevel;Lio/embercrypt/Journey;Lio/embercrypt/VaultWorld;Lnet/minecraft/world/entity/Mob;Lio/embercrypt/Encounter$Actor;Lnet/minecraft/server/level/ServerPlayer;"))
                    throw new IllegalStateException("Encounter.step ABI changed");
                var args=new InsnList();
                for(String name:new String[]{"id","node","visited"}){
                    args.add(new VarInsnNode(ALOAD,2));
                    args.add(new MethodInsnNode(INVOKEVIRTUAL,ROOT+"Journey",name,"()I",false));
                }
                for(String name:new String[]{"m_20185_","m_20189_"}){
                    args.add(new VarInsnNode(ALOAD,6));
                    args.add(new MethodInsnNode(INVOKEVIRTUAL,"net/minecraft/server/level/ServerPlayer",name,"()D",false));
                }
                method.instructions.insertBefore(call,args);
                call.owner=CHOICE;
                call.desc=LOCK.replace(")","IIIDD)");
                edits++;
            }
            if(type.name.equals(ROOT+"client/ThreatHud") && insn instanceof FieldInsnNode field &&
                    field.owner.equals(ROOT+"Battle$Move") && (field.name.equals("title") || field.name.equals("hint")) &&
                    field.getPrevious() instanceof MethodInsnNode read && read.owner.equals(CAST) && read.name.equals("move")) {
                method.instructions.remove(read);
                method.instructions.set(field,new MethodInsnNode(INVOKESTATIC,CHOICE,field.name,"(L"+CAST+";)Ljava/lang/String;",false));
                edits++;
            }
            if(insn instanceof LdcInsnNode constant && constant.cst instanceof String text && HINTS.containsKey(text)) {
                constant.cst=HINTS.get(text);
                edits++;
            }
        }
        if(edits!=expected)throw new IllegalStateException("Unexpected "+type.name+" matches: "+edits+" instead of "+expected);
    }

    public static void main(String[] args) throws Exception {
        Path out=Path.of(args[1]);
        try(var jar=new JarFile(args[0])) {
            for(var target:Map.of("Encounter",1,"client/ThreatHud",2,"Journey",2,"Scout",2,"client/MoonHud",7).entrySet()) {
                String entry=ROOT+target.getKey()+".class";
                Path file=out.resolve(entry);
                ClassNode type=new ClassNode();
                try(var input=Files.isRegularFile(file)?Files.newInputStream(file):jar.getInputStream(jar.getJarEntry(entry))) {
                    new ClassReader(input).accept(type,0);
                }
                change(type,target.getValue());
                ClassWriter writer=new ClassWriter(ClassWriter.COMPUTE_MAXS);
                type.accept(writer);
                Files.createDirectories(file.getParent());
                Files.write(file,writer.toByteArray());
            }
        }
    }
}
