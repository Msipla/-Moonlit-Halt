package dev.mispla.wayfarer;

import org.joml.Quaterniondc;
import org.joml.Vector3d;
import org.joml.Vector3dc;

/** Response of hanging fittings to the motion of their own mounting point.
 * The controller holds the deck level. For horizontal acceleration the field
 * is a translation, a tangential term and a centripetal term. Filter those
 * four numbers once per tick, then evaluate anywhere on the vessel. */
final class CabinSway {
    private static final class Spring {
        double last,position,rate;
        void follow(double target){
            last=position;
            rate=.83*rate+.074*(target-position);
            position+=rate;
        }
        double at(float t){return last+(position-last)*t;}
        void rest(){last=position=rate=0;}
    }
    private final Spring x=new Spring(),z=new Spring(),spin=new Spring(),radial=new Spring();
    private final Vector3d velocity=new Vector3d(),acceleration=new Vector3d();
    private double pivotX,pivotZ,omega;
    private boolean primed;

    void reset(){
        x.rest();z.rest();spin.rest();radial.rest();
        primed=false;
    }

    // Difference in world space first. Differencing local velocities would
    // erase the acceleration of a steady turn. Radians and blocks per second.
    void sample(Vector3dc speed,double yawRate,Quaterniondc orientation,Vector3dc pivot){
        if(!speed.isFinite()||!Double.isFinite(yawRate)||!pivot.isFinite()){reset();return;}
        pivotX=pivot.x();
        pivotZ=pivot.z();
        if(primed){
            acceleration.set(speed).sub(velocity).mul(20);
            orientation.transformInverse(acceleration);
            // Do not fling the clapper when a packet corrects a stale position.
            if(acceleration.lengthSquared()>144)acceleration.normalize(12);
            x.follow(acceleration.x);
            z.follow(acceleration.z);
            spin.follow(Math.min(3,Math.max(-3,(yawRate-omega)*20)));
            radial.follow(yawRate*yawRate);
        }
        velocity.set(speed);
        omega=yawRate;
        primed=true;
    }
    float pitch(double u,double v,float t){
        return limit(z.at(t)-spin.at(t)*(u-pivotX)-radial.at(t)*(v-pivotZ));
    }
    float roll(double u,double v,float t){
        return -limit(x.at(t)+spin.at(t)*(v-pivotZ)-radial.at(t)*(u-pivotX));
    }
    private static float limit(double force){
        return (float)(23*Math.tanh(force*.227));
    }
}
