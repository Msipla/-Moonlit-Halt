package dev.mispla.wayfarer;

import net.minecraft.util.Mth;

/** Normalised bridge orders. Positive is starboard, opposite the physics yaw axis. */
final class Telegraph {
    enum Control {
        PORT(22,"左转 15°"), STARBOARD(23,"右转 15°"), DOWN(2,"减一挡"), UP(1,"加一挡"),
        RISE(20,"上升 3 格"), DESCEND(21,"下降 3 格"), BRAKE(0,"制动驻停");
        final int order;
        final String title;
        boolean available(Hull.Mode mode){
            return this!=RISE&&this!=DESCEND || mode==Hull.Mode.AIR || mode==Hull.Mode.DIVE;
        }
        Control(int order,String title){this.order=order;this.title=title;}
    }
    // Coordinates in model pixels. The chart shelf and plinth always open the panel.
    static Control pick(double x,double y,double z){
        if(!(x>=0 && x<=16 && y>=8.5 && y<=16 && z>7 && z<=16))return null;
        if(x>=13.5){
            if(z>=11.55)return Control.BRAKE;
            return z<7.45?null:z<9.56?Control.RISE:Control.DESCEND;
        }
        if(x>=9)return x<11.25?Control.DOWN:Control.UP;
        return x<4.65?Control.PORT:Control.STARBOARD;
    }
    // Suppress vanilla's repeated use while a button is held. The brake never waits.
    static final class Contact {
        private long last=Long.MIN_VALUE;
        boolean press(Control part,long now){
            long previous=last;
            last=now;
            return part==Control.BRAKE || previous==Long.MIN_VALUE || now<previous || now-previous>5;
        }
    }
    static int wheelOrder(double offset){
        double travel=Math.abs(offset);
        if(travel<6)return -1;
        return (travel<22?22:24)+(offset>0?1:0);
    }
    static int slot(double x){return Mth.clamp((int)Math.floor((x-129)/24),0,6);}
    static int rudder(double torque){
        return (int)Math.round(Mth.clamp(-torque/.53,-1,1)*127);
    }
    static float fraction(int code){return Mth.clamp(code/127f,-1,1);}
    static float dial(float speed,Hull.Mode mode){
        return Mth.clamp(speed/mode.speed,0,1);
    }

    /** Closed-form critically damped motion. Duplicate passes at one timestamp
     * are a no-op. A different keel must never inherit the old readings. */
    static final class Motion {
        private static final class Pointer {
            double x,v;
            void advance(double goal,double dt,double tau){
                if(dt<0){x=goal;v=0;return;}
                double offset=x-goal,decay=Math.exp(-dt/tau),rate=v+offset/tau;
                x=goal+(offset+rate*dt)*decay;
                v=(v-rate*dt/tau)*decay;
            }
        }
        private final Pointer wheel=new Pointer(),lever=new Pointer(),needle=new Pointer(),card=new Pointer();
        private double last=Double.NaN;
        void reset(){last=Double.NaN;}
        void update(double now,float rudder,int gear,float speed,float bearing){
            double dt=now-last;
            if(dt==0)return;
            if(!Double.isFinite(dt)||dt<0||dt>10)dt=-1;
            last=now;
            wheel.advance(rudder*112,dt,1.08);
            lever.advance(gear,dt,.78);
            needle.advance(speed,dt,1.55);
            card.advance(dt<0?bearing:card.x+Mth.wrapDegrees(bearing-card.x),dt,.93);
        }
        float wheel(){return (float)wheel.x;}
        float lever(){return (float)lever.x;}
        float speed(){return (float)needle.x;}
        float bearing(){return (float)((card.x%360+360)%360);}
    }
}
