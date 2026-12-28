package dev.mispla.wayfarer;

import dev.mispla.wayfarer.Hull.Mode;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;

/** The server keeps the last locked form until both latches close. The clock travels
 * with block entity updates, never with the save. Reversing retraces the same pose. */
record Shift(Mode from,Mode to,long start,boolean returning) {
    static final int TICKS=52;
    float position(double now){
        float p=Mth.clamp((float)((now-start)/TICKS),0,1);
        return returning?1-p:p;
    }
    boolean finished(long now){return now-start>=TICKS || now<start;}
    Shift reverse(long now){
        if(returning)return this;
        return new Shift(from,to,now-TICKS+Math.max(0L,Math.min(TICKS,now-start)),true);
    }
    void write(CompoundTag t){
        t.putString("Shifting",to.name());
        t.putLong("Latch",start);
        t.putBoolean("Returning",returning);
    }
    static Shift read(CompoundTag t,Mode locked,Design design){
        if(!t.contains("Latch",4))return null;
        for(var m:Mode.values())if(m!=locked && design.modes.contains(m) && m.name().equals(t.getString("Shifting")))
            return new Shift(locked,m,t.getLong("Latch"),t.getBoolean("Returning"));
        return null;
    }
    static float ease(float v,float a,float b){
        float t=Mth.clamp((v-a)/(b-a),0,1);
        return t*t*(3-2*t);
    }
    // Quintic cam profile. Zero velocity and acceleration at either limit.
    static float cam(float t,float begin,float end){
        float u=Mth.clamp((t-begin)/(end-begin),0,1);
        return u*u*u*(10+u*(6*u-15));
    }
    // Per-tick displacement controls the servo, even when the stroke runs backwards.
    float load(float fraction,boolean sub){
        float h=.5f/TICKS;
        if(sub)return Math.min(1,24*(ease(fraction+h,.15f,.90f)-ease(fraction-h,.15f,.90f)));
        var a=Rig.sample(this,fraction-h);
        var b=Rig.sample(this,fraction+h);
        float swing=Math.abs(a.shoulder-b.shoulder)+Math.abs(a.yaw-b.yaw)+Math.abs(a.pitch-b.pitch);
        float shell=Math.abs(a.fold-b.fold)+Math.abs(a.trim-b.trim);
        return Math.min(1,Math.abs(a.length-b.length)*5+swing*.065f+shell*.08f);
    }
    /** Angles in degrees. The arm length measures pin to pin, never a scale factor.
     * Both ends of every strut can be reconstructed from this one pose. */
    record Rig(float length,float shoulder,float yaw,float pitch,float fold,float trim,float bolt,float lift) {
        static Rig locked(Mode m){
            return switch(m){
                case LAND -> new Rig(1.56f,-35,90,0,73,0,0,0);
                case SEA -> new Rig(2.43f,-13,0,0,-38,0,0,0);
                case AIR -> new Rig(3.06f,14,0,90,0,0,0,1);
                case DIVE -> new Rig(1.97f,6,0,18,7,22,0,0);
            };
        }
        float reach(){return length*Mth.cos(shoulder*Mth.DEG_TO_RAD);}
        float rise(){return length*Mth.sin(shoulder*Mth.DEG_TO_RAD);}
        float middle(){return (length-1.10f)*.5f;}
        float ramLength(){
            return (float)Math.hypot(.94f*Mth.cos(shoulder*Mth.DEG_TO_RAD),.39f+.94f*Mth.sin(shoulder*Mth.DEG_TO_RAD));
        }
        static Rig sample(Shift change,float p){
            var a=locked(change.from);var b=locked(change.to);
            if(p<=0)return a;
            if(p>=1)return b;
            // Clear the hull before slewing. The rear gimbal always turns via the
            // propeller position, so a wheel cannot swing through the boom.
            float berth=Math.max(2.44f,Math.max(a.length,b.length));
            float extend=cam(p,.065f,.51f),seat=cam(p,.52f,.925f);
            float length=Mth.lerp(seat,Mth.lerp(extend,a.length,berth),b.length);
            float raise=a.shoulder*(1-cam(p,.11f,.51f))+b.shoulder*cam(p,.49f,.915f);
            float yaw=a.yaw*(1-cam(p,.21f,.50f))+b.yaw*cam(p,.50f,.79f);
            float pitch=a.pitch*(1-cam(p,.20f,.49f))+b.pitch*cam(p,.51f,.80f);
            float fold=Mth.lerp(cam(p,.20f,.78f),a.fold,b.fold);
            float trim=Mth.lerp(cam(p,.33f,.84f),a.trim,b.trim);
            float bolt=cam(p,0,.112f)-cam(p,.888f,1);
            float lift=a.lift*(1-cam(p,0,.26f))+b.lift*cam(p,.765f,1);
            return new Rig(length,raise,yaw,pitch,fold,trim,bolt,lift);
        }
    }
}
