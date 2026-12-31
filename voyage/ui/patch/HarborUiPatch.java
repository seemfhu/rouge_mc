import java.util.*;
import jdk.internal.org.objectweb.asm.tree.*;
import static jdk.internal.org.objectweb.asm.Opcodes.*;

/** Narrow, ABI-checked hooks for the 3.2.0 TideRise client. Original stack-map
 * frames remain valid. Guards add a single same-frame branch at method entry. */
public final class HarborUiPatch {
    private static final String C="io/embercrypt/client/", UI=C+"HarborUI";
    private static MethodNode method(ClassNode c,String name){
        var matches=c.methods.stream().filter(m->m.name.equals(name)).toList();
        if(matches.size()!=1)throw new IllegalStateException(c.name+"."+name+": "+matches.size());
        return matches.get(0);
    }
    private static void check(int actual,int expected,String name){
        if(actual!=expected)throw new IllegalStateException(name+" expected "+expected+" hooks, got "+actual);
    }
    private static MethodInsnNode ui(String name,String desc){return new MethodInsnNode(INVOKESTATIC,UI,name,desc,false);}
    private static int target(MethodNode m,String owner,String name,String newOwner,String newName){
        int n=0;
        for(var insn:m.instructions.toArray())if(insn instanceof MethodInsnNode c&&c.getOpcode()==INVOKESTATIC&&
                c.owner.equals(C+owner)&&c.name.equals(name)){
            c.owner=C+newOwner;c.name=newName;n++;
        }
        return n;
    }
    private static void guard(MethodNode m,String condition){
        var cont=new LabelNode();var pre=new InsnList();
        pre.add(ui(condition,"()Z"));pre.add(new JumpInsnNode(IFEQ,cont));
        if(m.desc.endsWith(")Z")){pre.add(new InsnNode(ICONST_0));pre.add(new InsnNode(IRETURN));}
        else if(m.desc.endsWith(")V"))pre.add(new InsnNode(RETURN));
        else throw new IllegalStateException(m.desc);
        pre.add(cont);pre.add(new FrameNode(F_SAME,0,null,0,null));
        m.instructions.insert(pre);
    }
    private static void centerZ(MethodNode m){
        int n=0;
        for(var i:m.instructions.toArray())if(i instanceof MethodInsnNode c&&
            c.owner.equals("io/embercrypt/Expedition")&&c.name.equals("center")&&i.getNext().getOpcode()==IADD){
            m.instructions.insert(i.getNext(),ui("centerZ","(I)I"));n++;
        }
        check(n,1,"island center "+m.name);
    }
    private static void battleCenter(MethodNode m,int x,int z){
        int n=0;
        for(var i:m.instructions.toArray())if(i instanceof VarInsnNode v&&v.getOpcode()==ISTORE&&(v.var==x||v.var==z)){
            m.instructions.insertBefore(i,new VarInsnNode(ALOAD,0));
            m.instructions.insertBefore(i,ui(v.var==x?"battleX":"battleZ","(ILio/embercrypt/VaultNet$Frame;)I"));
            n++;
        }
        check(n,2,m.name+" battle center");
        m.maxStack=Math.max(2,m.maxStack);
    }
    static void battleCourt(ClassNode owner,int expected){
        int n=0;
        for(var m:owner.methods)for(var i:m.instructions.toArray())if(i instanceof MethodInsnNode c&&
            c.owner.equals("io/embercrypt/StormCourt")){
            switch(c.name){
                case "active" -> {m.instructions.insert(i,ui("large","(Z)Z"));n++;}
                case "fightingSpace" -> {c.owner=UI;c.name="arena";n++;}
                case "inside" -> {c.owner=UI;n++;}
            }
        }
        check(n,expected,owner.name+" court");
    }
    public static void patch(Map<String,ClassNode> classes){
        ClassNode view=classes.get(C+"VaultView"),hud=classes.get(C+"WaterHud"),fire=classes.get(C+"FireHud");
        // The report and legacy overlay remain the sole handlers outside interactions.
        for(String n:List.of("render","click","key"))
            check(target(method(hud,n),n.equals("key")?"FireHud":"FireReport",n,"HarborUI",n),1,n);
        for(String n:List.of("prior$render","prior$click"))
            check(target(method(hud,n),"VoyageBar","show","HarborUI","routes"),1,n);
        check(target(method(hud,"status"),"VaultHud","label","HarborUI","statusLabel"),9,"status label");
        check(target(method(hud,"status"),"WaterHud","center","HarborUI","statusCenter"),3,"status center");
        check(target(method(fire,"panel"),"FireHud","draft","HarborDraft","draft"),2,"draft");
        int near=0;
        for(String n:List.of("strip","click","key")){
            var m=method(fire,n);
            for(var i:m.instructions.toArray())if(i instanceof FieldInsnNode f&&f.getOpcode()==GETFIELD&&
                f.owner.equals("io/embercrypt/FireView")&&(f.name.equals("near")||f.name.equals("canOpen"))){
                m.instructions.insert(i,ui("market","(Z)Z"));near++;
            }
        }
        check(near,6,"market");
        // Keep all other FireView validation, especially the card and form bounds.
        var read=method(classes.get("io/embercrypt/FireView"),"read");
        int hand=0;
        for(var i:read.instructions.toArray())if(i.getOpcode()==ICONST_3&&i.getNext().getOpcode()==IF_ICMPGT){
            read.instructions.set(i,new InsnNode(ICONST_4));hand++;
        }
        check(hand,1,"four-card hand");

        var tick=method(view,"tick");int ticks=0;
        for(var i:tick.instructions.toArray())if(i instanceof MethodInsnNode c&&
                c.owner.equals(C+"TacticalFlow")&&c.name.equals("tick")&&
                c.desc.equals("(Lio/embercrypt/VaultNet$Frame;Z)V")){
            var code=new InsnList();
            // Copy the existing Frame and inside flag for this END tick.
            tick.instructions.insertBefore(c,new InsnNode(DUP2));
            code.add(new FieldInsnNode(GETSTATIC,view.name,"override","I"));
            code.add(ui("tick","(Lio/embercrypt/VaultNet$Frame;ZI)V"));
            tick.instructions.insert(c,code);ticks++;
        }
        check(ticks,1,"tick");tick.maxStack=Math.max(4,tick.maxStack);
        var choosing=method(view,"choosing");
        for(var i:choosing.instructions.toArray())if(i.getOpcode()==IRETURN){
            choosing.instructions.insertBefore(i,ui("modal","()Z"));
            choosing.instructions.insertBefore(i,new InsnNode(IOR));
        }
        choosing.maxStack=Math.max(2,choosing.maxStack);
        var camera=method(view,"halfHeight");
        for(var i:camera.instructions.toArray())if(i.getOpcode()==FRETURN)
            camera.instructions.insertBefore(i,ui("camera","(F)F"));

        // No implicit mainland travel during votes, the side mission or crossing.
        // During combat still let VaultView.pursue run its normal chase and dodge.
        guard(method(view,"advance"),"pauseAdvance");
        guard(method(view,"beginRoute"),"pauseRoutes");
        guard(method(view,"visit"),"pauseRoutes");
        // Steering and dodge each computed their own center from the mainland
        // node. Keep both routines on the same side court as the server.
        var dodge=classes.get(C+"WaterDodge");
        battleCenter(method(view,"pursue"),4,5);
        battleCenter(method(dodge,"escape"),7,8);
        battleCourt(view,1);battleCourt(dodge,3);battleCourt(classes.get(C+"WaterStyle"),3);
        var terrain=method(view,"terrain");
        int bounds=0;
        for(var i:terrain.instructions.toArray()){
            if(i instanceof IntInsnNode b&&b.getOpcode()==BIPUSH&&b.operand==16){
                terrain.instructions.set(i,ui("navTop","()I"));bounds++;
            }else if(i instanceof LdcInsnNode b&&Integer.valueOf(-29002048).equals(b.cst)){
                terrain.instructions.set(i,ui("navBottom","()I"));bounds++;
            }
        }
        check(bounds,2,"terrain");
        // No mainland gate, prebaked block shadows, petals or water mask on
        // the island. Remap only procedural sky and the live column animation.
        guard(method(classes.get(C+"Lagoon"),"render"),"island");
        guard(method(classes.get(C+"DepthCue"),"render"),"island");
        guard(method(classes.get(C+"MoonGate"),"visible"),"island");
        centerZ(method(classes.get(C+"MoonVista"),"draw"));
        centerZ(classes.get(C+"QuayRise$Window").methods.stream().filter(m->m.name.equals("prepare")&&m.desc.endsWith("JF)Z")).findFirst().orElseThrow());
    }
}
