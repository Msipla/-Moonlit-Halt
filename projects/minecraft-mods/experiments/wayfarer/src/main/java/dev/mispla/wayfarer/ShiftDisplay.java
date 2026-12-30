package dev.mispla.wayfarer;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import static dev.mispla.wayfarer.Instruments.*;
import static dev.mispla.wayfarer.Hull.Mode;

/** A live mechanical diagram between the compass and the controls. No guessed start on click. */
final class ShiftDisplay {
    static Drive currentDrive(){
        var level=Minecraft.getInstance().level;
        var at=Cockpit.keel;
        return Cockpit.ticks>0 && at!=null && level!=null && level.hasChunkAt(at) &&
            level.getBlockEntity(at) instanceof Drive d?d:null;
    }
    static Shift current(){
        var drive=currentDrive();
        return drive==null?null:drive.shift;
    }
    static Approach approach(){
        var drive=currentDrive();
        return drive==null?null:drive.approach;
    }
    private static String title(Mode m){
        var d=currentDrive();
        return m==Mode.LAND&&d!=null&&d.plan()==Design.ROVER?"房车":m.title;
    }
    private static String stage(Shift shift,float progress,boolean sub){
        if(shift.returning())return "复位";
        if(progress<.11f)return "解锁";
        if(progress>.89f)return "锁定";
        if(sub)return shift.to()==Mode.DIVE?"放平侧翼":"立起侧翼";
        if(progress<.28f)return "支臂让位";
        if(progress>.81f)return "支臂就位";
        return switch(shift.to()){
            case LAND -> "放下轮组";
            case SEA -> "撑开浮筒";
            case AIR -> "翻转升力桨";
            case DIVE -> "展开潜舵";
        };
    }
    static void compact(GuiGraphics g,Shift change,float dt){
        var mc=Minecraft.getInstance();
        float t=RotorRenderer.progress(currentDrive(),change,mc.level.getGameTime()+(double)dt);
        int x=g.guiWidth()/2-82;
        g.fill(x,8,x+164,26,0xdd0b1c22);
        g.drawCenteredString(mc.font,title(change.from())+"    /    "+(change.returning()?"复位":title(change.to())),x+82,12,IVORY);
        track(g,x+3,24,158,t);
    }
    private static void track(GuiGraphics g,int x,int y,int w,float t){
        int tip=x+Math.round(t*w);
        g.fill(x,y,x+w,y+1,EDGE);
        g.fill(x,y,tip,y+1,FOAM);
        for(int i=0;i<5;i++){
            int u=x+w*i/4;
            g.fill(u-1,y-1,u+1,y+2,u<=tip?GOLD:EDGE);
        }
        g.fill(tip-1,y-2,tip+2,y+3,GOLD);
    }
    static void render(GuiGraphics g,int x,int y,Shift change,boolean sub,float dt){
        var mc=Minecraft.getInstance();
        double now=mc.level.getGameTime()+(double)dt;
        var drive=currentDrive();
        float t=change==null?1:RotorRenderer.progress(drive,change,now);
        var mode=change!=null?change.to():drive!=null?drive.form():Mode.values()[Cockpit.mode];
        var rig=change==null?Shift.Rig.locked(mode):Shift.Rig.sample(change,t);
        String phase=change==null?"已锁定":stage(change,t,sub);
        if(change!=null&&change.groundFlight()&&!change.returning()){
            boolean up=change.to()==Mode.AIR;
            float air=change.flight(t);
            boolean feet=drive!=null&&drive.rig.has(RigPlan.Kind.WALK);
            boolean duct=drive!=null&&drive.rig.has(RigPlan.Kind.DUCT);
            if(air<.07f)phase=up?"解锁":"着地锁定";
            else if(air<.44f)phase=duct?(up?"展开涵道":"收起涵道"):(up?"展开升力桨":"收起升力桨");
            else if(air<.55f)phase=up?"接合升力":"卸载升力";
            else if(air<.69f)phase=up?"托起船体":"缓冲承重";
            else if(air<.95f)phase=feet?(up?"并足收膝":"伸足迎地"):(up?"离地爬升":"缓降着陆");
            else phase=up?"悬停锁定":"解除悬停";
        }else if(change!=null&&drive!=null&&drive.rig.manual()&&!change.returning()&&t>.11&&t<.89){
            boolean lifting=change.to()==Mode.AIR;
            if((lifting||change.from()==Mode.AIR)&&drive.rig.has(RigPlan.Kind.DUCT))
                phase=lifting?(t<.35?"推出风箱":t<.66?"涵道转平":"开启百叶"):(t<.39?"合拢百叶":"收回风箱");
            else if(drive.rig.foils(change.to()))
                phase=t<.48?"转移支承":change.to()==Mode.DIVE?"展开潜舵":"放下水翼";
            else if(drive.rig.has(RigPlan.Kind.WALK)&&(change.to()==Mode.LAND||change.from()==Mode.LAND))
                phase=change.to()==Mode.LAND?"落足支承":"并足收膝";
            else if((lifting||change.from()==Mode.AIR)&&drive.rig.has(RigPlan.Kind.FAN))
                phase=lifting?(t<.46?"伸出桨座":t<.81?"张开桨叶":"接合旋翼"):(t<.53?"收拢桨叶":"收回桨座");
            else if(drive.rig.has(RigPlan.Kind.BELT)&&!drive.rig.has(RigPlan.Kind.ARM))
                phase=change.from()==Mode.LAND?"提起履带":change.to()==Mode.LAND?"放下履带":"切换传动";
        }
        Brass.chart(g,x+10,y+93,288,98);
        g.drawString(mc.font,change==null?title(mode)+"机组":title(change.from())+"  /  "+title(mode),x+18,y+100,IVORY,false);
        right(g,mc.font,phase,x+291,y+100,GOLD);
        track(g,x+20,y+184,268,t);
        g.flush();
        g.enableScissor(x+12,y+96,x+296,y+181);
        Lighting.setupFor3DItems();
        var p=g.pose();
        p.pushPose();
        // Keep one continuous camera scale across both end stops.
        p.translate(x+154,y+143,170);
        float zoom=sub?12:17;
        if(drive!=null&&drive.rig.manual()){
            long count=drive.rig.mounts().stream().map(RigPlan.Mount::kind).distinct().count();
            zoom=Math.min(zoom,51f/count);
        }
        p.scale(zoom,-zoom,zoom);
        p.mulPose(Axis.XP.rotationDegrees(24));
        p.mulPose(Axis.YP.rotationDegrees(-19));
        var out=g.bufferSource();
        if(sub){
            float opened=change==null?(mode==Mode.DIVE?1:0):mode==Mode.DIVE?t:1-t;
            for(int s=-1;s<=1;s+=2){
                p.pushPose();
                p.translate(2*s,-1,-1);
                p.mulPose(Axis.ZP.rotationDegrees(-90*s*Shift.ease(opened,.15f,.90f)));
                for(int i=0;i<3;i++)for(int j=0;j<3-i;j++)
                    RotorRenderer.part(p,out,LightTexture.FULL_BRIGHT,OverlayTexture.NO_OVERLAY,
                        i==2?Wayfarer.JET:Wayfarer.PANEL,0,i+.5f,j,1,1,1);
                p.popPose();
            }
        }else if(drive!=null&&drive.rig.manual()){
            // The small binnacle shows one working example of each installed kind.
            var shown=new java.util.LinkedHashMap<RigPlan.Kind,RigPlan.Mount>();
            for(var m:drive.rig.mounts())shown.putIfAbsent(m.kind(),m);
            var actual=RigMotion.sample(mode,change,t);
            var gear=RotorRenderer.runningGear(drive);
            var diagram=new RigRenderer(p,out,LightTexture.FULL_BRIGHT,OverlayTexture.NO_OVERLAY,true);
            diagram.walking=0;
            int i=0;
            for(var kind:shown.keySet()){
                p.pushPose();
                p.mulPose(Axis.YP.rotationDegrees(19));
                p.translate((i++-(shown.size()-1)*.5)*5.1,-.38,0);
                float scale=kind==RigPlan.Kind.BELT?1.12f:.89f;
                p.scale(scale,scale,scale);
                p.translate(kind==RigPlan.Kind.FAN?-2.7:-2,kind==RigPlan.Kind.FAN?-1.02:0,-.5);
                p.mulPose(Axis.YP.rotationDegrees(-21));
                var root=net.minecraft.core.BlockPos.ZERO;
                var face=net.minecraft.core.Direction.EAST;
                var state=Loft.material(kind.code(face));
                FurnitureRenderer.display(state,p,out,LightTexture.FULL_BRIGHT,OverlayTexture.NO_OVERLAY);
                // Block rendering can switch buffer layers.
                if(kind==RigPlan.Kind.WALK)diagram.feet=gear.pads(drive.rig.mounts().indexOf(shown.get(kind)));
                diagram.draw(new RigPlan.Mount(root,kind,face),actual,gear.angle(),0,gear.angle(),0);
                p.popPose();
            }
        }else{
            var unit=new Outrigger(p,out,LightTexture.FULL_BRIGHT,OverlayTexture.NO_OVERLAY,true);
            RotorRenderer.diagram(drive,unit,rig);
        }
        g.flush();
        p.popPose();
        g.disableScissor();
    }
}
