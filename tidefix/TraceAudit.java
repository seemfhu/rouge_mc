import java.util.*;
import java.util.zip.*;
import java.io.*;
import jdk.internal.org.objectweb.asm.*;
import jdk.internal.org.objectweb.asm.tree.*;
import jdk.internal.org.objectweb.asm.tree.analysis.*;
import static jdk.internal.org.objectweb.asm.Opcodes.*;

/** Offline JDK 17+ check for the rendering diagnostic build. Does not load the mod or its dependencies. */
public final class TraceAudit {
    static final String ROOT = "io/embercrypt/client/";
    static final String TRACE = ROOT+"RenderTrace";
    static final String EVENT = "net/minecraftforge/client/event/RenderLevelStageEvent";
    static int checked, compared, probes, extraStages, calls, jumps;
    static ClassNode trace;
    static void check(boolean ok, String reason) { if (!ok) throw new AssertionError(reason); }
    static byte[] read(ZipFile z, String key) throws IOException {
        try (InputStream i = z.getInputStream(z.getEntry(key))) { return i.readAllBytes(); }
    }
    static ClassNode load(ZipFile z, String key) throws IOException {
        ClassNode c = new ClassNode();
        new ClassReader(read(z,key)).accept(c,0);
        check(c.name.concat(".class").equals(key) && c.version <= V17, "Class path/version: "+key+" "+c.version);
        return c;
    }
    static void analyze(ClassNode c) throws Exception {
        for (MethodNode m : c.methods) {
            if ((m.access & (ACC_ABSTRACT | ACC_NATIVE)) != 0) continue;
            try { new Analyzer<BasicValue>(new BasicVerifier()).analyze(c.name,m); }
            catch(Exception e) { throw new IllegalStateException(c.name+"."+m.name+m.desc,e); }
            checked++;
        }
    }
    static boolean isTrace(AbstractInsnNode n) {
        return n instanceof MethodInsnNode m && m.owner.equals(TRACE);
    }
    static boolean isStage(AbstractInsnNode n) {
        return n instanceof MethodInsnNode m && n.getOpcode()==INVOKEVIRTUAL && m.owner.equals(EVENT)
            && m.name.equals("getStage") && m.desc.equals("()L"+EVENT+"$Stage;");
    }
    static void checkTrace(MethodInsnNode call, String id) {
        check(call.getOpcode()==INVOKESTATIC && Type.getReturnType(call.desc).equals(Type.VOID_TYPE)
            && trace != null && trace.methods.stream().anyMatch(m -> m.name.equals(call.name) && m.desc.equals(call.desc)
            && (m.access & (ACC_STATIC|ACC_PRIVATE))==ACC_STATIC), id+" invalid probe "+call.name+call.desc);
        probes++;
    }
    // Track all control transfers, original method calls, field writes and exception regions.
    // Targets are anchored to basic-block boundaries so inserted probe operands do not shift them.
    static List<String> flow(MethodNode m, AbstractInsnNode skip) {
        Set<LabelNode> labels = new HashSet<>();
        m.tryCatchBlocks.forEach(h->{labels.add(h.start);labels.add(h.end);labels.add(h.handler);});
        for (AbstractInsnNode n : m.instructions) {
            if(n instanceof JumpInsnNode j) labels.add(j.label);
            if(n instanceof TableSwitchInsnNode s) { labels.add(s.dflt);labels.addAll(s.labels); }
            if(n instanceof LookupSwitchInsnNode s) { labels.add(s.dflt);labels.addAll(s.labels); }
        }
        Map<LabelNode,Integer> dest = new HashMap<>();
        for(AbstractInsnNode n : m.instructions) if(n instanceof LabelNode l && labels.contains(l)) dest.put(l,dest.size());
        check(dest.size()==labels.size(),m.name+" invalid label");
        List<String> out = new ArrayList<>();
        for(AbstractInsnNode n : m.instructions) {
            if(n==skip || isTrace(n)) continue;
            int op=n.getOpcode();
            if(n instanceof LabelNode l && labels.contains(l)) out.add("L"+dest.get(l));
            if(n instanceof JumpInsnNode j) out.add(op+"->"+dest.get(j.label));
            if(n instanceof TableSwitchInsnNode s) out.add("table "+s.min+"/"+s.max+" "+dest.get(s.dflt)+" "+s.labels.stream().map(dest::get).toList());
            if(n instanceof LookupSwitchInsnNode s) out.add("lookup "+s.keys+" "+dest.get(s.dflt)+" "+s.labels.stream().map(dest::get).toList());
            if(n instanceof MethodInsnNode a) out.add(op+" "+a.owner+"."+a.name+a.desc+" "+a.itf);
            if(n instanceof InvokeDynamicInsnNode a) out.add("indy "+a.name+a.desc+" "+a.bsm+" "+Arrays.deepToString(a.bsmArgs));
            if(n instanceof FieldInsnNode f && (op==PUTFIELD || op==PUTSTATIC)) out.add(op+" "+f.owner+"."+f.name+f.desc);
            if((op>=IRETURN && op<=RETURN) || op==ATHROW || op==MONITORENTER || op==MONITOREXIT || op==RET) out.add("op "+op);
        }
        m.tryCatchBlocks.forEach(h->out.add("catch "+dest.get(h.start)+"-"+dest.get(h.end)+" "+dest.get(h.handler)+" "+h.type));
        return out;
    }
    static void compare(ClassNode old,ClassNode now) {
        check(old.methods.size()==now.methods.size(),"Method count changed "+now.name);
        // Normalise only the two exact stage selectors and the single gate
        // matrix expression. All original jumps/fields/other calls must match.
        if(old.name.equals(ROOT+"TideWindow")||old.name.equals(ROOT+"StormFront")){
            int routes=0, matrices=0;
            for(MethodNode m:now.methods)for(var n:m.instructions.toArray())if(n instanceof MethodInsnNode call&&call.owner.equals(ROOT+"LatePass")){
                if(m.name.equals("render") && call.name.equals(old.name.endsWith("TideWindow")?"portal":"rain")
                  &&call.desc.equals("(L"+EVENT+";)L"+EVENT+"$Stage;")){
                    m.instructions.remove(n);routes++;
                }else if(m.name.equals("draw") && call.name.equals("portalMatrix") && old.name.endsWith("TideWindow")
                  &&call.desc.equals("(L"+EVENT+";)Lorg/joml/Matrix4f;")){
                    m.instructions.remove(n);matrices++;
                }else throw new AssertionError(call.name);
            }
            check(routes==1&&matrices==(old.name.endsWith("TideWindow")?1:0),"late routing");
            if(matrices==1){
                var expr=List.of("<init>","getProjectionMatrix","getPoseStack","m_85850_","m_252922_","mul");
                List<String> removed=new ArrayList<>();
                for(MethodNode m:old.methods)if(m.name.equals("draw"))for(var n:m.instructions.toArray()){
                    if(n instanceof MethodInsnNode call && expr.contains(call.name) &&
                        (!call.name.equals("<init>") || call.owner.equals("org/joml/Matrix4f"))){
                        removed.add(call.name);m.instructions.remove(n);
                    }
                }
                check(removed.equals(List.of("getProjectionMatrix","<init>","getPoseStack","m_85850_","m_252922_","mul")),"projection and pose sequence");
            }
        }
        Map<String,MethodNode> methods = new HashMap<>();
        for(MethodNode m : now.methods) methods.put(m.name+m.desc,m);
        for(MethodNode a : old.methods) {
            MethodNode b = methods.get(a.name+a.desc);
            String id = old.name+"."+a.name+a.desc;
            check(b!=null && b.access==a.access, id+" missing/changed access");
            for(AbstractInsnNode n : b.instructions) if(isTrace(n)) checkTrace((MethodInsnNode)n,id);
            for(AbstractInsnNode n : a.instructions) {
                if(n instanceof JumpInsnNode || n instanceof TableSwitchInsnNode || n instanceof LookupSwitchInsnNode) jumps++;
                if(n instanceof MethodInsnNode || n instanceof InvokeDynamicInsnNode) calls++;
            }
            compared++;
            List<String> x = flow(a,null), y = flow(b,null);
            if(x.equals(y)) continue;
            boolean allowed = false;
            if(now.name.equals(ROOT+"FloorTide") && extraStages==0) {
                for(AbstractInsnNode n : b.instructions) if(isStage(n) && x.equals(flow(b,n))) {
                    extraStages++; allowed=true; break;
                }
            }
            if(!allowed) {
                int i=0; while(i<Math.min(x.size(),y.size()) && x.get(i).equals(y.get(i))) i++;
                throw new AssertionError(id+" flow mismatch at "+i+" old "+x.subList(i,Math.min(x.size(),i+4))+" new "+y.subList(i,Math.min(y.size(),i+4)));
            }
        }
    }
    static SortedSet<String> names(ZipFile z) {
        SortedSet<String> result = new TreeSet<>();
        z.stream().map(ZipEntry::getName).filter(n->n.endsWith(".class")).forEach(n->check(result.add(n),"Duplicate "+n));
        return result;
    }
    public static void main(String[] args) throws Exception {
        if(args.length!=2) throw new IllegalArgumentException("Usage: TraceAudit old.jar new.jar");
        try(ZipFile a = new ZipFile(args[0]); ZipFile b = new ZipFile(args[1])) {
            Set<String> before=names(a), after=names(b);
            for(String f : before) check(after.contains(f),"Missing "+f);
            for(String f : after) {
                boolean helper = f.equals(TRACE+".class") || f.startsWith(TRACE+"$") || f.equals(ROOT+"StageProbe.class") || f.equals(ROOT+"LatePass.class") || f.equals(ROOT+"SoundFocus.class") || f.equals(ROOT+"SoundFocus$Sample.class") || f.equals("io/embercrypt/mixin/VaultHearing.class");
                check(before.contains(f) || helper,"Unexpected new class "+f);
                if(helper) {
                    ClassNode c=load(b,f);
                    if(c.name.equals(TRACE)) trace=c;
                    analyze(c);
                    System.out.println("Helper "+c.name+" "+c.methods.size()+" methods");
                }
            }
            for(String f : before) {
                boolean core = f.matches(ROOT+"(TideWindow|StormFront|Squall|FloorTide|Locks)(\\$.*)?\\.class");
                boolean diff = !Arrays.equals(read(a,f),read(b,f));
                if(!core && !diff) continue;
                ClassNode x=load(a,f), y=load(b,f);
                analyze(x); analyze(y);
                int prev = probes;
                compare(x,y);
                System.out.printf("%s %s methods=%d probes=%d%n",diff?"Changed":"Same",y.name,y.methods.size(),probes-prev);
            }
            check(trace==null || probes>0,"Helper present but no probes");
            System.out.printf("PASS BasicVerifier method checks=%d compared=%d jumps/switches=%d calls=%d traceCalls=%d extraGetStage=%d%n",checked,compared,jumps,calls,probes,extraStages);
        }
    }
}
