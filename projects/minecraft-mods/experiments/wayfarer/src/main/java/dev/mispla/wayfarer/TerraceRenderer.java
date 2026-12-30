package dev.mispla.wayfarer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.lighting.LevelLightEngine;
import net.minecraft.world.level.material.FluidState;
import static net.minecraft.world.level.block.Blocks.*;

/** Hinge around the inboard edge, in the original panel's coordinates. */
final class TerraceRenderer implements BlockAndTintGetter {
    private final Level w;
    private final BlockPos base;
    private final BlockState[] panels=new BlockState[Terrace.COUNT];
    private final int light;
    private final RandomSource random=RandomSource.create();

    private TerraceRenderer(Drive d,int light){
        w=d.getLevel();bay=d.terrace.bay;
        base=d.getBlockPos().offset(d.terrace.bay.root());
        this.light=LightTexture.pack(Math.max(7,LightTexture.block(light)),
            Math.max(LightTexture.sky(light),w.getBrightness(LightLayer.SKY,base.above(7))));
    }
    static void draw(Drive d,double now,PoseStack p,MultiBufferSource out,int light,int overlay){
        var t=d.terrace;
        if(t.bay==null)return;
        var view=new TerraceRenderer(d,light);
        var renderer=Minecraft.getInstance().getBlockRenderer();
        p.pushPose();
        ParlorRenderer.orient(t.bay.root(),t.bay.face(),p);
        p.translate(0,1,-.5);
        boolean intact=true;
        for(int i=0;i<Terrace.COUNT;i++){
            var actual=view.actual(d,t.bay.at(i,t.open()));
            view.panels[i]=t.moving()?Loft.material(t.cargo(i)):actual;
            if(view.panels[i].isAir())intact=false;
            // An edit in a destination cell is a real obstacle. Show it at its
            // own position, even if the owner has to clear it before stowing.
            var unused=t.bay.at(i,!t.open());
            var obstacle=view.actual(d,unused);
            if(!obstacle.isAir()){
                int row=i/Terrace.WIDTH;
                p.pushPose();
                turn(p,t.bay,row,!t.open()?1:0);
                p.translate(i%5-2.5,row,-1);
                renderer.renderSingleBlock(obstacle,p,out,view.light,overlay);
                p.popPose();
            }
        }
        float f=t.progress(now);
        for(int i=0;i<Terrace.COUNT;i++){
            var state=view.panels[i];
            if(state.isAir())continue;
            int row=i/Terrace.WIDTH;
            p.pushPose();
            turn(p,t.bay,row,f);
            view.leaf=t.bay.upper(row)?1:0;
            int x=i%5-2;
            p.translate(x-.5,row,-1);
            renderer.renderBatched(state,new BlockPos(x,row,0),view,p,
                out.getBuffer(ItemBlockRenderTypes.getMovingBlockRenderType(state)),true,view.random);
            p.popPose();
        }
        if(intact)trim(p,t.bay,new RigMesh(out,overlay),f,view.light);
        p.popPose();
    }
    private BlockState actual(Drive d,BlockPos cell){
        var pos=d.getBlockPos().offset(cell);
        if(!w.hasChunkAt(pos))return Loft.EMPTY;
        var s=w.getBlockState(pos);
        return Terrace.material(s)==0?Loft.EMPTY:s;
    }
    // Same pivot as turn(), expressed in the light source's frame.
    static Matrix4f receiver(Matrix4f model,Terrace.Bay bay,BlockPos source,boolean upper,float angle){
        var right=bay.face().getClockWise();
        var hinge=bay.root().subtract(source);
        float x=hinge.getX()+.5f+.5f*bay.face().getStepX();
        float y=hinge.getY()+(upper?5:1);
        float z=hinge.getZ()+.5f+.5f*bay.face().getStepZ();
        // Use a half-angle rotation like the leaf itself. Deriving cos from
        // a float sin near 90 degrees loses the last fraction of the stroke.
        var turn=new Quaternionf().rotationAxis((float)Math.toRadians(angle),right.getStepX(),0,right.getStepZ());
        return new Matrix4f(model).translate(x,y,z).rotate(turn).translate(-x,-y,-z);
    }
    static void turn(PoseStack p,Terrace.Bay bay,int row,float f){
        boolean top=bay.upper(row);
        if(top)p.translate(0,4,0);
        p.mulPose(Axis.XP.rotationDegrees(bay.angle(f,top)));
        if(top)p.translate(0,-4,0);
    }
    private static void trim(PoseStack p,Terrace.Bay bay,RigMesh mesh,float f,int light){
        float span=bay.style().reach;
        for(int row=0;row<4;row+=bay.style().reach){
            boolean top=bay.upper(row);
            p.pushPose();
            turn(p,bay,row,f);
            float edge=top?4.08f-span:span-.08f;
            for(float z:new float[]{-1.012f,.012f}){
                mesh.box(p.last(),DARK_PRISMARINE,light,0,edge,z,5,.14f,.06f);
                mesh.box(p.last(),EXPOSED_CUT_COPPER,light,0,edge,z<0?-1.05f:.05f,5,.035f,.027f);
                for(int side:new int[]{-1,1}){
                    mesh.box(p.last(),SMOOTH_QUARTZ,light,side*2.42f,row+span/2,z,.145f,span,.055f);
                    mesh.box(p.last(),POLISHED_DEEPSLATE,light,side*1.49f,row+span/2,z,.055f,span-.06f,.045f);
                }
            }
            for(int n=-2;n<=2;n++){
                mesh.box(p.last(),EXPOSED_CUT_COPPER,light,n,top?3.96f:.04f,0,.86f,.115f,.13f);
                if(top||f>.97f)mesh.box(p.last(),OCHRE_FROGLIGHT,LightTexture.FULL_BRIGHT,n,
                    edge,.059f,.35f,.045f,.035f);
            }
            p.popPose();
        }
        // Two take-up cables wind off the header and carry the edge of the deck.
        boolean canopy=bay.style()==Terrace.Style.SHADE;
        double a=Math.toRadians(bay.angle(f,canopy));
        float arm=span-.12f;
        float dy=3.91f-arm*(float)Math.cos(a),dz=arm*(float)Math.sin(a);
        float length=(float)Math.hypot(dy,dz);
        for(int side:new int[]{-1,1}){
            p.pushPose();
            p.translate(side*2.44,canopy?.09:3.91,0);
            if(canopy)p.mulPose(Axis.ZP.rotationDegrees(180));
            mesh.box(p.last(),POLISHED_DEEPSLATE,light,0,0,0,.15f,.23f,.24f);
            p.mulPose(Axis.XP.rotation((float)Math.atan2(-dz,dy)));
            mesh.box(p.last(),IRON_BLOCK,light,0,-length*.5f,0,.046f,length,.046f);
            if(canopy){
                mesh.box(p.last(),POLISHED_DEEPSLATE,light,0,-length*.23f,0,.14f,.46f*length,.14f);
                mesh.box(p.last(),EXPOSED_CUT_COPPER,light,0,-length*.46f,0,.17f,.1f,.17f);
            }
            mesh.box(p.last(),EXPOSED_CUT_COPPER,light,0,.12f-length,0,.083f,.31f,.085f);
            p.popPose();
        }
    }
    private int leaf;
    private final Terrace.Bay bay;
    public BlockState getBlockState(BlockPos p){
        int x=p.getX()+2,y=p.getY();
        return x<0||x>=5||y<0||y>=4||(bay.upper(y)?1:0)!=leaf||p.getZ()!=0?Loft.EMPTY:panels[y*5+x];
    }
    public FluidState getFluidState(BlockPos p){return getBlockState(p).getFluidState();}
    public BlockEntity getBlockEntity(BlockPos p){return null;}
    public LevelLightEngine getLightEngine(){return w.getLightEngine();}
    public int getBrightness(LightLayer l,BlockPos p){return l==LightLayer.SKY?LightTexture.sky(light):LightTexture.block(light);}
    public float getShade(Direction side,boolean shade){return w.getShade(side,shade);}
    public int getBlockTint(BlockPos p,ColorResolver r){return w.getBlockTint(base,r);}
    public int getHeight(){return w.getHeight();}
    public int getMinBuildHeight(){return w.getMinBuildHeight();}
}
