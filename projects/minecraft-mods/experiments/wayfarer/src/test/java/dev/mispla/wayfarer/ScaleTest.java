package dev.mispla.wayfarer;

import java.util.*;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.level.block.state.BlockState;
import static net.minecraft.world.level.block.Blocks.*;

final class ScaleTest {
    private static void check(boolean ok,String name){if(!ok)throw new AssertionError(name);}
    static void check(){
        var origin=new BlockPos(-18279600,78,13244800);
        var map=new LinkedHashMap<BlockPos,BlockState>();
        for(int z=-160;z<=160;z++)for(int x=-8;x<=8;x++)
            map.put(origin.offset(x,0,z),SPRUCE_PLANKS.defaultBlockState());
        var plan=new Assembly.Plan(origin,map,List.of(BlockPos.ZERO),Room.OPEN);
        var expected=Assembly.relative(plan);
        var model=new Loft(expected);
        check(model.problem()==null,"connected 5457-cell deck");
        var changed=Map.of(new BlockPos(0,0,-159),GLASS.defaultBlockState(),
            new BlockPos(7,0,160),BRICKS.defaultBlockState());
        var wire=PacketByteBufs.create();
        var pages=new ArrayList<FriendlyByteBuf>();
        try{
            Loft.write(wire,changed);
            check(Loft.read(wire).equals(changed)&&model.stage(changed)==null&&model.problem()==null,"wide works order");
            pages.add(SurveyPages.write(plan,7,pages::add));
            check(pages.size()==3,"three pages");
            var reader=new SurveyPages();
            check(reader.read(new FriendlyByteBuf(pages.get(0).duplicate()))==null,"no early survey");
            check(reader.read(new FriendlyByteBuf(pages.get(2).duplicate()))==null,"missing middle");
            check(reader.read(pages.get(0))==null&&reader.read(pages.get(1))==null,"hold until complete");
            check(expected.equals(reader.read(pages.get(2))),"all pages, signed coordinates");
        }finally{wire.release();pages.forEach(FriendlyByteBuf::release);}

        var high=new BlockPos(352,163,-351);
        check(new Room(high,high.offset(7,5,10)).valid(),"remote cabin");
        var rail=new SlidePlan(high,high.offset(2,2,1),Direction.WEST,3);
        var saved=new CompoundTag();
        saved.putByteArray("Rail",rail.encode());
        saved.putByteArray("RailLoad",java.nio.ByteBuffer.allocate(9).putLong(high.asLong()).put((byte)9).array());
        var slide=new Slide();slide.read(saved,false);
        check(rail.equals(slide.plan)&&slide.cargo().equals(Map.of(high,9)),"interrupted distant room");
        var mounts=new ArrayList<RigPlan.Mount>();
        for(int i=0;i<32;i++)mounts.add(new RigPlan.Mount(high.south(12*i),RigPlan.Kind.FAN,Direction.EAST,i%2==0));
        var rig=new RigPlan(mounts);
        rig.write(saved);
        check(RigPlan.read(saved).equals(rig)&&rig.inspect(p->false,Hull.Mode.LAND,Hull.Mode.AIR)==null,"32 distant sockets");
        var body=Chassis.find(-5,6,-141,19,(x,z)->Math.abs(x)<5);
        check(body.get(0).z()==-138&&body.get(1).z()==15,"full chassis");
        System.out.println("Scale passed: 5457 cells, partial pages, far build, cabin, rail recovery, 32 sockets and long gear");
    }
}
