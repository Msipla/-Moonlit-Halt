package dev.mispla.wayfarer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.BlockHitResult;

import static net.minecraft.world.level.block.Blocks.*;

/** The four keys keep their positions while the actual carousel turns. */
final class OrderPanelRenderer implements BlockEntityRenderer<OrderPanel.Face> {
    @Override public void render(OrderPanel.Face panel,float partial,PoseStack pose,MultiBufferSource buffers,int light,int overlay) {
        var source=panel.source();
        var mc=Minecraft.getInstance();
        var mesh=new RigMesh(buffers,overlay);
        boolean fitting=mc.player!=null&&mc.player.getMainHandItem().is(Shuttle.RULE);
        int aim=-1,recall=-1;
        if(!mc.options.hideGui&&mc.hitResult instanceof BlockHitResult hit
                &&hit.getType()==net.minecraft.world.phys.HitResult.Type.BLOCK&&hit.getBlockPos().equals(panel.getBlockPos())){
            var local=Instruments.localHit(mc,hit);
            aim=panel.key(local);
            // Crouching lowers the crosshair. Keep the pending key visible
            // when the player points at a neighbor or the gap between keys.
            if(source!=null&&local.getDirection()==panel.facing()&&mc.player!=null
                    &&mc.player.isShiftKeyDown()&&mc.player.getMainHandItem().isEmpty())
                recall=source.recallKey();
        }
        int missing=panel.batch(aim)!=0&&mc.player!=null&&mc.player.getMainHandItem().isEmpty()
                &&!mc.player.isShiftKeyDown()?panel.missingKeys(source):0;
        pose.pushPose();
        pose.translate(.5,.5,.5);
        pose.mulPose(Axis.YP.rotationDegrees(-panel.facing().toYRot()));
        var base=pose.last();
        for(int i=0;i<4;i++){
            float x=(i%2==0?-.21875f:.21875f),y=i<2?.21875f:-.21875f;
            boolean down=source!=null&&source.target()==i;
            boolean empty=source==null||source.getItem(i).isEmpty();
            float z=down?-.32f:-.281f;
            boolean sold=!empty&&source.available(i)==0;
            var glass=down?(source.waiting()?REDSTONE_BLOCK:HONEYCOMB_BLOCK):sold||empty?POLISHED_DEEPSLATE:SEA_LANTERN;
            mesh.box(base,down?STRIPPED_SPRUCE_WOOD:DARK_PRISMARINE,light,x,y,z-.032f,.393f,.385f,.083f);
            mesh.box(base,glass,empty?light:LightTexture.FULL_BRIGHT,x-.138f,y-.143f,z+.016f,.062f,.035f,.02f);
            if(panel.watches(i)){
                // A pair of blue jaws closes around the stock lamp. The red stud stays independent.
                for(int side=-1;side<=1;side+=2)
                    mesh.box(base,LIGHT_BLUE_CONCRETE,LightTexture.FULL_BRIGHT,
                            x-.138f+side*.043f,y-.143f,z+.03f,.018f,.066f,.021f);
            }
            if(panel.batch(i)!=0){
                // The starting key has a gold knot at the top right.
                for(int side=-1;side<=1;side+=2){
                    mesh.box(base,HONEYCOMB_BLOCK,light,x+.125f+side*.037f,y+.132f,z+.037f,.047f,.051f,.023f);
                    mesh.box(base,BIRCH_PLANKS,light,x+.125f+side*.021f,y+.092f,z+.045f,.017f,.046f,.014f);
                }
                mesh.box(base,GOLD_BLOCK,LightTexture.FULL_BRIGHT,x+.125f,y+.132f,z+.05f,.043f,.046f,.024f);
            }
            if(source!=null&&source.queued(i))
                mesh.box(base,HONEYCOMB_BLOCK,LightTexture.FULL_BRIGHT,x,y+.173f,z+.024f,.17f,.019f,.019f);
            if(panel.bellKey()==i){
                mesh.box(base,CUT_COPPER,light,x-.146f,y+.131f,z+.019f,.076f,.076f,.023f);
                mesh.box(base,REDSTONE_BLOCK,panel.lit()?LightTexture.FULL_BRIGHT:light,x-.146f,y+.131f,z+.039f,.05f,.05f,.019f);
                if(panel.lit())mesh.box(base,SEA_LANTERN,LightTexture.FULL_BRIGHT,x-.146f,y+.131f,z+.05f,.027f,.027f,.009f);
            }
            if(sold)mesh.box(base,CUT_COPPER,light,x,y-.145f,z+.02f,.125f,.026f,.016f);
            if(recall==i||(missing&(1<<i))!=0){
                var rim=missing!=0?REDSTONE_BLOCK:aim==i?SEA_LANTERN:HONEYCOMB_BLOCK;
                for(int side=-1;side<=1;side+=2){
                    mesh.box(base,rim,LightTexture.FULL_BRIGHT,x+side*.18f,y,z+.025f,.023f,.373f,.024f);
                    mesh.box(base,rim,LightTexture.FULL_BRIGHT,x,y+side*.175f,z+.025f,.337f,.023f,.024f);
                }
            }else if(recall<0&&aim==i&&!empty)
                mesh.box(base,HONEYCOMB_BLOCK,LightTexture.FULL_BRIGHT,x,y+.164f,z+.019f,.21f,.021f,.018f);
            if(source!=null&&source.rest(i)!=null)
                mesh.box(base,PRISMARINE_BRICKS,LightTexture.FULL_BRIGHT,x+.129f,y+.144f,z+.024f,.075f,.040f,.018f);
            if(empty){
                mesh.box(base,fitting?SEA_LANTERN:STRIPPED_WARPED_STEM,light,x,y,z+.015f,.112f,.021f,.01f);
                if(fitting)mesh.box(base,SEA_LANTERN,light,x,y,z+.015f,.021f,.112f,.01f);
            }
        }
        // Keep the backing in the solid batch, behind the lettering. The font's
        // translucent background otherwise covers the glyphs on a south-facing sign.
        boolean caption=recall<0&&source!=null&&aim>=0&&!source.getItem(aim).isEmpty();
        if(caption){
            mesh.box(base,STRIPPED_DARK_OAK_WOOD,light,0,.438f,-.22f,.973f,.118f,.068f);
            mesh.box(base,POLISHED_BLACKSTONE,light,0,.438f,-.18f,.918f,.1f,.024f);
            for(int side:new int[]{-1,1})
                mesh.box(base,CUT_COPPER,light,side*.468f,.438f,-.177f,.034f,.085f,.03f);
        }
        if(source!=null)for(int i=0;i<4;i++){
            var item=source.getItem(i);
            if(item.isEmpty())continue;
            float x=(i%2==0?-.21875f:.21875f),y=i<2?.21875f:-.21875f;
            float z=source.target()==i?-.32f:-.281f;
            pose.pushPose();
            pose.translate(x,y+.029f,z+.044f);
            var renderer=mc.getItemRenderer();
            boolean solid=renderer.getModel(item,panel.getLevel(),null,i).isGui3d();
            if(solid){
                pose.translate(0,0,.088f);
                pose.mulPose(Axis.XP.rotationDegrees(20));
                pose.mulPose(Axis.YP.rotationDegrees(-35));
            }
            float size=solid?.196f:.292f;
            pose.scale(size,size,size);
            renderer.renderStatic(item,ItemDisplayContext.FIXED,light,overlay,pose,buffers,panel.getLevel(),i);
            pose.popPose();
            String count=String.valueOf(source.available(i));
            pose.pushPose();
            pose.translate(x+.157f,y-.073f,z+.152f);
            pose.scale(.011f,-.011f,.011f);
            mc.font.drawInBatch(count,-mc.font.width(count),0,source.available(i)>0?0xfffcf1cc:0xffffad79,true,pose.last().pose(),
                buffers,Font.DisplayMode.NORMAL,0,LightTexture.FULL_BRIGHT);
            pose.popPose();
        }
        if(caption){
            // Keep identically shaped tools and books distinguishable before ordering.
            String name=source.getItem(aim).getHoverName().getString();
            if(mc.font.width(name)>87)name=mc.font.plainSubstrByWidth(name,87-mc.font.width("…"))+"…";
            pose.pushPose();
            pose.translate(0,.478,-.158);
            pose.scale(.01f,-.01f,.01f);
            mc.font.drawInBatch(name,-mc.font.width(name)*.5f,0,0xfff9edcd,false,pose.last().pose(),
                buffers,Font.DisplayMode.NORMAL,0,LightTexture.FULL_BRIGHT);
            pose.popPose();
        }
        pose.popPose();
    }
}
