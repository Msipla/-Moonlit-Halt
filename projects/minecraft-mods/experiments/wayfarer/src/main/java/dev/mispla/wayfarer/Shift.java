package dev.mispla.wayfarer;

import dev.mispla.wayfarer.Hull.Mode;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;

/** The server keeps the last locked form until both latches close. The clock travels
 * with block entity updates, never with the save. Reversing retraces the same pose. */
record Shift(Mode from,Mode to,long start,boolean returning,int held) {
    Shift(Mode from,Mode to,long start,boolean returning){this(from,to,start,returning,-1);}
    // A stalled suspension sends one frozen phase and one release. In between
    // there is no speculative animation or stream of clock corrections.
    boolean paused(){return held>=0;}
    private int elapsed(long now){return paused()?held:(int)Math.max(0L,Math.min(ticks(),now-start));}
    Shift pause(long now){return new Shift(from,to,start,returning,elapsed(now));}
    Shift resume(long now){return new Shift(from,to,now-held,returning);}
    // A separate stroke for ground/air gives the lift gear its normal deployment
    // time, then the suspension time to unload. Both directions share one cam.
    boolean groundFlight(){return from==Mode.LAND&&to==Mode.AIR || from==Mode.AIR&&to==Mode.LAND;}
    int ticks(){return groundFlight()?88:52;}
    float flight(float p){return to==Mode.AIR?p:from==Mode.AIR?1-p:0;}
    float rotor(float p){
        float air=flight(p);
        return groundFlight()?Mth.clamp(air/.56f,0,1):air;
    }
    float position(double now){
        float p=Mth.clamp((float)((paused()?held:now-start)/ticks()),0,1);
        return returning?1-p:p;
    }
    boolean finished(long now){return !paused()&&(now-start>=ticks() || now<start);}
    Shift reverse(long now){
        if(returning)return this;
        return new Shift(from,to,now-ticks()+elapsed(now),true);
    }
    void write(CompoundTag t){
        t.putString("Shifting",to.name());
        t.putLong("Latch",start);
        t.putBoolean("Returning",returning);
        if(paused())t.putInt("HeldPhase",held);
    }
    static Shift read(CompoundTag t,Mode locked,Design design){
        if(!t.contains("Latch",4))return null;
        for(var m:Mode.values())if(m!=locked && design.modes.contains(m) && m.name().equals(t.getString("Shifting")))
            return new Shift(locked,m,t.getLong("Latch"),t.getBoolean("Returning"),
                t.contains("HeldPhase",3)?t.getInt("HeldPhase"):-1);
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
        float h=.5f/ticks();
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
            if(change.groundFlight()){
                float rotor=change.rotor(p);
                p=change.to==Mode.AIR?rotor:1-rotor;
            }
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
