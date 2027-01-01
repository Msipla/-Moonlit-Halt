package dev.mispla.wayfarer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.core.Direction;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.world.item.*;
import static net.minecraft.world.level.block.Blocks.*;

/** Hinged platen and flywheels driven by the same clamping phase as the recipe. */
final class PressRenderer implements BlockEntityRenderer<PatternPress.Bed> {
    @Override public void render(PatternPress.Bed bed,float partial,PoseStack m,MultiBufferSource buf,int light,int overlay){
        if(bed.getLevel()==null)return;
        var mesh=new RigMesh(buf,overlay);
        m.pushPose();
        m.translate(.5,0,.5);
        m.mulPose(Axis.YP.rotationDegrees(-bed.getBlockState().getValue(PatternPress.FRONT).toYRot()));
        double now=bed.getLevel().getGameTime()+(double)partial;
        boolean near=ShuttleRenderer.detailed(m.last(),0);
        float t=bed.closed(now);
        int out=bed.output();
        mesh.box(m.last(),out>=0?SEA_LANTERN:bed.taught()?HONEYCOMB_BLOCK:DARK_PRISMARINE,
            LightTexture.FULL_BRIGHT,0,.13f,.505f,.27f,.064f,.024f);
        if(bed.callsForParts())for(int sign:new int[]{-1,1}){
            mesh.box(m.last(),bed.ordering()?SEA_LANTERN:CUT_COPPER,LightTexture.FULL_BRIGHT,
                sign*.247f,.13f,.505f,.066f,.067f,.024f);
        }
        if(near&&(bed.minimum()>0||bed.jammed())){
            // Side windows remain visible when the barrel covers the front.
            var lamp=bed.jammed()||bed.waiting()&&bed.reading()<0?REDSTONE_BLOCK:
                    bed.waiting()?EMERALD_BLOCK:LAPIS_BLOCK;
            for(int sign:new int[]{-1,1})mesh.box(m.last(),lamp,LightTexture.FULL_BRIGHT,
                    sign*.502f,.134f,.26f,.025f,.065f,.21f);
        }
        if(!near)mesh.box(m.last(),STRIPPED_SPRUCE_WOOD,light,0,.247f,.03f,.837f,.031f,.837f);
        else for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++){
            int i=(z+1)*3+x+1;
            var item=bed.getItem(i);
            var tile=!item.isEmpty()?CUT_COPPER:bed.wants(i)!=Items.AIR?HONEYCOMB_BLOCK:DARK_PRISMARINE;
            mesh.box(m.last(),tile,light,x*.283f,.244f,.03f+z*.283f,.267f,.024f,.267f);
            mesh.box(m.last(),STRIPPED_SPRUCE_WOOD,light,x*.283f,.25f,.03f+z*.283f,.229f,.025f,.229f);
        }
        for(int sign:new int[]{-1,1}){
            m.pushPose();m.translate(.447*sign,.315,-.354);m.mulPose(Axis.XP.rotationDegrees(270*t));
            mesh.box(m.last(),POLISHED_DEEPSLATE,light,0,0,0,.092f,.18f,.18f);
            if(near)for(int i=0;i<6;i++){
                m.mulPose(Axis.XP.rotationDegrees(60));
                mesh.box(m.last(),CUT_COPPER,light,0,.103f,0,.087f,.067f,.08f);
            }
            mesh.box(m.last(),IRON_BLOCK,light,0,0,0,.13f,.08f,.08f);
            m.popPose();
        }
        m.pushPose();m.translate(0,.31,-.368);
        m.mulPose(Axis.XP.rotationDegrees(-88*(1-t)));
        // A lattice keeps the small samples visible through the standing lid.
        if(!near){
            mesh.box(m.last(),CUT_COPPER,light,0,0,.345f,.80f,.055f,.71f);
            mesh.box(m.last(),DARK_PRISMARINE,light,0,-.03f,.345f,.61f,.031f,.55f);
        }else for(int i=0;i<=3;i++){
            mesh.box(m.last(),CUT_COPPER,light,(i-1.5f)*.25f,0,.345f,.05f,.058f,.71f);
            mesh.box(m.last(),DARK_PRISMARINE,light,0,0,.231f*i,.79f,.075f,.045f);
        }
        mesh.box(m.last(),DARK_OAK_PLANKS,light,0,.045f,.644f,.39f,.055f,.064f);
        m.popPose();
        float fork=bed.fork(now);
        if(fork>.001f){
            // Two telescoping tines raise the product over the rim, then slide back.
            float dy=lift(fork),dz=.96f*fork;
            float span=(float)Math.hypot(dy,dz);
            m.pushPose();m.translate(0,.271,.04);
            m.mulPose(Axis.XP.rotationDegrees(-(float)Math.toDegrees(Math.atan2(dy,dz))));
            for(int sign:new int[]{-1,1}){
                mesh.box(m.last(),CUT_COPPER,light,sign*.088f,0,span*.28f,.038f,.031f,span*.56f);
                mesh.box(m.last(),IRON_BLOCK,light,sign*.088f,0,span*.76f,.028f,.022f,span*.52f);
            }
            m.popPose();
            mesh.box(m.last(),DARK_PRISMARINE,light,0,.277f+dy,.04f+dz,.235f,.038f,.16f);
        }
        float offer=bed.offered(partial);
        float rise=.213f*offer;
        if(offer>.001f){
            // The cap parks flush with the work surface. The stem and collar
            // stay inside the footprint even next to another working press.
            mesh.box(m.last(),IRON_BLOCK,light,0,.26f+rise*.5f,.04f,.075f,rise,.075f);
            mesh.box(m.last(),CUT_COPPER,light,0,.26f+rise*.23f,.04f,.128f,rise*.46f,.128f);
            mesh.box(m.last(),DARK_PRISMARINE,light,0,.24f+rise,.04f,.29f,.042f,.255f);
            for(int sign:new int[]{-1,1})
                mesh.box(m.last(),CUT_COPPER,light,.13f*sign,.26f+rise,.04f,.03f,.042f,.255f);
        }
        if(out>=0)draw(bed.getItem(out),m,buf,light,overlay,0,.41f+rise,.04f,.42f*(1-t),19+26*offer,0);
        else for(int i=0;i<9;i++){
            var s=bed.getItem(i);
            boolean sample=s.isEmpty();
            if(sample&&!near)continue;
            if(sample&&bed.wants(i)!=Items.AIR)s=new ItemStack(bed.wants(i));
            if(s.isEmpty())continue;
            float x=(i%3-1)*.283f,y=.306f,z=.03f+(i/3-1)*.283f;
            float q=sample?1:bed.progress(i,now);
            float size=sample?.135f:.247f+.055f*(1-q),yaw=0,pitch=-90;
            if(q<1){
                var front=bed.getBlockState().getValue(PatternPress.FRONT);
                boolean drop=bed.source()==Direction.UP,rear=bed.source()==front.getOpposite();
                float side=bed.source()==front.getCounterClockWise()?1:-1;
                if(drop){
                    // The same stack falls through the slot, lands on the spoon,
                    // then slides over the grid. No projected sample during flight.
                    var above=bed.getLevel().getBlockState(bed.getBlockPos().above());
                    float axis=above.is(Shuttle.STROKE)?above.getValue(Shuttle.FACE).toYRot():front.toYRot();
                    yaw=net.minecraft.util.Mth.wrapDegrees(24+front.toYRot()-axis)*(1-SlidePlan.ease(q/.35f));
                    pitch*=SlidePlan.ease((q-.12f)/.34f);
                    size=.51f-.263f*SlidePlan.ease(q/.22f);
                    float move=SlidePlan.ease((q-.57f)/.32f);
                    x*=move;z*=move;
                    y+=1.469f-1.155f*SlidePlan.ease((q-.15f)/.45f)-.314f*SlidePlan.ease((q-.79f)/.21f);
                }else{
                    // Lift first, pass over the rim, then lower into the actual empty cell.
                    float from=1-SlidePlan.ease(rear?(q-.21f)/.55f:q/.84f);
                    x+=((rear?0:.551f*side)-x)*from;
                    z+=((rear?-.551f:0)-z)*from;
                    float lift=rear?.586f:.088f;
                    y+=.27f+lift*SlidePlan.ease(q/.32f)-(.27f+lift)*SlidePlan.ease((q-.66f)/.34f);
                }
                float end=SlidePlan.ease((1-q)/.24f)*(drop?SlidePlan.ease(q/.33f):1);
                float hub=rear||drop?(i%3==2?.446f:-.446f):side*.446f;
                float arm=hub+(x-hub)*end;
                float shelf=z*end-.35f*(1-end);
                float height=.265f+((drop?Math.min(y,.62f):y)-.306f)*end;
                mesh.box(m.last(),IRON_BLOCK,light,hub,(height+.265f)*.5f,-.35f,.034f,height-.24f,.034f);
                mesh.box(m.last(),CUT_COPPER,light,hub,height,(shelf-.35f)*.5f,.042f,.037f,Math.abs(shelf+.35f)+.034f);
                mesh.box(m.last(),IRON_BLOCK,light,(hub+arm)*.5f,height,shelf,Math.abs(hub-arm)+.036f,.021f,.031f);
                mesh.box(m.last(),DARK_PRISMARINE,light,arm,height,shelf,.19f*end,.024f,.126f*end);
            }
            draw(s,m,buf,light,overlay,x,y,z,size*(1-t),yaw,pitch);
        }
        m.popPose();
    }
    private static float lift(float t){return .32f*t+.72f*t*(1-t);}
    static boolean placeOnTray(Shuttle.Unit tray,PoseStack m,float travel,float partial){
        var w=tray.getLevel();
        var back=tray.getBlockPos().relative(tray.face().getOpposite());
        if(!w.hasChunkAt(back)||!(w.getBlockEntity(back) instanceof PatternPress.Bed bed)
                ||bed.getBlockState().getValue(PatternPress.FRONT)!=tray.face())return false;
        float from=bed.remaining(w.getGameTime()+(double)partial);
        if(from<=0)return false;
        float t=1-from;
        m.translate(0,-.09f+lift(t)+.045f*t,-(.96f+travel)*from);
        m.mulPose(Axis.YP.rotationDegrees(19+5*t));
        float size=.42f+.09f*t;
        m.scale(size,size,size);
        return true;
    }
    private static void draw(ItemStack item,PoseStack m,MultiBufferSource buf,int light,int overlay,
                             float x,float y,float z,float scale,float yaw,float pitch){
        if(scale<.01f)return;
        m.pushPose();
        m.translate(x,y,z);
        if(yaw!=0)m.mulPose(Axis.YP.rotationDegrees(yaw));
        if(pitch!=0)m.mulPose(Axis.XP.rotationDegrees(pitch));
        m.scale(scale,scale,scale);
        var mc=Minecraft.getInstance();
        mc.getItemRenderer().renderStatic(item,ItemDisplayContext.FIXED,light,overlay,m,buf,mc.level,0);
        m.popPose();
    }
}
