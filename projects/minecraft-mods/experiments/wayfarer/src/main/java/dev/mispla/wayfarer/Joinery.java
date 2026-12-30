package dev.mispla.wayfarer;

import java.util.*;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.AbstractGlassBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import static dev.mispla.wayfarer.Instruments.*;
import static net.minecraft.world.level.block.Blocks.*;

/** Playback of an acknowledged delta. No tickets, inventory or level writes.
 * The socket and its actual articulated mount share one pivot throughout. */
final class Joinery {
    private enum Pass {
        REMOVE("起件",Wayfarer.JOIN), WOOD("合榫",Wayfarer.JOIN), GLASS("嵌窗",Wayfarer.GLAZE),
        GEAR("扣座",Wayfarer.PAWL), LIGHT("上灯",Wayfarer.PAWL);
        final String label;
        final SoundEvent sound;
        Pass(String name,SoundEvent event){label=name;sound=event;}
    }
    private record Part(BlockPos pos,BlockState from,BlockState to,Pass pass,float yaw){
        Part(BlockPos pos,BlockState from,BlockState to){
            this(pos,from,to,to.isAir()?Pass.REMOVE:to.getBlock() instanceof RigSocket?Pass.GEAR:
                to.getBlock() instanceof AbstractGlassBlock?Pass.GLASS:to.hasProperty(Interior.LIGHT)?Pass.LIGHT:Pass.WOOD,
                from.getBlock()==to.getBlock()&&to.hasProperty(Interior.FRONT)?
                Mth.wrapDegrees(to.getValue(Interior.FRONT).toYRot()-from.getValue(Interior.FRONT).toYRot()):0);
        }
        boolean swap(){return !from.isAir()&&from.getBlock()!=to.getBlock();}
        boolean lit(){return to.hasProperty(Interior.LIGHT)&&to.getValue(Interior.LIGHT)>0;}
    }
    private final List<Part> parts=new ArrayList<>();
    private final Map<BlockPos,Integer> order=new HashMap<>();
    private final Vector3f center;
    private final float yaw,pitch,extent;
    private final int duration,span,delay,hold;
    private Lamplight.Proof ignition;
    private final boolean turn;
    private final RigPreview rigs;
    private final Map<BlockPos,BlockState> model;
    private long start=-1;
    private int time,active,heard=-1,lastHit=-1000;
    private boolean released,lit;

    Joinery(Loft old,LoftDesk desk){
        rigs=desk.rigs;
        model=desk.draft.model;
        old.changes().forEach((at,to)->parts.add(new Part(at,old.original(at),to)));
        parts.sort(Comparator.comparing(Part::pass).thenComparing(Part::pos));
        Vector3f lo=new Vector3f(20),hi=new Vector3f(-20);
        for(int i=0;i<parts.size();i++){
            var at=parts.get(i).pos;
            order.put(at,i);
            var v=new Vector3f(at.getX()+.5f,at.getY()+.5f,at.getZ()+.5f);
            lo.min(v);hi.max(v);
        }
        center=new Vector3f(lo).lerp(hi,.5f);
        turn=parts.size()==1&&parts.get(0).yaw!=0;
        boolean gear=parts.stream().anyMatch(p->p.pass==Pass.GEAR);
        float u=center.x-.5f,v=center.z-.5f;
        yaw=Math.abs(u)+Math.abs(v)<.9?33:-(float)Math.atan2(u,v)*Mth.RAD_TO_DEG+19;
        pitch=gear?41:26;
        extent=Math.max(gear?5.6f:3.9f,hi.distance(lo)+3.2f);
        delay=turn?340:250;
        span=turn?1060:830;
        hold=parts.get(parts.size()-1).pass==Pass.LIGHT&&parts.get(parts.size()-1).lit()?860:350;
        duration=delay+span+(parts.size()==1?0:Math.min(1730,420+parts.size()*175))+hold;
    }
    int count(){return parts.size();}
    static float ease(float t){
        t=Mth.clamp(t,0,1);
        return t*t*(3-2*t);
    }
    static void sound(SoundEvent event,float pitch,float volume){
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(event,pitch,volume));
    }
    private float progress(int i){
        float offset=i*(duration-delay-span-(float)hold)/Math.max(1,parts.size()-1);
        return Mth.clamp((time-delay-offset)/span,0,1);
    }
    boolean tick(long now){
        if(start<0)start=now;
        time=(int)Math.min(duration,now-start);
        if(time>=duration)return false;
        while(active+1<parts.size()&&progress(active+1)>.16f&&progress(active)>.58f)active++;
        if(turn&&!released&&progress(0)>.05f){
            sound(Wayfarer.PAWL,.76f,.40f);released=true;
        }
        // Never play a backlog of sounds after a slow frame or a window drag.
        int n=heard;
        while(n+1<parts.size()&&progress(n+1)>.68f)n++;
        if(n>heard){
            var part=parts.get(n);
            if(time-lastHit>175){
                sound(part.pass.sound,part.pass==Pass.LIGHT?1.25f:1+(n%3-1)*.065f,.64f);
                lastHit=time;
            }
            heard=n;
        }
        if(!lit&&progress(parts.size()-1)>.91f&&parts.get(parts.size()-1).lit()){
            sound(Wayfarer.CHIME,1.32f,.23f);lit=true;
        }
        return true;
    }
    private static void shift(PoseStack p,BlockPos at,int sign){
        p.translate(sign*(at.getX()+.5),sign*(at.getY()+.5),sign*(at.getZ()+.5));
    }
    private void fit(PoseStack p,Part part,float step){
        if(part.yaw!=0){
            float unlock=ease(step/.21f)-ease((step-.77f)/.21f);
            p.translate(0,.34*unlock,0);
            p.mulPose(Axis.YP.rotationDegrees(part.yaw*(1-ease((step-.2f)/.57f))));
        }else if(part.swap()||part.from.isAir()){
            float enter=part.swap()?(step-.32f)/.68f:step;
            float free=1-ease(enter);
            float scale=.14f+.86f*ease(enter*1.65f);
            if(part.pass==Pass.GLASS){
                p.translate(0,free*1.40,0);
                p.mulPose(Axis.XP.rotationDegrees(12*free));
            }else if(part.pass==Pass.LIGHT||part.pass==Pass.GEAR){
                p.translate(0,free*.86,0);
                p.mulPose(Axis.YP.rotationDegrees(-65*free));
            }else{
                p.translate(free*.55,free*.64,0);
                p.mulPose(Axis.ZP.rotationDegrees(-7*free));
            }
            p.scale(scale,scale,scale);
        }
    }
    boolean mount(PoseStack p,BlockPos at){
        var i=order.get(at);
        if(i==null)return visible(at);
        var part=parts.get(i);
        float step=progress(i);
        if(step<=(part.swap()?.32f:0)&&part.from.getBlock()!=part.to.getBlock())return false;
        shift(p,at,1);fit(p,part,step);shift(p,at,-1);
        return true;
    }
    private void drawPart(GuiGraphics g,int i){
        var part=parts.get(i);
        float step=progress(i);
        var p=g.pose();
        p.pushPose();
        shift(p,part.pos,1);
        if(part.pass==Pass.GLASS&&step>0&&step<1)jig(g,step);
        var s=part.to;
        if(part.swap()&&(part.to.isAir()||step<=.32f)){
            float out=ease(step/(part.to.isAir()?1:.32f));
            s=out>.99f?Loft.EMPTY:part.from;
            p.translate(-out*.75,out*.95,0);
            p.mulPose(Axis.ZP.rotationDegrees(13*out));
            p.scale(1-out,1-out,1-out);
        }else if(step==0&&part.from.isAir())s=Loft.EMPTY;
        else{
            fit(p,part,step);
            if(s.hasProperty(Interior.LIGHT)&&step<.88f)
                s=s.setValue(Interior.LIGHT,part.from.hasProperty(Interior.LIGHT)?part.from.getValue(Interior.LIGHT):0);
            if(s.hasProperty(Furniture.FOLDED)&&step<.5f&&!part.from.isAir())s=part.from;
        }
        if(!s.isAir()){
            p.translate(-.5,-.5,-.5);
            FurnitureRenderer.display(s,0,p,g.bufferSource(),LightTexture.FULL_BRIGHT,OverlayTexture.NO_OVERLAY);
        }
        p.popPose();
    }
    // Four brass-faced corner dogs belong to the bench, not the bill of
    // materials. Close on the pane's rim, then release as it bottoms out.
    private void jig(GuiGraphics g,float step){
        var p=g.pose();
        var mesh=new RigMesh(g.bufferSource(),OverlayTexture.NO_OVERLAY);
        int lit=LightTexture.FULL_BRIGHT;
        float grip=ease(step/.27f)*ease((1-step)/.12f);
        p.pushPose();
        p.mulPose(Axis.YP.rotationDegrees(-Math.round(yaw/90)*90));
        for(int x=-1;x<=1;x+=2)for(int y=-1;y<=1;y+=2){
            float u=x*(.76f-grip*.28f),v=y*(.68f-grip*.2f),a=.54f;
            mesh.box(p.last(),DARK_PRISMARINE,lit,u,v,a,.127f*grip,.127f*grip,.095f*grip);
            mesh.box(p.last(),CUT_COPPER,lit,u-x*.164f*grip,v,a,.28f*grip,.058f*grip,.067f*grip);
            mesh.box(p.last(),CUT_COPPER,lit,u,v-y*.164f*grip,a,.058f*grip,.28f*grip,.067f*grip);
            mesh.box(p.last(),GOLD_BLOCK,lit,u,v,a+.051f,.058f*grip,.058f*grip,.033f*grip);
        }
        p.popPose();
    }
    private final Vector3f eye=new Vector3f();
    private boolean visible(BlockPos pos){
        float dx=pos.getX()+.5f-center.x,dy=pos.getY()+.5f-center.y,dz=pos.getZ()+.5f-center.z;
        // Let the pane pass the lintel. A general depth cut misses the roof
        // directly above the clamp at a low viewing angle.
        boolean overhead=dy>.55f&&dx*dx+dz*dz<2.26f;
        return !overhead&&eye.dot(dx,dy,dz)<.58f||time<65||time>duration-65;
    }
    void draw(GuiGraphics g,LoftDesk desk,DockView camera,float panX,float panY,float zoom,
              int l,int t,int r,int b){
        Brass.chart(g,l,t,r-l,b-t);
        g.flush();g.enableScissor(l,t,r,b);
        var p=g.pose();
        p.pushPose();
        float focus=ease(time/(delay+85f))*ease((duration-time)/315f);
        p.translate((l+r)*.5+panX*(1-focus),(t+b)*.5+panY*(1-focus),165);
        var hull=rigs.view(desk.bounds);
        camera.focus(p,hull,r-l,b-t,zoom,center,yaw,pitch,extent,focus);
        var m=p.last().pose();
        eye.set(m.m02(),m.m12(),m.m22()).normalize();
        m.m02(m.m02()*.065f).m12(m.m12()*.065f).m22(m.m22()*.065f).m32(165+(m.m32()-165)*.065f);
        var frame=new Matrix4f(m);
        Lighting.setupFor3DItems();
        // Lift the foreground clear, like the lid of a sectional model.
        float lift=ease((time-65)/205f)*ease((duration-time-65)/205f);
        for(var e:model.entrySet()){
            var pos=e.getKey();
            if(order.containsKey(pos))continue;
            boolean front=!visible(pos);
            if(front&&lift>=1)continue;
            p.pushPose();
            p.translate(pos.getX(),pos.getY()+(front?lift*extent*2:0),pos.getZ());
            FurnitureRenderer.display(e.getValue(),0,p,g.bufferSource(),LightTexture.pack(9,10),OverlayTexture.NO_OVERLAY);
            p.popPose();
        }
        for(int i=0;i<parts.size();i++)drawPart(g,i);
        rigs.draw(g,hull.high().getY(),true,this,null,1);
        g.flush();p.popPose();
        if(lit&&hold>350&&lift==1){
            if(ignition==null){
                var cutaway=new HashMap<>(model);
                cutaway.keySet().removeIf(at->!order.containsKey(at)&&!visible(at));
                ignition=new Lamplight.Proof(cutaway,order.keySet(),hull.high().getY(),true);
            }
            ignition.draw(frame,ease((time-duration+hold+60)/200f)*ease((duration-time-270)/160f));
        }
        var part=parts.get(active);
        p.pushPose();p.translate(0,0,390);
        if(focus>.65f){
            if(turn)arc(g,frame,part,progress(active));
            else DockView.mark(g,frame,part.pos,progress(active)>.88f?FOAM:GOLD);
        }
        g.flush();p.popPose();g.disableScissor();
        float step=progress(active);
        String label=turn?step<.2?"开锁":step<.77?"转向":"扣紧":part.pass.label;
        if(time>duration-360)label="复测完成";
        desk.text(g,"建造台   /   "+label+"   "+(active+1)+"  /  "+count(),l-5,t-19,r-l-94,GOLD);
        String item=(part.to.isAir()?part.from:part.to).getBlock().getName().getString();
        desk.text(g,item+"    "+part.pos.toShortString(),l,b+10,r-l-72,IVORY);
        g.fill(l,b+27,r,b+29,EDGE);
        int end=l+(r-l)*time/duration;
        g.fill(l,b+27,end,b+29,FOAM);
        g.fill(end-1,b+25,end+1,b+31,GOLD);
        desk.text(g,"已施工  ·  空格略过装配回放，Esc 回现场",l,b+36,r-l,MUTED);
    }
    private void arc(GuiGraphics g,Matrix4f frame,Part part,float step){
        float from=part.from.getValue(Interior.FRONT).toYRot();
        float u=ease((step-.2f)/.57f);
        Vector3f last=null;
        for(int i=0;i<=32;i++){
            float a=(from+part.yaw*i/32)*Mth.DEG_TO_RAD;
            var v=frame.transformPosition(center.x-1.42f*Mth.sin(a),center.y+.15f,center.z+1.42f*Mth.cos(a),new Vector3f());
            if(i!=0&&(i<=32*u||i%3!=0))LoftDesk.line(g,last,v,i<=32*u?GOLD:0xaa96ddd5);
            if(i%8==0||i==Math.round(u*32)){
                int x=Math.round(v.x),y=Math.round(v.y),s=i==Math.round(u*32)?2:1;
                g.fill(x-s,y-s,x+s,y+s,i<=u*32?GOLD:FOAM);
            }
            last=v;
        }
    }
}
