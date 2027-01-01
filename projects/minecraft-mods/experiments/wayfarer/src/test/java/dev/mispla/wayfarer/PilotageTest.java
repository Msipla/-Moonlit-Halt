package dev.mispla.wayfarer;

import java.util.Random;

/** Standalone Java 17 check. This models free horizontal motion, not a VS world.
 *  Compile Pilotage.java, Shaft.java and PilotageTest.java together, then run this class. */
public final class PilotageTest {
    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private record Command(double speed, double turn) {}
    private static final Command OFF = new Command(0, 0);
    private static double clamp(double n, double max) { return Math.max(-max, Math.min(max, n)); }

    // Same horizontal speed servo, acceleration cap and angular damping as Drive.
    // The integration step runs at 100 Hz, five samples per Minecraft game tick.
    private static void run(int[][] route, double speed, double yaw, int delay) {
        run(route, speed, yaw, delay, 0, 0, false);
    }

    private static void run(int[][] route, double speed, double yaw, int delay,
                            double x, double z, boolean berth) {
        var pilot = new Pilotage();
        pilot.beginLeg(berth ? 0 : Double.NaN);
        double vx = 0, vz = 0, angular = 0;
        Command[] delayLine = new Command[delay + 1];
        java.util.Arrays.fill(delayLine, OFF);
        int leg = 0;
        for (int tick = 0; tick < 18000; tick++) {
            double dx = route[leg][0] - x, dz = route[leg][1] - z;
            var step = pilot.step(dx, dz, yaw, Math.hypot(vx, vz), leg == route.length - 1, berth);
            require(step != Pilotage.Step.STALLED, "open water stall");
            if (step == Pilotage.Step.ARRIVED) {
                require(leg == route.length - 1 && pilot.distance < Pilotage.ARRIVAL, "early arrival");
                require(Math.hypot(vx, vz) < .20 && pilot.gear == 0, "arrived under way");
                // Allow for the servo coasting the rest of the way to zero.
                double error = Math.hypot(dx - vx / 3.3, dz - vz / 3.3);
                require(error < .5, "stopped in adjacent cell");
                if (berth) {
                    require(error < .12, "missed gangway " + error);
                    double angle = Math.toRadians(yaw) - angular / 6;
                    double drift = x + vx / 3.3;
                    require(pilot.astern && Math.abs(angle) < .0001, "swung across quay " + yaw);
                    require(Math.abs(drift) + Math.abs(Math.sin(angle)) * 18 < .002,
                            "bridge footprint crossed quay " + drift + " / " + yaw);
                }
                return;
            }
            if (step == Pilotage.Step.NEXT) {
                require(pilot.gear == 0 && Math.hypot(vx, vz) < .20, "pivot before settling");
                leg++;
                pilot.beginLeg();
            }
            double err = Pilotage.wrap(yaw - pilot.bearing);
            double turn = Pilotage.aligned(err, angular, berth) ? 0 : clamp(Math.toRadians(err) * 1.65, .53);
            double set = clamp(pilot.gear * speed * .25, pilot.limit);
            require(Math.abs(set) <= .75 * speed, "throttle");
            delayLine[tick % delayLine.length] = new Command(set, turn);
            var cmd = delayLine[(tick + 1) % delayLine.length];
            for (int k = 0; k < 5; k++) {
                double ax = (Math.sin(Math.toRadians(yaw)) * cmd.speed - vx) * 3.3;
                double az = (-Math.cos(Math.toRadians(yaw)) * cmd.speed - vz) * 3.3;
                double scale = .01 / Math.max(1, Math.hypot(ax, az) / 10);
                vx += ax * scale;
                vz += az * scale;
                angular += .06 * (cmd.turn - angular);
                x += vx * .01;
                z += vz * .01;
                yaw = Pilotage.wrap(yaw - Math.toDegrees(angular) * .01);
            }
        }
        throw new AssertionError("route did not finish");
    }

    private static void shaftCheck() {
        float[] reference = new float[4];
        for (int frames : new int[]{20, 30, 60, 90, 120, 144, 240}) {
            var shaft = new Shaft();
            shaft.advance(0, 0);
            int phase = 0;
            for (double velocity : new double[]{4, 0, -4, 0}) {
                float end = 0;
                for (int f = 1; f <= frames; f++) {
                    double now = phase * 20 + 20.0 * f / frames;
                    end = shaft.advance(now, velocity);
                    require(end == shaft.advance(now, velocity), "duplicate render advanced the shaft");
                    require(end == shaft.advance(now - .01, velocity), "replayed frame advanced the shaft");
                }
                if (frames == 20) reference[phase] = end;
                else require(Math.abs(end - reference[phase]) < .001, "frame-dependent shaft rate");
                phase++;
            }
        }
        require(reference[1] > reference[0] && reference[2] < reference[1], "coast or reverse");
    }

    public static void main(String[] args) {
        shaftCheck();
        require(Pilotage.wrap(-359) == 1 && Pilotage.wrap(359) == -1, "north crossing");
        var p = new Pilotage();
        p.beginLeg();
        p.step(0, 30, 0, 0, true);
        require(p.astern && p.gear == -2 && p.bearing == 0, "back out of berth");
        p.step(20, 15, 0, 0, true);
        require(p.astern && p.gear == 0, "direction not latched");
        p.beginLeg();
        for (int i = 0; i < 200; i++)
            require(p.step(0, -25, 0, 0, true) == Pilotage.Step.SAIL, "stall timeout too short");
        require(p.step(0, -25, 0, 0, true) == Pilotage.Step.STALLED, "stall timeout");
        p.beginLeg();
        require(p.step(0, -.66, 0, .45, true) == Pilotage.Step.SAIL && p.gear == 1 && p.limit <= .45, "creep to berth");
        p.beginLeg();
        require(p.step(0, -.5, 0, 2, false) == Pilotage.Step.SETTLE, "intermediate stop");
        require(p.step(0, -3, 0, 2, false) == Pilotage.Step.STALLED, "external drift");
        p.beginLeg();
        require(p.step(0, -.5, 0, 3, true) == Pilotage.Step.SETTLE, "premature log entry");
        for (int i = 0; i < 3; i++)
            require(p.step(0, -.25, 0, .12, true) == Pilotage.Step.SETTLE, "arrival debounce");
        require(p.step(0, -.2, 0, .1, true) == Pilotage.Step.ARRIVED, "stable berth");
        p.beginLeg();
        for (int i = 0; i < 4; i++) p.step(0, -.2, 0, 2, true);
        require(p.step(0, 1.4, 0, .1, true) == Pilotage.Step.STALLED, "drifted past berth");
        run(new int[][]{{0, -80}, {24, -80}, {24, -24}, {0, -24}, {0, 0}}, 6, 0, 0);
        run(new int[][]{{0, 80}}, 6, 0, 1);
        require(Pilotage.aligned(.07175, 0, false) && !Pilotage.aligned(.07175, 0, true), "berth yaw resolution");
        require(!Pilotage.aligned(0, .001, true) && Pilotage.aligned(.0005, 0, true), "berth yaw rate");
        // Whitecap's return from 88 blocks north, including command lag.
        for (int delay : new int[]{0, 1, 3})
            for (double yaw : new double[]{0, .5, -.5})
                run(new int[][]{{0, 0}}, 4, yaw, delay, .018, -88.141, true);
        int runs = 0;
        for (int delay : new int[]{0, 1, 3}) {
            var rng = new Random(55821);
            for (double speed : new double[]{3, 4, 4.5, 5, 6, 6.75, 9}) {
                for (int j = 0; j < 144; j++) {
                    int[][] points = new int[Pilotage.MAX_LEGS][2];
                    int x = 0, z = 0;
                    for (var point : points) {
                        double a = Math.toRadians(360 * rng.nextDouble());
                        int length = 5 + rng.nextInt(115);
                        point[0] = x += (int)Math.round(length * Math.sin(a));
                        point[1] = z -= (int)Math.round(length * Math.cos(a));
                    }
                    run(points, speed, j * 2.5 - 180, delay);
                    runs++;
                }
            }
        }
        System.out.println("Passed " + runs + " simulated routes and focused manoeuvres");
    }
}
