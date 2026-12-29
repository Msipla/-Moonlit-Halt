package dev.mispla.wayfarer;

/** Travel is measured in ticks, the fittings in model pixels. The rail cannot
 * start until the table has folded and cannot unlock before the carriage stops. */
final class CabinMotion {
    static final int LOCK=12;
    static int duration(int travel){return 2*LOCK+12+9*travel;}
    static float fold(double elapsed,int duration){
        return SlidePlan.ease(Math.min(elapsed,duration-elapsed)/LOCK);
    }
    static float travel(double elapsed,int duration){
        return SlidePlan.ease((elapsed-LOCK)/(duration-2*LOCK));
    }
    record Jack(double endY,double endZ,float angle) {
        double length(){return Math.hypot(endY-1.25,endZ-5);}
    }
    static Jack jack(float degrees){
        double a=Math.toRadians(degrees);
        double y=9.5+6.5*Math.sin(a)-.75*Math.cos(a);
        double z=6+6.5*Math.cos(a)+.75*Math.sin(a);
        return new Jack(y,z,(float)Math.toDegrees(Math.atan2(y-1.25,z-5)));
    }
}
