import java.util.*;
import jdk.internal.org.objectweb.asm.tree.*;
import jdk.internal.org.objectweb.asm.Type;
import static jdk.internal.org.objectweb.asm.Opcodes.*;

/** Extend manual travel on floor four without changing Moon.explore. That flag
 * also chooses map geometry, rewards, doors and spawners for floors 1–3. */
public final class GatesPatch {
    private static final String R="io/embercrypt/", C=R+"client/", F="L"+R+"VaultNet$Frame;",
        RULES=R+"FireGateRules", MENU=C+"FireGateMenu";
    private static MethodNode method(Map<String,ClassNode> classes,String owner,String name) {
        var list=classes.get(owner).methods.stream().filter(m->m.name.equals(name)).toList();
        if(list.size()!=1)throw new IllegalStateException(owner+"."+name+" changed");
        return list.get(0);
    }
    private static MethodInsnNode find(MethodNode m,String owner,String name) {
        MethodInsnNode out=null;
        for(var insn:m.instructions)if(insn instanceof MethodInsnNode i&&owner.equals(i.owner)&&name.equals(i.name)){
            if(out!=null)throw new IllegalStateException("Ambiguous "+name);
            out=i;
        }
        return Objects.requireNonNull(out,m.name+" needs "+name);
    }
    /** Each callback sees the old return value and the remaining input
     * arguments. Existing stack-map frames and private client methods survive. */
    private static void route(MethodNode m,int start) {
        var ret=Type.getReturnType(m.desc);
        var args=Type.getArgumentTypes(m.desc);
        var parameters=new Type[args.length-start+1];
        parameters[0]=ret;
        System.arraycopy(args,start,parameters,1,args.length-start);
        int count=0;
        for(var n:m.instructions.toArray())if(n.getOpcode()==ret.getOpcode(IRETURN)){
            InsnList hook=new InsnList();
            for(int i=start;i<args.length;i++)hook.add(new VarInsnNode(args[i].getOpcode(ILOAD),i));
            hook.add(new MethodInsnNode(INVOKESTATIC,MENU,m.name,Type.getMethodDescriptor(ret,parameters),false));
            m.instructions.insertBefore(n,hook);count++;
        }
        if(count==0)throw new IllegalStateException("No return in "+m.name);
    }
    public static void patch(Map<String,ClassNode> classes){
        for(String name:List.of("open","approve")){
            var test=find(method(classes,R+"Harbor",name),R+"Moon","explore");
            test.owner=RULES;test.name="allowsReturn";
        }
        // A backtrack may change Journey.id from 11 to 10. Do not send a
        // group to a new spawn pad for a room change on the same floor.
        var party=method(classes,R+"MoonParty","tick");
        var land=find(party,R+"Passage","landGroup");
        if(!(findByFirst(party,R+"Journey","id").getNext() instanceof VarInsnNode v&&v.getOpcode()==ISTORE))
            throw new IllegalStateException("Missing source-room local");
        party.instructions.insertBefore(land,new VarInsnNode(ILOAD,v.var));
        land.owner=RULES;land.desc=land.desc.replace(")V","I)V");

        route(method(classes,C+"HarborRoute","automatic"),1);
        route(method(classes,C+"HarborRoute","options"),1);
        route(method(classes,C+"VoyageBar","show"),0);

        // The market cannot interrupt a selected route to the far sluice.
        // This adjusts only the client leg splitter, never the real visit bit.
        var steps=method(classes,C+"MoonTravel","steps");
        var mark=find(steps,R+"Moon","cleared");
        var next=new InsnList();next.add(new VarInsnNode(ALOAD,0));next.add(new VarInsnNode(ILOAD,2));
        steps.instructions.insertBefore(mark,next);
        mark.owner=MENU;mark.name="traversable";mark.desc="(II"+F+"I)Z";
    }
    private static MethodInsnNode findByFirst(MethodNode method,String owner,String name){
        for(var insn:method.instructions)if(insn instanceof MethodInsnNode i&&owner.equals(i.owner)&&name.equals(i.name))return i;
        throw new IllegalStateException("Missing "+owner+"."+name);
    }
}
