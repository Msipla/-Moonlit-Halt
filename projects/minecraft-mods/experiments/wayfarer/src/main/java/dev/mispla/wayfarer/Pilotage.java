package dev.mispla.wayfarer;

/** Horizontal commands only. No game objects, clock, world access or forces here. */
final class Pilotage {
    enum Step { SAIL, SETTLE, NEXT, ARRIVED, STALLED }

    static final int MAX_LEGS = 6;
    // A turn can tolerate a wider circle. At the destination leave braking
    // room inside the actual chart cell, so the log and HUD agree on the berth.
    static final double ARRIVAL = .42;
    private static final double WAYPOINT = .85;
    // The last .45 blocks/s coast about .14 blocks at the 3.3 braking gain.
    private static final double BERTH_BRAKE = .16;
    static double radius(boolean last) { return last ? ARRIVAL : WAYPOINT; }
    static final double LOCAL = 140;
    static final double LIMIT = 2048;
    private double best, berthHeading = Double.NaN;
    private int stalled, settle;
    double distance, bearing, limit;
    int gear;
    boolean astern;

    void beginLeg() { beginLeg(Double.NaN); }

    void beginLeg(double preferredHeading) {
        berthHeading = preferredHeading;
        best = Double.POSITIVE_INFINITY;
        stalled = settle = gear = 0;
        limit = 0;
        astern = false;
    }

    static double wrap(double degrees) {
        return degrees - 360 * Math.floor((degrees + 180) / 360);
    }

    // At a gangway 18 blocks aft, even 0.07 degrees leaves 0.022 blocks
    // of sideways swing. Allow fine corrections only on a saved sea return.
    static boolean aligned(double error, double yawRate, boolean precise) {
        return Math.abs(error) < (precise ? .001 : .15) && Math.abs(yawRate) < (precise ? .0001 : .018);
    }

    static double azimuth(double dx, double dz) {
        return (Math.toDegrees(Math.atan2(dx, -dz)) + 360) % 360;
    }

    // Commit to a direction for the whole leg. A ship backing out of a
    // berth must not flip its bow at the first small cross-track error.
    Step step(double dx, double dz, double yaw, double speed, boolean last) {
        return step(dx, dz, yaw, speed, last, false);
    }

    Step step(double dx, double dz, double yaw, double speed, boolean last, boolean preciseBerth) {
        distance = Math.hypot(dx, dz);
        gear = 0;
        limit = 0;
        bearing = yaw;
        double brake = last && preciseBerth ? BERTH_BRAKE : radius(last);
        if (settle > 0 || distance < brake || (speed > 1 && distance < WAYPOINT)) {
            // Cut thrust, let VS damp the old velocity, then choose the next
            // bearing from the actual stop. Never pivot through a berth at speed.
            if (++settle > 40 || distance > 2) return Step.STALLED;
            if (settle >= 5 && speed < .20) {
                if (!last) return Step.NEXT;
                // Crossing the arrival circle at speed is not a successful docking.
                return distance < ARRIVAL ? Step.ARRIVED : Step.STALLED;
            }
            return Step.SETTLE;
        }
        bearing = azimuth(dx, dz);
        if (best == Double.POSITIVE_INFINITY) {
            astern = Math.abs(wrap(bearing - yaw)) > 145;
            // Only a near-collinear final approach gets a preferred end. Turn in
            // open water at the waypoint, never spin the hull against the dock.
            if (last && distance <= LOCAL && Double.isFinite(berthHeading)) {
                double angle = Math.abs(wrap(bearing - berthHeading));
                if (angle <= 20 || angle >= 160) astern = angle >= 160;
            }
        }
        if (astern) bearing = (bearing + 180) % 360;
        // Keep the last metres of a straight return parallel to the dock.
        // A small cross-track error should not swing the ends of a long hull.
        if (last && preciseBerth && distance < 4 && Math.abs(wrap(bearing - berthHeading)) < 10
                && Math.abs(Math.sin(Math.toRadians(bearing - berthHeading)) * distance) < .08)
            bearing = berthHeading;
        if (distance < best - .25) {
            best = distance;
            stalled = 0;
        }
        if (++stalled > 200) return Step.STALLED;
        double error = Math.abs(wrap(bearing - yaw));
        if (error < 12) {
            gear = distance > 24 ? 3 : distance > 9 ? 2 : 1;
            if (astern) gear = -Math.min(2, gear);
            // Ease into the new heading even at full throttle in flight.
            limit = Math.max(.45, distance * .55) * Math.min(1, (12 - error) / 7);
        }
        return Step.SAIL;
    }
}
