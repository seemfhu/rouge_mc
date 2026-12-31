import jdk.internal.org.objectweb.asm.*;
import jdk.internal.org.objectweb.asm.tree.*;
import static jdk.internal.org.objectweb.asm.Opcodes.*;
import java.util.*;
import java.util.zip.*;
import java.nio.file.*;

public class PatchTrace {
    static final String C="io/embercrypt/client/", T=C+"RenderTrace";
    static final String event="net/minecraftforge/client/event/RenderLevelStageEvent",stage=event+"$Stage";
    static final String checks="no-main-target no-depth target scissor stencil multiple-draw-buffers unpack-buffer no-depth-id depth-not-texture foreign-depth viewport-x viewport-y viewport-width viewport-height";
    static final Map<String,String> plans=Map.of(
        "TideWindow.active","no-frame not-five-floors invalid-room last-floor not-exit-room not-exit-node phase-hidden decorations-off quality-low-or-off terrain-off transition-paused",
        "TideWindow.render","- previous-error - view-off player-absent ground-mismatch -",
        "TideWindow.draw","no-projection no-world uneven-column-rise outside-x outside-y - - - - west-not-loaded east-not-loaded west-not-compiled east-not-compiled "+checks,
        "StormFront.active","no-frame invalid-room invalid-room not-storm-floor decorations-off quality-off transition-paused",
        "StormFront.render","- - - previous-error - view-off player-absent ground-mismatch - - - -",
        "StormFront.draw","- no-early-capture seed-changed origin-changed room-changed depth-changed no-projection "+checks+" - - - - -",
        "Squall.paint","- - - - - config-off prior-lens-failure quality-low menu-open - - - - - - - - - - - - - -",
        "PortalSurface.mainTarget","read-target-changed draw-target-changed multisample"
    );
    static MethodInsnNode trace(String key,String desc){return new MethodInsnNode(INVOKESTATIC,T,key,desc,false);}
    static MethodInsnNode tick(String key){return trace(key,"()V");}
    static InsnList status(String kind,String value){
        var a=new InsnList();a.add(new LdcInsnNode(value));a.add(trace(kind,"(Ljava/lang/String;)V"));return a;
    }
    static int plansSeen=0;
    static void instrument(String what,MethodNode m){
        String name=what+"."+m.name;
        String fn=switch(what){case "TideWindow" -> "gate";case "StormFront" -> "storm";case "Squall" -> "lens";default -> "target";};
        String[] plan=plans.containsKey(name)?plans.get(name).split(" "):null;
        if(plan!=null)plansSeen++;
        InsnList ins=m.instructions;
        var original=ins.toArray();
        if(name.equals("FloorTide.beforeWorldEffects")){
            var p=new InsnList();
            p.add(new VarInsnNode(ALOAD,0));
            p.add(new MethodInsnNode(INVOKEVIRTUAL,event,"getStage","()L"+stage+";",false));
            for(String k:List.of("AFTER_CUTOUT_BLOCKS","AFTER_TRIPWIRE_BLOCKS","AFTER_LEVEL"))
                p.add(new FieldInsnNode(GETSTATIC,stage,k,"L"+stage+";"));
            p.add(trace("stage","(Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;)V"));
            ins.insert(p);
        }
        if(name.equals("Squall.phase")){
            var q=new InsnList();
            for(String f:List.of("NO_DRUM","NO_THUNDER","badAudio"))q.add(new FieldInsnNode(GETSTATIC,C+"Squall",f,"Z"));
            q.add(trace("soundSettings","(ZZZ)V"));ins.insert(q);
        }
        if(name.equals("QuayRise.frame")){
            var t=new InsnList();
            t.add(new VarInsnNode(ALOAD,0));
            for(int pos:new int[]{1,3,5})t.add(new VarInsnNode(DLOAD,pos));
            t.add(trace("track","(Lio/embercrypt/Navigation$Camera;DDD)V"));ins.insert(t);
        }
        if(name.equals("QuayRise.reset")||name.equals("FloorTide.logout"))ins.insert(tick("resetHearing"));
        // Forge's AFTER_LEVEL pose isn't a world-view pose. Keep the normal
        // camera path on compatible renderers and use a frozen matrix on retry.
        if(name.equals("TideWindow.render")||name.equals("StormFront.render")){
            int routes=0;
            for(AbstractInsnNode a:original)if(a instanceof FieldInsnNode field &&
                field.owner.equals(stage)&&field.name.equals("AFTER_TRIPWIRE_BLOCKS")){
                ins.insertBefore(a,new VarInsnNode(ALOAD,0));
                ins.set(a,new MethodInsnNode(INVOKESTATIC,C+"LatePass",what.equals("TideWindow")?"portal":"rain",
                    "(L"+event+";)L"+stage+";",false)); routes++;
            }
            if(routes!=1)throw new AssertionError(name);
        }
        if(name.equals("TideWindow.draw")){
            int count=0;
            for(AbstractInsnNode a:original)if(a instanceof TypeInsnNode t &&
                a.getOpcode()==NEW && t.desc.equals("org/joml/Matrix4f")){
                var r=new InsnList();r.add(new VarInsnNode(ALOAD,1));
                r.add(new MethodInsnNode(INVOKESTATIC,C+"LatePass","portalMatrix","(L"+event+";)Lorg/joml/Matrix4f;",false));
                ins.insertBefore(a,r);
                AbstractInsnNode it=a;
                for(int k=0;k<10;k++){
                    if(k==9 && (!(it instanceof MethodInsnNode mat)||!mat.name.equals("mul")))throw new AssertionError("matrix shape");
                    var next=it.getNext();ins.remove(it);it=next;
                }
                count++;
            }
            if(count!=1)throw new AssertionError("matrix count");
        }
        if(name.equals("StormFront.active"))fn="activeCandidate";
        int i=0,n=0;
        for(AbstractInsnNode a:original){
            if(plan!=null && a instanceof JumpInsnNode && a.getOpcode()!=GOTO){
                String reason=plan[i++];
                if(!reason.equals("-"))ins.insertBefore(a,status(fn,reason));
            }
            if(name.equals("FloorTide.pauseEffects")&&a.getOpcode()==IRETURN){
                ins.insertBefore(a,new InsnNode(DUP));ins.insertBefore(a,trace("veil","(Z)V"));
            }
            if(name.equals("FloorTide.scene")&&a.getOpcode()==ARETURN){
                ins.insertBefore(a,new InsnNode(DUP));ins.insertBefore(a,trace("scene","(Lio/embercrypt/VaultNet$Frame;)V"));
            }
            if(a instanceof MethodInsnNode call){
                if(name.equals("StormFront.render")&&call.name.equals("active")&&call.owner.equals(C+"StormFront")){
                    var result=new InsnList();result.add(new InsnNode(DUP));result.add(trace("activeResult","(Z)V"));ins.insert(a,result);
                }
                if((name.equals("Squall.phase")&&call.name.equals("screen"))||
                   (what.equals("Lagoon")||what.equals("StormFront")||what.equals("TideWindow"))&&call.name.equals("quality")){
                    var q=new InsnList();q.add(new InsnNode(DUP));
                    q.add(trace(call.name.equals("screen")?"menu":"quality","(Ljava/lang/Object;)V"));ins.insert(a,q);
                }
                if(name.equals("Squall.sound")&&call.name.equals("m_6263_")){
                    var q=new InsnList();q.add(new VarInsnNode(ALOAD,0));
                    q.add(trace("sound","(Ljava/lang/String;)V"));ins.insert(a,q);
                }
                if(name.equals("TideWindow.render")&&call.name.equals("scene"))
                    ins.insertBefore(a,tick("portalCheck"));
                if(name.equals("StormFront.render") && call.name.equals("scene")){
                    ins.insertBefore(a,new VarInsnNode(ILOAD,2));ins.insertBefore(a,trace("pass","(Z)V"));
                }
                if(name.equals("FloorTide.render")&&call.name.equals("paint"))ins.insert(a,tick("clouds"));
                if(name.equals("SkywakeFilm.draw")&&call.owner.equals("java/lang/reflect/Method")&&call.name.equals("invoke"))ins.insert(a,tick("sky"));
                if((name.equals("StormFront.render")||name.equals("TideWindow.render")||name.equals("Squall.paint"))&&call.name.equals("log"))
                    ins.insert(a,status(fn,"caught-error"));
                if(call.name.equals("glDrawArrays")){
                    String key=switch(name){
                        case "TideWindow.draw" -> "gateDraw";case "StormFront.draw"->"stormDraw";
                        case "Lagoon.draw"->"water";case "Locks.draw"->"lock";case "Squall.paint"->n==1?"bolt":n==2?"drop":null;
                        default->null;
                    };
                    if(key!=null)ins.insert(a,tick(key));
                    n++;
                }
            }
        }
        if(plan!=null && i!=plan.length)throw new AssertionError(name+" branches:"+i+" vs "+plan.length);
        if(name.equals("Squall.paint")&&n!=3)throw new AssertionError("draw count");
    }
    public static void main(String[] args)throws Exception{
        try(ZipFile in=new ZipFile(args[1])){
            for(String what:List.of("TideWindow","StormFront","Squall","FloorTide","Locks","SkywakeFilm","PortalSurface","Lagoon","QuayRise")){
                var key=C+what+".class";
                ClassReader r=new ClassReader(in.getInputStream(in.getEntry(key)));
                ClassNode cls=new ClassNode();r.accept(cls,0);
                for(MethodNode m:cls.methods)instrument(what,m);
                var writer=new ClassWriter(r,ClassWriter.COMPUTE_MAXS);
                cls.accept(writer);
                Files.write(Path.of(args[0],key),writer.toByteArray());
            }
        }
        if(plansSeen!=plans.size()) throw new AssertionError("guard sets "+plansSeen);
    }
}
