package dev.mispla.wayfarer;

import net.minecraft.util.Mth;

/** One moving paper strip per occupied base, independent of visible instruments.
 * Samples are client ticks, not render callbacks or packet arrival counts. */
final class RunLog {
    static final int WINDOW=200;
    private final float[] strip=new float[WINDOW+2];
    private int head,tail,feed;
    private boolean moving,writing;
    private float peak,dial,angle,rpm,oldAngle,oldEffort,effort,loss,flow;
    private int hold;
    private float lift;
    private boolean strike;
    static int encode(double speed){return (int)Math.round(Mth.clamp(speed,-12.7,12.7)*10);}
    static float decode(byte b){return b*.1f;}
    void reset(){
        java.util.Arrays.fill(strip,0);
        head=tail=feed=hold=0;
        peak=dial=angle=rpm=oldAngle=oldEffort=effort=loss=flow=lift=0;
        moving=writing=strike=false;
    }

    void tick(Hull.Mode form,boolean active,float speed,float ahead,float request,float turn,float vertical){
        speed=active?Math.max(0,speed):0;
        if(!active)ahead=request=turn=0;
        float horizontal=Math.abs(ahead);
        lift=active&&(form==Hull.Mode.AIR||form==Hull.Mode.DIVE)?vertical:0;
        float heave=Math.abs(lift);
        float demand=Math.abs(request)/form.speed;
        float mismatch=Math.abs(request-ahead);
        boolean opposing=ahead*request<0;
        float retarding=opposing?horizontal:horizontal-Math.abs(request);
        boolean braking=active && retarding>.32f;
        // One detent per brake application, with hysteresis for pilot corrections.
        strike=braking && retarding>.8f && hold==0;
        if(strike)hold=12;
        if(hold>0 && !braking)hold--;
        loss=Mth.lerp(.29f,loss,braking?Math.min(1,retarding/2):0);
        float rise=heave<.58f?0:Math.min(1,heave*.32f);
        float pull=braking?0:Math.min(1,mismatch*.43f);
        float power=Math.max(Math.abs(turn)*.49f,Math.max(rise,.65f*demand+.35f*pull));
        oldEffort=effort;
        effort=Mth.lerp(power>effort?.48f:.17f,effort,power);
        flow=Mth.lerp(.21f,flow,Math.min(1,speed/form.speed));
        float desired=active?2.2f+power*13+flow*3:0;
        rpm=Mth.lerp(desired>rpm?.23f:.105f,rpm,desired);
        if(rpm<.035f)rpm=0;
        oldAngle=angle;
        angle+=rpm;
        if(angle>=360){angle-=360;oldAngle-=360;}
        if(active)tail=20;
        writing=tail>0;
        if(active && !moving)peak=0;
        moving=active;
        peak=Math.max(peak,speed);
        dial=Mth.lerp(.33f,dial,speed);
        if(dial<.006f)dial=0;
        if(writing){
            if(!active)tail--;
            head=(head+1)%strip.length;
            strip[head]=dial;
            feed=(feed+1)%WINDOW;
        }
    }

    float lift(){return lift;}
    float peak(){return peak;}
    float effort(){return effort;}
    float effort(float dt){return Mth.clamp(Mth.lerp(dt,oldEffort,effort),0,1);}
    float loss(){return loss;}
    float flow(){return flow;}
    float rpm(){return rpm;}
    boolean strike(){return strike;}
    float rotation(float dt){return Mth.lerp(dt,oldAngle,angle);}
    float feed(float dt){return (feed+(writing?dt-1:0))/WINDOW;}
    float sample(int age,float dt){
        int i=(head-age+strip.length)%strip.length;
        return Mth.lerp(writing?dt:1,strip[i==0?strip.length-1:i-1],strip[i]);
    }
    static final float CRANK=.94f, ROD=2.81f;
    static float extension(float x){return (float)Math.sqrt(ROD*ROD-x*x);}
}
