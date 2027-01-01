package dev.mispla.wayfarer;

import com.mojang.blaze3d.platform.Lighting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import static dev.mispla.wayfarer.Instruments.*;

/** Two deliberate gestures. The preview is local until release. Actual dial
 * positions track only the server's accepted orders, including automatic turns. */
final class BridgePanel {
    private enum Grab { RIM, RAIL }
    private Grab grab;
    private double start;
    private int form;
    private static boolean rim(double x,double y){return Math.hypot(x-66,y-134)<=27;}
    private static boolean rail(double x,double y){return x>=129&&x<297&&y>=123&&y<141;}
    boolean begin(double x,double y){
        grab=rim(x,y)?Grab.RIM:rail(x,y)?Grab.RAIL:null;
        start=x;
        form=Cockpit.mode;
        return grab!=null;
    }
    boolean dragging(){return grab!=null;}
    void cancel(){grab=null;}
    private int preview(double x,double y){
        if(form!=Cockpit.mode||x<10||x>298||y<92||y>169)return -1;
        if(grab==Grab.RIM && x<=124)return Telegraph.wheelOrder(x-start);
        if(grab==Grab.RAIL && x>=125 && y<=145)return 30+Telegraph.slot(x);
        return -1;
    }
    int release(double x,double y){
        int result=preview(x,y);
        cancel();
        return result;
    }
    private static String name(int n){return n==0?"空挡":(n>0?"前进 ":"倒退 ")+Math.abs(n)+" 挡";}
    String hint(int x,int y,boolean precise){
        if(grab==null){
            if(rim(x,y))return "按住舵轮左右拖动  ·  松开转向，回到起点取消";
            if(rail(x,y))return "沿挡槽拖动  ·  松开换挡，移出取消";
            if(!precise){
                if(x>=130&&x<296&&(x-130)%57<52&&y>=104&&y<122)
                    return name(x<182?-1:x<239?2:4)+"  ·  拖动下方挡杆可细调";
                if(x>=12&&x<121&&(x<39||x>=94)&&y>=124&&y<142)
                    return "向"+(x<39?"左":"右")+"转 15°  ·  自动回舵";
                if(Cockpit.mode>=2&&x>=129&&x<296&&(x<211||x>=214)&&y>=146&&y<164)
                    return (x<211?"下降":"上升")+" 3 格  ·  到位后保持高度";
                return null;
            }
            if(x>=129&&x<297&&(x-129)%24>=2&&(x-129)%24<23&&y>=104&&y<122)return name(Telegraph.slot(x)-2)+"  ·  点选换挡";
            if(x>=12&&x<121&&(x<39||x>=94)&&((y>=113&&y<131)||(y>=136&&y<154)))
                return "向"+(x<39?"左":"右")+"转 "+(y<131?"15°":"45°")+"  ·  自动回舵";
            if(Cockpit.mode>=2 && x>=129&&x<297 && y>=146&&y<164)
                return (x<213?"下降":"上升")+(x<171||x>=255?" 10 格":" 3 格")+"  ·  到位后保持高度";
            return null;
        }
        int choice=preview(x,y);
        if(choice<0)return "松开取消";
        if(choice>=30)return "松开切入"+name(choice-32);
        return "松开向"+(choice%2==0?"左":"右")+"转 "+(choice>=24?"45°":"15°");
    }
    void render(GuiGraphics g,int left,int top,int mx,int my,float dt){
        var mc=Minecraft.getInstance();
        var m=HelmRenderer.sample(mc.level.getGameTime()+(double)dt);
        var f=mc.font;
        int x=mx-left,y=my-top,choice=preview(x,y);
        float angle=m.wheel();
        if(grab==Grab.RIM&&choice>=0)angle+=(float)Math.max(-86,Math.min(86,(x-start)*2.6));
        Brass.chart(g,left+11,top+94,111,73);
        g.drawString(f,"左",left+22,top+100,MUTED,false);
        g.drawString(f,"右",left+103,top+100,MUTED,false);
        g.fill(left+65,top+99,left+68,top+105,GOLD);
        if(grab==Grab.RIM||rim(x,y))Brass.border(g,left+10,top+93,113,75,GOLD);
        for(int i=-6;i<=6;i++){
            double theta=i*Math.PI/12;
            int ax=left+66+(int)Math.round(Math.sin(theta)*28);
            int ay=top+134-(int)Math.round(Math.cos(theta)*28);
            g.fill(ax-1,ay-1,ax+1,ay+1,i==0?GOLD:i%3==0?BRASS:0xff4f6e6b);
        }
        g.flush();
        Lighting.setupForFlatItems();
        var p=g.pose();p.pushPose();
        p.translate(left+66,top+134,160);
        HelmRenderer.miniature(p,g.bufferSource(),angle);
        g.flush();p.popPose();
        Lighting.setupFor3DItems();
        g.drawString(f,"车钟",left+130,top+93,BRASS,false);
        right(g,f,Cockpit.running?name(Cockpit.gear):"制动驻停",left+297,top+93,Cockpit.running?FOAM:GOLD);
        int cy=top+130;
        g.fill(left+130,cy-2,left+296,cy+3,INK);
        g.fill(left+131,cy+2,left+295,cy+3,EDGE);
        for(int i=0;i<7;i++){
            int u=left+140+24*i;
            g.fill(u-1,cy-4,u+1,cy+6,i<2?ALERT:i==2?GOLD:FOAM);
            if(choice==30+i || grab==null&&rail(x,y)&&Telegraph.slot(x)==i)
                Brass.border(g,u-8,cy-6,16,13,GOLD);
        }
        int lever=left+188+Math.round(24*m.lever());
        g.fill(lever-7,cy-5,lever+7,cy+7,INK);
        g.fill(lever-6,cy-4,lever+6,cy+5,BRASS);
        g.fill(lever-4,cy-4,lever+4,cy+4,IVORY);
        g.fill(lever-1,cy-3,lever+1,cy+3,Brass.BROWN);
        if(Cockpit.mode<2){
            g.fill(left+129,top+143,left+297,top+167,INK);
            // Keep the outcome above the pointer hints until the server clears it.
            String result=Cockpit.fix.warning();
            if(!Cockpit.running && !Cockpit.deckOut() && Cockpit.fix.target()==null && !result.isEmpty()){
                g.drawString(f,fit(f,result,154),left+135,top+151,Passage.ARRIVED.equals(result)?FOAM:GOLD,false);
                return;
            }
            String caption=!Cockpit.pilot?"乘客视角":Cockpit.deckOut()?"动力锁定":Cockpit.fix.target()!=null?"自动巡航":Float.isFinite(Cockpit.course)?"定向转舵":"手动驾驶";
            String reading=Float.isFinite(Cockpit.course)?"目标 "+degrees(Cockpit.course):
                Math.abs(Cockpit.rudder)>.02f?Cockpit.rudder>0?"右舵":"左舵":"正舵";
            g.drawString(f,caption,left+135,top+151,MUTED,false);
            right(g,f,reading,left+290,top+151,FOAM);
        }
    }
}
