package dev.mispla.wayfarer;

import dev.mispla.wayfarer.Hull.Mode;
import java.util.*;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.joml.Vector3d;
import org.valkyrienskies.core.api.ships.*;
import org.valkyrienskies.core.api.world.PhysLevel;
import org.valkyrienskies.mod.api.BlockEntityPhysicsListener;
import org.valkyrienskies.mod.common.VSGameUtilsKt;

final class Drive extends BlockEntity implements BlockEntityPhysicsListener {
    private static final Map<ServerPlayer,BlockPos> CREW = new WeakHashMap<>();
    private UUID owner;
    private Mode mode = Mode.LAND;
    private Design plan = Design.ROVER;
    Design plan() { return plan; }
    boolean isSealed() { return sealed; }
    void equip(Design design) { plan=design;mode=design.start;setChanged(); }
    @Override public CompoundTag getUpdateTag() {
        var tag=new CompoundTag();
        tag.putInt("Design",plan.ordinal());
        tag.putBoolean("Sealed",sealed);
        return tag;
    }
    @Override public net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket getUpdatePacket() {
        return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
    }
    private boolean sealed, active;
    private int gear, steer, lift, steeringTicks, liftTicks, idle;
    private double height;
    private volatile String dimension = "";
    // A single immutable sample crosses from Minecraft to the physics thread.
    private record Order(double speed, double turn, double height) {}
    private volatile Order order;

    Drive(BlockPos pos, BlockState s) { super(Wayfarer.TYPE,pos,s); }
    public String getDimension() { return dimension; }
    public void setDimension(String d) { dimension=d; }
    void claim(Player p) { owner=p.getUUID();setChanged(); }
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        if(owner!=null) tag.putUUID("Pilot",owner);
        tag.putString("Form",mode.name());
        tag.putInt("Design",plan.ordinal());
    }
    public void load(CompoundTag tag) {
        super.load(tag);
        plan=Design.from(tag.getInt("Design"));
        if(tag.contains("Sealed"))sealed=tag.getBoolean("Sealed");
        if(tag.hasUUID("Pilot")) owner=tag.getUUID("Pilot");
        for(var m:Mode.values()) if(m.name().equals(tag.getString("Form"))) mode=m;
    }
    static Drive aboard(ServerPlayer p) {
        var pos=CREW.get(p);
        if(pos==null || !p.serverLevel().hasChunkAt(pos) || !(p.level().getBlockEntity(pos) instanceof Drive drive)) return null;
        var ship=VSGameUtilsKt.getLoadedShipManagingPos(p.serverLevel(),drive.worldPosition);
        return ship!=null && drive.contains(ship,p) ? drive : null;
    }
    // On world entry VS can expose the hull before its block ticker starts.
    // Only accept an actual core inside the same hull and a complete dry shell.
    static boolean dry(ServerPlayer p) {
        Drive d=aboard(p);
        if(d!=null) {
            var ship=VSGameUtilsKt.getLoadedShipManagingPos(p.serverLevel(),d.worldPosition);
            return d.sealed && ship!=null && d.inside(ship,p);
        }
        if(p.tickCount>100 || !p.level().getFluidState(BlockPos.containing(p.getEyePosition())).is(FluidTags.WATER))return false;
        var w=p.serverLevel();
        for(var ship:VSGameUtilsKt.getShipsIntersecting(w,p.getBoundingBox())) {
            var v=ship.getWorldToShip().transformPosition(new Vector3d(p.getX(),p.getY(),p.getZ()));
            var feet=BlockPos.containing(v.x,v.y+.05,v.z);
            for(var pos:BlockPos.betweenClosed(feet.offset(-2,-3,-7),feet.offset(2,-1,7))) {
                if(!w.hasChunkAt(pos) || !w.getBlockState(pos).is(Wayfarer.CORE))continue;
                if(w.getBlockEntity(pos) instanceof Drive drive && drive.inside(ship,p)) {
                    drive.sealed=Hull.sealed(w,pos,drive.plan);
                    CREW.put(p,pos.immutable());
                    return drive.sealed;
                }
            }
        }
        return false;
    }
    private boolean inside(Ship ship,Player p) {
        var v=ship.getWorldToShip().transformPosition(new Vector3d(p.getX(),p.getY(),p.getZ()));
        return plan.inside(v.x-worldPosition.getX()-.5,v.y-worldPosition.getY(),v.z-worldPosition.getZ()-.5);
    }

    // The weather deck or a connected extension can carry a pilot without being a dry room.
    private boolean contains(Ship ship,Player p) {
        if(inside(ship,p))return true;
        var feet=ship.getWorldToShip().transformPosition(new Vector3d(p.getX(),p.getY(),p.getZ()));
        if(Math.abs(feet.x-worldPosition.getX())>18 || Math.abs(feet.z-worldPosition.getZ())>18)return false;
        for(var b:BlockPos.betweenClosed(BlockPos.containing(feet.x-.26,feet.y-1.65,feet.z-.26),
                                        BlockPos.containing(feet.x+.26,feet.y-.02,feet.z+.26))) {
            if(level.hasChunkAt(b) && !level.getBlockState(b).getCollisionShape(level,b).isEmpty()
               && VSGameUtilsKt.getLoadedShipManagingPos(level,b)==ship)return true;
        }
        return false;
    }
    private Vector3d at(Ship ship,double x,double z) {
        return ship.getShipToWorld().transformPosition(new Vector3d(worldPosition.getX()+.5+x,worldPosition.getY()+.5,worldPosition.getZ()+.5+z));
    }
    private void stop() { gear=steer=lift=steeringTicks=liftTicks=0; }
    private void say(Player p,String s) { p.displayClientMessage(Component.literal(s),true); }

    void input(ServerPlayer p,int a) {
        if(!p.getUUID().equals(owner) || p.isSpectator()) { say(p,"仅部署者可以驾驶");return; }
        ServerLevel w=p.serverLevel();
        var ship=VSGameUtilsKt.getLoadedShipManagingPos(w,worldPosition);
        if(ship==null) return;
        var center=at(ship,0,0);
        if(a>=10 && a<=13) {
            var next=Mode.values()[a-10];
            if(mode==next || !plan.modes.contains(next))return;
            if(active || !ship.isStatic()) { say(p,"先按 B 停稳再变形");return; }
            if(next==Mode.DIVE && !Hull.sealed(w,worldPosition,plan)) { say(p,"潜航前请关门，检查外壳和舱内积水");return; }
            if((next==Mode.SEA || next==Mode.DIVE) && !Double.isFinite(water(w,center))) { say(p,"请先飞至水面上方 10 格以内");return; }
            if(next==Mode.LAND && !Double.isFinite(ground(w,ship))) { say(p,"请靠近陆地再变形");return; }
            if(!Hull.change(w,ship,worldPosition,mode,next,plan)) { say(p,"变形受阻 · 请检查外侧净空和底盘");return; }
            mode=next;
            setChanged();
            say(p,"已切换至"+mode.title+" · 方向键启动");
            return;
        }
        if(a==0) { stop(); return; }
        if(a<1 || a>6 || (a>=5 && mode!=Mode.AIR && mode!=Mode.DIVE)) return;
        if(!active) {
            height=center.y;
            order=new Order(0,0,height);
            active=true;
            ship.setStatic(false);
        }
        idle=0;
        if(a<=2) gear=Mth.clamp(gear+(a==1 ? 1:-1),-2,4);
        else if(a<=4) { steer=a==3 ? 1:-1; steeringTicks=4; }
        else { lift=a==5 ? 1:-1; liftTicks=4; }
    }

    private double water(ServerLevel w,Vector3d c) {
        int start=Mth.floor(c.y);
        BlockPos.MutableBlockPos pos=new BlockPos.MutableBlockPos();
        for(int y=start+3;y>=start-11;y--) {
            pos.set(Mth.floor(c.x),y,Mth.floor(c.z));
            if(w.getFluidState(pos).is(FluidTags.WATER)) {
                while(y<w.getMaxBuildHeight() && w.getFluidState(pos.setY(y+1)).is(FluidTags.WATER)) y++;
                return y+1;
            }
            if(y<start && !w.getBlockState(pos).getCollisionShape(w,pos).isEmpty())break;
        }
        return Double.NaN;
    }
    private double ground(ServerLevel w,Ship ship) {
        double top=Double.NEGATIVE_INFINITY;
        BlockPos.MutableBlockPos pos=new BlockPos.MutableBlockPos();
        for(int x=-2;x<=2;x+=2) for(int z=-6;z<=6;z+=3) {
            var c=at(ship,x,z);
            for(int y=Mth.floor(c.y);y>=c.y-9;y--) {
                pos.set(Mth.floor(c.x),y,Mth.floor(c.z));
                if(!w.getBlockState(pos).getCollisionShape(w,pos).isEmpty()) { top=Math.max(top,y+1);break; }
            }
        }
        return top;
    }

    void tick(ServerLevel w) {
        var ship=VSGameUtilsKt.getLoadedShipManagingPos(w,worldPosition);
        if(ship==null)return;
        var c=at(ship,0,0);
        if(w.getGameTime()%4==0) {
            boolean dry=Hull.sealed(w,worldPosition,plan);
            if(sealed!=dry) {
                sealed=dry;
                w.sendBlockUpdated(worldPosition,getBlockState(),getBlockState(),2);
            }
        }
        boolean pilot=false;
        for(ServerPlayer p:w.getEntitiesOfClass(ServerPlayer.class,new AABB(c.x-26,c.y-8,c.z-26,c.x+26,c.y+20,c.z+26))) {
            if(!contains(ship,p))continue;
            CREW.put(p,worldPosition);
            if(owner==null && !p.isSpectator())claim(p);
            if(p.isAlive() && !p.isSpectator() && p.getUUID().equals(owner))pilot=true;
            if(w.getGameTime()%3==0) {
                var data=PacketByteBufs.create();
                data.writeByte(mode.ordinal()).writeByte(gear).writeBoolean(active).writeBoolean(sealed)
                    .writeFloat(active ? (float)ship.getVelocity().length() : 0f).writeFloat((float)c.y);
                data.writeBlockPos(worldPosition);
                data.writeByte(plan.ordinal());
                ServerPlayNetworking.send(p,Wayfarer.STATUS,data);
            }
        }
        if(!active) {
            if(!ship.isStatic())ship.setStatic(true);
            return;
        }
        if(!pilot || !w.getWorldBorder().isWithinBounds(BlockPos.containing(c.x,c.y,c.z))) stop();
        if(steeringTicks--<=0)steer=0;
        if(liftTicks--<=0)lift=0;
        double desired=height;
        if(mode==Mode.LAND) {
            double ground=ground(w,ship);
            if(Double.isFinite(ground))desired=ground+1.64;
            else stop();
        } else if(mode==Mode.AIR) desired+=lift*.16;
        else {
            double water=water(w,c);
            if(!Double.isFinite(water)) stop();
            else if(mode==Mode.SEA)desired=water+.42;
            else desired=Math.min(water+.42,desired+lift*.12);
        }
        // Do not accumulate a huge height command while pressing against rock.
        if(mode==Mode.AIR || mode==Mode.DIVE) desired=Mth.clamp(desired,c.y-2.5,c.y+2.5);
        height=Mth.clamp(desired,w.getMinBuildHeight()+2,w.getMaxBuildHeight()-plan.ceiling);
        if(gear==0 && steer==0 && lift==0) {
            if(++idle>8 && ((ship.getVelocity().lengthSquared()<.008 && ship.getAngularVelocity().lengthSquared()<.002) || idle>50)) {
                ship.setStatic(true); active=false; order=null; return;
            }
        } else idle=0;
        order=new Order(gear*mode.speed*.25,steer*.53,height);
    }

    public void physTick(PhysShip ship, PhysLevel space) {
        Order target=order;
        if(ship==null || target==null || ship.isStatic() || ship.getMass()<=0)return;
        ship.setBuoyantFactor(0);
        ship.setDoFluidDrag(false);
        var rotation=ship.getTransform().getShipToWorldRotation();
        Vector3d forward=rotation.transform(new Vector3d(0,0,-1));
        forward.y=0;
        if(forward.lengthSquared()>.001) forward.normalize();
        double error=target.height-at(ship,0,0).y;
        var accel=forward.mul(target.speed);
        accel.y=Mth.clamp(error*2.4,-4.5,4.5);
        accel.sub(ship.getVelocity()).mul(3.3);
        if(accel.lengthSquared()>100)accel.normalize(10);
        accel.y+=space.getAerodynamicUtils().getAtmosphereForDimension(space.getDimension()).getThird();
        ship.applyWorldForce(accel.mul(ship.getMass()),ship.getKinematics().getPosition());

        var up=rotation.transform(new Vector3d(0,1,0));
        var torque=up.cross(0,1,0).mul(26);
        torque.y=target.turn*6;
        torque.fma(-6,ship.getAngularVelocity());
        rotation.transformInverse(torque);
        ship.getMomentOfInertia().transform(torque);
        ship.applyModelTorque(torque);
    }
}
