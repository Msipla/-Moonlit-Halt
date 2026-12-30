package dev.mispla.wayfarer;

import java.util.Map;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Matrix4f;
import static dev.mispla.wayfarer.Hull.Mode;
import static dev.mispla.wayfarer.Instruments.*;

/** Workbench rehearsal. No network messages or changes to the installed form. */
final class RigPreview {
    RigPlan plan=RigPlan.AUTO;
    RigPlan.Fault fault,installation,passage;
    private Map<BlockPos,BlockState> layout=Map.of();
    private SlidePlan saved;
    private BlockState alternative;
    private RigPlan.Fault issue(){return installation!=null?installation:fault!=null?fault:passage;}
    BlockState alternative(){return alternative;}
    BlockPos pivot(){return issue().mount().root();}
    String diagnosis(){
        if(installation!=null)return "当前装不上  ·  "+installation.message();
        if(fault!=null)return "切换受阻  ·  "+fault.message();
        if(passage!=null)return form==Mode.AIR?"收舱可飞  ·  悬停时不能推出滑舱":
            "可以定程  ·  "+form.title+"停稳后仍不能推出滑舱";
        return plan.manual()?"手装 "+plan.mounts().size()+" / 12  ·  "+form.title+"预演  ·  青框是机座":
            "自动配装  ·  装上第一座后改为手装，拆完恢复自动";
    }
    Mode form;
    private Mode source;
    private long started;
    private final Shaft blade=new Shaft();
    final Mode home;
    RigPreview(boolean aboard){
        var d=aboard?ShiftDisplay.currentDrive():null;
        home=form=source=d==null?Mode.LAND:d.form();
    }
    void target(Mode next,Map<BlockPos,BlockState> model){
        source=next==form&&form!=home?home:form;
        form=next;
        started=Util.getMillis();
        refresh(model);
    }
    void refresh(Map<BlockPos,BlockState> model){
        layout=model;
        plan=RigPlan.survey(model);
        installation=plan.inspect(model::containsKey,home,home);
        fault=source==home&&form==home?installation:plan.inspect(model::containsKey,source,form);
        passage=passage(plan,saved,form);
        alternative=turn();
    }
    void rail(SlidePlan rail){
        saved=rail;
        passage=passage(plan,rail,form);
        alternative=turn();
    }
    private static RigPlan.Fault passage(RigPlan plan,SlidePlan rail,Mode mode){
        if(rail==null||!rail.valid())return null;
        for(var mount:plan.mounts()){
            var zone=mount.space(mode,mode);
            for(var p:rail.sweep())if(zone.contains(p))
                return new RigPlan.Fault(mount,p.immutable(),"挡住滑舱");
        }
        return null;
    }
    RigPlan.Fault conflict(SlidePlan rail){return passage(plan,rail,home);}
    // Try one bearing in the draft only. Do not trade a flight obstruction
    // for a locked landing gear or a blocked room in a different mode.
    private BlockState turn(){
        var issue=issue();
        if(issue==null||issue.mount().kind()!=RigPlan.Kind.FAN||plan.mounts().size()>RigPlan.LIMIT)return null;
        var mount=issue.mount();
        var candidate=layout.get(mount.root());
        var list=new java.util.ArrayList<>(plan.mounts());
        int slot=list.indexOf(mount);
        for(int i=0;i<3;i++){
            candidate=RigSocket.turn(candidate);
            list.set(slot,RigPlan.Mount.fit(layout,mount.root(),mount.kind(),candidate.getValue(Interior.FRONT)));
            var test=new RigPlan(list);
            if(test.inspect(layout::containsKey,source,form)!=null)continue;
            boolean fits=true;
            for(var dest:Mode.values()){
                if(test.inspect(layout::containsKey,home,dest)!=null||
                    dest!=Mode.DIVE&&passage(test,saved,dest)!=null){fits=false;break;}
            }
            if(fits)return candidate;
        }
        return null;
    }
    Hull.Blueprint view(Hull.Blueprint hull){
        if(!plan.manual())return hull;
        var box=net.minecraft.world.level.levelgen.structure.BoundingBox.fromCorners(hull.low(),hull.high());
        for(var m:plan.mounts()){
            var zone=m.space(Mode.LAND,Mode.AIR);
            box.encapsulate(zone.low().below());box.encapsulate(zone.high());
        }
        return new Hull.Blueprint(hull.blocks(),new BlockPos(box.minX(),box.minY(),box.minZ()),
            new BlockPos(box.maxX(),box.maxY(),box.maxZ()));
    }
    void draw(GuiGraphics g,int cut,boolean rail){draw(g,cut,rail,null,null,1);}
    void draw(GuiGraphics g,int cut,boolean rail,Joinery play,Hull.Blueprint launching,float stroke){
        if(!plan.manual())return;
        double tick=Util.getMillis()/50.0;
        float t=Mth.clamp((float)((tick-started/50.0)/Shift.TICKS),0,1);
        var change=rail||source==form?null:new Shift(source,form,0,false);
        var mode=rail?home:form;
        var pose=RigMotion.sample(mode,change,t);
        float angle=blade.advance(tick,pose.clutch()*2.35);
        var painter=new RigRenderer(g.pose(),g.bufferSource(),LightTexture.FULL_BRIGHT,OverlayTexture.NO_OVERLAY,true);
        int count=0;
        for(var m:plan.mounts()){
            if(m.root().getY()>cut)continue;
            if(++count>RigPlan.LIMIT)break;
            var s=layout.get(m.root());
            int lamp=s!=null&&s.hasProperty(Interior.LIGHT)?s.getValue(Interior.LIGHT):0;
            g.pose().pushPose();
            if(launching!=null)Shipyard.seat(g.pose(),launching,m.root(),stroke);
            if(play==null||play.mount(g.pose(),m.root()))painter.draw(m,pose,angle,0,angle,0,0,lamp);
            g.pose().popPose();
        }
    }
    void outline(GuiGraphics g,Matrix4f frame,BlockPos at){
        for(var m:plan.mounts())if(m.root().equals(at)){
            frame(g,frame,m.space(source,form),0x995adec9);
            break;
        }
    }
    private static void frame(GuiGraphics g,Matrix4f frame,RigPlan.Zone zone,int color){
        var points=new org.joml.Vector3f[8];
        for(int i=0;i<8;i++){
            var p=frame.transformPosition((i&1)==0?zone.low().getX():zone.high().getX()+1,
                (i&2)==0?zone.low().getY()-(float)zone.below():zone.high().getY()+1,
                (i&4)==0?zone.low().getZ():zone.high().getZ()+1,new org.joml.Vector3f());
            points[i]=p;
            for(int bit=1;bit<8;bit*=2)if((i&bit)!=0)
                LoftDesk.line(g,points[i-bit],p,color);
        }
    }
    void mark(GuiGraphics g,Matrix4f frame,int cut){
        var issue=issue();
        for(var m:plan.mounts())if(m.root().getY()<=cut)
            DockView.mark(g,frame,m.root(),issue!=null&&issue.mount()==m?GOLD:FOAM);
        if(issue!=null){
            DockView.mark(g,frame,issue.cell(),ALERT);
            if(issue==passage){
                frame(g,frame,issue.mount().space(form,form),0x995adec9);
                frame(g,frame,new RigPlan.Zone(saved.at(saved.low(),true),saved.at(saved.high(),true),0),0xbff3c170);
                var a=issue.mount().root();
                var b=issue.cell();
                LoftDesk.line(g,frame.transformPosition(a.getX()+.5f,a.getY()+.5f,a.getZ()+.5f,new org.joml.Vector3f()),
                    frame.transformPosition(b.getX()+.5f,b.getY()+.5f,b.getZ()+.5f,new org.joml.Vector3f()),GOLD);
            }
        }
    }
}
