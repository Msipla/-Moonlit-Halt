package dev.mispla.wayfarer;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import org.joml.Vector3f;

final class TerraceTest {
    private static void require(boolean ok,String what){if(!ok)throw new AssertionError(what);}
    static void check(){
        for(var side:Direction.Plane.HORIZONTAL){
            var t=new Terrace();
            var b=t.bay=new Terrace.Bay(new BlockPos(1,2,-3),side);
            require(b.valid()&&!b.isolated(null,new Room(b.cell(-2,1,0).north(3).west(3),
                b.cell(-2,1,0).south(3).east(3).above(4))),"room overlap");
            var cells=new HashSet<BlockPos>();
            for(int i=0;i<Terrace.COUNT;i++)for(boolean open:new boolean[]{false,true}){
                var q=b.at(i,open);
                require(cells.add(q)&&b.covers(q),"duplicate or outside swept cells");
                var p=new PoseStack();
                ParlorRenderer.orient(b.root(),side,p);
                p.translate(0,1,-.5);
                TerraceRenderer.turn(p,i/5,open?1:0);
                var v=p.last().pose().transformPosition(new Vector3f(i%5-2,i/5+.5f,-.5f));
                require(v.distance(q.getX()+.5f,q.getY()+.5f,q.getZ()+.5f)<.00001f,"endpoint "+q+" got "+v);
            }
            var tag=new CompoundTag();
            t.write(tag,false);
            var a=tag.getCompound("Terrace");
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
