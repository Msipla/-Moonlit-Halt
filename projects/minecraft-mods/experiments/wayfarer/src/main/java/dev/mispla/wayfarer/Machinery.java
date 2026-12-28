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
    private static Machinery engine;
    private static boolean engaged;
    private static int shiftStage;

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
            float effort=motion.load(t,drive.plan()==Design.BELUGA);
            volume=Mth.lerp(.45f,volume,.17f*effort);
            pitch=Mth.lerp(.33f,pitch,(motion.returning()?.58f:.68f)+effort*.48f);
        }
    }
    private static int lastMode=-1, retry;
    // A muted or unavailable mixer never accepts the loop. Avoid submitting it every tick.
    static boolean startLoop(boolean running, boolean audible, boolean playing) {
        if (!running || !audible || playing) {
            retry = 0;
            return false;
        }
        if (retry > 0) { retry--; return false; }
        retry = 39;
        return true;
    }

    private Machinery(){
        super(Wayfarer.ENGINE,SoundSource.BLOCKS,RandomSource.create());
        looping=true;
        relative=true;
        attenuation=Attenuation.NONE;
        volume=.01f;
    }
    public void tick(){
        if(Cockpit.ticks<=0){stop();return;}
        float speed = Math.min(1, Cockpit.speed / Hull.Mode.values()[Cockpit.mode].speed);
        float throttle = Math.abs(Cockpit.gear) * .25f;
        float load = Mth.clamp(throttle - speed, 0, 1);
        float gain = Cockpit.running ? .10f + .23f * speed + .12f * load : 0;
        // The engine picks up under load before the hull gains speed.
        float cabin = Cockpit.mode == 3 ? .57f : Cockpit.sealed ? .76f : 1;
        volume = Mth.lerp(.13f, volume, gain * cabin);
        pitch = Mth.lerp(.10f, pitch, .69f + .51f * speed + .19f * load
            + (Cockpit.mode == 2 ? .10f : Cockpit.mode == 3 ? -.06f : 0));
        if (!Cockpit.running && volume < .008f) stop();
    }
    static void update(Minecraft mc){
        if (mc.level == null || mc.player == null) {
            if (engine != null) engine.stop();
            shiftStage=0;
            engaged = false;
            lastMode = -1;
            retry = 0;
            engine = null;
            return;
        }
        if (mc.isPaused()) return;
        if (Cockpit.ticks <= 0) {
            shiftStage=0;
            engaged = false;
            lastMode = -1;
            retry = 0;
        } else {
            var sounds=mc.getSoundManager();
            var drive=ShiftDisplay.currentDrive();
            var shift=drive==null?null:drive.shift;
            int step=shift==null?0:shift.returning()?2:1;
            if(step!=shiftStage){
                if(shiftStage==0)sounds.play(new Servo(drive));
                if(step==1)mc.player.playSound(Wayfarer.CLUTCH,.34f,.77f);
                else if(step==2)mc.player.playSound(Wayfarer.BRAKE,.25f,1.22f);
                else if(shiftStage==2)mc.player.playSound(Wayfarer.CLUTCH,.36f,1.06f);
            }
            shiftStage=step;
            if (Instruments.rangBell) {
                mc.player.playSound(net.minecraft.sounds.SoundEvents.BELL_BLOCK, .23f, 1.32f);
            } else if(lastMode!=-1 && (engaged!=Cockpit.running || lastMode!=Cockpit.mode)){
                boolean start=Cockpit.running || lastMode!=Cockpit.mode;
                mc.player.playSound(start?Wayfarer.CLUTCH:Wayfarer.BRAKE,.52f,1f);
            }
            boolean audible = mc.options.getSoundSourceVolume(SoundSource.MASTER) > 0
                && mc.options.getSoundSourceVolume(SoundSource.BLOCKS) > 0;
            boolean playing = engine != null && !engine.isStopped() && sounds.isActive(engine);
            if (startLoop(Cockpit.running, audible, playing)) {
                engine = new Machinery();
                sounds.play(engine);
            }
            engaged=Cockpit.running;
            lastMode=Cockpit.mode;
        }
        if (mc.level.getGameTime() % 2 != 0) return;
        int budget = 42;
        for (var drive : Waterline.visible) {
            if (drive.isRemoved() || drive.getLevel() != mc.level) continue;
            if (Cockpit.ticks > 0 && drive.getBlockPos().equals(Cockpit.keel) && !Cockpit.running) continue;
            var ship = VSGameUtilsKt.getLoadedShipManagingPos(mc.level, drive.getBlockPos());
            if (ship == null) continue;
            var center = ship.getTransform().getPositionInWorld();
            double distance = mc.player.distanceToSqr(center.x(), center.y(), center.z());
            if (distance > 88 * 88) continue;
            budget -= wake(mc.level, drive, ship, distance < 32 * 32, budget);
            if (budget <= 0) break;
        }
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
