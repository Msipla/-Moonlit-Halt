package dev.mispla.wayfarer;

import static dev.mispla.wayfarer.Hull.Mode;

/** One set of cams drives the blueprint, the exterior and the reverse stroke. */
record RigMotion(Shift.Rig arm,float stowed,float reach,float height,float fan,float clutch,float air,float sea,float dive){
    // Peak work, not a sum per socket: fitting a second identical drive should
    // not double the cabin volume. Use the same cam derivatives on the way back.
    static float work(RigPlan plan,Shift shift,float t){
        float half=.5f/Shift.TICKS;
        var start=sample(shift.from(),shift,t-half);
        var end=sample(shift.from(),shift,t+half);
        float peak=0;
        for(var mount:plan.mounts()){
            var a=start.linked(mount.link());var b=end.linked(mount.link());
            float effort=switch(mount.kind()){
                case ARM -> shift.load(t,false);
                case BELT -> 12*Math.abs(a.stowed-b.stowed);
                case WALK -> 9*Math.abs(a.stowed-b.stowed);
                case FOIL -> 8*Math.abs(a.floatArm()-b.floatArm())+9*Math.abs(a.sword()-b.sword())+
                    6*Math.abs(a.plane()-b.plane());
                case DUCT -> 7*Math.abs(a.tray()-b.tray())+8*Math.abs(a.tilt()-b.tilt())+
                    4*Math.abs(a.louvre()-b.louvre());
                case FAN -> 8*Math.abs(a.reach-b.reach)+5*Math.abs(a.height-b.height)+
                    10*Math.abs(a.fan-b.fan)+4*Math.abs(a.clutch-b.clutch);
            };
            peak=Math.max(peak,effort);
        }
        return Math.min(1,peak);
    }
    // A copper heel takes three sliding box sections. The inner blade
    // spars only unnest once the knuckle has straightened above the roofline.
    float boom(){return (reach-1.04f)*(2.04f/1.39f);}
    float spar(){return .56f*Shift.cam(fan,.67f,1);}
    static float rootAngle(float fan){return 77*(1-fan);}
    static float elbowAngle(float fan){return 20*(1-Shift.cam(fan,0,.70f));}
    float tray(){return Shift.cam(air,.04f,.43f);}
    float tilt(){return Shift.cam(air,.32f,.68f);}
    float louvre(){return Shift.cam(air,.60f,.83f);}
    RigMotion linked(RigPlan.Link link){
        return link==RigPlan.Link.BOTH?this:new RigMotion(arm,stowed,reach,height,fan,clutch,air,
            link.sea()?sea:0,link.dive()?dive:0);
    }
    float floatArm(){return Shift.cam(sea+dive,.08f,.56f);}
    float sword(){return Shift.cam(sea,.57f,.91f);}
    float plane(){return Shift.cam(dive,.55f,.91f);}
    static RigMotion sample(Mode locked,Shift shift,float t){
        var arm=shift==null?Shift.Rig.locked(locked):Shift.Rig.sample(shift,t);
        float belt=shift==null?(locked==Mode.LAND?0:1):Track.stow(shift,t);
        float unfold=shift==null?(locked==Mode.AIR?1:0):
            shift.to()==Mode.AIR?t:shift.from()==Mode.AIR?1-t:0;
        // Move the folded crown clear of the window first. Feather the blades
        // before retracting, so their tips never pass through the side wall.
        float reach=1.04f+1.39f*Shift.cam(unfold,.045f,.46f);
        float height=.50f+1.07f*Shift.cam(unfold,.25f,.69f);
        float fan=Shift.cam(unfold,.46f,.79f);
        float sea=phase(locked,shift,t,Mode.SEA),dive=phase(locked,shift,t,Mode.DIVE);
        return new RigMotion(arm,belt,reach,height,fan,Shift.cam(unfold,.80f,.975f),unfold,sea,dive);
    }
    private static float phase(Mode locked,Shift shift,float t,Mode form){
        return shift==null?(locked==form?1:0):shift.to()==form?t:shift.from()==form?1-t:0;
    }
}
