package dev.mispla.wayfarer;

/** Exact first-order response in degrees per game tick. A reversal spins down
 *  through zero; multiple renders in one tick do not accelerate the shaft. */
final class Shaft {
    private double previous = Double.NaN, angle, rate;

    float angle(){return (float)angle;}

    float advance(double now, double velocity) {
        if (!Double.isFinite(now) || now <= previous) return (float)angle;
        double dt = Double.isFinite(previous) ? Math.min(3, now - previous) : 0;
        previous = now;
        double speed = Math.abs(velocity);
        double target = speed < .12 ? 0 : Math.copySign(Math.min(22, 2.5 + 2.75 * speed), velocity);
        double tau = target == 0 ? 5.5 : 3.25;
        double decay = Math.exp(-dt / tau);
        angle = (angle + target * dt + (rate - target) * tau * (1 - decay)) % 360;
        rate = target + (rate - target) * decay;
        return (float)angle;
    }
}
