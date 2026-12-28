package dev.mispla.wayfarer;

import dev.mispla.wayfarer.Hull.Mode;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;

/** The server keeps the last locked form until both latches close. The clock travels
 * with block entity updates, never with the save. Reversing retraces the same pose. */
record Shift(Mode from,Mode to,long start,boolean returning) {
    static final int TICKS=40;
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
    /** The old tool folds into its hub, then the shoulder slews and the new tool opens. */
    record Rig(float reach,float rise,float tilt,float wheel,float floatBox,float wing,float plane) {
        static Rig locked(Mode m){
            return switch(m){
                case LAND -> new Rig(1.31f,-.92f,0,1,0,0,0);
                case SEA -> new Rig(1.89f,-.22f,0,0,1,0,0);
                case AIR -> new Rig(3.48f,.84f,90,0,0,1,0);
                case DIVE -> new Rig(1.13f,.07f,0,0,0,0,1);
            };
        }
        static Rig sample(Shift change,float p){
            var a=locked(change.from);var b=locked(change.to);
            float travel=ease(p,.16f,.78f),hinge=ease(p,.24f,.71f);
            float f=1-ease(p,.03f,.36f),g=ease(p,.54f,.94f);
            return new Rig(Mth.lerp(travel,a.reach,b.reach),Mth.lerp(travel,a.rise,b.rise),
                Mth.lerp(hinge,a.tilt,b.tilt),a.wheel*f+b.wheel*g,a.floatBox*f+b.floatBox*g,
                a.wing*f+b.wing*g,a.plane*f+b.plane*g);
        }
    }
}
