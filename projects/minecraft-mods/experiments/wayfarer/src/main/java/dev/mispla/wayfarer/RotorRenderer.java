package dev.mispla.wayfarer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import org.joml.Vector3d;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.valkyrienskies.mod.common.VSGameUtilsKt;

// Each shaft turns independently of the physics step. Mirrored pitch cancels the visual roll.
final class RotorRenderer implements BlockEntityRenderer<Drive> {
    static final ResourceLocation BODY=new ResourceLocation("wayfarer","block/desk_body"),
        LEAF=new ResourceLocation("wayfarer","block/desk_leaf"),
        SLEEVE=new ResourceLocation("wayfarer","block/desk_sleeve"),
        ROD=new ResourceLocation("wayfarer","block/desk_rod");
    static void desk(net.minecraft.world.level.block.state.BlockState state,float lift,
                             PoseStack pose,MultiBufferSource buffers,int light,int overlay){
        var mc=Minecraft.getInstance();
        var renderer=mc.getBlockRenderer().getModelRenderer();
        var out=buffers.getBuffer(net.minecraft.client.renderer.RenderType.solid());
        pose.translate(.5,0,.5);
        pose.mulPose(Axis.YP.rotationDegrees(-state.getValue(Interior.FRONT).toYRot()));
        pose.translate(-.5,0,-.5);
        renderer.renderModel(pose.last(),out,state,mc.getModelManager().getModel(BODY),1,1,1,light,overlay);
        var jack=CabinMotion.jack(lift);
        pose.pushPose();
        pose.translate(0,1.25/16,5/16.0);
        pose.mulPose(Axis.XP.rotationDegrees(-jack.angle()));
        pose.translate(0,-1.25/16,-5/16.0);
        renderer.renderModel(pose.last(),out,state,mc.getModelManager().getModel(SLEEVE),1,1,1,light,overlay);
        pose.translate(0,0,(jack.length()-6.75)/16);
        renderer.renderModel(pose.last(),out,state,mc.getModelManager().getModel(ROD),1,1,1,light,overlay);
        pose.popPose();
        pose.translate(0,9.5/16,6/16.0);
        pose.mulPose(Axis.XP.rotationDegrees(-lift));
        pose.translate(0,-9.5/16,-6/16.0);
        renderer.renderModel(pose.last(),out,state,mc.getModelManager().getModel(LEAF),1,1,1,light,overlay);
    }

    private static final class Motion {
        final RailView rail=new RailView();
        final Shaft prop=new Shaft();
        final EngineRenderer plant=new EngineRenderer();
        final ShiftClock clock=new ShiftClock();
        final Chassis chassis=new Chassis();
        final RunningGear road=new RunningGear();
        final RigRenderer.Travel manual=new RigRenderer.Travel();
        FrameMotion frame;
        double previous=Double.NaN;
        float roll;
        float travel(double now,double velocity){
            if(Double.isFinite(previous))roll=(roll-(float)(Math.min(3,Math.max(0,now-previous))*velocity*180/(20*Math.PI*.73)))%360;
            previous=now;
            return roll;
        }
    }
    private static final WeakHashMap<Drive,Motion> shafts=new WeakHashMap<>();

    static java.util.Map<BlockPos,Integer> room(Drive d){
        return shafts.computeIfAbsent(d,k->new Motion()).rail.contents(d);
    }
    static float progress(Drive drive,Shift shift,double now){
        if(drive==null)return shift.position(now);
        return shafts.computeIfAbsent(drive,k->new Motion()).clock.sample(shift,now);
    }
    static RigRenderer.Travel runningGear(Drive drive){
        return shafts.computeIfAbsent(drive,k->new Motion()).manual;
    }
    static void diagram(Drive drive,Outrigger unit,Shift.Rig rig){
        var motion=shafts.get(drive);
        if(motion==null)unit.draw(rig,0,0,0);
        else unit.draw(rig,motion.roll+motion.prop.angle(),motion.roll,0);
    }

    @Override public int getViewDistance(){return 256;}
    @Override public boolean shouldRender(Drive d,net.minecraft.world.phys.Vec3 camera){
        if(BlockEntityRenderer.super.shouldRender(d,camera))return true;
        // A remote keel still owns the visible deck. Compare the world camera
        // to the transformed hull, even if the dispatcher supplied local eyes.
        var mc=Minecraft.getInstance();
        if(mc.level==null||mc.level!=d.getLevel())return false;
        var ship=VSGameUtilsKt.getLoadedShipManagingPos(mc.level,d.getBlockPos());
        if(ship==null)return false;
        var b=ship.getWorldAABB();
        var eye=mc.gameRenderer.getMainCamera().getPosition();
        double x=Math.max(0,Math.max(b.minX()-eye.x,eye.x-b.maxX()));
        double y=Math.max(0,Math.max(b.minY()-eye.y,eye.y-b.maxY()));
        double z=Math.max(0,Math.max(b.minZ()-eye.z,eye.z-b.maxZ()));
        return x*x+y*y+z*z<=getViewDistance()*getViewDistance();
    }
    public boolean shouldRenderOffScreen(Drive drive) {return true;}
    public void render(Drive drive,float partial,PoseStack pose,MultiBufferSource buffers,int light,int overlay) {
        if(drive.getLevel()==null)return;
        var world=drive.getLevel();
        var ship=VSGameUtilsKt.getLoadedShipManagingPos(world,drive.getBlockPos());
        if(ship==null)return;
        if(Minecraft.getInstance().screen instanceof Shipyard yard)yard.drawn(ship.getId());
        var spin=shafts.computeIfAbsent(drive,k->new Motion());
        spin.rail.draw(drive,world.getGameTime()+(double)partial,pose,buffers,overlay);
        TerraceRenderer.draw(drive,world.getGameTime()+(double)partial,pose,buffers,light,overlay);
        WingRenderer.render(drive,world.getGameTime()+(double)partial,pose,buffers,light,overlay);
        if (drive.patio.moving()) {
            var annex=drive.patio;
            float progress=annex.progress(world.getGameTime()+(double)partial);
            if (annex.parlor) ParlorRenderer.render(annex.root,annex.facing,progress,false,pose,buffers,light,overlay);
            else BalconyRenderer.render(annex.root,annex.facing,progress,pose,buffers,light,overlay);
        }
        if (drive.bridge.moving()) renderTread(drive.bridge,world.getGameTime()+(double)partial,pose,buffers,light,overlay);
        boolean sub=drive.plan()==Design.BELUGA;
        var forward = ship.getShipToWorld().transformDirection(new Vector3d(0, 0, -1));
        double velocity = forward.dot(ship.getVelocity());
        if (!sub && drive.plan() == Design.AURORA && Math.abs(velocity) < .2)
            velocity = Math.abs(ship.getVelocity().y()) * .65;
        boolean onboard=Cockpit.ticks>0 && drive.getBlockPos().equals(Cockpit.keel);
        if(onboard && !Cockpit.running)velocity=0;
        // The screw can turn before translation and on vertical dives. Keep
        // road wheel rotation tied strictly to measured travel.
        double shaftSpeed=velocity;
        if(onboard && Cockpit.running && drive.form()!=Hull.Mode.LAND && drive.shift==null){
            double load=Cockpit.log.effort()*drive.form().speed;
            double direction=Cockpit.gear<0?-1:Cockpit.gear>0?1:velocity<-.12?-1:1;
            if(Math.abs(shaftSpeed)<load)shaftSpeed=direction*load;
        }
        double now=world.getGameTime()+(double)partial;
        float progress=drive.shift==null?1:spin.clock.sample(drive.shift,now);
        var rig=drive.shift==null?Shift.Rig.locked(drive.form()):Shift.Rig.sample(drive.shift,progress);
        boolean modular=drive.plan()==Design.CUSTOM || drive.plan()==Design.ROVER;
        float angle=spin.prop.advance(now,modular&&rig.lift()>.01f?
            rig.lift()*(2.9+Math.abs(shaftSpeed)*.46+Math.abs(ship.getVelocity().y())*.5):
            modular&&drive.form()==Hull.Mode.LAND?0:shaftSpeed);
        var center = ship.getTransform().getPositionInWorld();
        var viewer = Minecraft.getInstance().player;
        boolean near = viewer != null && viewer.distanceToSqr(center.x(), center.y(), center.z()) < 32 * 32;
        int lit=LightTexture.pack(Math.max(6,LightTexture.block(light)),Math.max(10,LightTexture.sky(light)));
        if(!drive.motors.isEmpty())spin.plant.draw(drive,pose,buffers,now,onboard?Cockpit.log.rotation(partial):angle,lit,overlay);
        if(drive.plan()==Design.ROVER||drive.plan()==Design.BELUGA){
            if(spin.frame==null||!spin.frame.matches(drive))spin.frame=new FrameMotion(drive);
            spin.frame.render(drive,progress,angle,pose,buffers,lit,overlay);
        }
        if(modular){
            float roll=spin.travel(now,drive.form()==Hull.Mode.LAND?velocity:0);
            angle+=roll;
            if(drive.plan()==Design.ROVER){
                spin.road.render(drive,ship,now,velocity,progress,rig,angle,roll,pose,buffers,lit,overlay,near);
                return;
            }
            if(drive.rig.manual()){
                var motion=RigMotion.sample(drive.form(),drive.shift,progress);
                spin.manual.draw(drive,ship,now,velocity,shaftSpeed,motion,angle,roll,pose,buffers,lit,overlay,near);
                return;
            }
            var unit=new Outrigger(pose,buffers,lit,overlay,near);
            if(!drive.motors.isEmpty()){
                for(var axle:spin.chassis.mounts(world,drive.getBlockPos())){
                    for(int s=-1;s<=1;s+=2){
                        int x=s<0?axle.left():axle.right();
                        if(!world.getBlockState(drive.getBlockPos().offset(x+s,0,axle.z())).isAir())continue;
                        pose.pushPose();
                        pose.translate(.5+x,.5,.5+axle.z());
                        unit.side(s,rig,angle,roll);
                        pose.popPose();
                    }
                }
            }
            for(var offset:drive.motors){
                var mount=drive.getBlockPos().offset(offset);
                if(!Engine.motor(world.getBlockState(mount))||!world.getBlockState(mount.south()).isAir())continue;
                // A row of closely spaced motors shares the two outward assemblies.
                boolean port=true,starboard=true;
                for(var other:drive.motors){
                    if(other==offset || Math.abs(offset.getY()-other.getY())>2||Math.abs(offset.getZ()-other.getZ())>2)continue;
                    int dx=other.getX()-offset.getX();
                    if(Math.abs(dx)<10){
                        if(dx<0)port=false;
                        if(dx>0)starboard=false;
                    }
                }
                if(!port&&!starboard)continue;
                pose.pushPose();
                pose.translate(.5+offset.getX(),.5+offset.getY(),2.34+offset.getZ());
                unit.draw(rig,angle,roll,port&&starboard?0:port?-1:1);
                pose.popPose();
            }
            return;
        }
        for(int index=0;index<2;index++) {
            var offset=new net.minecraft.core.BlockPos(index==0?-5:5,sub?1:0,sub?7:5);
            int s=offset.getX()<0?-1:1;
            var mount=drive.getBlockPos().offset(offset);
            if(!world.getBlockState(mount).is(Wayfarer.TURBINE))continue;
            pose.pushPose();
            pose.translate(.5+offset.getX(),.5+offset.getY(),1.22+offset.getZ());
            pose.mulPose(Axis.ZP.rotationDegrees(s*angle));
            int blades=sub?5:4;
            for(int i=0;i<blades;i++) {
                pose.mulPose(Axis.ZP.rotationDegrees(360f/blades));
                pose.pushPose();
                pose.mulPose(Axis.YP.rotationDegrees(21*s));
                var foil = sub ? Blocks.EXPOSED_COPPER : Blocks.DARK_PRISMARINE;
                if (near) {
                    part(pose,buffers,light,overlay,Blocks.POLISHED_DEEPSLATE,0,.34f,0,.21f,.32f,.12f);
                    part(pose,buffers,light,overlay,foil,.04f*s,.68f,0,.31f,.49f,.10f);
                    part(pose,buffers,light,overlay,Blocks.QUARTZ_BLOCK,.09f*s,.96f,0,.21f,.09f,.10f);
                    part(pose,buffers,light,overlay,Blocks.CUT_COPPER,.12f*s,1.04f,0,.15f,.07f,.10f);
                } else {
                    part(pose,buffers,light,overlay,foil,.04f*s,.62f,0,.28f,.88f,.10f);
                }
                pose.popPose();
            }
            part(pose,buffers,light,overlay,Blocks.POLISHED_DEEPSLATE,0,0,-.10f,.55f,.55f,.52f);
            part(pose,buffers,light,overlay,Blocks.CUT_COPPER,0,0,.19f,.34f,.34f,.16f);
            if (near) part(pose,buffers,light,overlay,Blocks.IRON_BLOCK,0,0,.32f,.15f,.15f,.12f);
            pose.popPose();
        }
    }
    static void extend(PoseStack pose,Gangway.Span span,int index,float fraction) {
        var axis=span.facing;
        var cell=span.at(index);
        float scale=Math.max(.001f,fraction);
        pose.translate(cell.getX()+Math.max(-axis.getStepX(),0)*(1-scale),cell.getY(),
            cell.getZ()+Math.max(-axis.getStepZ(),0)*(1-scale));
        pose.scale(axis.getStepX()!=0?scale:1,1,axis.getStepZ()!=0?scale:1);
    }
    private static void renderTread(Gangway.Span span,double now,PoseStack pose,MultiBufferSource buffers,int light,int overlay) {
        if (span.fraction(now)<=.001f) return;
        pose.pushPose();
        extend(pose,span,span.length+1,span.fraction(now));
        Minecraft.getInstance().getBlockRenderer().renderSingleBlock(span.tread(span.length+1),pose,buffers,light,overlay);
        pose.popPose();
    }
    static void part(PoseStack p,MultiBufferSource out,int light,int overlay,Block material,
                             float x,float y,float z,float w,float h,float d) {
        p.pushPose();
        p.translate(x,y,z);
        p.scale(w,h,d);
        p.translate(-.5,-.5,-.5);
        Minecraft.getInstance().getBlockRenderer().renderSingleBlock(material.defaultBlockState(),p,out,light,overlay);
        p.popPose();
    }
}
