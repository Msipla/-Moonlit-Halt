package dev.mispla.wayfarer;

/** Keep the two end dwells clear for the locks and rising floor. */
final class CabinMotion {
    static final int LOCK=12;
    static int duration(int travel){return 2*LOCK+12+9*travel;}
    static float fold(double elapsed,int duration){
        return SlidePlan.ease(Math.min(elapsed,duration-elapsed)/LOCK);
    }
    static float floor(double openingTime,int duration){
        return SlidePlan.ease((openingTime-duration+LOCK)/LOCK);
    }
    static float travel(double elapsed,int duration){
        return SlidePlan.ease((elapsed-LOCK)/(duration-2*LOCK));
    }
    /** A suspended bell lags the rail under acceleration, crosses the
     * vertical on braking and keeps its momentum after the latch. */
    static final class Pendulum {
        private double last=Double.NaN,x,v,angle,rate;
        void reset(){last=Double.NaN;}
        float sample(double now,float distance){
            double dt=now-last;
            if(!Double.isFinite(dt)||dt<0||dt>5||Math.abs(distance-x)>1.5){
                angle=rate=v=0;
            }else if(dt>1e-4){
                double speed=(distance-x)/dt;
                // Apply the velocity change over small steps, independent of FPS.
                int steps=(int)Math.ceil(dt*8);
                double h=dt/steps;
                double torque=(v-speed)*180/dt;
                for(int i=0;i<steps;i++){
                    rate+=(torque-.117*angle-.14*rate)*h;
                    angle+=rate*h;
                }
                v=speed;
            }else return (float)angle;
            last=now;x=distance;
            angle=Math.max(-20,Math.min(20,angle));
            return (float)angle;
        }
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
