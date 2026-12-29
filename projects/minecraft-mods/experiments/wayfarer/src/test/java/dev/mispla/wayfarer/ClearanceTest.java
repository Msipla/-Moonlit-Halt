package dev.mispla.wayfarer;

import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import org.joml.Matrix4d;
import static dev.mispla.wayfarer.Hull.Mode;
import static dev.mispla.wayfarer.Clearance.Kind;

final class ClearanceTest {
    private static void check(boolean ok,String name){if(!ok)throw new AssertionError(name);}
    static void check(){
        var cursor=new BlockPos.MutableBlockPos(-8,74,-16);
        var wing=new BlockPos(-7,2,3);
        var h=new Clearance(Mode.AIR,Kind.TERRAIN,wing,cursor,Component.translatable("block.minecraft.lantern"));
        cursor.move(0,-5,8);
        check(h.contact().equals(new BlockPos(-8,74,-16))&&h.station().equals("左舷翼尖"),"retain original impact");
        var opposite=new Clearance(Mode.AIR,Kind.PASSENGER,new BlockPos(7,2,3),cursor,Component.literal("乘客"));
        check(opposite.station().equals("右舷翼尖"),"right side");
        int count=0;
        for(var mode:Mode.values())for(var kind:Kind.values()){
            var report=new Clearance(mode,kind,wing,h.contact(),h.object());
            var wire=new FriendlyByteBuf(Unpooled.buffer());
            try{
                report.write(wire);
                check(wire.readableBytes()<=128,"compact notice");
                check(Clearance.read(wire).equals(report)&&!wire.isReadable(),"localised notice");
            }finally{wire.release();}
            count++;
        }
        var k=new BlockPos(-28669952,126,12290046);
        for(int q=0;q<4;q++){
            var m=new Matrix4d().translation(-124.5,71.64,42.5).rotateY(q*Math.PI/2).translate(-k.getX()-.5,-k.getY()-.5,-k.getZ()-.5);
            int x=new int[]{-7,3,7,-3}[q],z=new int[]{3,7,-3,-7}[q];
            check(Clearance.world(m,k.offset(wing)).equals(new BlockPos(-125+x,73,42+z)),"rotated storage position");
        }
        System.out.println("Clearance passed: "+count+" notice round trips, moving cursor, port/starboard and four world bearings");
    }
}
