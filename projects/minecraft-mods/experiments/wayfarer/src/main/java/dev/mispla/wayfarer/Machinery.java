package dev.mispla.wayfarer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.client.multiplayer.ClientLevel;
import org.valkyrienskies.core.api.ships.Ship;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import org.joml.Vector3d;
import org.valkyrienskies.mod.common.VSGameUtilsKt;

final class Machinery extends AbstractTickableSoundInstance {
    private static final Channel driveSound=new Channel(), contactSound=new Channel();
    private static BlockPos vessel;
    private final boolean contact;
    private static boolean engaged;
    private static float hover;
    private static Hull.Mode contactForm;
    private static int shiftStage;
    private static long lastLatch=Long.MIN_VALUE;

    // Gear packets, the coupling and the mode latch can arrive together.
    static void latch(Minecraft mc,boolean brake,float gain,float pitch){
        if(mc.level==null)return;
        long now=mc.level.getGameTime();
        if(lastLatch!=Long.MIN_VALUE&&now>=lastLatch&&now-lastLatch<5)return;
        lastLatch=now;
        var event=brake?Wayfarer.BRAKE:Wayfarer.CLUTCH;
        mc.getSoundManager().play(new SimpleSoundInstance(event.getLocation(),SoundSource.BLOCKS,
            gain,pitch,RandomSource.create(),false,0,Attenuation.NONE,0,0,0,true));
    }

    /** One continuous loop for the occupant. A mid-stroke brake reverses the
     * mechanism without leaving a second, uncancellable sample playing. */
    private static final class Servo extends AbstractTickableSoundInstance {
        private final Drive drive;
        Servo(Drive drive){
            super(Wayfarer.SERVO,SoundSource.BLOCKS,RandomSource.create());
            this.drive=drive;
            looping=true;
            relative=true;
            attenuation=Attenuation.NONE;
            volume=.01f;
        }
        public void tick(){
            var motion=drive.shift;
            if(motion==null||drive!=ShiftDisplay.currentDrive()||drive.isRemoved()){
                stop();
                return;
            }
            float t=motion.position(drive.getLevel().getGameTime());
            float effort=drive.rig.manual()?RigMotion.work(drive.rig,motion,t):motion.load(t,drive.plan()==Design.BELUGA);
            volume=Mth.lerp(.45f,volume,.17f*effort);
            pitch=Mth.lerp(.33f,pitch,(motion.returning()?.58f:.68f)+effort*.48f);
        }
    }
    // The rail moves across the listener, even while the vessel is moored.
    // One spatial loop per stroke. Cabinet hinges and the main screw run at
    // different speeds, and only a moving pendant can sound at the stop.
    private static final java.util.Set<Drive> rolling=java.util.Collections.newSetFromMap(new java.util.WeakHashMap<>());
    private static final class Screw extends AbstractTickableSoundInstance {
        final Drive drive;
        final BlockPos pendant;
        boolean loaded,rang;
        Screw(Drive d,Ship ship){
            super(Wayfarer.SERVO,SoundSource.BLOCKS,RandomSource.create());
            drive=d;looping=true;volume=.01f;
            locate(ship,d.slide.position(d.getLevel().getGameTime()));
            pendant=d.slide.cargo().entrySet().stream()
                .filter(e->SlidePlan.material(e.getValue()).is(Furnishing.PENDANT.block()))
                .map(java.util.Map.Entry::getKey).findFirst().orElse(null);
        }
        void locate(Ship ship,float step){
            var plan=drive.slide.plan;
            var p=drive.getBlockPos().offset(plan.low());
            double dx=(plan.high().getX()-plan.low().getX()+1)*.5;
            double dz=(plan.high().getZ()-plan.low().getZ()+1)*.5;
            var v=ship.getShipToWorld().transformPosition(new Vector3d(
                p.getX()+dx+step*plan.face().getStepX(),p.getY()+step*plan.face().getStepY(),p.getZ()+dz+step*plan.face().getStepZ()));
            x=v.x;y=v.y;z=v.z;
        }
        public void tick(){
            var s=drive.slide;
            var w=Minecraft.getInstance().level;
            if(w==null||drive.isRemoved()||drive.getLevel()!=w||!s.moving()){stop();return;}
            var ship=VSGameUtilsKt.getLoadedShipManagingPos(w,drive.getBlockPos());
            if(ship==null){stop();return;}
            double t=w.getGameTime();
            float at=s.position(t);
            locate(ship,at);
            float speed=Math.min(1,Math.abs(at-s.position(t-1))*7);
            float hinge=Math.min(1,Math.abs(s.leaf(t)-s.leaf(t-1))*.16f);
            volume=Mth.lerp(.5f,volume,.009f+.14f*speed+.055f*hinge);
            pitch=Mth.lerp(.42f,pitch,.52f+.69f*speed+.23f*hinge);
            if(speed>.48f)loaded=true;
            if(pendant!=null&&loaded&&!rang&&speed<.24f){
                rang=true;
                var p=drive.getBlockPos().offset(pendant);
                var v=ship.getShipToWorld().transformPosition(new Vector3d(
                    p.getX()+.5+at*s.plan.face().getStepX(),p.getY()+.25,p.getZ()+.5+at*s.plan.face().getStepZ()));
                w.playLocalSound(v.x,v.y,v.z,Wayfarer.CHIME,SoundSource.BLOCKS,.099f,s.open?1.14f:.96f,false);
            }
        }
    }
    private static int lastMode=-1;
    private static final class Channel {
        private Machinery loop;
        private int retry;
        void clear(){
            if(loop!=null)loop.stop();
            loop=null;
            retry=0;
        }
        void follow(Minecraft mc,boolean audible,boolean contact){
            if(!audible){clear();return;}
            if(!Cockpit.running && !(contact&&hover>0)){retry=0;return;} // tick() lets the tail decay.
            var sounds=mc.getSoundManager();
            if(loop!=null&&!loop.isStopped()&&sounds.isActive(loop)){retry=0;return;}
            if(retry>0){retry--;return;}
            retry=39;
            if(loop!=null)loop.stop();
            loop=new Machinery(contact);
            sounds.play(loop);
        }
    }
    private Machinery(boolean contact){
        super(!contact?Wayfarer.ENGINE:switch(contactForm){
            case LAND -> Wayfarer.ROLL;
            case SEA -> Wayfarer.WASH;
            case AIR -> Wayfarer.DOWNWASH;
            case DIVE -> Wayfarer.BUBBLES;
        },SoundSource.BLOCKS,RandomSource.create());
        this.contact=contact;
        looping=true;
        relative=true;
        attenuation=Attenuation.NONE;
        volume=.01f;
    }
    public void tick(){
        if(Cockpit.ticks<=0){stop();return;}
        var log=Cockpit.log;
        var form=contact?contactForm:Hull.Mode.values()[Cockpit.mode];
        float air=form==Hull.Mode.DIVE?.68f:Cockpit.sealed?.84f:1;
        float flow=log.flow(),work=log.effort();
        float gain,frequency;
        if(contact){
            // Tyre, wake and water noise follow travel. Blade beat also
            // follows lift when the flight controls command a vertical climb.
            gain=switch(form){
                case LAND -> .29f*flow;
                case SEA -> .34f*flow;
                case AIR -> .07f+.17f*work+.1f*flow;
                case DIVE -> .28f*flow+.11f*work;
            };
            frequency=form==Hull.Mode.AIR?.7f+.5f*work:.64f+.62f*flow;
            var d=ShiftDisplay.currentDrive();
            if(d!=null){
                if(form==Hull.Mode.AIR&&d.rig.has(RigPlan.Kind.DUCT)){frequency*=1.32f;gain*=.70f;}
                if(form==Hull.Mode.LAND&&d.rig.has(RigPlan.Kind.WALK))gain*=.54f;
                if(form==Hull.Mode.SEA&&d.rig.foils(form))frequency+=.18f*flow;
            }
        }else{
            gain=.074f+.13f*work+.053f*flow;
            frequency=.65f+.035f*log.rpm()+(form==Hull.Mode.AIR?.12f:form==Hull.Mode.DIVE?-.07f:0);
            if(Cockpit.power.quiet(Cockpit.gear)){gain*=.26f;frequency*=1.32f;}
            else if(Cockpit.power.steam()){
                gain*=.92f+.28f*Mth.cos(2*log.rotation(1)*Mth.DEG_TO_RAD);
                frequency*=.78f;
            }
        }
        float target=Cockpit.running?Math.max(.002f,gain*air):contact?hover*(.033f+.055f*Math.min(1,Math.abs(log.lift()))):0;
        if(contact&&hover>0&&!Cockpit.running)frequency*=.69f+.31f*hover;
        volume=Mth.lerp(contact?.17f:.24f,volume,target);
        pitch=Mth.lerp(.23f,pitch,frequency);
        if(target==0&&volume<.004f)stop();
    }
    private static void disconnect(){
        driveSound.clear();
        CabinBell.reset();
        contactSound.clear();
        lastLatch=Long.MIN_VALUE;shiftStage=0;engaged=false;hover=0;lastMode=-1;vessel=null;
    }
    static void update(Minecraft mc){
        if(mc.level==null||mc.player==null){disconnect();Wash.clear();return;}
        if(mc.isPaused())return;
        if(Cockpit.ticks<=0)disconnect();
        else {
            if(!Cockpit.keel.equals(vessel)){
                disconnect();
                vessel=Cockpit.keel;
            }
            var sounds=mc.getSoundManager();
            var drive=ShiftDisplay.currentDrive();
            var shift=drive==null?null:drive.shift;
            CabinBell.tick(mc,drive);
            int step=shift==null?0:shift.returning()?2:1;
            if(step!=shiftStage){
                if(shiftStage==0)sounds.play(new Servo(drive));
                if(step==1)latch(mc,false,.28f,.77f);
                else if(step==2)latch(mc,true,.22f,1.12f);
                else if(shiftStage==2)latch(mc,false,.27f,1.06f);
            }
            shiftStage=step;
            if (Instruments.rangBell) {
                mc.player.playSound(net.minecraft.sounds.SoundEvents.BELL_BLOCK, .23f, 1.32f);
            } else if(lastMode!=-1 && (engaged!=Cockpit.running || lastMode!=Cockpit.mode)){
                boolean start=Cockpit.running || lastMode!=Cockpit.mode;
                latch(mc,!start,start?.29f:.26f,1f);
            }
            boolean audible = mc.options.getSoundSourceVolume(SoundSource.MASTER) > 0
                && mc.options.getSoundSourceVolume(SoundSource.BLOCKS) > 0;
            // Match the sound to the loaded shaft. Keep a single loop across
            // the mode packet, including a reversal just before touchdown.
            var form=Hull.Mode.values()[Cockpit.mode];
            hover=0;
            if(shift!=null&&shift.groundFlight()){
                form=Hull.Mode.AIR;
                hover=RigMotion.sample(drive.form(),shift,shift.position(mc.level.getGameTime())).clutch();
            }else if(drive!=null&&shift==null&&!Cockpit.running){
                form=drive.form();
                if(form==Hull.Mode.AIR&&(drive.plan()==Design.CUSTOM||drive.plan()==Design.ROVER))hover=1;
            }
            if(contactForm!=form){contactSound.clear();contactForm=form;}
            driveSound.follow(mc,audible,false);
            contactSound.follow(mc,audible,true);
            if(audible&&Cockpit.log.strike()&&engaged&&Cockpit.mode!=Hull.Mode.DIVE.ordinal())
                sounds.play(new SimpleSoundInstance(Wayfarer.RELEASE.getLocation(),SoundSource.BLOCKS,
                    .17f,Cockpit.mode==Hull.Mode.LAND.ordinal()?1.14f:.83f,RandomSource.create(),false,0,
                    Attenuation.NONE,0,0,0,true));
            engaged=Cockpit.running;
            lastMode=Cockpit.mode;
        }
        if (mc.level.getGameTime() % 2 != 0) return;
        rolling.removeIf(d->d.isRemoved()||d.getLevel()!=mc.level||!d.slide.moving());
        int budget = 42;
        for (var drive : Waterline.visible) {
            if (drive.isRemoved() || drive.getLevel() != mc.level) continue;
            boolean aboard=Cockpit.ticks>0&&drive.getBlockPos().equals(Cockpit.keel);
            if(drive.slide.moving()&&!rolling.contains(drive)){
                var vessel=VSGameUtilsKt.getLoadedShipManagingPos(mc.level,drive.getBlockPos());
                if(vessel!=null){
                    rolling.add(drive);
                    mc.getSoundManager().play(new Screw(drive,vessel));
                }
            }
            if(aboard&&!Cockpit.running&&drive.shift==null&&drive.approach==null)continue;
            var ship = VSGameUtilsKt.getLoadedShipManagingPos(mc.level, drive.getBlockPos());
            if (ship == null) continue;
            var center = ship.getTransform().getPositionInWorld();
            double distance = mc.player.distanceToSqr(center.x(), center.y(), center.z());
            if (distance > 88 * 88) continue;
            if(distance<40*40)budget-=SurfaceEffect.update(mc.level,drive,ship,budget);
            if(budget<=0)break;
            if(drive.shift!=null||aboard&&!Cockpit.running)continue;
            budget -= wake(mc.level, drive, ship, distance < 32 * 32, budget);
            if(budget>0 && Cockpit.ticks>0 && drive.getBlockPos().equals(Cockpit.keel) && Cockpit.running && Cockpit.power.steam()
                && !Cockpit.power.quiet(Cockpit.gear) && worldPuff(mc.level,drive,ship))budget--;
            if (budget <= 0) break;
        }
    }

    private static boolean worldPuff(ClientLevel w,Drive d,Ship ship){
        if(d.motors.isEmpty())return false;
        int n=(int)(w.getGameTime()/2 % d.motors.size());
        var pos=d.getBlockPos().offset(d.motors.get(n));
        if(!w.getBlockState(pos).is(Wayfarer.STEAM)||!w.isEmptyBlock(pos.above()))return false;
        double vent=(w.getGameTime()/2/d.motors.size())%2==0?.27:.73;
        var at=ship.getShipToWorld().transformPosition(new Vector3d(pos.getX()+.5,pos.getY()+1.03,pos.getZ()+vent));
        var cell=BlockPos.containing(at.x,at.y,at.z);
        if(!w.hasChunkAt(cell))return false;
        boolean wet=w.getFluidState(cell).is(FluidTags.WATER);
        w.addParticle(wet?ParticleTypes.BUBBLE:ParticleTypes.CLOUD,at.x,at.y,at.z,0,.034,0);
        return true;
    }

    // Water contact, not the selected mode, determines spray. No world mutation.
    private static int wake(ClientLevel world, Drive drive, Ship ship, boolean near, int budget) {
        var box = ship.getShipAABB();
        if (box == null) return 0;
        var tr = ship.getShipToWorld();
        var aft = tr.transformDirection(new Vector3d(0, 0, 1));
        double signed = aft.dot(ship.getVelocity());
        double speed = Math.abs(signed);
        if (speed < .4) return 0;
        if (signed > 0) aft.negate();
        double load = Math.min(1, speed / 5);
        double trail = signed > 0 ? box.minZ() : box.maxZ();
        double bow = signed > 0 ? box.maxZ() : box.minZ();
        double width = box.maxX() - box.minX();
        double centerX = (box.maxX() + box.minX()) * .5;
        double keelY = drive.getBlockPos().getY() + .5;
        var random = world.random;
        int used = 0;
        for (int side = -1; side <= 1; side += 2) {
            double sx = aft.z * side, sz = -aft.x * side;
            for (int end = 0; end < (near && speed > 1.8 ? 2 : 1); end++) {
                boolean front = end == 1;
                double lateral = (width - 1) * (front ? .35 : .47) * side;
                if (signed > 0) lateral = -lateral;
                var pt = tr.transformPosition(new Vector3d(centerX + lateral, keelY, front ? bow : trail));
                var water = BlockPos.containing(pt.x, pt.y - 1, pt.z);
                if (!world.hasChunkAt(water) || !world.getFluidState(water).is(FluidTags.WATER)) continue;
                boolean deep = world.getFluidState(water.above(2)).is(FluidTags.WATER);
                if (deep && front) continue;
                if (world.getFluidState(water.above()).is(FluidTags.WATER)) water = water.above();
                int count = Math.min(budget - used, near ? 1 + (int)((front ? 2 : 4) * load) : 1);
                for (int i = 0; i < count; i++) {
                    double offset = (random.nextDouble() - .5) * .85;
                    double drift = random.nextDouble() * (front ? .8 : 1.4);
                    double x = pt.x + sx * offset + aft.x * drift;
                    double z = pt.z + sz * offset + aft.z * drift;
                    double spread = (.025 + .11 * load) * (front ? 1 : .7);
                    double vx = sx * spread + aft.x * .06 * load;
                    double vz = sz * spread + aft.z * .06 * load;
                    if (deep) {
                        world.addParticle(ParticleTypes.BUBBLE, x, pt.y - .35, z, vx, .02, vz);
                    } else {
                        double y = water.getY() + 1.01;
                        var particle = front || i % 3 == 0 ? ParticleTypes.SPLASH : ParticleTypes.BUBBLE_POP;
                        world.addParticle(particle, x, y, z, vx, (front ? .12 : .055) * load, vz);
                    }
                    used++;
                }
            }
        }
        return used;
    }
}
