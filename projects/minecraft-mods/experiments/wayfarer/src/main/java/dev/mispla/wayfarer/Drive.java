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
import org.joml.Vector3d;
import org.valkyrienskies.core.api.ships.*;
import org.valkyrienskies.core.api.world.PhysLevel;
import org.valkyrienskies.mod.api.BlockEntityPhysicsListener;
import org.valkyrienskies.mod.common.VSGameUtilsKt;

final class Drive extends BlockEntity implements BlockEntityPhysicsListener {
    private static final Map<ServerPlayer,BlockPos> CREW = new WeakHashMap<>();
    private UUID owner;
    final Gangway.Span bridge=new Gangway.Span();
    final Balcony patio=new Balcony();
    final Wings wings=new Wings();
    private final Road road=new Road();
    private final DeckMotion deck=new DeckMotion();
    boolean roadReady(){return shift==null && (plan==Design.CUSTOM||plan==Design.ROVER)&&mode==Mode.LAND&&!active&&
        !bridge.out()&&!patio.out()&&!wings.out()&&!slide.out()&&!terrace.out();}
    void cut(ServerPlayer p,long id,int cell){road.cut(this,p,id,cell);}
    final Terrace terrace=new Terrace();
    final Slide slide=new Slide();
    private final Passage trip=new Passage();
    Room room=Room.stock(Design.ROVER);
    RigPlan rig=RigPlan.AUTO;
    List<BlockPos> motors=List.of();
    private double course=Double.NaN, altitude=Double.NaN;
    private Mode mode = Mode.LAND;
    Mode form(){return mode;}
    Shift shift;
    private Transfer transfer;
    private int settleChecks;
    static final double HEAVE=2.4;
    Approach approach;
    private int blockedLift;
    private Design plan = Design.ROVER;
    Design plan() { return plan; }
    boolean isSealed() { return sealed; }
    boolean canAnnounceMeal() { return trip.warningTime <= 0 && (mode != Mode.DIVE || sealed); }
    void equip(Design design) { plan=design;room=Room.stock(plan);mode=design.start;setChanged(); }
    void custom(Room box,List<BlockPos> mounts) {
        equip(Design.CUSTOM);
        room=box;
        motors=List.copyOf(mounts);
        exposure=new long[(motors.size()+15)/16];
        sampleAt=Long.MIN_VALUE;
    }
    boolean ownedBy(ServerPlayer player) {return player.getUUID().equals(owner) && !player.isSpectator();}
    boolean docked() {return shift==null && plan==Design.CUSTOM && !active && mode!=Mode.DIVE;}
    private boolean stowed(){return !bridge.out()&&!patio.out()&&!wings.out()&&!slide.out()&&!terrace.out();}
    boolean cruising(){return plan==Design.CUSTOM&&active&&shift==null&&approach==null;}
    boolean readyForWork() {return docked()&&stowed();}
    void refit(Room box,List<BlockPos> mounts) {
        room=box;
        motors=List.copyOf(mounts);
        exposure=new long[(motors.size()+15)/16];
        sampleAt=Long.MIN_VALUE;
        fault=room.inspect(level,worldPosition);
        inspected=true;
        sealed=fault==null;
        syncHull();
    }
    void syncHull() {
        setChanged();
        level.sendBlockUpdated(worldPosition,getBlockState(),getBlockState(),2);
    }
    private void writePlan(CompoundTag tag) {
        tag.putInt("Design",plan.ordinal());
        if(plan!=Design.CUSTOM && !motors.isEmpty())
            tag.putLongArray("Auxiliary",motors.stream().mapToLong(BlockPos::asLong).toArray());
        if(plan==Design.CUSTOM){
            tag.putLong("RoomMin",room.min().asLong());tag.putLong("RoomMax",room.max().asLong());
            rig.write(tag);
            tag.putLongArray("Motors",motors.stream().mapToLong(BlockPos::asLong).toArray());
        }
    }
    @Override public CompoundTag getUpdateTag() {
        var tag=new CompoundTag();
        writePlan(tag);
        tag.putBoolean("Sealed",sealed);
        // Transient, aligned to the same motor list on board and ashore.
        if(exposure.length>0)tag.putLongArray("CollectorLight",exposure);
        tag.putString("Form",mode.name());
        if(shift!=null)shift.write(tag);
        if(approach!=null)approach.write(tag);
        bridge.write(tag,true);
        patio.write(tag,true);
        terrace.write(tag,true);
        wings.write(tag,true);
        slide.write(tag);
        return tag;
    }
    @Override public net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket getUpdatePacket() {
        return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
    }
    private boolean sealed, active;
    private Room.Fault fault;
    private boolean inspected;
    private int gear, steer, lift, steeringTicks, liftTicks, idle, stalledLift;
    private double height;
    private volatile String dimension = "";
    // A single immutable sample crosses from Minecraft to the physics thread.
    private record Order(double speed, double turn, double height,Mode form,float pull,double limit) {
        Order(double speed,double turn,double height,Mode form){this(speed,turn,height,form,1,10);}
    }
    private volatile Order order;

    Drive(BlockPos pos, BlockState s) { super(Wayfarer.TYPE,pos,s); }
    public String getDimension() { return dimension; }
    public void setDimension(String d) { dimension=d; }
    void claim(Player p) { owner=p.getUUID();setChanged(); }
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        trip.write(tag);
        bridge.write(tag,false);
        patio.write(tag,false);
        terrace.write(tag,false);
        wings.write(tag,false);
        slide.write(tag);
        if(owner!=null) tag.putUUID("Pilot",owner);
        if(mode==Mode.LAND&&(settleChecks>0||transfer!=null||approach!=null&&approach.land()))tag.putBoolean("SettleGear",true);
        tag.putString("Form",mode.name());
        writePlan(tag);
    }
    public void load(CompoundTag tag) {
        super.load(tag);
        trip.read(tag);
        bridge.read(tag,level!=null && level.isClientSide);
        terrace.read(tag,level!=null && level.isClientSide);
        patio.read(tag,level!=null && level.isClientSide);
        wings.read(tag,level!=null && level.isClientSide);
        slide.read(tag,level!=null && level.isClientSide);
        // Reload into a live block entity must also cancel any physics order.
        order = null;
        active = inspected = false;
        fault = null;
        stalledLift = idle = gear = steer = lift = steeringTicks = liftTicks = 0;
        course = altitude = Double.NaN;
        plan=Design.from(tag.getInt("Design"));
        room=Room.stock(plan);
        rig=plan==Design.CUSTOM?RigPlan.read(tag):RigPlan.AUTO;
        if(plan==Design.CUSTOM){
            room=new Room(BlockPos.of(tag.getLong("RoomMin")),BlockPos.of(tag.getLong("RoomMax")));
            motors=Arrays.stream(tag.getLongArray("Motors")).mapToObj(BlockPos::of).filter(Loft::fits).distinct().toList();
        }
        else motors=Arrays.stream(tag.getLongArray("Auxiliary")).mapToObj(BlockPos::of)
            .filter(Loft::fits).distinct().toList();
        sampleAt=Long.MIN_VALUE;
        exposure=tag.getLongArray("CollectorLight");
        sealed = tag.getBoolean("Sealed");
        owner = tag.hasUUID("Pilot") ? tag.getUUID("Pilot") : null;
        mode = plan.start;
        for(var m:Mode.values()) if(m.name().equals(tag.getString("Form"))) mode=m;
        transfer=null;
        settleChecks=mode==Mode.LAND&&tag.getBoolean("SettleGear")?20:0;
        shift=Shift.read(tag,mode,plan);
        approach=level!=null&&level.isClientSide?Approach.read(tag):null;
        blockedLift=0;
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
            // Look up loaded block entities only, including a distant keel.
            var chunks=w.getChunkSource();
            var candidates=new ArrayList<Drive>();
            ship.getActiveChunksSet().forEach((x,z)->{
                var chunk=chunks.getChunkNow(x,z);
                if(chunk!=null)for(var entity:chunk.getBlockEntities().values())
                    if(entity instanceof Drive drive&&!drive.isRemoved())candidates.add(drive);
            });
            for(var drive:candidates)if(drive.inside(ship,p)){
                var pos=drive.getBlockPos();
                if(VSGameUtilsKt.getLoadedShipManagingPos(w,pos)!=ship)continue;
                drive.sealed=drive.room.sealed(w,pos);
                CREW.put(p,pos);
                return drive.sealed;
            }
        }
        return false;
    }
    private boolean inside(Ship ship,Player p) {
        var v=ship.getWorldToShip().transformPosition(new Vector3d(p.getX(),p.getY(),p.getZ()));
        return room.valid() && room.inside(v.x-worldPosition.getX(),v.y-worldPosition.getY(),v.z-worldPosition.getZ());
    }

    // The weather deck or a connected extension can carry a pilot without being a dry room.
    boolean contains(Ship ship,Player p) {
        if((plan!=Design.CUSTOM || sealed) && inside(ship,p))return true;
        var feet=ship.getWorldToShip().transformPosition(new Vector3d(p.getX(),p.getY(),p.getZ()));
        for(var b:BlockPos.betweenClosed(BlockPos.containing(feet.x-.26,feet.y-1.65,feet.z-.26),
                                        BlockPos.containing(feet.x+.26,feet.y-.02,feet.z+.26))) {
            if(level.hasChunkAt(b) && !level.getBlockState(b).getCollisionShape(level,b).isEmpty()
               && VSGameUtilsKt.getLoadedShipManagingPos(level,b)==ship)return true;
        }
        // A descending rider can clear the last tread before reaching the deck.
        // Never use this to board, wake a parked hull or claim a new pilot.
        return active && plan==Design.CUSTOM && p instanceof ServerPlayer rider
            && worldPosition.equals(CREW.get(rider)) && ship instanceof LoadedServerShip hull
            && DeckMotion.aboveLanding(rider,hull,feet);
    }
    private Vector3d at(Ship ship,double x,double z) {
        return ship.getShipToWorld().transformPosition(new Vector3d(worldPosition.getX()+.5+x,worldPosition.getY()+.5,worldPosition.getZ()+.5+z));
    }
    private boolean readyToDive(ServerPlayer player) {
        var fault = room.inspect(player.serverLevel(), worldPosition);
        if (fault == null) return true;
        say(player, fault.describe());
        return false;
    }

    void navigate(ServerPlayer p, int action, BlockPos target, List<BlockPos> stops) {
        if (p.isSpectator() || shift!=null) return;
        var ship=VSGameUtilsKt.getLoadedShipManagingPos(p.serverLevel(),worldPosition);
        if(ship==null)return;
        // Only the server supplies a position. Passengers spend their own paper.
        if (action == SailingPlan.NOTE) {
            if (!target.equals(worldPosition) || !active || !p.isAlive()) return;
            if (mode == Mode.DIVE && !sealed) { say(p, "请先上浮或修补舱室"); return; }
            var pt = ship.getTransform().getPositionInWorld();
            say(p, VoyageSlip.write(p, BlockPos.containing(pt.x(), pt.y(), pt.z()), plan));
            return;
        }
        // Passengers may mark their own compass without gaining piloting rights.
        if (action == SailingPlan.BIND || action == SailingPlan.REBIND) {
            if (!target.equals(worldPosition)) return;
            if (active || !ship.isStatic()) { say(p, "请在停稳后标记泊位"); return; }
            var berth = at(ship, 0, 0);
            say(p, BerthCompass.bind(p, BlockPos.containing(berth.x, berth.y, berth.z),
                action == SailingPlan.REBIND));
            return;
        }
        if (!p.getUUID().equals(owner)) return;
        var center=ship.getTransform().getPositionInWorld();
        if(action>=0 && action<Passage.SLOTS){
            if (!target.equals(BlockPos.ZERO) && !target.equals(worldPosition)) return;
            if(active || !ship.isStatic()){say(p,"请先停稳再记下泊位");return;}
            trip.log[action]=BlockPos.containing(center.x(),0,center.z());
            setChanged();say(p,"泊位 "+(action+1)+" 已记录");return;
        }
        if (active || !ship.isStatic()) { say(p, "请先停稳"); return; }
        if (action == SailingPlan.COPY) {
            if (!target.equals(worldPosition) || trip.returnTrack(center.x(), center.z()).isEmpty()) return;
            say(p, trip.copyBook(p, plan));
            return;
        }
        boolean returning = action == SailingPlan.RETURN;
        if (action == 10) {
            stops = List.of(new BlockPos(target.getX(), 0, target.getZ()));
        } else {
            if (!target.equals(worldPosition) || (!returning && action != SailingPlan.PLOT)) return;
            if (returning) {
                var track = trip.chartTrack(center.x(), center.z(), mode == Mode.SEA);
                if (track.isEmpty() || !track.subList(1, track.size()).equals(stops)) {
                    say(p, "返航记录已变化"); return;
                }
            }
        }
        String error = SailingPlan.check(center.x(), center.z(), stops, trip.log, returning);
        if (!error.isEmpty()) { say(p, error); return; }
        for (var dest : stops) {
            if (!level.getWorldBorder().isWithinBounds(dest)) { say(p, "航点超出世界边界"); return; }
        }
        if (mode == Mode.DIVE && !readyToDive(p)) return;
        // The first status can precede the pilot's first course and gear.
        // Release in neutral so an astern departure never announces forward thrust.
        input(p, 32);
        if (active) {
            trip.start(center.x(), center.z(), stops, level.getGameTime(),
                LogStamp.observe(p.serverLevel(), BlockPos.containing(center.x(), center.y(), center.z())),
                heading(ship), returning && mode == Mode.SEA);
            setChanged();
        }
    }

    private void stop() { stop(trip.target == null ? "已制动" : "巡航终止  ·  已制动"); }

    private void stop(String reason) {
        if (trip.target != null || gear != 0 || steer != 0 || lift != 0
                || Double.isFinite(course) || Double.isFinite(altitude)) trip.end(reason);
        if (active) order = new Order(0, 0, height,mode);
        gear=steer=lift=steeringTicks=liftTicks=0;
        course=altitude=Double.NaN;
    }
    private static double heading(Ship ship) {
        var v=ship.getTransform().getShipToWorldRotation().transform(new Vector3d(0,0,-1));
        return (Math.toDegrees(Math.atan2(v.x,-v.z))+360)%360;
    }
    void connect(ServerPlayer p,BlockPos pos,LoadedServerShip ship){
        var offset=pos.subtract(worldPosition);
        if(!ownedBy(p)||!p.isAlive()||!p.mayBuild()||!(level.getBlockState(pos).getBlock() instanceof Engine))return;
        if(!Loft.fits(offset)){say(p,"请把机组装在本船龙骨层或上方");return;}
        if(!motors.contains(offset)){
            if(plan==Design.CUSTOM){say(p,"请在舵台整备主体，接入新机组");return;}
            if(active||shift!=null||!ship.isStatic()){say(p,"请停稳后空手右击机组接入");return;}
            var slots=new ArrayList<>(motors);
            slots.removeIf(o->!(level.getBlockState(worldPosition.offset(o)).getBlock() instanceof Engine));
            slots.add(offset.immutable());
            motors=List.copyOf(slots);
            exposure=new long[(motors.size()+15)/16];
            syncHull();
        }
        sampleAt=Long.MIN_VALUE;
        say(p,"已接入  ·  "+power(ship).display(mode));
    }
    private long sampleAt=Long.MIN_VALUE;
    private long[] exposure=new long[0];
    Power.Light light(int slot){
        return slot/16<exposure.length?Power.Light.at(exposure[slot/16],slot%16):Power.Light.PENDING;
    }
    boolean sunlit(int slot){return light(slot)==Power.Light.SUNLIT;}
    private Power power(Ship ship){
        if(plan!=Design.CUSTOM && motors.isEmpty())return Power.FACTORY;
        int n=0,flags=0;
        long now=level.getGameTime();
        boolean sample=now>=sampleAt || sampleAt-now>8;
        long[] previous=exposure;
        if(sample){sampleAt=now+8;exposure=new long[(motors.size()+15)/16];}
        for(int i=0;i<motors.size();i++){
            var pos=worldPosition.offset(motors.get(i));
            if(!level.hasChunkAt(pos))continue;
            var s=level.getBlockState(pos);
            if(s.getBlock() instanceof Engine unit){
                if(VSGameUtilsKt.getLoadedShipManagingPos(level,pos)!=ship)continue;
                flags|=unit.kind;
                if(unit.kind==Power.SOLAR){
                    if(sample)exposure[i/16]=Engine.exposure(level,ship,pos).set(exposure[i/16],i%16);
                    if(sunlit(i))flags|=Power.SUN;
                }
                n++;
            }else if(plan==Design.CUSTOM && s.is(Wayfarer.MOTOR))n++;
        }
        // Client sky darkening can disagree with the server at night.
        // Only resend the keel when an individual leaf actually changes state.
        if(!Arrays.equals(previous,exposure))level.sendBlockUpdated(worldPosition,getBlockState(),getBlockState(),2);
        return plan!=Design.CUSTOM && n==0?Power.FACTORY:new Power(n,plan==Design.CUSTOM?flags:flags|Power.BUILTIN);
    }
    void say(ServerPlayer p,String s) {
        var packet=PacketByteBufs.create();
        packet.writeUtf(s);
        ServerPlayNetworking.send(p,Wayfarer.NOTICE,packet);
    }

    // Both latches are checked at the real height. For presets Hull.change
    // also hides the moving frame, so never call it to preview a descent.
    private boolean clear(ServerPlayer p,ServerShip ship,Mode next,boolean apply){
        var w=p.serverLevel();
        if(!plan.modes.contains(next)||next==mode||!ship.isStatic()||active||!stowed()||
            !ownedBy(p)||!p.isAlive()||aboard(p)!=this)return false;
        if(power(ship).count()==0){say(p,"动力缺失，请先整备");return false;}
        if(next==Mode.DIVE && !readyToDive(p))return false;
        if((next==Mode.SEA||next==Mode.DIVE)&&!Double.isFinite(water(w,at(ship,0,0)))){
            say(p,"请先飞至水面上方 10 格以内");return false;
        }
        if(next==Mode.LAND){
            double floor=ground(w,ship);
            if(!Double.isFinite(floor)||flooded(floor,water(w,at(ship,0,0)))){
                say(p,"请靠近浅滩或平地再落轮");return false;
            }
        }
        return report(p,plan==Design.CUSTOM?rig.check(w,ship,worldPosition,mode,next):
            Hull.change(w,ship,worldPosition,mode,next,plan,apply));
    }
    private boolean report(ServerPlayer p,Clearance hit){
        if(hit==null)return true;
        if(hit.kind()==Clearance.Kind.WRITE)say(p,"机架更新失败，请检查后重试");
        else{
            var data=PacketByteBufs.create();
            data.writeUtf(hit.station()+"受阻  ·  "+hit.instruction());
            data.writeBlockPos(worldPosition);
            hit.write(data);
            ServerPlayNetworking.send(p,Wayfarer.NOTICE,data);
        }
        return false;
    }
    private void beginShift(ServerPlayer p,ServerShip ship,Mode next){
        var action=new Shift(mode,next,level.getGameTime(),false);
        Transfer stroke=null;
        if(action.groundFlight()){
            double y=at(ship,0,0).y;
            double land=next==Mode.LAND?ground(p.serverLevel(),ship)+Approach.GROUND:y;
            if(!Double.isFinite(land))return;
            stroke=next==Mode.AIR?new Transfer(y,y+Transfer.LIFT):new Transfer(Math.min(y,land),y);
            var leg=new Approach(next,stroke.goal(action),action.start());
            if(!report(p,leg.blocked(this,p.serverLevel(),ship,y,true)))return;
        }
        if(!clear(p,ship,next,false))return;
        transfer=stroke;
        shift=action;
        if(plan!=Design.CUSTOM)FramePlate.begin(this);
        syncHull();
    }

    private void change(ServerPlayer p,LoadedServerShip ship,Mode next){
        if(!plan.modes.contains(next)||next==mode||!ownedBy(p)||!p.isAlive()||aboard(p)!=this)return;
        var w=p.serverLevel();
        var c=at(ship,0,0);
        if(mode==Mode.DIVE&&next==Mode.LAND){say(p,"先选浮航上浮，再到浅滩落轮");return;}
        boolean touchdown=next==Mode.LAND;
        boolean waterEntry=(mode==Mode.AIR||mode==Mode.LAND)&&(next==Mode.SEA||next==Mode.DIVE);
        boolean surface=mode==Mode.DIVE&&(next==Mode.SEA||next==Mode.AIR);
        if(touchdown||waterEntry||surface){
            if(power(ship).count()==0){say(p,"动力缺失，请先整备");return;}
            if(next==Mode.DIVE&&!readyToDive(p))return;
            double target;
            if(touchdown){
                var ground=ground(w,ship);
                if(flooded(ground,water(w,c))){
                    say(p,mode==Mode.SEA?"深水不能落轮，驶到浅滩或选飞行":"下方是深水，请选浮航");return;
                }
                if(!Double.isFinite(ground)){say(p,"先降至地面上方 8 格以内");return;}
                target=ground+Approach.GROUND;
                if(target>c.y+.3){say(p,"附近有高地，请升高后移至平地");return;}
                if(mode==Mode.AIR)target=Math.min(c.y,Transfer.approach(ground,mode));
            }else{
                double sea=water(w,c,Approach.RANGE);
                if(!Double.isFinite(sea)||Math.abs(sea-c.y)>Approach.RANGE){
                    say(p,"请移到开阔水面上方 32 格以内");return;
                }
                if(!surface&&!Approach.deep(w,c.x,c.z,sea)){
                    say(p,"浅滩不够深，请找至少两格深的水面");return;
                }
                target=sea+Approach.FLOAT;
            }
            if(Math.abs(c.y-target)>.045){
                if(plan==Design.CUSTOM&&!report(p,rig.check(w,ship,worldPosition,mode,next)))return;
                report(p,startLeg(w,ship,new Approach(next,target,w.getGameTime())));
                return;
            }
        }
        beginShift(p,ship,next);
    }

    private Clearance startLeg(ServerLevel w,LoadedServerShip ship,Approach leg){
        double y=at(ship,0,0).y;
        var hit=leg.blocked(this,w,ship,y,true);
        if(hit!=null)return hit;
        gear=steer=lift=idle=steeringTicks=liftTicks=blockedLift=0;
        course=Double.NaN;
        trip.warningTime=0;
        approach=leg;active=true;altitude=leg.goal();height=y;
        order=new Order(0,0,y,mode);
        release(w,ship);
        syncHull();
        return null;
    }

    // VS freezes the pose but retains the last physics velocity. Reset it
    // on the parking edge and on waking a save or an externally frozen ship.
    private static void clearMotion(ServerLevel w,LoadedServerShip ship){
        if(ship.getVelocity().lengthSquared()<1e-10&&ship.getAngularVelocity().lengthSquared()<1e-10)return;
        var pose=ship.getTransform();
        var rest=new org.valkyrienskies.core.impl.game.ShipTeleportDataImpl(
            pose.getPositionInWorld(),pose.getShipToWorldRotation(),
            new Vector3d(),new Vector3d(),null,null,null);
        VSGameUtilsKt.getShipObjectWorld(w).teleportShip(ship,rest);
    }

    private static void release(ServerLevel w,LoadedServerShip ship){
        if(!ship.isStatic())return;
        clearMotion(w,ship);
        ship.setStatic(false);
    }

    private void hold(LoadedServerShip ship){
        order=null;
        ship.setStatic(true);
        if(level instanceof ServerLevel w)clearMotion(w,ship);
    }
    private void park(LoadedServerShip ship){
        hold(ship);
        active=false;
        altitude=Double.NaN;
        approach=null;
        syncHull();
    }

    private void guide(ServerLevel w,LoadedServerShip ship,ServerPlayer pilot,Vector3d c,Power power){
        var leg=approach;
        long elapsed=w.getGameTime()-leg.start();
        double speed=ship.getVelocity().length();
        if(pilot==null||power.count()==0||ship.isStatic()||elapsed<0||elapsed>560||
            leg.target()==Mode.DIVE&&!sealed){
            park(ship);
            if(pilot!=null)say(pilot,"交接中止，保持当前形态 · 请检查动力与舱室");
            return;
        }
        boolean done=leg.settled(c.y,speed);
        if(done||elapsed%3==0){
            var hit=leg.blocked(this,w,ship,c.y,false);
            if(hit!=null){
                park(ship);say(pilot,"路径被占用，已驻停 · "+hit.object().getString()+" "+hit.contact().toShortString());return;
            }
            if(leg.land()){
                double floor=ground(w,ship);
                if(!Double.isFinite(floor)||flooded(floor,water(w,c))||Math.abs(Transfer.approach(floor,mode)-leg.goal())>.1){
                    park(ship);say(pilot,"落点有变，已悬停");return;
                }
            }else if(!leg.lift(mode)){
                double sea=water(w,c,Approach.RANGE);
                if(!Double.isFinite(sea)||Math.abs(sea+Approach.FLOAT-leg.goal())>.1||
                    mode!=Mode.DIVE&&!Approach.deep(w,c.x,c.z,sea)){
                    park(ship);say(pilot,"水面有变，已驻停");return;
                }
            }
        }
        if(done){
            park(ship);
            if(mode!=leg.target())beginShift(pilot,ship,leg.target());
            return;
        }
        blockedLift=elapsed>20&&speed<.045&&Math.abs(leg.goal()-c.y)>.12?blockedLift+1:0;
        if(blockedLift>24){park(ship);say(pilot,"升降受阻，保持当前形态");return;}
        height=leg.command(c.y);
        order=new Order(0,0,height,mode);
    }

    private enum Stroke { MOVING, READY, STOP }
    private Stroke transferStep(ServerLevel w,LoadedServerShip ship,ServerPlayer p,Vector3d c,long now){
        float air=shift.flight(shift.position(now));
        double goal=transfer.goal(shift),target=transfer.command(shift,air);
        if(now%3==0||shift.finished(now)||order==null&&Math.abs(c.y-target)>.001){
            var leg=new Approach(shift.to(),goal,now);
            var hit=leg.blocked(this,w,ship,c.y,false);
            boolean floorMoved=shift.to()==Mode.LAND&&!shift.returning()&&
                Math.abs(ground(w,ship)+Approach.GROUND-goal)>.31;
            if(hit!=null||floorMoved){
                if(hit!=null)report(p,hit);else say(p,"落点有变，恢复悬停");
                if(shift.returning())return Stroke.STOP;
                hold(ship);
                shift=shift.reverse(now);
                syncHull();
                return Stroke.MOVING;
            }
        }
        if(order!=null||Math.abs(target-c.y)>.001){
            order=new Order(0,0,target,mode);
            if(ship.isStatic())release(w,ship);
        }
        if(transfer.waitForHull(shift,air,c.y,ship.getVelocity().y())){
            if(!shift.paused()){
                shift=shift.pause(now);
                syncHull();
            }else if(now-shift.start()-shift.held()>80){
                say(p,"升降受阻，已停止交接");
                return Stroke.STOP;
            }
            return Stroke.MOVING;
        }
        if(shift.paused()){
            shift=shift.resume(now);
            syncHull();
        }
        return shift.finished(now)?Stroke.READY:Stroke.MOVING;
    }

    private void tickShift(ServerLevel w,LoadedServerShip ship,ServerPlayer p,Vector3d c,Power power){
        long now=w.getGameTime();
        var before=mode;
        boolean interrupted=p==null || now<shift.start() || ship.isStatic()!=(order==null);
        if(transfer!=null){
            var state=interrupted||power.count()==0?Stroke.STOP:transferStep(w,ship,p,c,now);
            if(state==Stroke.MOVING)return;
            if(mode==Mode.LAND&&(p==null||power.count()==0))settleChecks=20;
            interrupted=state==Stroke.STOP;
            hold(ship);
        }
        if(interrupted){
            shift=null;
        }else if(!shift.finished(now)){
            if(shift.returning()||!rig.manual()||(now-shift.start())%4!=0||
                report(p,rig.check(w,ship,worldPosition,mode,shift.to())))return;
            shift=shift.reverse(now);
        }
        else if(shift.returning())shift=null;
        else if(clear(p,ship,shift.to(),true)){
            mode=shift.to();shift=null;
            trip.warningTime=0;
        }else shift=shift.reverse(now);
        if(shift==null){
            transfer=null;
            FramePlate.release(this,w);
        }
        syncHull();
        if(mode==Mode.AIR&&(before==Mode.SEA||before==Mode.DIVE)){
            double surface=water(w,at(ship,0,0));
            double y=at(ship,0,0).y;
            if(Double.isFinite(surface)&&Math.abs(surface+Approach.FLOAT-y)<.15)
                report(p,startLeg(w,ship,new Approach(Mode.AIR,y+Approach.RISE,now)));
        }
    }
    void input(ServerPlayer p,int a) {
        if(!p.getUUID().equals(owner) || p.isSpectator()) { say(p,"仅部署者可以驾驶");return; }
        ServerLevel w=p.serverLevel();
        var ship=VSGameUtilsKt.getLoadedShipManagingPos(w,worldPosition);
        if(ship==null) return;
        if(approach!=null){
            if(a==0){park(ship);say(p,"已驻停  ·  保持"+mode.title);}
            return;
        }
        if(settleChecks>0){settleChecks=0;setChanged();}
        if(a!=0&&CabinRest.asleep(this)){say(p,"还有人在卧铺休息");return;}
        if(shift!=null){
            if(a==0&&!shift.returning()){
                shift=shift.reverse(w.getGameTime());
                syncHull();
            }
            return;
        }
        if(terrace.out()){
            if(a==0&&terrace.moving())terrace.reverse(this,ship,p,"翻舷制动");
            else if(a==39&&!terrace.moving())terrace.toggle(this,p,ship,terrace.bay);
            else if(a!=0)say(p,"请先在驾驶台收起露台");
            return;
        }
        if(a==0&&slide.moving()){
            if(aboard(p)==this)slide.reverse(this,ship,p,"滑舱制动");
            return;
        }
        if (a==37) {Assembly.refit(p,this);return;}
        if(a==16){road.inspect(this,p);return;}
        if(a==17||a==18){
            if(terrace.bay==null||!p.isAlive()||!p.mayBuild()||aboard(p)!=this)return;
            if(a==17)terrace.toggle(this,p,ship,terrace.bay);
            else terrace.cycle(this,p,ship,terrace.bay);
            return;
        }
        if(a==14){
            if(terrace.bay!=null&&(slide.open||slide.plan==null))terrace.toggle(this,p,ship,terrace.bay);
            else if(readyForWork()&&slide.plan!=null)slide.toggle(this,p);
            return;
        }
        if(a==15){
            if(slide.open&&!slide.moving()&&docked()&&ship.isStatic()&&p.isAlive()&&p.mayBuild()&&aboard(p)==this){
                slide.rooms.stop();slide.rooms.remove(slide.plan);syncHull();
                say(p,"已解除滑轨定程，舱体留在原处 · 请重新整备");
            }
            return;
        }
        if (a!=0 && slide.out()) {
            if (slide.moving())say(p,"请等滑舱锁定");
            else if (a==39)slide.toggle(this,p);
            else say(p,"请先在驾驶台收回滑舱");
            return;
        }
        if (a!=0 && wings.moving()) {say(p,"请等折翼锁定");return;}
        if (a==38) {bridge.stow(this,p,ship);return;}
        if (a==39) {
            if(wings.out())wings.stowLast(this,p,ship);
            else patio.stow(this,p,ship);
            return;
        }
        if (a!=0 && wings.out()) {say(p,"折翼尚未收起  ·  可在驾驶台逐片收回");return;}
        if (a!=0 && patio.out()) {say(p,patio.name()+"尚未收起  ·  请先清空并收回");return;}
        if (a!=0 && bridge.out()) {say(p,"舷桥未收回  ·  请先在驾驶台收桥");return;}
        if(a>=10 && a<=13) {
            var next=Mode.values()[a-10];
            if(active || !ship.isStatic()){say(p,"请先制动并停稳");return;}
            if(next!=mode&&plan==Design.CUSTOM&&mode!=Mode.DIVE&&!deck.prepare(this,p,ship))return;
            change(p,ship,next);
            return;
        }
        var center=at(ship,0,0);
        if(a==0) { stop(); return; }
        if(!(a>=1 && a<=6 || a>=20 && a<=27 || a>=30 && a<=36))return;
        if((a==5 || a==6 || a==20 || a==21 || a==26 || a==27) && mode!=Mode.AIR && mode!=Mode.DIVE)return;
        var power=power(ship);
        if(power.count()==0){say(p,"请补装机组并在基地整备");return;}
        if(mode==Mode.DIVE && !sealed && a!=5 && a!=20 && a!=26){
            if (readyToDive(p)) say(p,"舱室正在复检，请稍候");
            return;
        }
        if (trip.target != null) {
            // Releasing the cruise speed limit must not turn a course correction
            // into a burst of full gear thrust beside a pier.
            boolean trim = a >= 3 && a <= 6 || a >= 20 && a <= 27;
            boolean coast = trim && Math.abs(power.thrust(gear,mode)) > trip.pilot.limit + .001;
            if (coast) gear = 0;
            trip.end(coast ? "手动接管  ·  已收至空挡" : "已切换手动驾驶");
            course = Double.NaN;
        } else if (!active || gear == 0 && (a == 1 || a == 2 || a >= 30 && a != 32)) {
            trip.warningTime = 0;
        }
        if(!active) {
            // Plotted routes issue this same command. Never trap an emergency ascent.
            if(plan==Design.CUSTOM&&mode!=Mode.DIVE&&!deck.prepare(this,p,ship))return;
            height=center.y;
            order=new Order(0,0,height,mode);
            active=true;
            release(w,ship);
        }
        idle=0;
        if(a>=30){gear=a-32;return;}
        if(a>=22 && a<=25){
            double step=a<24?15:45;
            course=((Double.isFinite(course)?course:heading(ship))+(a%2==0?-step:step)+360)%360;
            return;
        }
        if(a>=20){
            stalledLift=0;
            double step=a<26?3:10;
            altitude=Mth.clamp((Double.isFinite(altitude)?altitude:height)+(a%2==0?step:-step),w.getMinBuildHeight()+2,ceiling(w,ship));
            return;
        }
        if(a<=2) gear=Mth.clamp(gear+(a==1 ? 1:-1),-2,4);
        else if(a<=4) { course=Double.NaN;steer=a==3 ? 1:-1; steeringTicks=4; }
        else { altitude=Double.NaN;lift=a==5 ? 1:-1; liftTicks=4; }
    }

    private double water(ServerLevel w,Vector3d c) {return water(w,c,11);}
    private double water(ServerLevel w,Vector3d c,int range) {
        int start=Mth.floor(c.y);
        BlockPos.MutableBlockPos pos=new BlockPos.MutableBlockPos();
        for(int y=start+3;y>=start-range;y--) {
            pos.set(Mth.floor(c.x),y,Mth.floor(c.z));
            if(w.getFluidState(pos).is(FluidTags.WATER)) {
                while(y<w.getMaxBuildHeight() && w.getFluidState(pos.setY(y+1)).is(FluidTags.WATER)) y++;
                return y+1;
            }
            if(y<start && !w.getBlockState(pos).getCollisionShape(w,pos).isEmpty())break;
        }
        return Double.NaN;
    }
    // A road may ford a single layer of water. A deeper bed would put
    // the keel under water, even if the ground probe still finds a floor.
    static boolean flooded(double floor,double surface) {
        return Double.isFinite(surface) && surface-floor>1;
    }
    // Pair the two sides, independent of the number of installed floats.
    // A damaged pair settles back onto the hull. No horizontal speed bonus.
    static double foilRise(double speed){
        return .38*Shift.cam((float)speed,2.3f,5.6f);
    }
    private boolean foils(ServerLevel w){
        int sides=0;
        for(var m:rig.mounts())if(m.kind()==RigPlan.Kind.FOIL&&m.link().sea()){
            var anchor=worldPosition.offset(m.root());
            if(w.hasChunkAt(anchor)&&m.matches(w.getBlockState(anchor)))sides|=m.side()>0?1:2;
            if(sides==3)return true;
        }
        return false;
    }
    private double ceiling(ServerLevel w,Ship ship){
        var box=ship.getShipAABB();
        if(plan!=Design.CUSTOM||box==null)return w.getMaxBuildHeight()-plan.ceiling;
        return w.getMaxBuildHeight()-(box.maxY()-worldPosition.getY());
    }
    private double ground(ServerLevel w,Ship ship) {return ground(w,ship,0);}
    private double ground(ServerLevel w,Ship ship,int lead) {
        double top=Double.NEGATIVE_INFINITY;
        BlockPos.MutableBlockPos pos=new BlockPos.MutableBlockPos();
        // Sample the actual extremities even on a hull with the keel at the stern.
        // These are suspension probes. Landing clearance still covers the full shaft.
        int x0=-2,x1=2,z0=-6,z1=6;
        var box=ship.getShipAABB();
        if(plan==Design.CUSTOM&&box!=null){
            x0=box.minX()-worldPosition.getX();x1=box.maxX()-1-worldPosition.getX();
            z0=box.minZ()-worldPosition.getZ();z1=box.maxZ()-1-worldPosition.getZ();
        }
        int nx=Math.max(1,Math.min(12,(x1-x0+1)/2)), nz=Math.max(1,Math.min(24,(z1-z0+2)/3));
        for(int i=0;i<=nx;i++) for(int j=0;j<=nz;j++) {
            var c=at(ship,x0+(x1-x0)*i/nx,z0+(z1-z0)*j/nz+lead);
            if(!w.hasChunkAt(BlockPos.containing(c.x,c.y,c.z)))continue;
            for(int y=Mth.floor(c.y);y>=c.y-9;y--) {
                pos.set(Mth.floor(c.x),y,Mth.floor(c.z));
                if(!w.getBlockState(pos).getCollisionShape(w,pos).isEmpty()) { top=Math.max(top,y+1);break; }
            }
        }
        return top;
    }

    // A mid-lift save retains only a request to seat the LAND suspension.
    // The keel can arrive before its outer chunks. Wait for a stationary ship
    // and an occupied cabin. Never start a trip or persist a throttle order.
    private void settle(ServerLevel w,LoadedServerShip ship,ServerPlayer pilot,Vector3d c){
        settleChecks--;
        if(shift==null&&!active&&mode==Mode.LAND&&stowed()){
            double floor=ground(w,ship),y=floor+Approach.GROUND;
            if(!Double.isFinite(floor)&&settleChecks>0)return;
            if(c.y>y+.04&&c.y<y+Transfer.LIFT+.1&&!flooded(floor,water(w,c))){
                var hit=startLeg(w,ship,new Approach(mode,y,w.getGameTime()));
                if(hit!=null&&hit.kind()==Clearance.Kind.UNLOADED&&settleChecks>0)return;
                report(pilot,hit);
            }
        }
        settleChecks=0;
        setChanged();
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
        if(!inspected&&shift==null)FramePlate.release(this,w);
        if(!inspected || w.getGameTime()%4==0) {
            fault = room.inspect(w, worldPosition);
            inspected = true;
            boolean dry = fault == null;
            if(sealed!=dry) {
                sealed=dry;
                w.sendBlockUpdated(worldPosition,getBlockState(),getBlockState(),2);
            }
        }
        var power=power(ship);
        Boarding.check(this,ship,w,owner);
        ServerPlayer pilot=null;
        // The entity section index can lag behind the moving deck as chunks
        // enter tracking range. Read the level's players directly and still
        // require actual support or a sealed cabin on every tick.
        for(ServerPlayer p:w.players()) {
            if(p.isRemoved()||p.isSpectator()||!contains(ship,p))continue;
            CREW.put(p,worldPosition);
            if(owner==null)claim(p);
            if(p.isAlive() && ownedBy(p))pilot=p;
            if(w.getGameTime()%3==0) {
                var data=PacketByteBufs.create();
                data.writeByte(mode.ordinal()).writeByte(gear).writeBoolean(active).writeBoolean(sealed)
                    .writeFloat(active ? (float)ship.getVelocity().length() : 0f).writeFloat((float)c.y);
                data.writeBlockPos(worldPosition);
                data.writeByte(plan.ordinal());
                room.write(data);
                data.writeFloat((float)heading(ship)).writeFloat((float)course).writeFloat((float)altitude);
                data.writeVarInt(power.count()).writeBoolean(p.getUUID().equals(owner));
                var centre = ship.getTransform().getPositionInWorld();
                trip.sync(data,centre.x(),centre.z(),w.getGameTime(),
                        !active && ship.isStatic() && p.getUUID().equals(owner),mode);
                if (mode == Mode.DIVE && !sealed && fault != null) fault.write(data);
                // Preserve both optional deck slots before appending the signed rudder order.
                data.writeByte(bridge.moving()?4:bridge.length);
                data.writeByte(terrace.out()?terrace.status():slide.out()?(slide.moving()?8:terrace.bay!=null?12:7):wings.out()&&!patio.moving()?wings.status():
                    patio.out()?patio.status():slide.plan!=null?9:terrace.bay!=null?13:0);
                var current=order;
                data.writeByte(Telegraph.rudder(active&&current!=null?current.turn:0));
                // Same velocity sample as the helm. Preserve the signed travel
                // and capped pilot request, including a reversal through zero.
                var bow=ship.getTransform().getShipToWorldRotation().transform(new Vector3d(0,0,-1));
                data.writeByte(RunLog.encode(active?bow.dot(ship.getVelocity()):0));
                data.writeByte(RunLog.encode(active&&current!=null?current.speed:0));
                data.writeByte(RunLog.encode(active||transfer!=null&&order!=null?ship.getVelocity().y():0));
                data.writeByte(power.flags());
                ServerPlayNetworking.send(p,Wayfarer.STATUS,data);
            }
        }
        deck.tick(this,w,pilot);
        if(settleChecks>0&&pilot!=null&&ship.isStatic()&&power.count()>0&&w.getGameTime()%4==0){
            settle(w,ship,pilot,c);
        }
        if(approach!=null){
            guide(w,ship,pilot,c,power);
            return;
        }
        if(shift!=null){
            tickShift(w,ship,pilot,c,power);
            return;
        }
        if(!active) {
            if(!ship.isStatic())hold(ship);
            bridge.tick(this,w,ship,pilot);
            terrace.tick(this,w,ship,pilot);
            patio.tick(this,w,ship,pilot);
            wings.tick(this,w,ship,pilot);
            slide.rooms.advance(this,pilot);
            slide.tick(this,w,ship,pilot);
            return;
        }
        if (pilot==null) stop("驾驶员离开基地  ·  已制动");
        else if (power.count()==0) stop("动力缺失  ·  已制动");
        else if (!w.getWorldBorder().isWithinBounds(BlockPos.containing(c.x,c.y,c.z))) stop("世界边界  ·  已制动");
        else if (mode == Mode.DIVE && !sealed && (trip.target != null || gear != 0 || lift < 0 || altitude < height))
            stop("舱室失密  ·  已制动");
        if(steeringTicks--<=0)steer=0;
        if(liftTicks--<=0)lift=0;
        double cruiseLimit=Double.POSITIVE_INFINITY;
        if(trip.target!=null){
            double yaw=heading(ship);
            var previousTarget = trip.target;
            String reason=trip.steer(w,ship,mode,yaw);
            if (reason == null && !previousTarget.equals(trip.target)) setChanged();
            if(reason!=null){
                stop(reason);
                setChanged();
            }else{
                course=trip.pilot.bearing;
                gear=trip.pilot.gear;
                cruiseLimit=trip.pilot.limit;
            }
        }
        double turn=steer*.53;
        if(Double.isFinite(course)){
            double error=Mth.wrapDegrees(heading(ship)-course);
            if(Pilotage.aligned(error,ship.getAngularVelocity().y(),trip.preciseBerth(mode)))course=Double.NaN;
            else turn=Mth.clamp(Math.toRadians(error)*1.65,-.53,.53);
        }
        double vertical=lift;
        if(Double.isFinite(altitude)){
            if(Math.abs(height-altitude)<.04)altitude=Double.NaN;
            else vertical=Mth.clamp((altitude-height)*6,-1,1);
        }
        // VS handles the physical hull. The folded racks sit outside it,
        // so a vertical order must not press them into a bank that would
        // subsequently veto surfacing. Keep manual ascent available.
        // The servo can still be descending after the last requested step.
        boolean descending=vertical<0 || vertical==0&&height<c.y-.06;
        if(mode==Mode.DIVE&&descending&&w.getGameTime()%3==0){
            double look=Approach.depthMargin(ship.getVelocity().y());
            var depth=new Approach(mode,c.y-look,w.getGameTime());
            var hit=depth.blocked(this,w,ship,c.y,false);
            if(hit!=null){
                stop("下潜净空不足");
                height=c.y;
                vertical=turn=0;
                if(pilot!=null)say(pilot,"下潜制动 · "+hit.object().getString()+" "+hit.contact().toShortString()+" · 可上升或换位");
            }
        }
        double desired=height;
        if(mode==Mode.LAND) {
            double ground=ground(w,ship);
            if(!Double.isFinite(ground)){
                stop("地面落差过大  ·  已制动");turn=0;
            }else{
                // Look about two stopping distances down the road, in either
                // direction. Do not command a descent while coasting to rest.
                int lead=-3*Integer.signum(gear);
                double surface=water(w,c);
                if(!flooded(ground,surface))desired=ground+Approach.GROUND;
                if(lead!=0){
                    double ahead=water(w,at(ship,0,lead));
                    if(Double.isFinite(ahead)&&flooded(ground(w,ship,lead),ahead)){
                        stop("深水前已制动  ·  可切换浮航或退回岸上");turn=0;
                    }
                }
            }
        } else if(mode==Mode.AIR) desired+=vertical*.16;
        else {
            double water=water(w,c);
            if(!Double.isFinite(water)) { stop("水域中断  ·  已制动"); turn = vertical = 0; }
            else if(mode==Mode.SEA){
                desired=water+Approach.FLOAT;
                double rise=foilRise(Math.hypot(ship.getVelocity().x(),ship.getVelocity().z()));
                if(rise>0&&foils(w))desired+=rise;
            }
            else {
                if(altitude>water+Approach.FLOAT)altitude=water+Approach.FLOAT;
                desired=Math.min(water+Approach.FLOAT,desired+vertical*.12);
            }
        }
        // Do not accumulate a huge height command while pressing against rock.
        if(mode==Mode.AIR || mode==Mode.DIVE) desired=Mth.clamp(desired,c.y-2.5,c.y+2.5);
        height=Mth.clamp(desired,w.getMinBuildHeight()+2,ceiling(w,ship));
        // Under a roof or resting on a ledge a preset height may be unreachable.
        // A moment of zero vertical speed at a reversal must not cancel a climb.
        if((mode==Mode.DIVE||mode==Mode.AIR)&&Double.isFinite(altitude)
            &&Math.abs(altitude-c.y)>.25&&Math.abs(ship.getVelocity().y())<.045){
            if(++stalledLift>=40){
                height=c.y;vertical=0;stalledLift=0;
                stop("升降受阻  ·  已取消目标高度并制动");
            }
        }else stalledLift=0;
        if(trip.target==null && gear==0 && turn==0 && vertical==0) {
            // A vertical reversal also has near-zero velocity. Only moor when
            // the keel is at its target, with a timeout for a blocked hull.
            boolean levelled = Math.abs(height - c.y) < .06 && ship.getVelocity().lengthSquared() < .008
                && ship.getAngularVelocity().lengthSquared() < .002;
            // A long descent from flight to water can take more than 50 ticks.
            boolean blocked = idle >= 50 && Math.abs(ship.getVelocity().y()) < .09;
            if (++idle > 8 && (levelled || blocked || idle > 100)) {
                hold(ship); active=false; return;
            }
        } else idle=0;
        order=new Order(Mth.clamp(power.thrust(gear,mode), -cruiseLimit, cruiseLimit),turn,height,mode,power.takeoff(gear),
            plan==Design.CUSTOM?power.pullLimit(ship.getInertiaData().getShipMass(),gear):10);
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
        var velocity = ship.getVelocity();
        // Preserve braking distances used by the navigator. Ease into thrust when starting.
        double response=switch(target.form){
            case LAND -> 4.0;
            case SEA -> 2.35;
            case AIR -> 3.3;
            case DIVE -> 1.85;
        };
        double surge=velocity.dot(forward);
        double along=surge*target.speed;
        double gain=along>=0 && along<target.speed*target.speed?response*target.pull:3.3;
        double demand=Power.demand(target.speed,surge,gain,target.limit);
        var accel=forward.mul(demand).sub(velocity).mul(gain);
        // Dampen heave independently of horizontal throttle. Ease into the
        // surface instead of passing below it and springing back up.
        double climb = Mth.clamp(error * HEAVE, -4.5, 4.5);
        accel.y = Mth.clamp((climb - velocity.y()) * 7.2, -7, 7);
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
