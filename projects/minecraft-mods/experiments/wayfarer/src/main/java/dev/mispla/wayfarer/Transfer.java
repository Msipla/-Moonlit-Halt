package dev.mispla.wayfarer;

import net.minecraft.util.Mth;
import static dev.mispla.wayfarer.Hull.Mode;

/** Measured keel heights at the two latches. The same stroke runs on takeoff,
 * touchdown and a mid-stroke brake. Only the server commands the hull. */
record Transfer(double ground,double hover) {
    static final double LIFT=1.0;
    static double approach(double floor,Mode from){
        return floor+Approach.GROUND+(from==Mode.AIR?LIFT:0);
    }
    boolean rising(Shift shift){return (shift.to()==Mode.AIR)!=shift.returning();}
    double goal(Shift shift){return rising(shift)?hover:ground;}
    double position(float air){return Mth.lerp(Shift.cam(air,.51f,.90f),ground,hover);}

    // Feed the cam velocity to the existing height servo. Never ask it for
    // a point outside the cleared interval, even on an abrupt reversal.
    double command(Shift shift,float air){
        float h=.5f/shift.ticks();
        double velocity=20*(position(air+h)-position(air-h));
        return Mth.clamp(position(air)+(rising(shift)?velocity:-velocity)/Drive.HEAVE,ground,hover);
    }
    boolean waitForHull(Shift shift,float air,double y,double speed){
        // A foot may not fold under load. On descent keep the rotors engaged
        // until the suspension is carrying the hull, even on a slow server.
        if(rising(shift)&&air>=.66f&&air<.99f)
            return y<ground+Math.min(.49,(hover-ground)*.50);
        if(rising(shift)?air<.99f:air>.56f)return false;
        return Math.abs(y-goal(shift))>.018 || Math.abs(speed)>.055;
    }
}
