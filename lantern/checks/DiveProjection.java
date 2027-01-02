package io.embercrypt;

import java.lang.invoke.*;
import java.util.List;
import jdk.internal.org.objectweb.asm.ClassReader;
import jdk.internal.org.objectweb.asm.ClassWriter;
import jdk.internal.org.objectweb.asm.tree.*;
import static jdk.internal.org.objectweb.asm.Opcodes.*;

/**
 * Isolates the packet-construction block in the JAR being checked. Only
 * replaces reads of external fixture inputs: Journey.origin, Kit.offer,
 * Dive.build and the local weapon choices. All getters, price conversions
 * and the constructor invocation are copied from the real Dive.tick.
 * No class in the original or patched JAR is rewritten by this test.
 */
final class DiveProjection {
    static MethodHandle load() throws Exception {
        var dive = new ClassNode();
        try (var in = DiveProjection.class.getResourceAsStream("/io/embercrypt/Dive.class")) {
            new ClassReader(in).accept(dive,ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
        }
        MethodNode tick = dive.methods.stream().filter(m -> "tick".equals(m.name)).findFirst().orElseThrow();
        String water = "io/embercrypt/VaultNet$Water";
        var mt = MethodType.methodType(VaultNet.Water.class, Blessings.class, List.class, int.class, int.class);
        var writer = new ClassWriter(ClassWriter.COMPUTE_MAXS | ClassWriter.COMPUTE_FRAMES);
        writer.visit(V17, ACC_FINAL, "io/embercrypt/DiveProjectionFixture", null, "java/lang/Object", null);
        var method = writer.visitMethod(ACC_PUBLIC | ACC_STATIC, "project", mt.toMethodDescriptorString(), null, null);
        method.visitCode();
        boolean inside = false;
        int constructors = 0, prices = 0;
        for (var node : tick.instructions) {
            if (node.getOpcode()==NEW && ((TypeInsnNode)node).desc.equals(water)) inside = true;
            if (!inside || node.getOpcode() < 0) continue;
            if (node instanceof VarInsnNode n) {
                if (n.getOpcode()!=ALOAD || n.var!=0 && n.var!=2 && n.var!=10)
                    throw new AssertionError("Unexpected packet fixture input");
                if (n.var==10) method.visitVarInsn(ALOAD,1);
            } else if (node instanceof FieldInsnNode f) {
                switch (f.owner+"."+f.name) {
                    case "io/embercrypt/Dive.build" -> method.visitVarInsn(ALOAD,0);
                    case "io/embercrypt/Journey.origin" -> method.visitVarInsn(ILOAD,2);
                    case "io/embercrypt/Dive.kit" -> { /* kit.offer follows */ }
                    case "io/embercrypt/Kit.offer" -> method.visitVarInsn(ILOAD,3);
                    default -> throw new AssertionError(f.owner+"."+f.name);
                }
            } else {
                node.accept(method);
                if (node instanceof MethodInsnNode call) {
                    if (call.name.equals("refreshPrice")) prices++;
                    if (call.owner.equals(water) && call.name.equals("<init>")) {
                        constructors++;
                        inside = false;
                    }
                }
            }
        }
        if (inside || constructors!=1 || prices!=1) throw new AssertionError("Unexpected Dive.tick code shape");
        method.visitInsn(ARETURN);
        method.visitMaxs(0,0);
        method.visitEnd();
        writer.visitEnd();
        var lookup = MethodHandles.lookup();
        return lookup.findStatic(lookup.defineClass(writer.toByteArray()), "project", mt);
    }
}
