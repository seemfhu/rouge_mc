import java.util.*;
import java.util.zip.*;
import jdk.internal.org.objectweb.asm.*;
import jdk.internal.org.objectweb.asm.tree.*;
import jdk.internal.org.objectweb.asm.tree.analysis.*;
import jdk.internal.org.objectweb.asm.util.CheckClassAdapter;

/**
 * Offline structural and data-flow check. Neither jar is added to the classpath.
 * BasicVerifier treats all object types as references. This checks stack categories,
 * not Forge class hierarchy or linkage to external mods.
 */
public final class CheckBytecode {
    private static int methods, frames, calls;
    private static final String HELPER = "io/embercrypt/client/StillLife";

    private static final Set<String> OWNERS=Set.of(HELPER,"io/embercrypt/client/SurfaceTexture",
        "io/embercrypt/client/Terrace","io/embercrypt/client/Look","io/embercrypt/client/Dusk",
        "io/embercrypt/client/Drift","io/embercrypt/client/Tides","io/embercrypt/client/Orchard","io/embercrypt/client/Locks",
        "io/embercrypt/client/Squall","io/embercrypt/client/MoonGate","io/embercrypt/client/WorldGrade");
    static void require(boolean condition, String what) {
        if (!condition) throw new AssertionError(what);
    }
    static BasicValue category(Object slot) {
        if (Opcodes.TOP.equals(slot)) return BasicValue.UNINITIALIZED_VALUE;
        if (Opcodes.INTEGER.equals(slot)) return BasicValue.INT_VALUE;
        if (Opcodes.FLOAT.equals(slot)) return BasicValue.FLOAT_VALUE;
        if (Opcodes.LONG.equals(slot)) return BasicValue.LONG_VALUE;
        if (Opcodes.DOUBLE.equals(slot)) return BasicValue.DOUBLE_VALUE;
        if (slot instanceof String || slot instanceof LabelNode ||
            Opcodes.NULL.equals(slot) || Opcodes.UNINITIALIZED_THIS.equals(slot))
            return BasicValue.REFERENCE_VALUE;
        throw new AssertionError("Unknown StackMapTable entry " + slot);
    }

    static void checkFrame(FrameNode declared, Frame<BasicValue> inferred, String where) {
        require(declared.type == Opcodes.F_NEW, where+" expected expanded stack map");
        int stack = declared.stack == null ? 0 : declared.stack.size();
        require(stack == inferred.getStackSize(), where+" stack height");
        for (int i=0;i<stack;i++)
            require(category(declared.stack.get(i)).equals(inferred.getStack(i)), where+" stack type "+i);
        int index=0;
        if (declared.local != null) for (Object slot : declared.local) {
            BasicValue expected=category(slot);
            // TOP also marks compiler-discarded values leaving lexical scope.
            require(index + expected.getSize() <= inferred.getLocals(), where+" max_locals");
            if (!Opcodes.TOP.equals(slot))
                require(expected.equals(inferred.getLocal(index)), where+" local type "+index);
            index+=expected.getSize();
        }
        frames++;
    }

    static AbstractInsnNode target(AbstractInsnNode n) {
        while (n != null && n.getOpcode()<0) n=n.getNext();
        return n;
    }
    static void checkMethod(Map<String,ClassNode> classes, String owner, MethodNode m) throws Exception {
        if ((m.access & (Opcodes.ACC_NATIVE|Opcodes.ACC_ABSTRACT))!=0) return;
        String name=owner+"."+m.name+m.desc;
        Frame<BasicValue>[] flow=new Analyzer<BasicValue>(new BasicVerifier()).analyze(owner,m);
        Set<AbstractInsnNode> targets=new HashSet<>(), maps=new HashSet<>();
        maps.add(target(m.instructions.getFirst())); // implicit method entry
        for (TryCatchBlockNode t:m.tryCatchBlocks) targets.add(target(t.handler));
        for (int i=0;i<flow.length;i++) {
            AbstractInsnNode n=m.instructions.get(i);
            if (n instanceof JumpInsnNode j) targets.add(target(j.label));
            if (n instanceof TableSwitchInsnNode t) {
                targets.add(target(t.dflt));
                for (var label:t.labels) targets.add(target(label));
            }
            if (n instanceof LookupSwitchInsnNode t) {
                targets.add(target(t.dflt));
                for (var label:t.labels) targets.add(target(label));
            }
            if (n instanceof FrameNode f) maps.add(target(f));
            if (n instanceof MethodInsnNode c && (OWNERS.contains(c.owner) || c.owner.startsWith(HELPER+"$") || c.owner.startsWith("io/embercrypt/client/SurfaceTexture$"))) {
                var type=classes.get(c.owner);
                require(type!=null && type.methods.stream().anyMatch(k->k.name.equals(c.name)
                    && k.desc.equals(c.desc) && ((k.access & Opcodes.ACC_STATIC)!=0)==(c.getOpcode()==Opcodes.INVOKESTATIC)),
                    name+" unresolved "+c.owner+"."+c.name+c.desc);
                calls++;
            }
            if (flow[i]==null) continue;
            int words=0;
            for(int s=0;s<flow[i].getStackSize();s++) words+=flow[i].getStack(s).getSize();
            require(words<=m.maxStack,name+" max_stack at "+i);
            if(n instanceof FrameNode f) checkFrame(f,flow[i],name+" at "+i);
        }
        require(!targets.contains(null) && maps.containsAll(targets),name+" missing branch target stack map");
        methods++;
    }

    public static void main(String[] args) throws Exception {
        Map<String,ClassNode> changed=new TreeMap<>();
        try (var parent=new ZipFile(args[0]);var out=new ZipFile(args[1])) {
            for (var e:Collections.list(parent.entries()))
                if (e.getName().endsWith(".class"))
                    require(out.getEntry(e.getName())!=null,"Removed "+e.getName());
            for (var e:Collections.list(out.entries())) {
                String path=e.getName();
                if (!path.endsWith(".class")) continue;
                var old=parent.getEntry(path);
                byte[] raw=out.getInputStream(e).readAllBytes();
                if (old!=null && Arrays.equals(raw,parent.getInputStream(old).readAllBytes())) continue;
                var type=new ClassNode();
                new ClassReader(raw).accept(new CheckClassAdapter(type,false),ClassReader.EXPAND_FRAMES);
                require(type.version==Opcodes.V17 && path.equals(type.name+".class"),"Expected Java 17 in "+path);
                require(changed.put(type.name,type)==null,"Duplicate "+path);
            }
        }
        require(changed.keySet().containsAll(OWNERS),"Missing rendering helper");
        for (var c:changed.values()) {
            int start=methods, first=frames;
            for (var m:c.methods) checkMethod(changed,c.name,m);
            System.out.printf("OK  %s  methods %d  frames %d%n",c.name,methods-start,frames-first);
        }
        System.out.printf("PASS  Java 17  %d changed classes  %d methods  %d frames  %d helper calls%n",
                changed.size(),methods,frames,calls);
    }
}
