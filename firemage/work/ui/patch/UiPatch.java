import java.util.*;
import jdk.internal.org.objectweb.asm.*;
import jdk.internal.org.objectweb.asm.tree.*;
import static jdk.internal.org.objectweb.asm.Opcodes.*;

/** 2.9.1 hooks only. Keep the original route strip, voyage controls, equipment,
 * replay, exit confirmation, and settlement logic, including their net tokens. */
public final class UiPatch {
    static final String CLIENT="io/embercrypt/client/";
    static MethodNode method(ClassNode c,String name){
        return c.methods.stream().filter(m->m.name.equals(name)).findFirst()
            .orElseThrow(()->new AssertionError(c.name+"."+name));
    }
    static MethodNode replace(ClassNode c,String n,boolean keep){
        MethodNode old=method(c,n);
        if(keep){ old.name="prior$"+n; old.access&=~ACC_PRIVATE; }
        else c.methods.remove(old);
        MethodNode out=new MethodNode(old.access,n,old.desc,null,null);
        c.methods.add(out);
        return out;
    }
    static void hook(ClassNode c,String n,boolean keep){hook(c,n,keep,"FireHud");}
    static void hook(ClassNode c,String n,boolean keep,String target){
        MethodNode m=replace(c,n,keep);
        boolean instance=(m.access&ACC_STATIC)==0;
        int slot=0;
        if(instance)m.visitVarInsn(ALOAD,slot++);
        for(Type t:Type.getArgumentTypes(m.desc)){
            m.visitVarInsn(t.getOpcode(ILOAD),slot); slot+=t.getSize();
        }
        m.visitMethodInsn(INVOKESTATIC,CLIENT+target,n,instance?"(L"+c.name+";"+m.desc.substring(1):m.desc,false);
        m.visitInsn(Type.getReturnType(m.desc).getOpcode(IRETURN));
    }
    static void constant(ClassNode c,String n,String text){
        MethodNode m=replace(c,n,false);m.visitLdcInsn(text);m.visitInsn(ARETURN);
    }
    static String update(String v){
        return v.replace("奥术祝福总等级 2 → 魔法箭 · 5 → 星海落瀑","收集 5 张法术或火法祝福即可晋升")
                .replace("奥术飞弹","火焰箭").replace("追踪飞弹","火焰箭")
                .replace("每3发触发共鸣","缺蓝自动用火焰箭")
                .replace("法术书觉醒","选择法术书").replace("魔力共鸣","火焰箭")
                .replace("奥术共鸣","火焰法师");
    }
    public static void patch(Map<String,ClassNode> classes){
        // Observe each validated cue before the old mixer groups its sounds and motes.
        // The old note only drew text. Keep the entire scatter / pickup glow path.
        var harvest=classes.get(CLIENT+"Harvest");
        for(var f:harvest.fields)if(Set.of("hero","clock","x","y","z","x0","y0","z0").contains(f.name))f.access&=~ACC_PRIVATE;
        method(harvest,"hidden").access&=~ACC_PRIVATE;
        var scatter=method(harvest,"scatter");
        var record=new InsnList();
        record.add(new VarInsnNode(ALOAD,0));
        record.add(new MethodInsnNode(INVOKESTATIC,CLIENT+"FirePickups","receive",scatter.desc,false));
        scatter.instructions.insert(record);
        var tick=method(harvest,"tick");
        int hooks=0;
        for(var i:tick.instructions.toArray())if(i instanceof MethodInsnNode call&&call.owner.equals("java/util/ArrayDeque")&&call.name.equals("clear")){
            tick.instructions.insert(i,new MethodInsnNode(INVOKESTATIC,CLIENT+"FirePickups","reset","()V",false));
            hooks++;
        }
        if(hooks!=1)throw new IllegalStateException("Harvest reset hook changed");
        replace(harvest,"note",false).visitInsn(RETURN);
        hook(harvest,"draw",true,"FirePickups");hook(harvest,"deal",false,"FirePickups");
        var water=classes.get(CLIENT+"WaterHud");
        var book=classes.get(CLIENT+"TacticalScreen");
        var voyage=classes.get(CLIENT+"VoyageBar");
        for(String n:List.of("tip","badge"))hook(voyage,n,true);
        for(String n:List.of("render","click","key"))hook(water,n,true);
        // Remove the old corner list and hit boxes. The fire HUD owns this area.
        for(String n:List.of("blessings","passiveTip"))replace(water,n,false).visitInsn(RETURN);
        var hover=replace(water,"hoverBlessing",false); hover.visitInsn(ACONST_NULL); hover.visitInsn(ARETURN);
        hook(water,"pickupMargin",false);
        constant(water,"hint","5 张法术或火法祝福晋升  ·  J 进入集市");
        constant(water,"inherit","继承法术属性");
        constant(book,"affinity","法术属性");
        hook(book,"gear",true);hook(book,"stats",false);hook(book,"cards",false);
        for(var f:book.fields)if(Set.of("data","book","groups","tab","selected","total","visible","row","offset").contains(f.name))f.access&=~ACC_PRIVATE;
        for(String n:List.of("avatar","option","trinkets","index","browse","hit","button","number"))method(book,n).access&=~ACC_PRIVATE;
        // The filters belong to the open book, never to the server snapshot.
        book.fields.add(new FieldNode(0,"fireFilter","I",null,null));
        var reset=new InsnList();
        reset.add(new VarInsnNode(ALOAD,0));reset.add(new InsnNode(ICONST_0));
        reset.add(new FieldInsnNode(PUTFIELD,book.name,"fireFilter","I"));
        method(book,"tab").instructions.insert(reset);
        // Preserve the original tab navigation, including numeric hotkeys.
        var init=method(book,"<clinit>");
        for(var i:init.instructions.toArray())if(i instanceof FieldInsnNode f&&f.name.equals("TABS")&&f.getOpcode()==PUTSTATIC){
            init.instructions.insertBefore(f,new MethodInsnNode(INVOKESTATIC,CLIENT+"FireHud","tabs","([Ljava/lang/String;)[Ljava/lang/String;",false));
        }
        for(ClassNode c:List.of(water,book))for(MethodNode m:c.methods)for(AbstractInsnNode i:m.instructions.toArray()){
            if(i instanceof LdcInsnNode l&&l.cst instanceof String s)
                l.cst=m.name.equals("<clinit>")&&s.equals("进化")?"形态":update(s);
            if(i instanceof InvokeDynamicInsnNode d&&d.bsm.getOwner().equals("java/lang/invoke/StringConcatFactory")){
                for(int j=0;j<d.bsmArgs.length;j++)if(d.bsmArgs[j] instanceof String s)
                    if(m.name.equals("finish")&&s.contains("进化")&&d.desc.equals("(II)Ljava/lang/String;"))
                        m.instructions.set(d,new MethodInsnNode(INVOKESTATIC,CLIENT+"FireHud","result",d.desc,false));
                    else d.bsmArgs[j]=update(s);
            }
        }
    }
}
