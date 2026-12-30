package dev.mispla.wayfarer;

import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Block;
import static dev.mispla.wayfarer.Instruments.*;

/** Read-only engine room. The lever and gauge use the same motion sample. */
final class EnginePanel {
    private int selected;

    private static void disc(GuiGraphics g,int x,int y,int radius,int colour){
        for(int n=-radius;n<=radius;n++){
            int half=(int)Math.sqrt(radius*radius-n*n);
            g.fill(x-half,y+n,x+half+1,y+n+1,colour);
        }
    }
    private static void dial(GuiGraphics g,int x,int y,float dt){
        var f=Minecraft.getInstance().font;
        var log=Cockpit.log;
        boolean braking=log.loss()>.15f;
        disc(g,x,y+1,39,0xff081316);
        disc(g,x,y,38,Brass.LINE);
        disc(g,x,y-1,37,BRASS);
        disc(g,x,y,36,0xff193638);
        disc(g,x,y,33,INK);
        var pose=g.pose();
        pose.pushPose();
        pose.translate(x+.5f,y+.5f,0);
        for(int i=0;i<=24;i++){
            pose.pushPose();
            pose.mulPose(Axis.ZP.rotationDegrees(-120+i*10));
            boolean major=i%4==0;
            g.fill(-1,-32,major?1:0,major?-25:-29,i>=21?GOLD:major?FOAM:MUTED);
            pose.popPose();
        }
        pose.mulPose(Axis.ZP.rotationDegrees(-120+240*log.effort(dt)));
        g.fill(-1,-29,1,8,0xffff8251);
        g.fill(-2,6,2,11,BRASS);
        pose.popPose();
        disc(g,x,y,4,Brass.LINE);
        disc(g,x,y-1,3,GOLD);
        g.fill(x-1,y-1,x+2,y+1,INK);
        String text=braking?"制动":Cockpit.running?"负荷":"驻停";
        g.drawString(f,text,x-f.width(text)/2,y+17,braking?ALERT:IVORY,false);
    }

    // Mirror the recorder strip in the spare space beside a small installation.
    // One horizontal division per second. Do not advance it when the paper stops.
    private static void trace(GuiGraphics g,int x,int y,float dt,float full){
        int w=80;
        g.fill(x-1,y-1,x+w+2,y+21,INK);
        for(int u=0;u<=w;u+=8)g.fill(x+u,y,x+u+1,y+20,EDGE);
        g.fill(x,y+10,x+w,y+11,EDGE);
        int last=0;
        for(int u=0;u<=w;u++){
            int age=(w-u)*RunLog.WINDOW/w;
            float speed=Cockpit.log.sample(age,dt);
            int v=y+18-Math.round(16*Math.min(1,speed/full));
            if(u==0)last=v;
            g.fill(x+u,Math.min(last,v),x+u+1,Math.max(last,v)+1,FOAM);
            last=v;
        }
        g.fill(x+w-1,last-1,x+w+2,last+2,GOLD);
    }

    private static String position(BlockPos p){
        int x=p.getX(),z=p.getZ(),h=p.getY();
        return (x==0?"中线":(x<0?"左":"右")+Math.abs(x))+"  "+
            (z==0?"居中":(z<0?"前":"后")+Math.abs(z))+"  "+(h==0?"同层":(h<0?"下":"上")+Math.abs(h));
    }

    private static String condition(Drive d,int slot,Block block){
        if(block==Wayfarer.SOLAR)return d.light(slot).label;
        if(block==Wayfarer.STEAM)return Cockpit.running&&Cockpit.power.takeoff(Cockpit.gear)>1?
            "低挡牵引增强":"低挡助力";
        return "巡航动力";
    }

    private static final int PAGE=16;
    boolean scroll(double delta){
        var d=ShiftDisplay.currentDrive();
        if(d==null||d.motors.size()<=PAGE)return false;
        int page=Mth.clamp(selected/PAGE+(delta<0?1:-1),0,(d.motors.size()-1)/PAGE);
        selected=page*PAGE;
        return true;
    }
    void draw(GuiGraphics g,int x,int y,int mx,int my,float dt,Design design){
        var mc=Minecraft.getInstance();
        var f=mc.font;
        var d=ShiftDisplay.currentDrive();
        var source=Cockpit.power;
        boolean custom=design==Design.CUSTOM;
        var mode=Hull.Mode.values()[Cockpit.mode];
        Brass.chart(g,x+10,y+93,288,98);
        dial(g,x+58,y+142,dt);
        int left=x+107,top=y+115;
        g.fill(left-4,y+99,x+294,y+187,0xaf0c191d);
        String title=source.count()==0?"动力中断":source.steam()?(source.solar()?"混合动力":"蒸汽动力"):
            source.solar()?"日光动力":custom?"巡航动力":"内置动力";
        g.drawString(f,title,left,y+102,IVORY,false);
        int gear=Cockpit.gear;
        String detent=gear==0?"空挡":gear<0?"倒挡 "+(-gear):"前进 "+gear;
        g.drawString(f,detent,left+63,y+102,GOLD,false);
        right(g,f,"动力上限 "+source.percent(mode)+"%",x+289,y+102,source.percent(mode)<100?GOLD:FOAM);
        int n=d==null?0:d.motors.size();
        if(selected>=n)selected=0;
        if(n==0){
            g.fill(left,top,x+289,top+1,EDGE);
            String[] help=d==null?new String[]{"等待龙骨同步","",""}:custom?
                new String[]{"未登记机组","连入推进器、蒸汽机或日光电机","停稳后在舵台选择「基地整备」"}:
                new String[]{"内置机组已接通，可直接出发","可加装蒸汽机、日光电机","停稳后空手右击机组接入"};
            for(int i=0;i<3;i++)g.drawString(f,help[i],left,y+124+i*21,i==0?FOAM:IVORY,false);
            return;
        }
        int first=selected/PAGE*PAGE,end=Math.min(n,first+PAGE);
        for(int i=first;i<end;i++){
            int u=left+i%8*23,v=top+(i-first)/8*22;
            if(mx>=u && mx<u+21 && my>=v && my<v+21)selected=i;
        }
        String detail="",location="";
        int colour=MUTED;
        for(int i=first;i<end;i++){
            var offset=d.motors.get(i);
            var pos=d.getBlockPos().offset(offset);
            var block=mc.level.hasChunkAt(pos)?mc.level.getBlockState(pos).getBlock():null;
            boolean mounted=block instanceof Engine || custom && block==Wayfarer.MOTOR;
            int u=left+i%8*23,v=top+(i-first)/8*22;
            int lamp=block==null?MUTED:!mounted?(source.count()==0?ALERT:0xff96a8a6):block==Wayfarer.SOLAR&&!d.sunlit(i)?GOLD:FOAM;
            g.fill(u,v,u+21,v+21,selected==i?0xff355252:INK);
            Brass.border(g,u,v,21,21,selected==i?GOLD:EDGE);
            if(mounted)g.renderItem(block.asItem().getDefaultInstance(),u+2,v+1);
            else g.drawString(f,block==null?"?":"×",u+7,v+5,lamp,false);
            g.fill(u+6,v+17,u+15,v+19,lamp);
            if(selected==i){
                detail=block==null?"等待区块加载":!mounted?custom?"空机位 · 补装或重新整备":"已拆除 · 可原位重装":
                    block.getName().getString()+"  ·  "+condition(d,i,block);
                colour=lamp;
                location=(n>PAGE?"滚轮 "+(selected+1)+"/"+n+"  ":n>8?"机位 "+(selected+1)+"     ":"")+"距龙骨   "+position(offset);
            }
        }
        if(n<=4)trace(g,left+99,top,dt,mode.speed);
        if(n<=8){
            String line=source.count()==0?"请补装机组":source.quiet(Cockpit.gear)?"低噪运行":
                source.steam()&&source.takeoff(Cockpit.gear)>1?"蒸汽助力":"正常运行";
            if(!Cockpit.running && source.count()>0)line="待命";
            g.drawString(f,"机位 "+(selected+1)+" / "+n,left,y+143,MUTED,false);
            if(n<=4)g.drawString(f,"速度 10s",left+73,y+143,MUTED,false);
            right(g,f,line,x+289,y+143,source.count()==0?ALERT:IVORY);
        }
        g.fill(left,y+159,x+289,y+160,EDGE);
        g.drawString(f,fit(f,detail,181),left,y+163,colour,false);
        g.drawString(f,fit(f,location,181),left,y+177,MUTED,false);
    }
}
