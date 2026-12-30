package dev.mispla.wayfarer;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import org.joml.Vector3f;

final class TerraceTest {
    private static void require(boolean ok,String what){if(!ok)throw new AssertionError(what);}
    static void check(){
        for(var side:Direction.Plane.HORIZONTAL)for(var style:Terrace.Style.values()){
            var t=new Terrace();
            var b=t.bay=new Terrace.Bay(new BlockPos(1,2,-3),side,style);
            require(b.valid()&&!b.isolated(null,new Room(b.cell(-2,1,0).north(3).west(3),
                b.cell(-2,1,0).south(3).east(3).above(4))),"room overlap");
            var cells=new HashSet<BlockPos>();
            for(int i=0;i<Terrace.COUNT;i++)for(boolean open:new boolean[]{false,true}){
                var q=b.at(i,open);
                require(cells.add(q)&&b.covers(q),"duplicate or outside swept cells");
                int leaf=b.leaf(q.getX(),q.getY(),q.getZ());
                boolean upper=b.upper(i/5);
                require(leaf==(open?2:0)+(upper?1:0),"receiver at either stop");
                var lamp=new BlockPos(-2,4,-1);
                for(float phase:new float[]{0,.23f,.57f,1}){
                    float angle=b.angle(phase,upper)-b.angle(open?1:0,upper);
                    var frame=TerraceRenderer.receiver(new org.joml.Matrix4f(),b,lamp,upper,angle);
                    var lit=frame.transformPosition(new Vector3f(q.getX()+.5f-lamp.getX(),q.getY()+.5f-lamp.getY(),q.getZ()+.5f-lamp.getZ()));
                    var leafPose=new PoseStack();
                    ParlorRenderer.orient(b.root(),side,leafPose);
                    leafPose.translate(0,1,-.5);
                    TerraceRenderer.turn(leafPose,b,i/5,phase);
                    var actual=leafPose.last().pose().transformPosition(new Vector3f(i%5-2,i/5+.5f,-.5f));
                    lit.add(lamp.getX(),lamp.getY(),lamp.getZ());
                    require(lit.distance(actual)<.00001f,
                        "light receiver "+side+" "+i+" "+open+" "+phase+" d="+lit.distance(actual));
                }
                var p=new PoseStack();
                ParlorRenderer.orient(b.root(),side,p);
                p.translate(0,1,-.5);
                TerraceRenderer.turn(p,b,i/5,open?1:0);
                var v=p.last().pose().transformPosition(new Vector3f(i%5-2,i/5+.5f,-.5f));
                require(v.distance(q.getX()+.5f,q.getY()+.5f,q.getZ()+.5f)<.00001f,"endpoint "+q+" got "+v);
            }
            var tag=new CompoundTag();
            t.write(tag,false);
            var a=tag.getCompound("Terrace");
            if(style==Terrace.Style.SPLIT)a.remove("Style");
            var load=new byte[20];Arrays.fill(load,(byte)2);
            a.putByteArray("Load",load);a.putLong("Start",80);a.putLong("Brake",110);
            t.read(tag,true);
            require(t.moving()&&t.progress(90)==t.progress(130)&&t.progress(140)==0,"reverse");
            var saved=new CompoundTag();
            t.write(saved,false);t.read(saved,false);
            require(!t.out()&&b.equals(t.bay),"resume at real stop");
        }
    }
}
