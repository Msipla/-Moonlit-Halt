package dev.mispla.wayfarer;

import java.util.*;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.*;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import static dev.mispla.wayfarer.Instruments.*;

/** A second sheet on the same drawing table. Shares its camera, section cut and hit test. */
final class SlideBench {
    private final LoftDesk desk;
    private final ItemStack mount=new ItemStack(Wayfarer.RAIL);
    private final List<BlockPos> rails;
    private final long ticket;
    private Direction direction=Direction.EAST;
    private int travel=2;
    private BlockPos first;
    private SlidePlan plan;
    private SlidePlan.Survey survey;
    private RigPlan.Fault clash;
    private Hull.Blueprint frame;
    private float stop,progress,lift,roof;
    private boolean split;
    private long play;
    private int x,y,w,h,left,right,bar;
    private boolean dragging,miss;
    private Brass.Key test,save,deploy;
    private static final String[] LABELS={"后侧","右侧","前侧","左侧","升降","开顶"};
    private static final Direction[] SIDES={Direction.SOUTH,Direction.EAST,Direction.NORTH,Direction.WEST,Direction.UP,Direction.UP};

    SlideBench(LoftDesk desk,long ticket){
        this.desk=desk;this.ticket=ticket;
        rails=desk.draft.model.entrySet().stream().filter(e->e.getValue().is(Wayfarer.RAIL)).map(Map.Entry::getKey).toList();
        plan=desk.saved;
        if(plan!=null){direction=plan.face();travel=plan.travel();split=plan.split();}
        update();
    }
    private void update(){
        survey=plan==null?null:plan.survey(desk.draft.model,false);
        clash=validRoom()?desk.rigs.conflict(plan):null;
        play=0;progress=stop=0;dragging=false;
        frame=desk.bounds;
        if(ready()){
            var box=net.minecraft.world.level.levelgen.structure.BoundingBox.fromCorners(frame.low(),frame.high());
            for(var cell:plan.sweep())box.encapsulate(cell);
            frame=new Hull.Blueprint(frame.blocks(),new BlockPos(box.minX(),box.minY(),box.minZ()),
                new BlockPos(box.maxX(),box.maxY(),box.maxZ()));
        }
    }
    private boolean validRoom(){return survey!=null&&survey.error()==null;}
    private boolean ready(){return validRoom()&&clash==null;}
    private void suggest(){
        var d=ShiftDisplay.currentDrive();
        if(d==null||rails.size()!=1)return;
        plan=SlidePlan.suggest(desk.draft.model,rails.get(0),direction,travel,d.room,Wayfarer.RAIL);
        miss=plan==null;
        if(miss)return;
        first=null;update();desk.rebuild();
    }
    void click(BlockPick hit){
        if(hit==null||plan!=null)return;
        miss=false;
        if(first==null)first=hit.at();
        else{
            var selection=SlidePlan.between(first,hit.at(),direction,travel);
            plan=new SlidePlan(selection.low(),selection.high(),direction,travel,split);
            first=null;
            update();desk.rebuild();
        }
    }
    private void adjust(Direction side,int length){
        direction=side;travel=length;miss=false;
        if(plan!=null)plan=new SlidePlan(plan.low(),plan.high(),direction,travel,split);
        update();desk.rebuild();
    }
    void init(int x,int y,int w,int h){
        this.x=x;this.y=y;this.w=w;this.h=h;
        bar=y+h-46;left=x+89;right=x+w-113;
        desk.key(x+w-69,y+5,60,17,"回到建造台",desk::leaveRail);
        desk.key(x+w-118,y+5,44,17,"重选",()->{plan=null;first=null;update();desk.rebuild();});
        if(plan==null&&rails.size()==1&&w>=309&&direction!=Direction.UP)
            desk.key(x+w-183,y+5,60,17,"试框房间",this::suggest).accent=GOLD;
        int gap=Math.min(23,(h-91)/LABELS.length);
        for(int i=0;i<LABELS.length;i++){
            int k=i;
            var side=desk.key(x+8,y+32+i*gap,25,gap-2,LABELS[i],()->{split=k==5;adjust(SIDES[k],travel);});
            side.selected=direction==SIDES[i]&&split==(i==5);
            side.accent=side.selected?GOLD:FOAM;
        }
        desk.key(x+10,bar-9,18,18,"短",()->adjust(direction,travel-1)).active=travel>1;
        desk.key(x+61,bar-9,18,18,"长",()->adjust(direction,travel+1)).active=travel<6;
        test=desk.key(x+w-103,bar-9,43,18,"试动",()->{
            play=Util.getMillis();stop=0;
        });
        save=desk.key(x+w-56,bar-9,45,18,"定程",()->send(false));
        deploy=desk.key(x+w-78,y+h-26,67,18,"定程并展开",()->send(true));
        deploy.accent=GOLD;
        // Keep a sound room design while its owner moves the gear in the way.
        save.active=validRoom();
        test.active=deploy.active=ready();
    }
    private void send(boolean open){
        if(!validRoom()||open&&clash!=null)return;
        var buf=PacketByteBufs.create();
        buf.writeLong(ticket).writeByte(open?1:0).writeBytes(plan.encode());
        ClientPlayNetworking.send(Wayfarer.SLIDE,buf);
        desk.onClose();
    }
    boolean press(double u,double v){
        return dragging=ready()&&Math.abs(v-bar)<=9&&u>=left-4&&u<=right+4&&scrub(u);
    }
    boolean scrub(double u){
        play=0;stop=Mth.clamp((float)(u-left)/(right-left),0,1);return true;
    }
    boolean drag(double u){return dragging&&scrub(u);}
    void release(){dragging=false;}
    boolean picking(){return plan==null;}
    Hull.Blueprint view(){
        progress=stop;
        lift=roof=0;
        if(plan!=null){
            double cursor=stop;
            if(play!=0){
                double time=(Util.getMillis()-play)/50d/plan.duration();
                cursor=Math.max(0,Math.min(time,Math.min(1,2.45-time)));
                if(time>=2.45){play=0;stop=0;}
            }
            progress=plan.stroke(cursor*plan.duration());
            roof=plan.roof(cursor*plan.duration());
            lift=CabinMotion.floor(cursor*plan.duration(),plan.duration());
        }
        return frame;
    }
    float lift(BlockPos cell){
        if(direction==Direction.UP||lift<=0||!ready()||!plan.vacated(cell)||!rails.contains(cell.below()))return 0;
        return desk.draft.model.get(cell).isCollisionShapeFullBlock(net.minecraft.world.level.EmptyBlockGetter.INSTANCE,cell)?lift:0;
    }
    void transform(BlockPos p,GuiGraphics g){
        if(!ready()||!plan.contains(p))return;
        var pose=g.pose();
        if(plan.lid(p)){
            pose.translate(plan.throwX(p)*roof,0,0);
            return;
        }
        if(plan.vertical()&&plan.vacated(p)&&rails.contains(p.below()))
            LiftPost.draw(pose,g.bufferSource(),net.minecraft.client.renderer.LightTexture.FULL_BRIGHT,
                net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY,BlockPos.ZERO,travel*progress,travel);
        float amount=travel*progress;
        pose.translate(amount*dx(),amount*direction.getStepY(),amount*dz());
    }
    int dx(){return direction.getStepX();}
    int dz(){return direction.getStepZ();}
    void overlay(GuiGraphics g,Matrix4f matrix,BlockPick hit,int cut){
        if(first!=null)DockView.mark(g,matrix,first,GOLD);
        if(clash!=null){
            DockView.mark(g,matrix,clash.mount().root(),GOLD);
            DockView.mark(g,matrix,clash.cell(),ALERT);
        }
        if(survey!=null&&survey.fault()!=null)DockView.mark(g,matrix,survey.fault(),ALERT);
        for(var p:rails)if(p.getY()<=cut&&(plan==null||ready()&&cut==p.getY()&&p.equals(survey.rail())))DockView.mark(g,matrix,p,FOAM);
        var outline=plan==null&&first!=null&&hit!=null?SlidePlan.between(first,hit.at(),direction,travel):plan;
        if(outline==null){
            if(hit!=null)DockView.mark(g,matrix,hit.at(),GOLD);
            return;
        }
        var lo=outline.low();var hi=outline.high();
        float x0=lo.getX(),x1=hi.getX()+1,y0=lo.getY(),y1=hi.getY()+(split?0:1),z0=lo.getZ(),z1=hi.getZ()+1;
        var pts=new Vector3f[8];
        int shade=ready()?FOAM:plan==null?GOLD:ALERT;
        for(int i=0;i<8;i++){
            float a=(i&1)==0?x0:x1,b=(i&2)==0?y0:y1,c=(i&4)==0?z0:z1;
            var pos=matrix.transformPosition(a+dx()*progress*travel,b+direction.getStepY()*progress*travel,c+dz()*progress*travel,new Vector3f());
            pts[i]=pos;
            for(int bit=1;bit<8;bit*=2)if((i&bit)!=0)
                LoftDesk.line(g,pts[i-bit],pos,(bit==2?0x70000000:0xa5000000)|(shade&0xffffff));
        }
        if(!ready())return;
        float a=(dx()==0?(x0+x1)/2:dx()>0?x1:x0), c=(dz()==0?(z0+z1)/2:dz()>0?z1:z0);
        var last=matrix.transformPosition(a,y1,c,new Vector3f());
        for(int i=0;i<=travel;i++){
            var dot=matrix.transformPosition(a+dx()*i,y1+direction.getStepY()*i,c+dz()*i,new Vector3f());
            LoftDesk.line(g,last,dot,GOLD);
            int u=Math.round(dot.x),v=Math.round(dot.y);
            g.fill(u-2,v-2,u+3,v+3,INK);g.fill(u-1,v-1,u+2,v+2,i==travel?IVORY:GOLD);
            last=dot;
        }
    }
    void paint(GuiGraphics g,int mx,int my,BlockPick hit){
        String count=plan==null?"选择对角":(plan.high().getX()-plan.low().getX()+1)+" × "+
            (plan.high().getY()-plan.low().getY()+1)+" × "+(plan.high().getZ()-plan.low().getZ()+1);
        desk.text(g,split?"开顶升舱":direction==Direction.UP?"升降图纸":"滑舱图纸",x+30,y+10,43,IVORY);
        desk.text(g,count+(ready()?"   /   "+survey.cargo().size()+" 块":""),x+82,y+10,w-(plan==null?267:204),GOLD);
        desk.text(g,travel+" 格",x+34,bar-4,26,IVORY);
        Brass.patch(g,left-5,bar-8,right-left+10,17,0,320,192,32);
        g.fill(left,bar,right,bar+2,Brass.BROWN);
        int head=left+Math.round((play==0?stop:progress)*(right-left));
        g.fill(left,bar,head,bar+2,0xff1c6b69);
        for(int i=0;i<=travel*4;i++){
            int at=left+(right-left)*i/(travel*4);
            g.fill(at,bar-(i%4==0?5:2),at+1,bar+4,Brass.LINE);
        }
        Brass.border(g,head-3,bar-7,7,15,INK);
        g.fill(head-2,bar-6,head+3,bar+7,ready()?0xff247779:Brass.LINE);
        g.fill(head,bar-4,head+1,bar+5,IVORY);
        String hint=rails.isEmpty()?"先把滑轨座嵌在地板下方的固定甲板里":
            miss?"没有合适的房间  ·  换方向或点选两个对角":
            plan==null&&first==null&&direction==Direction.UP?(split?"从地板框到最上层 · 顶层向两侧分开，下方升起":"框选升降台 · 在地板下嵌滑轨座"):
            plan==null&&first==null&&rails.size()==1?"选推出方向，点「试框房间」或手选两个对角":
            plan==null?(first==null?"点选房间一角":"点选另一对角")+(hit==null?"  ·  右拖旋转，Shift 滚轮切层":"   "+hit.at().toShortString()):
            clash!=null?clash.mount().kind().title+"占道 "+clash.cell().toShortString()+
                (desk.rigs.home==Hull.Mode.AIR?"  ·  悬停禁推，可收舱飞行":"  ·  可定程，换形或挪位后再推") :
            !ready()?survey.error():test.isMouseOver(mx,my)?"查看往返动作，不改变实船":
            save.isMouseOver(mx,my)?"保存行程，空手右击滑轨座收放":
            deploy.isMouseOver(mx,my)?"保存并展开实船，驾驶台可收回":
            "拖动标尺预演   ·   "+Math.round((split?.4f*roof+.6f*progress:progress)*100)+"%    "+(plan.equals(desk.saved)?"已定程":"待定程");
        g.renderItem(mount,x+9,y+h-25);
        desk.text(g,hint,x+29,y+h-21,w-112,plan!=null&&!ready()||rails.isEmpty()?ALERT:FOAM);
    }
}
