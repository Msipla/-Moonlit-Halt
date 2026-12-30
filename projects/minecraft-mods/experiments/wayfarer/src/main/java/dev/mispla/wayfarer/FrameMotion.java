package dev.mispla.wayfarer;

import java.util.*;
import static net.minecraft.world.level.block.Blocks.*;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/** Only the changing plates are drawn. The permanent ribs stay in the chunk mesh. */
final class FrameMotion {
    private static final Map<Design,Set<BlockPos>> variable=new EnumMap<>(Design.class);
    static Set<BlockPos> slots(Design plan){
        return variable.computeIfAbsent(plan,key->{
            var all=new HashSet<BlockPos>();
            var common=new HashMap<>(Hull.frame(key.start,key));
            for(var mode:key.modes){
                var frame=Hull.frame(mode,key);
                all.addAll(frame.keySet());
                common.entrySet().retainAll(frame.entrySet());
            }
            all.removeAll(common.keySet());
            return Set.copyOf(all);
        });
    }
    private final Shift change;
    private final Design design;
    private final Hull.Mode locked;
    private final Map<BlockPos,BlockState> source,target;
    private final List<BlockPos> stationary;
    boolean matches(Drive d){
        return design==d.plan()&&locked==d.form()&&Objects.equals(d.shift,change);
    }
    FrameMotion(Drive d){
        design=d.plan();
        locked=d.form();
        change=d.shift;
        source=new LinkedHashMap<>();
        target=new LinkedHashMap<>();
        stationary=new ArrayList<>(slots(design));
        if(change==null)return;
        source.putAll(Hull.frame(change.from(),design));
        target.putAll(Hull.frame(change.to(),design));
        source.entrySet().removeIf(e->{
            if(target.get(e.getKey())!=e.getValue())return false;
            target.remove(e.getKey());return true;
        });
        stationary.removeAll(source.keySet());
        stationary.removeAll(target.keySet());
    }
    void render(Drive d,float t,float spin,PoseStack p,MultiBufferSource out,int light,int overlay){
        var world=d.getLevel();
        int sun=world.getBrightness(net.minecraft.world.level.LightLayer.SKY,d.getBlockPos().above(8));
        light=net.minecraft.client.renderer.LightTexture.pack(net.minecraft.client.renderer.LightTexture.block(light),
            Math.max(sun,net.minecraft.client.renderer.LightTexture.sky(light)));
        if(design==Design.BELUGA){
            foils(d,t,p,out,light,overlay);
            return;
        }
        var w=d.getLevel();
        var mesh=new RigMesh(out,overlay);
        for(var cell:stationary){
            var pos=d.getBlockPos().offset(cell);
            if(!w.hasChunkAt(pos))continue;
            var state=w.getBlockState(pos);
            if(!(state.getBlock() instanceof FramePlate))continue;
            p.pushPose();
            p.translate(cell.getX(),cell.getY(),cell.getZ());
            plate(p,mesh,out,cell,state.setValue(FramePlate.MOVING,false),light,overlay,spin);
            p.popPose();
        }
        if(change!=null){
            panels(source,1-t,p,mesh,out,light,overlay,spin);
            panels(target,t,p,mesh,out,light,overlay,spin);
        }
    }
    // The same two-tone foil in both orientations. In sea trim the spine
    // faces out. When diving, the ivory cheek turns towards the surface.
    private void foils(Drive d,float t,PoseStack p,MultiBufferSource out,int light,int overlay){
        float down=change==null?0:Shift.cam(t,.13f,.87f);
        if(locked!=Hull.Mode.SEA)down=1-down;
        var mesh=new RigMesh(out,overlay);
        var w=d.getLevel();
        for(int side:new int[]{-1,1}){
            p.pushPose();
            p.translate(.5+5*side,1.5,0);
            p.mulPose(Axis.ZP.rotationDegrees(-90*down*side));
            for(int r=1;r<=3;r++)for(int z=1;z<=4-r;z++){
                if(change==null){
                    var pos=locked==Hull.Mode.SEA?d.getBlockPos().offset(side*5,1+r,z)
                        :d.getBlockPos().offset(side*(5+r),1,z);
                    if(!w.hasChunkAt(pos)||!(w.getBlockState(pos).getBlock() instanceof FramePlate))continue;
                }
                var face=p.last();
                mesh.box(face,Wayfarer.TRIM,light,0,r,z+.5f,.92f,.996f,.99f);
                mesh.box(face,Wayfarer.PANEL,light,-.468f*side,r,z+.5f,.058f,.91f,.94f);
                mesh.box(face,net.minecraft.world.level.block.Blocks.OXIDIZED_CUT_COPPER,light,
                    .47f*side,r,z+.5f,.058f,.8f,.88f);
                if(r==3){
                    int lit=net.minecraft.client.renderer.LightTexture.FULL_BRIGHT;
                    mesh.box(face,Wayfarer.JET,lit,0,r,z+.5f,1.006f,.22f,.925f);
                }
            }
            p.popPose();
        }
    }
    // Use one local frame for the locked and telescoping rack. The offset
    // ribs remain attached to their own segment, even in a partial reversal.
    private static void plate(PoseStack p,RigMesh mesh,MultiBufferSource out,BlockPos cell,BlockState state,
                              int light,int overlay,float spin){
        int span=Math.abs(cell.getX());
        if(span<4||cell.getY()<1){
            Minecraft.getInstance().getBlockRenderer().renderSingleBlock(state,p,out,light,overlay);
            return;
        }
        int side=cell.getX()>0?1:-1;
        var m=p.last();
        if(state.is(Wayfarer.JET)){
            // Counter-rotating impellers share the actual lift shaft.
            mesh.box(m,DARK_PRISMARINE,light,.5f,.16f,.5f,.94f,.32f,.94f);
            mesh.box(m,POLISHED_DEEPSLATE,light,.5f,.327f,.5f,.91f,.04f,.91f);
            for(int i=0;i<4;i++){
                p.pushPose();
                p.translate(.5,0,.5);
                p.mulPose(Axis.YP.rotationDegrees(i*90));
                mesh.box(p.last(),OXIDIZED_CUT_COPPER,light,0,.44f,-.434f,.968f,.29f,.10f);
                mesh.box(p.last(),Wayfarer.JET,net.minecraft.client.renderer.LightTexture.FULL_BRIGHT,
                    0,.17f,-.48f,.57f,.111f,.052f);
                p.mulPose(Axis.YP.rotationDegrees(spin*side));
                p.translate(0,.44,-.21);
                p.mulPose(Axis.ZP.rotationDegrees(20*side));
                mesh.box(p.last(),SMOOTH_QUARTZ,light,0,0,0,.12f,.038f,.31f);
                p.popPose();
            }
            mesh.box(m,EXPOSED_CUT_COPPER,light,.5f,.44f,.5f,.19f,.24f,.19f);
        }else{
            boolean nose=state.is(Wayfarer.TRIM);
            mesh.box(m,CYAN_TERRACOTTA,light,.5f,.474f,.5f,.996f,.84f,.997f);
            mesh.box(m,nose?OXIDIZED_CUT_COPPER:SMOOTH_QUARTZ,light,.5f,.937f,.5f,.99f,.116f,.99f);
            mesh.box(m,DARK_PRISMARINE,light,.5f,.068f,.5f,.976f,.12f,.992f);
            if(nose){
                mesh.box(m,EXPOSED_CUT_COPPER,light,.5f,.52f,.026f,.82f,.11f,.059f);
                mesh.box(m,SMOOTH_QUARTZ,light,.5f,.264f,.021f,.954f,.089f,.054f);
            }
            if(span==7){
                mesh.box(m,OXIDIZED_CUT_COPPER,light,.5f+side*.485f,.48f,.5f,.052f,.726f,.98f);
                mesh.box(m,SMOOTH_QUARTZ,light,.5f+side*.51f,.38f,.5f,.028f,.088f,.963f);
            }
        }
    }
    // A complete row moves as a rack. The hull masks the innermost plates as they
    // enter the side, keel or roof slot. Never squeeze the block or its texture.
    private static float rackOffset(int height,int z,float t,Hull.Mode form){
        boolean wing=form==Hull.Mode.AIR;
        int stroke=height>=5||height<0?2:wing?5:form==Hull.Mode.SEA?3:1;
        float offset=.009f*Math.abs(z);
        return stroke*(1-Shift.cam(t,wing?.40f+offset:.49f+offset,.89f+offset));
    }
    private void panels(Map<BlockPos,BlockState> parts,float t,PoseStack p,RigMesh mesh,MultiBufferSource out,int light,int overlay,float spin){
        if(t<=.39f)return;
        var form=parts==source?change.from():change.to();
        parts.forEach((cell,s)->{
            int x=cell.getX(),y=cell.getY(),z=cell.getZ();
            float offset=rackOffset(y,z,t,form);
            if(y>=5){
                if(y-offset<=4)return;
                p.pushPose();
                p.translate(x,y-offset,z);
            }else{
                if(Math.abs(x)-offset<=(y<0?1:2))return;
                p.pushPose();
                p.translate(x-Math.copySign(offset,x),y,z);
            }
            plate(p,mesh,out,cell,s,light,overlay,spin);
            p.popPose();
        });
    }
}
