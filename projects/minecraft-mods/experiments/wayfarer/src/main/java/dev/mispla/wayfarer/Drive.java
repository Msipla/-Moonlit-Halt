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
    private final Passage trip=new Passage();
    Room room=Room.stock(Design.ROVER);
    List<BlockPos> motors=List.of();
    private double course=Double.NaN, altitude=Double.NaN;
    private Mode mode = Mode.LAND;
    private Design plan = Design.ROVER;
    Design plan() { return plan; }
    boolean isSealed() { return sealed; }
    void equip(Design design) { plan=design;room=Room.stock(plan);mode=design.start;setChanged(); }
    void custom(Room box,List<BlockPos> mounts) {
        equip(Design.CUSTOM);
        room=box;
        motors=List.copyOf(mounts);
    }
    private void writePlan(CompoundTag tag) {
        tag.putInt("Design",plan.ordinal());
        if(plan==Design.CUSTOM){
            tag.putLong("RoomMin",room.min().asLong());tag.putLong("RoomMax",room.max().asLong());
            tag.putLongArray("Motors",motors.stream().mapToLong(BlockPos::asLong).toArray());
        }
    }
    @Override public CompoundTag getUpdateTag() {
        var tag=new CompoundTag();
        writePlan(tag);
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
        trip.write(tag);
        if(owner!=null) tag.putUUID("Pilot",owner);
        tag.putString("Form",mode.name());
        writePlan(tag);
    }
    public void load(CompoundTag tag) {
        super.load(tag);
        trip.read(tag);
        plan=Design.from(tag.getInt("Design"));
        room=Room.stock(plan);
        if(plan==Design.CUSTOM){
            room=new Room(BlockPos.of(tag.getLong("RoomMin")),BlockPos.of(tag.getLong("RoomMax")));
            motors=Arrays.stream(tag.getLongArray("Motors")).limit(16).mapToObj(BlockPos::of).toList();
        }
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
            for(var pos:BlockPos.betweenClosed(feet.offset(-15,-15,-15),feet.offset(15,0,15))) {
                if(!w.hasChunkAt(pos) || !w.getBlockState(pos).is(Wayfarer.CORE))continue;
                if(w.getBlockEntity(pos) instanceof Drive drive && drive.inside(ship,p)) {
                    drive.sealed=drive.room.sealed(w,pos);
                    CREW.put(p,pos.immutable());
                    return drive.sealed;
                }
            }
        }
        return false;
    }
    private boolean inside(Ship ship,Player p) {
        var v=ship.getWorldToShip().transformPosition(new Vector3d(p.getX(),p.getY(),p.getZ()));
        return room.valid() && room.inside(v.x-worldPosition.getX(),v.y-worldPosition.getY(),v.z-worldPosition.getZ());
    }

    // The weather deck or a connected extension can carry a pilot without being a dry room.
    private boolean contains(Ship ship,Player p) {
        if((plan!=Design.CUSTOM || sealed) && inside(ship,p))return true;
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
    void navigate(ServerPlayer p,int action,BlockPos target) {
        if(!p.getUUID().equals(owner) || p.isSpectator())return;
        var ship=VSGameUtilsKt.getLoadedShipManagingPos(p.serverLevel(),worldPosition);
        if(ship==null)return;
        var center=ship.getTransform().getPositionInWorld();
        if(action>=0 && action<Passage.SLOTS){
            if(active){say(p,"请先停稳再记下泊位");return;}
            trip.log[action]=BlockPos.containing(center.x(),0,center.z());
            setChanged();say(p,"泊位 "+(action+1)+" 已记录");return;
        }
        if(action!=10 || active || !ship.isStatic())return;
        var dest=new BlockPos(target.getX(),0,target.getZ());
        double dist=Math.hypot(dest.getX()+.5-center.x(),dest.getZ()+.5-center.z());
        if(dist<4 || dist>2048 || !level.getWorldBorder().isWithinBounds(dest)){
            say(p,"航程应在 4 至 2048 格之间");return;
        }
        if(dist>140 && !Arrays.asList(trip.log).contains(dest)){say(p,"远程只能选已记录的泊位");return;}
        if(mode==Mode.DIVE && !room.sealed(p.serverLevel(),worldPosition)){say(p,"请先封舱");return;}
        input(p,34);
        if(active)trip.start(dest,level.getGameTime());
    }

    private void stop() {
        if(trip.target!=null)trip.end("巡航终止  ·  已制动");
        gear=steer=lift=steeringTicks=liftTicks=0;
        course=altitude=Double.NaN;
    }
    private static double heading(Ship ship) {
        var v=ship.getTransform().getShipToWorldRotation().transform(new Vector3d(0,0,-1));
        return (Math.toDegrees(Math.atan2(v.x,-v.z))+360)%360;
    }
    private int power(){
        if(plan!=Design.CUSTOM)return 2;
        int n=0;
        for(var pos:motors)if(level.getBlockState(worldPosition.offset(pos)).is(Wayfarer.MOTOR))n++;
        return n;
    }
    private void say(ServerPlayer p,String s) {
        var packet=PacketByteBufs.create();
        packet.writeUtf(s);
        ServerPlayNetworking.send(p,Wayfarer.NOTICE,packet);
    }

    void input(ServerPlayer p,int a) {
        if(!p.getUUID().equals(owner) || p.isSpectator()) { say(p,"仅部署者可以驾驶");return; }
        ServerLevel w=p.serverLevel();
        var ship=VSGameUtilsKt.getLoadedShipManagingPos(w,worldPosition);
        if(ship==null) return;
        var center=at(ship,0,0);
        if(a>=10 && a<=13) {
            var next=Mode.values()[a-10];
            if(mode==next || !plan.modes.contains(next))return;
            if(active || !ship.isStatic()) { say(p,"请先制动并停稳");return; }
            if(next==Mode.DIVE && !room.sealed(w,worldPosition)) { say(p,"潜航前请关门，检查外壳和舱内积水");return; }
            if((next==Mode.SEA || next==Mode.DIVE) && !Double.isFinite(water(w,center))) { say(p,"请先飞至水面上方 10 格以内");return; }
            if(next==Mode.LAND && !Double.isFinite(ground(w,ship))) { say(p,"请靠近陆地再变形");return; }
            if(plan!=Design.CUSTOM && !Hull.change(w,ship,worldPosition,mode,next,plan)) { say(p,"变形受阻 · 请检查外侧净空和底盘");return; }
            mode=next;
            setChanged();
            say(p,"已切换至"+mode.title+" · 请选择巡航挡位");
            return;
        }
        if(a==0) { stop(); return; }
        if(!(a>=1 && a<=6 || a>=20 && a<=27 || a>=30 && a<=36))return;
        if((a==5 || a==6 || a==20 || a==21 || a==26 || a==27) && mode!=Mode.AIR && mode!=Mode.DIVE)return;
        if(power()==0){say(p,"请在原来的安装位补回推进器");return;}
        if(mode==Mode.DIVE && !sealed && a!=5 && a!=20 && a!=26){say(p,"舱室失密 · 请上浮或修补");return;}
        if(trip.target!=null){trip.end("已切换手动驾驶");course=Double.NaN;}
        if(!active) {
            height=center.y;
            order=new Order(0,0,height);
            active=true;
            ship.setStatic(false);
        }
        idle=0;
        if(a>=30){gear=a-32;return;}
        if(a>=22 && a<=25){
            double step=a<24?15:45;
            course=((Double.isFinite(course)?course:heading(ship))+(a%2==0?-step:step)+360)%360;
            return;
        }
        if(a>=20){
            double step=a<26?3:10;
            altitude=Mth.clamp((Double.isFinite(altitude)?altitude:height)+(a%2==0?step:-step),w.getMinBuildHeight()+2,w.getMaxBuildHeight()-plan.ceiling);
            return;
        }
        if(a<=2) gear=Mth.clamp(gear+(a==1 ? 1:-1),-2,4);
        else if(a<=4) { course=Double.NaN;steer=a==3 ? 1:-1; steeringTicks=4; }
        else { altitude=Double.NaN;lift=a==5 ? 1:-1; liftTicks=4; }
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
        if(trip.warningTime>0)trip.warningTime--;
        if(trip.log[0]==null){
            var pt=ship.getTransform().getPositionInWorld();
            trip.log[0]=BlockPos.containing(pt.x(),0,pt.z());setChanged();
        }
        if(w.getGameTime()%4==0) {
            boolean dry=room.sealed(w,worldPosition);
            if(sealed!=dry) {
                sealed=dry;
                w.sendBlockUpdated(worldPosition,getBlockState(),getBlockState(),2);
            }
        }
        int engines=power();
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
                room.write(data);
                data.writeFloat((float)heading(ship)).writeFloat((float)course).writeFloat((float)altitude)
                    .writeByte(engines).writeBoolean(p.getUUID().equals(owner));
                trip.sync(data,ship,w.getGameTime());
                ServerPlayNetworking.send(p,Wayfarer.STATUS,data);
            }
        }
        if(!active) {
            if(!ship.isStatic())ship.setStatic(true);
            return;
        }
        if(!pilot || engines==0 || !w.getWorldBorder().isWithinBounds(BlockPos.containing(c.x,c.y,c.z))) stop();
        if(mode==Mode.DIVE && !sealed && (gear!=0 || lift<0 || altitude<height))stop();
        if(steeringTicks--<=0)steer=0;
        if(liftTicks--<=0)lift=0;
        double cruiseLimit=Double.POSITIVE_INFINITY;
        if(trip.target!=null){
            double yaw=heading(ship);
            String reason=trip.steer(w,ship,mode,yaw);
            if(reason!=null){
                trip.end(reason);stop();
            }else{
                course=trip.bearing;
                double delta=Math.abs(Mth.wrapDegrees(course-yaw));
                gear=delta>12?0:trip.distance>24?3:trip.distance>9?2:1;
                if(trip.astern)gear=-Math.min(gear,2);
                cruiseLimit=Math.max(.45,trip.distance*.55);
            }
        }
        double turn=steer*.53;
        if(Double.isFinite(course)){
            double error=Mth.wrapDegrees(heading(ship)-course);
            if(Math.abs(error)<.15 && Math.abs(ship.getAngularVelocity().y())<.018)course=Double.NaN;
            else turn=Mth.clamp(Math.toRadians(error)*1.65,-.53,.53);
        }
        double vertical=lift;
        if(Double.isFinite(altitude)){
            if(Math.abs(height-altitude)<.04)altitude=Double.NaN;
            else vertical=Mth.clamp((altitude-height)*6,-1,1);
        }
        double desired=height;
        if(mode==Mode.LAND) {
            double ground=ground(w,ship);
            if(Double.isFinite(ground))desired=ground+1.64;
            else stop();
        } else if(mode==Mode.AIR) desired+=vertical*.16;
        else {
            double water=water(w,c);
            if(!Double.isFinite(water)) stop();
            else if(mode==Mode.SEA)desired=water+.42;
            else {
                if(altitude>water+.42)altitude=water+.42;
                desired=Math.min(water+.42,desired+vertical*.12);
            }
        }
        // Do not accumulate a huge height command while pressing against rock.
        if(mode==Mode.AIR || mode==Mode.DIVE) desired=Mth.clamp(desired,c.y-2.5,c.y+2.5);
        height=Mth.clamp(desired,w.getMinBuildHeight()+2,w.getMaxBuildHeight()-plan.ceiling);
        if(gear==0 && turn==0 && vertical==0) {
            if(++idle>8 && ((ship.getVelocity().lengthSquared()<.008 && ship.getAngularVelocity().lengthSquared()<.002) || idle>50)) {
                ship.setStatic(true); active=false; order=null; return;
            }
        } else idle=0;
        double thrust=engines<2?.75:1;
        order=new Order(Mth.clamp(gear*mode.speed*.25*thrust,-cruiseLimit,cruiseLimit),turn,height);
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
