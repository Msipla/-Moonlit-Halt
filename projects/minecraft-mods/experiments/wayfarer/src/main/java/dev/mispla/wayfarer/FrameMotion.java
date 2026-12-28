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
    // VS can upload the replacement terrain mesh several frames after the latch packet.
    // Cover up to 32 ticks of asynchronous rebuild (observed gaps beyond ten ticks).
    // Bridge this gap with slightly inset faces; the real mesh covers them without z-fighting.
    boolean hold(Hull.Mode locked,double now,PoseStack p,MultiBufferSource out,int light,int overlay){
        if(Double.isNaN(settled))settled=now;
        if(now<settled||now-settled>=32)return false;
        var renderer=Minecraft.getInstance().getBlockRenderer();
        (locked==change.to()?target:source).forEach((pos,s)->{
            p.pushPose();
            p.translate(pos.getX()+.002,pos.getY()+.002,pos.getZ()+.002);
            p.scale(.996f,.996f,.996f);
            renderer.renderSingleBlock(s,p,out,light,overlay);
            p.popPose();
        });
        return true;
    }
    void render(Drive d,double now,PoseStack p,MultiBufferSource out,int light,int overlay){
        float t=change.position(now);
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
    private static void panels(Map<BlockPos,BlockState> parts,float t,PoseStack p,MultiBufferSource out,int light,int overlay){
        if(t<.42f)return;
        parts.forEach((cell,s)->{
            int x=cell.getX(),y=cell.getY(),z=cell.getZ();
            float lag=.025f*Math.max(0,Math.abs(x)-3)+.008f*Math.abs(z);
            float f=Shift.ease(t,.42f+lag,.80f+lag);
            if(f<.002f)return;
            p.pushPose();
            if(y<0||y>=5){
                p.translate(x,y<0?f*y:5+(y-5)*f,z);
                p.scale(1,f,1);
            }else{
                int hinge=x<0?-2:3;
                p.translate(hinge+(x-hinge)*f,y,z);
                p.scale(f,1,1);
            }
            Minecraft.getInstance().getBlockRenderer().renderSingleBlock(s,p,out,light,overlay);
            p.popPose();
        });
    }
}
