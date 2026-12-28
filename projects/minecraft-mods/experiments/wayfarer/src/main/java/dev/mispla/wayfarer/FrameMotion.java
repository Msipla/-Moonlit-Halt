package dev.mispla.wayfarer;

import java.util.*;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/** Only the changing plates are drawn. The permanent ribs stay in the chunk mesh. */
final class FrameMotion {
    final Shift change;
    private final Map<BlockPos,BlockState> source,target;
    private double settled=Double.NaN;
    FrameMotion(Shift s,Design plan){
        change=s;
        source=new LinkedHashMap<>(Hull.frame(s.from(),plan));
        target=new LinkedHashMap<>(Hull.frame(s.to(),plan));
        source.entrySet().removeIf(e->{
            if(target.get(e.getKey())!=e.getValue())return false;
            target.remove(e.getKey());return true;
        });
    }
    // Fixed tolerance on both handovers: VS may still show the previous chunk at
    // unlock. Coplanar faces flicker even before the first plate starts moving.
    private static void inset(PoseStack p){
        p.translate(.002,.002,.002);
        p.scale(.996f,.996f,.996f);
    }
    // VS can upload the replacement terrain mesh several frames after the latch packet.
    // Cover up to 32 ticks of asynchronous rebuild (observed gaps beyond ten ticks).
    // Bridge this gap with slightly inset faces; the real mesh covers them without z-fighting.
    boolean hold(Hull.Mode locked,double now,PoseStack p,MultiBufferSource out,int light,int overlay){
        if(Double.isNaN(settled))settled=now;
        if(now<settled||now-settled>=32)return false;
        var renderer=Minecraft.getInstance().getBlockRenderer();
        (locked==change.to()?target:source).forEach((pos,s)->{
            p.pushPose();
            p.translate(pos.getX(),pos.getY(),pos.getZ());
            inset(p);
            renderer.renderSingleBlock(s,p,out,light,overlay);
            p.popPose();
        });
        return true;
    }
    void render(Drive d,float t,PoseStack p,MultiBufferSource out,int light,int overlay){
        if(d.plan()==Design.BELUGA){
            // Rotate each bank of three foils through a quarter turn about its own spindle.
            float rise=Shift.ease(t,.15f,.90f);
            float angle=(change.from()==Hull.Mode.SEA?-1:1)*90*rise;
            source.forEach((pos,s)->{
                int side=pos.getX()<0?-1:1;
                p.pushPose();
                p.translate(.5+side*5,1.5,0);
                p.mulPose(Axis.ZP.rotationDegrees(side*angle));
                p.translate(pos.getX()-side*5-.5,pos.getY()-1.5,pos.getZ());
                inset(p);
                var plate=s.is(Wayfarer.JET)||rise<.5?s:
                    (change.to()==Hull.Mode.SEA?Wayfarer.TRIM:Wayfarer.PANEL).defaultBlockState();
                Minecraft.getInstance().getBlockRenderer().renderSingleBlock(plate,p,out,light,overlay);
                p.popPose();
            });
        }else{
            panels(source,1-t,p,out,light,overlay);
            panels(target,t,p,out,light,overlay);
        }
    }
    // A complete row moves as a rack. The hull masks the innermost plates as they
    // enter the side, keel or roof slot. Never squeeze the block or its texture.
    private static float rackOffset(int height,int z,float t,boolean wing){
        int stroke=height>=5||height<0?2:wing?5:1;
        float offset=.009f*Math.abs(z);
        return stroke*(1-Shift.ease(t,wing?.40f+offset:.49f+offset,.89f+offset));
    }
    private void panels(Map<BlockPos,BlockState> parts,float t,PoseStack p,MultiBufferSource out,int light,int overlay){
        if(t<=.39f)return;
        boolean wing=(parts==source?change.from():change.to())==Hull.Mode.AIR;
        var renderer=Minecraft.getInstance().getBlockRenderer();
        parts.forEach((cell,s)->{
            int x=cell.getX(),y=cell.getY(),z=cell.getZ();
            float offset=rackOffset(y,z,t,wing);
            if(y>=5){
                if(y-offset<=4)return;
                p.pushPose();
                p.translate(x,y-offset,z);
            }else{
                if(Math.abs(x)-offset<=(y<0?1:2))return;
                p.pushPose();
                p.translate(x-Math.copySign(offset,x),y,z);
            }
            inset(p);
            renderer.renderSingleBlock(s,p,out,light,overlay);
            p.popPose();
        });
    }
}
