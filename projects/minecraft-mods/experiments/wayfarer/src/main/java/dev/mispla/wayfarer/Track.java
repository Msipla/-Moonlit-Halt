package dev.mispla.wayfarer;

/** Arc length in blocks. Going north, the lower run travels south against the deck. */
final class Track {
    static final float HALF=.98f, RADIUS=.427f, FOOT=RADIUS+.081f;
    static final double ARC=Math.PI*RADIUS, LOOP=4*HALF+2*ARC;
    static final int LINKS=28;
    record Shoe(float y,float z,float radians){}
    static Shoe at(double distance){
        double d=distance%LOOP;
        if(d<0)d+=LOOP;
        if(d<2*HALF)return new Shoe(-RADIUS,(float)d-HALF,0);
        d-=2*HALF;
        if(d<ARC)return bend(HALF,d/RADIUS);
        d-=ARC;
        if(d<2*HALF)return new Shoe(RADIUS,HALF-(float)d,(float)Math.PI);
        return bend(-HALF,Math.PI+(d-2*HALF)/RADIUS);
    }
    private static Shoe bend(float z,double a){
        return new Shoe((float)(-RADIUS*Math.cos(a)),z+(float)(RADIUS*Math.sin(a)),(float)a);
    }
    // The inside and outside belts can even run in opposite directions in a pivot.
    static double speed(double forward,double yawRate,double x){return forward+yawRate*x;}
    static float linkSpan(float half){return (float)Math.sqrt(Math.max(0,.81-half*half));}
    static float stow(Shift shift,float progress){
        if(shift==null)return 0;
        if(shift.groundFlight())return Shift.cam(shift.flight(progress),.66f,.96f);
        if(shift.from()==Hull.Mode.LAND)return Shift.cam(progress,.025f,.48f);
        if(shift.to()==Hull.Mode.LAND)return Shift.cam(1-progress,.025f,.48f);
        return 1;
    }
    static Shift.Rig foot(Shift.Rig rig,float extra){
        if(extra==0)return rig;
        float x=rig.reach(),y=rig.rise()-extra;
        return new Shift.Rig((float)Math.hypot(x,y),(float)Math.toDegrees(Math.atan2(y,x)),
            rig.yaw(),rig.pitch(),rig.fold(),rig.trim(),rig.bolt(),rig.lift());
    }
}
