package dev.mispla.wayfarer;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import static dev.mispla.wayfarer.RigPlan.*;
import static dev.mispla.wayfarer.Hull.Mode;

final class RigTest {
    private static void check(boolean ok,String part){if(!ok)throw new AssertionError(part);}
    private static void camera(){
        var view=new MachineView();
        var lens=new Matrix4f().perspective((float)Math.toRadians(70),1.6f,.05f,128);
        var eyes=new Matrix4f();
        var keel=new Matrix4f().translation(-.5f,-.5f,-.5f);
        var front=new BlockPos(0,0,-16);
        view.update(lens,eyes,keel);
        check(view.visible(front,1)&&!view.visible(front.south(32),1),"engine fore and aft");
        check(view.visible(BlockPos.ZERO,1),"eye inside engine bound");
        check(!view.visible(front.north(140),1),"far clip");
        var root=new BlockPos(0,0,7);
        check(!view.visible(root,1)&&view.visible(new Mount(root,Kind.FAN,Direction.NORTH,true)),
              "extended crown reaches past the camera");
        view.update(lens,eyes.rotationY((float)Math.PI),keel);
        check(!view.visible(front,1)&&view.visible(front.south(32),1),"look astern");
        view.update(lens,eyes.identity(),keel.translation(0,0,32));
        check(!view.visible(front,1),"separate hull transform");
        // Points in the pose stack's output space (keel transform already applied).
        var a=new Vector3f(-1,-1,-5);
        var b=new Vector3f(1,-1,-5);
        var c=new Vector3f(1,1,-5);
        check(!view.backFacing(a,b,c)&&view.backFacing(c,b,a),"winding with separate keel");
        check(!view.backFacing(a,a,c),"degenerate face");
        view.update(lens,new Matrix4f().translation(0,0,5),keel);
        check(!view.backFacing(a,b,c)&&!view.backFacing(c,b,a),"edge-on plane");
        view.update(lens,new Matrix4f().rotateY((float)Math.PI).translate(0,0,7),keel);
        check(view.backFacing(a,b,c)&&!view.backFacing(c,b,a),"camera behind face");
        view.update(new Matrix4f().ortho(-2,2,-2,2,.1f,30),eyes,keel);
        check(!view.backFacing(a,b,c)&&!view.backFacing(c,b,a),"orthographic draw");
        view.update(lens,new Matrix4f().scale(-1,1,1),keel);
        check(!view.backFacing(a,b,c)&&!view.backFacing(c,b,a),"mirrored camera");
    }

    static void check(){
        camera();
        var tag=new CompoundTag();
        check(read(tag).equals(AUTO),"unmodified hull");
        for(int i=FIRST;i<=LAST;i++){
            if(i>CROWN_END&&i<Kind.DUCT.first)continue;
            var k=Kind.of(i);
            var m=new Mount(new BlockPos(-15,k.elevated()?15:0,15),k,k.face(i));
            var rig=new RigPlan(List.of(m));
            rig.write(tag);
            check(m.code()==i&&Loft.slot(i)==Loft.RIG+k.ordinal()&&read(tag).equals(rig),"socket "+i);
            var z=m.space(Mode.LAND,Mode.AIR);
            check(z.contains(m.root().relative(m.face()))&&!z.contains(m.root()),"outboard");
        }
        for(var side:List.of(Direction.EAST,Direction.WEST))for(var link:Link.values()){
            var socket=new Mount(new BlockPos(8,0,2),Kind.FOIL,side,false,link);
            var rig=new RigPlan(List.of(socket));
            rig.write(tag);
            check(read(tag).equals(rig)&&Kind.of(socket.code())==Kind.FOIL,"per-side link");
            check(socket.space(Mode.LAND,Mode.SEA).contains(socket.root().relative(side,3))==link.sea(),"surface path");
            check(socket.space(Mode.DIVE,Mode.LAND).contains(socket.root().relative(side,4))==link.dive(),"depth path");
            check(RigMotion.sample(Mode.SEA,null,0).linked(link).sword()==(link.sea()?1:0),"surface slide");
            check(RigMotion.sample(Mode.DIVE,null,0).linked(link).plane()==(link.dive()?1:0),"depth slide");
        }
        tag.remove("RigLayout");
        int id=(CROWN_END<<14)|(30<<4)|15;
        tag.putIntArray("RigSockets",new int[]{id});
        check(read(tag).mounts().get(0).root().equals(new BlockPos(-15,15,15)),"old packed survey");
        for(int[] bad:List.of(new int[]{id,id},new int[]{-1},new int[13],new int[]{id|31<<9})){
            tag.putIntArray("RigSockets",bad);
            check(!read(tag).manual(),"corrupt survey");
        }
        AUTO.write(tag);
        check(!tag.contains("RigSockets"),"last socket removed");
        for(int i=FIRST;i<=Loft.LAST_SOCKET;i++)check(Loft.slot(i)>=Loft.RIG&&Loft.slot(i)<Loft.SLOTS,"invoice "+i);
        for(int i=0;i<=100;i++)for(int j=0;j<60;j++)for(int s:new int[]{-1,1})for(float d:new float[]{-.31f,.34f})
            for(float tuck:new float[]{0,Stride.INSET}){
            var q=Stride.pose(i*.01f,1,s,j*Stride.PERIOD/60,1,d,tuck);
            double l=Math.hypot(Math.hypot(q.kneeX()-Stride.HIP,q.kneeY()-Stride.HEIGHT),q.kneeZ()-.68*s);
            double r=Math.hypot(Math.hypot(q.kneeX()-q.x(),q.kneeY()-q.y()),q.kneeZ()-q.z());
            check(Math.abs(l-Stride.LINK)<1e-5&&Math.abs(r-Stride.LINK)<1e-5,"knee linkage");
            check(q.kneeY()<1.34&&q.kneeX()<3.25&&Math.abs(q.z())<1.23,"stride clearance");
        }
        var foot=new Stride.Pad();
        foot.plant(Float.POSITIVE_INFINITY,-.14f,40);
        check(foot.inset>.55f&&Math.abs(foot.drop+.14f)<1e-5,"dock edge");
        for(int i=0;i<50;i++){
            float height=1.5f+.01f*i;
            foot.plant(Float.POSITIVE_INFINITY,height-1.64f,40);
            var q=Stride.pose(0,1,1,0,0,foot.drop,foot.inset);
            check(q.x()+.26f<1.5f&&Math.abs(height+q.y()-.18f-Math.max(0,height-1.98f))<1e-5,"planted pad");
        }
        foot.plant(.1f,.1f,40);
        check(foot.inset<.001&&Math.abs(foot.drop-.1f)<1e-5,"full stance");
        check(Drive.foilRise(1)==0&&Drive.foilRise(4)>0&&Drive.foilRise(6)==.38,"foil height");
        var root=new BlockPos(4,0,-1);
        var invalid=new Mount(root,Kind.ARM,Direction.NORTH);
        check(new RigPlan(List.of(invalid)).inspect(p->false,Mode.LAND,Mode.LAND)!=null,"longitudinal axle");
        for(int i=0;i<=65;i++){
            float drop=i*.01f-.31f;
            float crank=(1.64f-Track.FOOT+drop+.10f)*.5f;
            check(crank<.8f,"no over-extension");
        }
        var arm=new Mount(root,Kind.ARM,Direction.EAST);
        var belt=new Mount(root,Kind.BELT,Direction.EAST);
        var aft=new Mount(root.south(4).above(2),Kind.FAN,Direction.SOUTH);
        var reinforced=new Mount(root.above(5),Kind.FAN,Direction.EAST,true);
        var high=new RigPlan(List.of(reinforced));
        high.write(tag);check(high.equals(read(tag)),"long boom save");
        check(high.inspect(root.above(5).east(8)::equals,Mode.LAND,Mode.AIR)!=null,"long boom tip");
        var rig=new RigPlan(List.of(arm,aft));
        var low=new RigPlan(List.of(belt,aft));
        var path=root.above().east(2);
        check(rig.obstruction(path,Mode.LAND)!=null&&low.obstruction(path,Mode.LAND)==null,"window clearance");
        check(rig.inspect(path::equals,Mode.LAND,Mode.LAND).cell().equals(path),"stable obstruction");
        var obstacle=aft.root().south(3).above(2);
        check(low.inspect(obstacle::equals,Mode.LAND,Mode.LAND)==null&&
              low.inspect(obstacle::equals,Mode.LAND,Mode.AIR).cell().equals(obstacle),"air envelope");
        var pair=new RigPlan(List.of(arm,new Mount(root.south(),Kind.BELT,Direction.EAST)));
        check(pair.inspect(p->false,Mode.LAND,Mode.AIR)!=null,"overlapping mounts");
        var aftBlocked=new RigPlan(List.of(arm,new Mount(root.south(3).above(),Kind.FAN,Direction.EAST)));
        check(aftBlocked.inspect(p->false,Mode.LAND,Mode.LAND)==null&&
            aftBlocked.inspect(p->false,Mode.LAND,Mode.AIR)!=null,"clear folded, conflict at takeoff");
        for(var from:Mode.values())for(var to:Mode.values())if(from!=to){
            var motion=new Shift(from,to,0,false);
            check(RigMotion.sample(from,motion,0).equals(RigMotion.sample(from,null,1)),"start "+from);
            check(RigMotion.sample(from,motion,1).equals(RigMotion.sample(to,null,0)),"end "+to);
            for(int j=0;j<=motion.ticks();j++){
                var r=RigMotion.sample(from,motion,motion.position(j));
                check(r.sword()*r.plane()==0,"retract foil before extending dive plane");
                check(r.tilt()==0||r.tray()>.7,"ring exits before tilt");
                check(r.clutch()<.01||r.louvre()>.91,"duct open before clutch");
                float sound=RigMotion.work(low,motion,motion.position(j));
                check(sound>=0&&sound<=1,"servo limit");
                if((from==Mode.SEA&&to==Mode.DIVE)||(from==Mode.DIVE&&to==Mode.SEA))
                    check(sound==0,"idle belt and folded crown");
                var reversed=motion.reverse(j);
                var back=RigMotion.sample(from,reversed,reversed.position(j));
                check(Math.abs(back.reach()-r.reach())<1e-5 && Math.abs(back.height()-r.height())<1e-5
                    &&Math.abs(back.fan()-r.fan())<1e-5 && Math.abs(back.clutch()-r.clutch())<1e-5
                    &&Math.abs(back.stowed()-r.stowed())<1e-5,"cancel "+j);
                double rootTilt=Math.toRadians(RigMotion.rootAngle(r.fan()));
                double tipTilt=rootTilt+Math.toRadians(RigMotion.elbowAngle(r.fan()));
                double knee=.2+.58*Math.cos(rootTilt);
                double radius=Math.max(knee,knee+.85*Math.cos(tipTilt));
                double edge=Math.hypot(radius+.076,.18);
                check(r.reach()-edge>.5,"hinged blade clears cabin");
                if(r.fan()==0)check(edge<.46,"folded lantern fits one cell");
                check(r.reach()+edge<4.5,"tip inside reserved span");
                double far=Math.hypot(knee+(.85+3*r.spar())*Math.cos(tipTilt)+.08,.25);
                check(r.reach()+r.boom()+far<8.5&&far<4.5,"long tip in envelope");
                check(r.reach()+r.boom()-far>.5,"long tip clear");
                check(r.height()+.2+.58*Math.sin(rootTilt)+(.85+3*r.spar())*Math.sin(tipTilt)<3.5,"tip height");
                check(r.clutch()==0||r.fan()>.95,"blade before clutch");
            }
        }
        for(var face:Direction.Plane.HORIZONTAL)for(int length=1;length<=7;length++){
            var pos=root.relative(face.getOpposite(),length);
            for(int y=-2;y<=2;y++)
                check(LanternLine.aligned(root,face,pos.above(y))==(length<=6&&Math.abs(y)<=1?length:0),"lamp corridor");
            check(LanternLine.aligned(root,face,pos.relative(face.getClockWise()))==0,"beside lamp");
            check(LanternLine.aligned(root,face.getOpposite(),pos)==0,"front of bearing");
        }
        System.out.println("Rig checks passed: 16 orientations, NBT limits, dock and flight clearance, 12 changes and reversal");
    }
}
