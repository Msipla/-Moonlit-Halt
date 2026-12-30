package dev.mispla.wayfarer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;
import static dev.mispla.wayfarer.Furnishing.*;

/** Rigid local assemblies, in model pixels. Shared by the world, drawing board and carriage. */
final class FurnitureRenderer implements BlockEntityRenderer<Furniture.Pivot> {
    private static ResourceLocation part(String path){return new ResourceLocation("wayfarer","block/"+path);}
    private static final ResourceLocation BOARD=part("table_leaf"),SHOE=part("table_arm"),
        SLAT=part("blind_lath"),END=part("blind_weight"),HOUR=part("dial_short"),MIN=part("dial_long"),
        FORM=part("dial_form"),SEAT=part("berth_seat"),PAD=part("berth_fold");
    static final ResourceLocation[] PARTS={BOARD,SHOE,SLAT,END,HOUR,MIN,FORM,SEAT,PAD};
    private record Draw(BlockState state,PoseStack pose,MultiBufferSource buffers,int light,int overlay){
        void model(ResourceLocation piece){
            var mc=Minecraft.getInstance();
            mc.getBlockRenderer().getModelRenderer().renderModel(pose.last(),buffers.getBuffer(RenderType.solid()),
                state,mc.getModelManager().getModel(piece),1,1,1,light,overlay);
        }
        void pivot(ResourceLocation piece,double y,double z,float degrees){
            pose.pushPose();
            pose.translate(0,y/16,z/16);
            pose.mulPose(Axis.XP.rotationDegrees(degrees));
            pose.translate(0,-y/16,-z/16);
            model(piece);
            pose.popPose();
        }
        void hand(ResourceLocation piece,float degrees){
            pose.pushPose();
            pose.translate(.5,.5,0);
            pose.mulPose(Axis.ZP.rotationDegrees(-degrees));
            pose.translate(-.5,-.5,0);
            model(piece);
            pose.popPose();
        }
        void render(Furnishing k,float fold,float mode){
            pose.pushPose();
            pose.translate(.5,0,.5);
            pose.mulPose(Axis.YP.rotationDegrees(-state.getValue(Interior.FRONT).toYRot()));
            pose.translate(-.5,0,-.5);
            switch(k){
                case TABLE -> {
                    // Retract the stays against the wall before the top comes down.
                    pivot(SHOE,8.2,.84,89*SlidePlan.ease(fold*2));
                    pivot(BOARD,9.25,2,89*SlidePlan.ease((fold-.29)/.71));
                }
                case BUNK -> {
                    model(SEAT);
                    pivot(PAD,7,8,-86*fold);
                }
                case BLIND -> {
                    float tilt=SlidePlan.ease(fold*3);
                    float rise=SlidePlan.ease((fold-.16)/.84);
                    double bottom=.45+10.2*rise;
                    for(int i=0;i<9;i++){
                        // Weight picks up the slats successively from below.
                        double y=Math.max(1.4+1.48*i,bottom+.44+.30*i);
                        pose.pushPose();
                        pose.translate(0,(y-8)/16,0);
                        pivot(SLAT,8,1.56,-62*(1-tilt));
                        pose.popPose();
                    }
                    pose.translate(0,(bottom-.45)/16,0);
                    model(END);
                }
                case CLOCK -> {
                    var level=Minecraft.getInstance().level;
                    long ticks=level==null?1000:level.getDayTime();
                    if(mode>=0){
                        pose.pushPose();
                        pose.translate(mode*2.92/16,0,0);
                        model(FORM);
                        pose.popPose();
                    }
                    pose.translate(0,1.25/16,0);
                    hand(HOUR,(ticks+6000)%12000*.03f);
                    hand(MIN,ticks%1000*.36f);
                }
                default -> {}
            }
            pose.popPose();
        }
    }
    public void render(Furniture.Pivot pivot,float partial,PoseStack pose,MultiBufferSource buffers,int light,int overlay){
        var s=pivot.getBlockState();
        if(!(s.getBlock() instanceof Furniture f)||pivot.getLevel()==null||MovingSurfaces.managed(pivot.getBlockPos()))return;
        if(f.kind==PENDANT){CabinBell.draw(pivot,partial,pose,buffers,light,overlay);return;}
        double now=pivot.getLevel().getGameTime()+(double)partial;
        float mode=f.kind==CLOCK&&HelmRenderer.linked(pivot)?dial(now):-1;
        new Draw(s,pose,buffers,light,overlay).render(f.kind,pivot.pose(now),mode);
    }
    static float dial(double now){
        var drive=ShiftDisplay.currentDrive();
        if(drive==null||drive.shift==null)return Cockpit.mode;
        var shift=drive.shift;
        float step=Shift.cam(RotorRenderer.progress(drive,shift,now),.18f,.82f);
        return shift.from().ordinal()+step*(shift.to().ordinal()-shift.from().ordinal());
    }
    static void hinges(BlockState state,float fold,float mode,PoseStack pose,MultiBufferSource out,int light,int overlay){
        if(state.getBlock() instanceof Furniture f&&(f.kind.moving()||f.kind==BUNK))
            new Draw(state,pose,out,light,overlay).render(f.kind,fold,mode);
    }
    static void display(BlockState s,float stow,PoseStack pose,MultiBufferSource buffers,int light,int overlay){
        display(s,stow,pose,buffers,light,overlay,-1);
    }
    static void display(BlockState s,float stow,PoseStack pose,MultiBufferSource buffers,int light,int overlay,int mode){
        if(s.is(Wayfarer.DESK)&&stow>0){
            RotorRenderer.desk(s,40*stow,pose,buffers,light,overlay);
            return;
        }
        if(!s.is(BUNK.block())||stow==0)
            Minecraft.getInstance().getBlockRenderer().renderSingleBlock(s,pose,buffers,light,overlay);
        if(s.getBlock() instanceof Furniture f&&(f.kind.moving()||f.kind==BUNK&&stow>0)){
            float fold=s.hasProperty(Furniture.FOLDED)&&s.getValue(Furniture.FOLDED)?1:stow;
            new Draw(s,pose,buffers,light,overlay).render(f.kind,fold,mode);
        }
    }
}
