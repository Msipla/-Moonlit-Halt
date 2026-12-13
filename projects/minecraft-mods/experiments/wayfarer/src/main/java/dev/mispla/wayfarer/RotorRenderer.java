package dev.mispla.wayfarer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.valkyrienskies.mod.common.VSGameUtilsKt;

// Each shaft turns independently of the physics step. Mirrored pitch cancels the visual roll.
final class RotorRenderer implements BlockEntityRenderer<Drive> {
    private static final class Spin { double time; float angle; }
    private final WeakHashMap<Drive,Spin> shafts=new WeakHashMap<>();

    public boolean shouldRenderOffScreen(Drive drive) {return drive.plan()!=Design.ROVER;}
    public void render(Drive drive,float partial,PoseStack pose,MultiBufferSource buffers,int light,int overlay) {
        if(drive.plan()==Design.ROVER || drive.getLevel()==null)return;
        var world=drive.getLevel();
        var ship=VSGameUtilsKt.getLoadedShipManagingPos(world,drive.getBlockPos());
        if(ship==null)return;
        boolean sub=drive.plan()==Design.BELUGA;
        var spin=shafts.computeIfAbsent(drive,k->new Spin());
        double now=world.getGameTime()+(double)partial;
        double dt=Math.min(2,Math.max(0,now-spin.time));
        spin.time=now;
        double speed=ship.getVelocity().length();
        spin.angle=(float)((spin.angle+dt*(speed<.24?0:Math.min(25,4+speed*3)))%360);
        boolean custom=drive.plan()==Design.CUSTOM;
        for(int index=0;index<(custom?drive.motors.size():2);index++) {
            var offset=custom?drive.motors.get(index):new net.minecraft.core.BlockPos(index==0?-5:5,sub?1:0,sub?7:5);
            int s=offset.getX()<0?-1:1;
            var mount=drive.getBlockPos().offset(offset);
            if(!world.getBlockState(mount).is(custom?Wayfarer.MOTOR:Wayfarer.TURBINE))continue;
            pose.pushPose();
            pose.translate(.5+offset.getX(),.5+offset.getY(),1.22+offset.getZ());
            pose.mulPose(Axis.ZP.rotationDegrees(s*spin.angle));
            int blades=sub?5:4;
            for(int i=0;i<blades;i++) {
                pose.mulPose(Axis.ZP.rotationDegrees(360f/blades));
                pose.pushPose();
                pose.mulPose(Axis.YP.rotationDegrees(21*s));
                part(pose,buffers,light,overlay,sub?Blocks.EXPOSED_COPPER:Blocks.DARK_OAK_PLANKS,.0f,.58f,0,.27f,.84f,.10f);
                part(pose,buffers,light,overlay,Blocks.QUARTZ_BLOCK,.04f*s,1.05f,0,.21f,.15f,.11f);
                pose.popPose();
            }
            part(pose,buffers,light,overlay,Blocks.POLISHED_DEEPSLATE,0,0,-.10f,.55f,.55f,.52f);
            part(pose,buffers,light,overlay,Blocks.CUT_COPPER,0,0,.19f,.34f,.34f,.16f);
            pose.popPose();
        }
    }
    private static void part(PoseStack p,MultiBufferSource out,int light,int overlay,Block material,
                             float x,float y,float z,float w,float h,float d) {
        p.pushPose();
        p.translate(x,y,z);
        p.scale(w,h,d);
        p.translate(-.5,-.5,-.5);
        Minecraft.getInstance().getBlockRenderer().renderSingleBlock(material.defaultBlockState(),p,out,light,overlay);
        p.popPose();
    }
}
