package dev.mispla.wayfarer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Vector3d;
import org.valkyrienskies.mod.common.VSGameUtilsKt;
import static net.minecraft.world.level.block.Blocks.*;

/** A marine clock on a cartography table drives a miniature mechanical sky.
 * The cage stays with the furniture, the horizon and hands stay world-aligned. */
final class Armillary {
    private static final Block BRASS=GOLD_BLOCK, PATINA=OXIDIZED_CUT_COPPER, INK=POLISHED_BLACKSTONE;
    private static final int FULL=LightTexture.FULL_BRIGHT;

    static void draw(BlockState clock,BlockPos at,PoseStack p,MultiBufferSource out,int light,int overlay,
                     float headroom,float partial){
        var w=Minecraft.getInstance().level;
        if(w==null||!w.dimensionType().natural())return;
        var bearing=clock.getValue(Interior.FRONT);
        var mesh=new RigMesh(out,overlay);
        var east=new Vector3d(1,0,0);
        var center=new Vector3d(at.getX()+.5,at.getY()+.5,at.getZ()+.5);
        var ship=VSGameUtilsKt.getLoadedShipManagingPos(w,at);
        if(ship!=null){
            var toWorld=ship.getRenderTransform().getShipToWorld();
            toWorld.transformDirection(east);
            toWorld.transformPosition(center);
        }
        float extension=.47f*headroom;
        int lit=LightTexture.pack(Math.max(9,LightTexture.block(light)),LightTexture.sky(light));
        p.pushPose();
        p.translate(.5+.115*bearing.getStepX(),.05,.5+.115*bearing.getStepZ());
        mesh.box(p.last(),INK,lit,0,0,0,.58f,.087f,.58f);
        mesh.box(p.last(),BRASS,lit,0,.055f,0,.48f,.031f,.48f);
        p.pushPose();
        p.mulPose(Axis.YP.rotationDegrees(-bearing.toYRot()));
        for(int side:new int[]{-1,1}){
            float x=.265f*side;
            mesh.box(p.last(),PATINA,lit,x,.138f,0,.083f,.189f,.112f);
            mesh.box(p.last(),BRASS,lit,x,.30f+extension/2,0,.031f,.22f+extension,.031f);
            mesh.box(p.last(),BRASS,lit,x,.451f+extension,0,.025f,.113f,.025f);
            mesh.box(p.last(),INK,lit,x,.38f+extension,0,.064f,.077f,.064f);
        }
        p.popPose();
        p.translate(0,.504f+extension,0);
        // A counter-rotating latitude circle and escapement fold under the transit latch.
        p.pushPose();
        p.mulPose(Axis.YP.rotationDegrees((w.getGameTime()%240+partial)*1.5f));
        p.mulPose(Axis.XP.rotationDegrees(8+27*headroom));
        ring(p,mesh,PATINA,lit,.29f,.018f,false);
        p.popPose();
        p.mulPose(Axis.YP.rotation((float)Math.atan2(east.z,east.x)));
        ring(p,mesh,BRASS,lit,.342f,.022f,true);
        mesh.box(p.last(),REDSTONE_BLOCK,FULL,0,.021f,-.34f,.041f,.047f,.075f);
        p.pushPose();
        var home=w.getSharedSpawnPos();
        double heading=Pilotage.azimuth(home.getX()+.5-center.x,home.getZ()+.5-center.z);
        p.mulPose(Axis.YP.rotationDegrees((float)-heading));
        mesh.box(p.last(),SEA_LANTERN,FULL,0,.053f,-.166f,.021f,.021f,.298f);
        mesh.box(p.last(),DARK_PRISMARINE,lit,0,.053f,-.275f,.075f,.026f,.045f);
        p.popPose();
        p.mulPose(Axis.XP.rotationDegrees(90));
        ring(p,mesh,BRASS,lit,.309f,.017f,false);
        p.mulPose(Axis.XP.rotationDegrees(-90));
        mesh.box(p.last(),PATINA,lit,0,0,0,.155f,.155f,.155f);
        mesh.box(p.last(),WHITE_CONCRETE,lit,0,.008f,0,.166f,.045f,.166f);
        p.mulPose(Axis.ZP.rotation(w.getTimeOfDay(partial)*(float)(2*Math.PI)));
        mesh.box(p.last(),EXPOSED_CUT_COPPER,lit,0,0,0,.02f,.61f,.02f);
        mesh.box(p.last(),SHROOMLIGHT,FULL,0,.306f,0,.112f,.112f,.112f);
        mesh.box(p.last(),SEA_LANTERN,FULL,0,-.306f,0,.081f,.081f,.081f);
        p.popPose();
    }
    private static void ring(PoseStack p,RigMesh mesh,Block metal,int light,float r,float gauge,boolean ticks){
        p.pushPose();
        for(int i=0;i<24;i++){
            mesh.box(p.last(),metal,light,0,0,-r,r*.268f,gauge,gauge);
            if(ticks)mesh.box(p.last(),i%6==0?OCHRE_FROGLIGHT:INK,i%6==0?FULL:light,
                0,gauge,-r,.016f,.02f,i%6==0?.084f:.036f);
            p.mulPose(Axis.YP.rotationDegrees(15));
        }
        p.popPose();
    }
}
