package dev.mispla.wayfarer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.world.level.block.Block;
import static net.minecraft.world.level.block.Blocks.*;
import static net.minecraft.util.Mth.*;

/** Brass chart recorder in sixteenths. The counterbalanced pen is fixed to
 * the last point. Paper rolls left underneath it, keeping the previous run. */
final class RecorderRenderer implements BlockEntityRenderer<Recorder.Unit> {
    private static final Block BRASS=STRIPPED_OAK_WOOD, STEEL=IRON_BLOCK, INK=POLISHED_BLACKSTONE,
        COPPER=EXPOSED_COPPER, RUBY=RED_CONCRETE, TEAL=OXIDIZED_COPPER;
    public int getViewDistance(){return 28;}
    public void render(Recorder.Unit unit,float dt,PoseStack p,MultiBufferSource out,int light,int overlay){
        boolean linked=HelmRenderer.linked(unit);
        var log=linked?Cockpit.log:null;
        p.pushPose();
        p.translate(.5,.5,.5);
        p.mulPose(Axis.YP.rotationDegrees(-unit.getBlockState().getValue(Recorder.FACING).toYRot()));
        p.scale(.0625f,.0625f,.0625f);
        p.translate(-8,-8,-8);
        var body=new Body(p,new RigMesh(out,overlay),LightTexture.pack(Math.max(11,LightTexture.block(light)),LightTexture.sky(light)));
        float speed=linked?log.sample(0,dt):0;
        body.dial(speed,linked?log.peak():0);
        body.linkage(linked?log.rotation(dt):0);
        body.paper(log,dt,speed);
        body.lamps(log);
        if(linked)nameplate(p,out,log);
        p.popPose();
    }

    static boolean reading(net.minecraft.client.gui.GuiGraphics g,net.minecraft.client.Minecraft mc){
        if(mc.level==null || mc.player==null || !mc.player.isShiftKeyDown()
            || !(mc.hitResult instanceof net.minecraft.world.phys.BlockHitResult hit)
            || hit.getType()!=net.minecraft.world.phys.HitResult.Type.BLOCK
            || !(mc.level.getBlockEntity(hit.getBlockPos()) instanceof Recorder.Unit meter)
            || !HelmRenderer.linked(meter))return false;
        float lift=Cockpit.log.lift();
        String reading=String.format(java.util.Locale.ROOT,"当前 %.2f   ·   峰值 %.2f m/s",Cockpit.speed,
            Math.max(Cockpit.speed,Cockpit.log.peak()));
        if(Cockpit.mode>=2)reading+=String.format(java.util.Locale.ROOT,"   ·   升降 %+.1f m/s",lift);
        if(Cockpit.power.flags()!=0)reading+="   ·   "+Cockpit.power.display(Hull.Mode.values()[Cockpit.mode]);
        String line=Instruments.fit(mc.font,reading,g.guiWidth()-28);
        int x=g.guiWidth()/2,y=g.guiHeight()-69,r=mc.font.width(line)/2+7;
        g.fill(x-r,y,x+r,y+15,0xe20d1b20);
        g.drawCenteredString(mc.font,line,x,y+3,Instruments.IVORY);
        return true;
    }
    private static void nameplate(PoseStack p,MultiBufferSource out,RunLog log){
        var font=net.minecraft.client.Minecraft.getInstance().font;
        String state=Cockpit.leaking()?"失密":ShiftDisplay.current()!=null?"变形":
            !Cockpit.running?Instruments.gear():log.loss()>.13f?"减速":
            Cockpit.fix.target()!=null?"巡航":Float.isFinite(Cockpit.altitude)?
            Cockpit.altitude>Cockpit.height?"上升":"下降":log.lift()>.25f?"上升":
            log.lift()<-.25f?"下降":Instruments.gear();
        String plate=Hull.Mode.values()[Cockpit.mode].title+"  ·  "+state;
        p.pushPose();
        p.translate(8,6.52,3.85);
        p.scale(.086f,-.086f,.086f);
        font.drawInBatch(plate,-font.width(plate)*.5f,0,
            Cockpit.leaking()||log.loss()>.13f?Instruments.ALERT:Instruments.IVORY,false,
            p.last().pose(),out,net.minecraft.client.gui.Font.DisplayMode.NORMAL,0,LightTexture.FULL_BRIGHT);
        p.popPose();
    }
    private record Body(PoseStack p,RigMesh mesh,int light){
        void put(Block b,float x,float y,float z,float w,float h,float d){
            mesh.box(p.last(),b,light,x,y,z,w,h,d);
        }
        private void dial(float speed,float peak){
            p.pushPose();
            p.translate(5.25,10.55,3.08);
            float high=135-27*clamp(peak,0,10);
            p.mulPose(Axis.ZP.rotationDegrees(high));
            put(INK,0,2.98f,.12f,.38f,.59f,.15f);
            put(COPPER,0,2.94f,.18f,.29f,.57f,.15f);
            p.mulPose(Axis.ZP.rotationDegrees(135-27*clamp(speed,0,10)-high));
            put(INK,0,.8f,.24f,.19f,3.22f,.16f);
            put(RUBY,0,2.14f,.27f,.135f,1.12f,.14f);
            put(BRASS,0,-.76f,.27f,.34f,.38f,.15f);
            put(INK,0,0,.36f,.56f,.56f,.21f);
            put(BRASS,0,0,.51f,.34f,.34f,.16f);
            p.popPose();
        }
        private void linkage(float angle){
            p.pushPose();
            p.translate(11.52,9.18,3.09);
            p.pushPose();
            p.mulPose(Axis.ZP.rotationDegrees(angle));
            for(int i=0;i<16;i++){
                put(i%4==0?BRASS:COPPER,0,1.56f,.21f,.67f,.34f,.3f);
                if(i%2==0)put(BRASS,0,.81f,.15f,.17f,1.33f,.2f);
                p.mulPose(Axis.ZP.rotationDegrees(22.5f));
            }
            put(INK,0,0,.28f,.75f,.75f,.35f);
            put(BRASS,0,0,.46f,.46f,.46f,.14f);
            p.popPose();
            float x=-sin(angle*DEG_TO_RAD)*RunLog.CRANK, y=cos(angle*DEG_TO_RAD)*RunLog.CRANK;
            float height=y+RunLog.extension(x);
            for(int side=-1;side<=1;side+=2)put(STEEL,side*.88f,2.99f,.42f,.13f,2.67f,.18f);
            put(TEAL,0,height,.48f,1.66f,.72f,.46f);
            put(BRASS,0,height+.28f,.63f,1.83f,.18f,.29f);
            // Solve the slider-crank and connect the actual wrist and crank pins.
            p.pushPose();
            p.translate(x,y,.77);
            p.mulPose(Axis.ZP.rotation((float)Math.asin(x/RunLog.ROD)));
            put(STEEL,0,RunLog.ROD/2,0,.29f,RunLog.ROD,.2f);
            put(INK,0,RunLog.ROD/2,.11f,.095f,RunLog.ROD-.67f,.08f);
            for(int pin=0;pin<=1;pin++){
                put(BRASS,0,pin*RunLog.ROD,0,.49f,.49f,.46f);
                put(INK,0,pin*RunLog.ROD,.23f,.22f,.22f,.13f);
            }
            p.popPose();
            p.popPose();
        }
        private float plot(float speed){return 1.89f+.325f*clamp(speed,0,10);}
        private void paper(RunLog log,float dt,float speed){
            final float pen=13.16f,span=10.69f;
            if(log!=null){
                float feed=log.feed(dt);
                for(int i=0;i<10;i++){
                    float mark=feed+i*.1f;
                    float x=pen-span*(mark-floor(mark));
                    put(i%5==0?BRASS:LIGHT_GRAY_TERRACOTTA,x,1.66f,3.08f,.07f,.2f,.06f);
                }
                float z=3.12f,old=plot(speed);
                for(int i=2;i<=RunLog.WINDOW;i+=2){
                    float at=plot(log.sample(i,dt));
                    float x=pen-span*i/RunLog.WINDOW;
                    mesh.stroke(p.last(),WARPED_HYPHAE,light,x,at,x+span*.01f,old,z,.107f);
                    old=at;
                }
            }
            float y=plot(speed);
            put(INK,13.91f,3.52f,3.26f,.13f,3.88f,.2f);
            put(COPPER,13.91f,y,3.45f,.53f,.55f,.32f);
            put(STEEL,13.53f,y,3.32f,.83f,.14f,.18f);
            put(RUBY,pen,y,3.24f,.21f,.21f,.26f);
            for(int i=0;i<2;i++){
                float x=1.94f+i*12.66f;
                put(BRASS,x,3.52f,3.19f,.42f,4.13f,.33f);
                for(int s=-1;s<=1;s+=2)put(INK,x,3.52f+1.92f*s,3.32f,.55f,.31f,.29f);
            }
        }
        private void lamps(RunLog log){
            int state=log==null?-1:Cockpit.leaking()||log.loss()>.13f?2:Cockpit.running?1:0;
            for(int i=0;i<3;i++){
                float y=8.38f+1.65f*i;
                put(BRASS,14.03f,y,3.16f,.8f,.83f,.27f);
                mesh.box(p.last(),i!=state?INK:i==0?SEA_LANTERN:i==1?EMERALD_BLOCK:SHROOMLIGHT,
                    i!=state?light:LightTexture.FULL_BRIGHT,14.03f,y,3.38f,.67f,.68f,.23f);
            }
        }
    }
}
