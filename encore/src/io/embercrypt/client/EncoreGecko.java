package io.embercrypt.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.embercrypt.encore.EncoreDJ;
import dev.embercrypt.encore.EncoreDJ.Box;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.cache.GeckoLibCache;
import software.bernie.geckolib.cache.object.*;
import software.bernie.geckolib.util.RenderUtils;

/** Loaded only on clients with GeckoLib 4. Copy the rig, never pose the shared cache. */
final class EncoreGecko implements EncoreDJ.Rig {
    private static final ResourceLocation MODEL=new ResourceLocation("embercrypt","geo/encore_dj.geo.json");
    private final GeoBone[] joints=new GeoBone[EncoreDJ.BONES.size()];
    private final PoseStack stack=new PoseStack();
    private final Box[] geometry;
    private final BakedGeoModel source;
    static EncoreDJ.Rig current(EncoreDJ.Rig previous){
        BakedGeoModel model=GeckoLibCache.getBakedModels().get(MODEL);
        if(model==null)return EncoreDJ.LOCAL;
        if(previous instanceof EncoreGecko g && g.source==model)return previous;
        return new EncoreGecko(model);
    }
    private EncoreGecko(BakedGeoModel model){
        source=model;
        Box[] palette=EncoreDJ.LOCAL.geometry();
        geometry=new Box[palette.length];
        int next=0;
        for(int i=0;i<joints.length;i++){
            var def=EncoreDJ.BONES.get(i);
            GeoBone bone=model.getBone(def.name()).orElseThrow();
            GeoBone parent=def.parent()<0?null:joints[def.parent()];
            if(parent==null?bone.getParent()!=null:bone.getParent()==null||!parent.getName().equals(bone.getParent().getName()))
                throw new IllegalStateException("Invalid DJ parent "+def.name());
            var own=new GeoBone(parent,def.name(),false,0d,false,false);
            own.setPivotX(bone.getPivotX());own.setPivotY(bone.getPivotY());own.setPivotZ(bone.getPivotZ());
            joints[i]=own;
            if(parent!=null)parent.getChildBones().add(own);
            for(var cube:bone.getCubes()){
                if(next>=palette.length||palette[next].bone()!=i)throw new IllegalStateException("Invalid DJ cube count");
                // The DJ export contains plain boxes, no per-cube rotation or face deletion.
                float x=Float.POSITIVE_INFINITY,y=x,z=x,X=-x,Y=-x,Z=-x;
                for(var quad:cube.quads())if(quad!=null)for(var vertex:quad.vertices()){
                    var v=vertex.position();
                    x=Math.min(x,v.x()); y=Math.min(y,v.y());z=Math.min(z,v.z());
                    X=Math.max(X,v.x()); Y=Math.max(Y,v.y());Z=Math.max(Z,v.z());
                }
                if(!(x<X&&y<Y&&z<Z&&x>=-8&&X<=8&&y>=-.01&&Y<=8&&z>=-8&&Z<=8))
                    throw new IllegalStateException("Invalid DJ bounds");
                geometry[next]=new Box(i,(x+X)*.5f,(y+Y)*.5f,(z+Z)*.5f,X-x,Y-y,Z-z,palette[next].rgb());
                next++;
            }
        }
        if(next!=geometry.length)throw new IllegalStateException("Missing DJ cubes");
    }
    public Box[] geometry(){return geometry;}
    public void local(int joint,float x,float y,float z,float[] out){
        GeoBone part=joints[joint];
        part.setRotX(x);part.setRotY(y);part.setRotZ(z);
        stack.m_85836_();
        try{
            RenderUtils.prepMatrixForBone(stack,part);
            stack.m_85850_().m_252922_().get(out);
        }finally{stack.m_85849_();}
    }
}
