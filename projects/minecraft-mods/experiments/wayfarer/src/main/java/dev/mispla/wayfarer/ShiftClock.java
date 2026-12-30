package dev.mispla.wayfarer;

/** One visual time per drive for the HUD, moving plates and running gear. The
 * server exclusively decides lock, reversal, collision and save state. */
final class ShiftClock {
    private Shift last;
    private double previous, interval=.5, tick;

    float sample(Shift motion,double now){
        double dt=now-previous;
        double target=motion.position(now)*motion.ticks();
        boolean reversing=last!=null&&!last.returning()&&motion.returning()
            &&last.from()==motion.from()&&last.to()==motion.to();
        if((!motion.equals(last)&&!reversing)||Math.abs(dt)>=5||Math.abs(target-tick)>5){
            // First sighting or a long absence: don't replay unseen animation.
            interval=.5;
            tick=target;
        }else if(dt>0){
            // A single slow frame shouldn't eat the whole pivot. Carry the balance
            // over subsequent frames. At a sustained low FPS adapt to its cadence.
            int dir=motion.returning()?-1:1;
            double gap=(target-tick)*dir;
            double limit=Math.max(.72,interval*1.55);
            double step=Math.min(limit,dt+Math.max(0,gap-dt)*.25);
            tick+=dir*Math.max(0,Math.min(gap,step));
            interval+=.24*(dt-interval);
        }else if(dt<0&&motion.equals(last)){
            return (float)(tick/motion.ticks());
        }
        previous=now;
        last=motion;
        return (float)(tick/motion.ticks());
    }
}
