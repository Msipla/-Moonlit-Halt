package dev.mispla.wayfarer;

import static dev.mispla.wayfarer.Hull.Mode;

/** One set of cams drives the blueprint, the exterior and the reverse stroke. */
record RigMotion(Shift.Rig arm,float stowed,float reach,float height,float fan,float clutch){
    static RigMotion sample(Mode locked,Shift shift,float t){
        var arm=shift==null?Shift.Rig.locked(locked):Shift.Rig.sample(shift,t);
        float belt=shift==null?(locked==Mode.LAND?0:1):Track.stow(shift,t);
        float unfold=shift==null?(locked==Mode.AIR?1:0):
            shift.to()==Mode.AIR?t:shift.from()==Mode.AIR?1-t:0;
        // Move the folded crown clear of the window first. Feather the blades
        // before retracting, so their tips never pass through the side wall.
        float reach=1.04f+1.39f*Shift.cam(unfold,.045f,.46f);
        float height=.50f+1.07f*Shift.cam(unfold,.25f,.69f);
        float fan=Shift.cam(unfold,.47f,.86f);
        return new RigMotion(arm,belt,reach,height,fan,Shift.cam(unfold,.81f,.99f));
    }
}
