package dev.mispla.wayfarer;

import com.mojang.blaze3d.vertex.PoseStack;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import org.joml.Vector3f;
import org.joml.Vector3d;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Blocks;

/** Wire compatibility, interrupted saves and the actual client matrices of each tread. */
final class RefitTest {
    private static void require(boolean valid, String name) {
        if (!valid) throw new AssertionError(name);
    }

    private static void movingDeck(){
        var keel=new BlockPos(-28_669_952,126,12_290_056);
        var room=new Room(new BlockPos(-3,0,-14),new BlockPos(3,4,-4));
        for(int x=-4;x<=4;x++)for(int y=-1;y<=5;y++)for(int z=-15;z<=-3;z++)
            require(DeckMotion.inside(room,keel,keel.offset(x,y,z))==
                (Math.abs(x)<3&&y>0&&y<4&&z> -14&&z< -4),"working space excludes all six walls");
        require(!DeckMotion.inside(Room.OPEN,keel,keel),"unmarked deck");
        var inverse=new org.joml.Matrix4d().translation(keel.getX()+.5,keel.getY(),keel.getZ()+.5)
            .rotateY(Math.PI/4);
        var body=new net.minecraft.world.phys.AABB(-.3,0,-.3,.3,1.8,.3);
        require(DeckMotion.touches(inverse,keel,body,0),"diagonal track occupied");
        require(!DeckMotion.touches(inverse,keel,body.move(.9,0,.9),0),"empty corner of rotated track");
        require(DeckMotion.touches(inverse,keel,body.move(.6,0,.6),0),"shoulder on track");
        require(!DeckMotion.touches(inverse,keel,body.move(0,1,0),0)
            &&DeckMotion.touches(inverse,keel,body.move(0,1,0),.06),"standing on retractable shutter");
        var flat=new org.joml.Matrix4d().translation(keel.getX()+.5,keel.getY(),keel.getZ()+.5);
        var shoes=body.move(0,1.02,0);
        for(var dir:Direction.Plane.HORIZONTAL){
            var base=keel.relative(dir);
            require(DeckMotion.touches(flat,keel,shoes,DeckMotion.footRoom(true,base,keel)),"feet on bridge");
            require(!DeckMotion.touches(flat,keel,shoes,DeckMotion.footRoom(false,base,keel)),"clear tray");
            require(!DeckMotion.touches(flat,keel,shoes.move(0,.06,0),DeckMotion.footRoom(true,base,keel)),
                "gap above bridge");
        }
        var world=new org.joml.Matrix4d(flat).invert();
        var lag=shoes.move(0,.16,.92);
        require(!DeckMotion.touches(flat,keel,lag,.06),"world sample misses moving bridge");
        require(DeckMotion.carriedBox(null,world,lag)==null,"no local feet");
        var feet=new Vector3d(keel.getX()+.5,keel.getY()+1,keel.getZ()+.5);
        var carried=DeckMotion.carriedBox(feet,world,lag);
        require(carried!=null&&DeckMotion.touches(flat,keel,carried,.06)
            &&!DeckMotion.touches(flat,keel,carried,0),"bridge waits without raising the tray");
        require(DeckMotion.carriedBox(feet,world,lag.move(3,0,0))==null,"player left the area");
        var turn=new org.joml.Matrix4d().translation(.2,.37,-.55).rotateY(.29).mul(world);
        var delayed=DeckPacket.project(feet,turn,lag);
        require(delayed!=null&&delayed.distanceToSqr(new net.minecraft.world.phys.Vec3(.2,1.37,-.55))<1e-12,
            "late deck receipt uses the new rotated pose and feet, not the body centre");
        require(DeckPacket.project(feet,turn,lag.move(3,0,0))==null
            &&DeckPacket.project(new Vector3d(Double.NaN),turn,lag)==null,"late receipt outside contact range");
        int lifetime=org.valkyrienskies.mod.common.util.EntityDraggingInformation.TICKS_TO_DRAG_ENTITIES;
        require(DeckPacket.fresh(0,null)&&!DeckPacket.fresh(1,null)
            && DeckPacket.fresh(3,delayed)&&DeckPacket.fresh(lifetime-1,delayed)
            && !DeckPacket.fresh(lifetime,delayed)&&!DeckPacket.fresh(-1,delayed),"pending VS receipt lifetime");
        var clear=DeckMotion.carriedBox(new Vector3d(feet).add(1,0,0),world,lag);
        require(clear!=null&&!DeckMotion.touches(flat,keel,clear,.06),"walked off bridge");
        require(DeckMotion.carriedBox(new Vector3d(Double.NaN),world,lag)==null,"invalid local feet");
        var floor=new net.minecraft.world.phys.AABB(keel);
        require(DeckMotion.onTop(feet,.3,floor),"flat deck");
        require(!DeckMotion.onTop(new Vector3d(feet).add(0,.04,0),.3,floor),"jump clears deck");
        require(!DeckMotion.onTop(new Vector3d(feet).sub(0,.1,0),.3,floor),"wall is not footing");
        require(DeckMotion.onTop(new Vector3d(feet).add(.7,.005,0),.3,floor),"foot on edge");
        require(!DeckMotion.onTop(new Vector3d(feet).add(.75,0,.75),.3,floor),"missed diagonal corner");
        var half=floor.contract(0,.5,0);
        require(!DeckMotion.onTop(feet,.3,half)
            &&DeckMotion.onTop(new Vector3d(feet).sub(0,.5,0),.3,half),"actual slab height");
    }

    private static void berthLamps(){
        for(Direction facing:Direction.Plane.HORIZONTAL){
            int bx=facing.getStepX(),bz=facing.getStepZ();
            for(int reach=0;reach<=12;reach++)for(int h=-4;h<=4;h++)for(int side=-5;side<=5;side++){
                int x=bx*reach-bz*side,z=bz*reach+bx*side;
                boolean lit=BerthLamp.Lens.sight(x,h*.5,z,bx,bz,facing.getOpposite());
                require(lit==(reach>=2&&reach*reach+side*side<=100&&Math.abs(h)<=3&&Math.abs(side)<=1),
                    "mooring range, offset and height");
                require(!BerthLamp.Lens.sight(x,h*.5,z,bx,bz,facing),"facing away");
            }
        }
        for(int sign:new int[]{-1,1}){
            double yaw=sign*Math.toRadians(15);
            require(BerthLamp.Lens.sight(6,0,0,Math.cos(yaw),Math.sin(yaw),Direction.WEST),"angled approach");
            require(!BerthLamp.Lens.sight(8,0,0,Math.cos(yaw),Math.sin(yaw),Direction.WEST),"out of beam");
            require(!BerthLamp.Lens.sight(2,0,1,Math.sqrt(.5),Math.sqrt(.5)*sign,Direction.WEST),"crossing");
        }
    }

    private static void freight(){
        var bin=new net.minecraft.world.SimpleContainer(3);
        var want=new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.TORCH,6);
        bin.setItem(0,want.copyWithCount(5));
        bin.setItem(1,want.copy().setHoverName(net.minecraft.network.chat.Component.literal("Lantern")));
        require(BerthCargo.needs(bin,want),"named stock cannot fill a plain order");
        bin.setItem(2,want.copyWithCount(1));
        require(!BerthCargo.needs(bin,want),"count across slots");
        require(BerthCargo.needs(bin,net.minecraft.world.item.ItemStack.EMPTY),"unfiltered by default");
        require(BerthCargo.aligned(3,0,-.07,-1),"whitecap quay");
        require(BerthCargo.aligned(8,.75,.75,-1),"outer reach");
        require(!BerthCargo.aligned(1.5,0,0,-1)&&!BerthCargo.aligned(8.01,0,0,-1),"reach");
        require(!BerthCargo.aligned(3,-1,0,-1)&&!BerthCargo.aligned(3,0,1,-1),"lamp sees, mouths miss");
        require(!BerthCargo.aligned(3,0,0,-.96)&&!BerthCargo.aligned(3,0,0,1),"bad bearing");
        require(!BerthCargo.aligned(Double.NaN,0,0,-1),"invalid hull transform");
        var root=new CompoundTag();
        require(BerthCargo.read(root)==null,"old lamp is optical only");
        for(var status:BerthCargo.Result.values())
            require(BerthCargo.Result.read((byte)status.ordinal())==status,"public delivery status");
        require(BerthCargo.Result.read(-1)==BerthCargo.Result.IDLE
            &&BerthCargo.Result.read(127)==BerthCargo.Result.IDLE,"unknown delivery status");
        var tag=new CompoundTag();
        root.put("Freight",tag);
        tag.putUUID("Owner",java.util.UUID.randomUUID());
        tag.putUUID("Seal",java.util.UUID.randomUUID());
        tag.putUUID("Target",java.util.UUID.randomUUID());
        tag.putLong("Ship",33L);
        for(int offset:new int[]{0,1,-3,6,-7,Integer.MAX_VALUE}){
            tag.put("Offset",net.minecraft.nbt.NbtUtils.writeBlockPos(new BlockPos(0,0,offset)));
            var cargo=BerthCargo.read(root);
            if(offset==0||Math.abs(offset)>6){require(cargo==null,"reject invalid barrel offset");continue;}
            var copy=new CompoundTag();
            cargo.save(copy);
            require(copy.equals(root),"both seals survive restart");
        }
        tag.remove("Owner");
        tag.put("Offset",net.minecraft.nbt.NbtUtils.writeBlockPos(BlockPos.ZERO.east()));
        require(BerthCargo.read(root)==null,"unowned dock");
    }

    static void check() {
        berthLamps();
        freight();
        movingDeck();
        var keel = new BlockPos(1444,64,453);
        require(Wayfarer.Control.current(0,0,1,true),"bound emergency stop");
        require(!Wayfarer.Control.current(0,0,0,true)&&!Wayfarer.Control.current(0,0,40,false),"stale or unbound brake");
        for(int i=1;i<40;i++)require(!Wayfarer.Control.current(i,0,40,true)&&
            Wayfarer.Control.current(i,1,0,false),"fresh orders only");
        require(!Drive.flooded(65,Double.NaN)&&!Drive.flooded(65,66)&&!Drive.flooded(66,65),"road and ford");
        require(Drive.flooded(65,67)&&Drive.flooded(Double.NEGATIVE_INFINITY,67),"deep water");
        for (int action : new int[]{14,15,16,17,18,37,38,39}) {
            var buf = new FriendlyByteBuf(Unpooled.buffer());
            try {
                buf.writeByte(action);
                require(Wayfarer.Control.decode(buf)==null,"unbound dock control");
                buf.clear().writeByte(action);
                buf.writeBlockPos(keel);
                var command = Wayfarer.Control.decode(buf);
                require(command.matches(keel) && !command.matches(keel.south()),"wrong ship");
                var rev = new Assembly.Revision(keel,Long.MIN_VALUE,4097,true);
                rev.write(buf);
                require(buf.readableBytes()==Assembly.Revision.BYTES && rev.equals(Assembly.Revision.read(buf)) && !buf.isReadable(),
                    "revision packet");
            } finally { buf.release(); }
        }
        var feet=new net.minecraft.world.phys.Vec3(-.5,73,3.5);
        require(Boarding.dropped(feet,feet.add(-.2,-2,0)),"late deck collision");
        require(!Boarding.dropped(feet,feet.add(-1,-2,0))&&!Boarding.dropped(feet,feet.add(0,-.5,0)), "walk off or settle");
        require(Boarding.dropped(feet,feet.add(0,-17.14,0))&&!Boarding.dropped(feet,feet.add(0,-33,0)),"missed crew bounds");
        var slab=Blocks.SPRUCE_SLAB.defaultBlockState();
        var empty=EmptyBlockGetter.INSTANCE;
        var low=new Vector3d(.5,.5,.5);
        var high=new Vector3d(.5,1.04,.5);
        require(Boarding.supported(slab,empty,BlockPos.ZERO,low)&&!Boarding.supported(slab,empty,BlockPos.ZERO,high),"landing plane");
        require(!Boarding.supported(Blocks.AIR.defaultBlockState(),empty,BlockPos.ZERO,high)
            &&Boarding.supported(Blocks.SPRUCE_PLANKS.defaultBlockState(),empty,BlockPos.ZERO,high),"actual floor only");
        var savedFeet=new Vector3d(-28669951.5,123.159984,12290053.5);
        var deck=Boarding.footing(savedFeet);
        var planks=Blocks.SPRUCE_PLANKS.defaultBlockState();
        require(deck.equals(new BlockPos(-28669952,122,12290053))
            &&Boarding.supported(planks,empty,deck,savedFeet),"legacy airborne login on a moving deck");
        require(!Boarding.supported(planks,empty,deck,new Vector3d(savedFeet).add(0,.06,0))
            &&!Boarding.supported(planks,empty,deck,new Vector3d(savedFeet).sub(0,.25,0))
            &&!Boarding.supported(slab,empty,deck,savedFeet),"no landing in open air or through a step");
        var half=new Vector3d(savedFeet).sub(0,.5,0);
        require(Boarding.supported(slab,empty,Boarding.footing(half),half),"raised slab login");
        var stair=Blocks.SPRUCE_STAIRS.defaultBlockState().setValue(net.minecraft.world.level.block.StairBlock.FACING,Direction.NORTH);
        require(Boarding.supported(stair,empty,BlockPos.ZERO,new Vector3d(.5,.5,.75))
            &&!Boarding.supported(stair,empty,BlockPos.ZERO,new Vector3d(.5,.5,.25)),"stair footprint");
        var edge=new Road.Window(69,50,8);
        require(edge.valid()&&edge.pages()==9&&edge.x()==64&&edge.y()==48&&edge.width()==5&&edge.height()==2
            &&!new Road.Window(69,50,9).valid(),"far survey and last partial window");
        var road = new FriendlyByteBuf(Unpooled.buffer());
        try {
            var hit=new Road.Hit(keel.north(),net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(),5,true);
            var face=new Road.Face(2,1,java.util.Arrays.asList(null,hit));
            require(new Road.Face(2,1,java.util.List.of(hit,hit)).batch().size()==1,"duplicate rays");
            var rows=new java.util.ArrayList<Road.Hit>();
            for(int i=0;i<60;i++)rows.add(new Road.Hit(keel.east(i),hit.state(),1,i!=0));
            var batch=new Road.Face(10,6,rows).batch();
            require(batch.size()==Road.LIMIT&&batch.get(0).pos().equals(keel.east()),"protected cells and pass limit");
            face.write(road);
            require(face.equals(Road.Face.read(road))&&!road.isReadable(),"road cross section");
            road.clear().writeByte(33).writeByte(24);
            require(Road.Face.read(road)==null,"road width");
            road.clear().writeByte(1).writeByte(1).writeByte(6);
            require(Road.Face.read(road)==null,"road depth");
        } finally {road.release();}
        for (Direction side : Direction.Plane.HORIZONTAL) {
            for (int i=0;i<Gangway.REACH;i++) {
                animate(side,i,1);
                animate(side,i,-1);
            }
        }
        var cell = keel.east(2);
        for (int y=0;y<4;y++) {
            var hit = cell.above(y);
            require((Gangway.Span.obstruction(cell,true,hit::equals)!=null)==(y==1||y==2),"access above mount");
            require((Gangway.Span.obstruction(cell,false,hit::equals)!=null)==(y<=2),"tread clearance");
        }
        require(cell.equals(Gangway.Span.obstruction(cell,false,p->true)),"lowest obstruction");
        var saved = new CompoundTag();
        var span = new Gangway.Span();
        span.root = new BlockPos(15,15,-15);
        span.length = Gangway.REACH;
        span.write(saved,false);
        span.read(saved,false);
        require(span.length==3 && span.out() && !span.moving(),"full extension reload");
        saved.getCompound("WayfarerGangway").putLong("Root",span.root.below(16).asLong());
        span.read(saved,false);
        require(!span.out(),"invalid mount");
        System.out.println("Refit checks passed: bound controls, save interruptions, all tread directions");
    }

    private static void animate(Direction side,int length,int motion) {
        var data = new CompoundTag();
        var root = new BlockPos(-1,1,3);
        data.putLong("Root",root.asLong());
        data.putInt("Side",side.get2DDataValue());
        data.putInt("Length",length);
        data.putInt("Motion",motion);
        data.putLong("Due",100+Gangway.TICKS);
        var wire = new CompoundTag();
        wire.put("WayfarerGangway",data);
        var span = new Gangway.Span();
        span.read(wire,true);
        require(span.moving() && span.out() && span.facing==side && span.length==length,"client motion");
        var save = new CompoundTag();
        span.write(save,false);
        var loaded = new Gangway.Span();
        loaded.read(save,false);
        require(!loaded.moving() && loaded.length==length && loaded.out()==(length>0),"resume after restart");
        if (length>0) require(loaded.root.equals(root) && loaded.facing==side,"save direction");

        var cell = root.relative(side,length+1);
        float dx=side.getStepX(), dz=side.getStepZ(), x=(1-dx)/2, z=(1-dz)/2;
        float previous = motion>0 ? 0 : 1;
        for (int i=0;i<=28;i++) {
            float fraction = span.fraction(100+i*Gangway.TICKS/28.);
            require((fraction-previous)*motion>=0 && fraction>=0 && fraction<=1,"travel");
            previous=fraction;
            if (i==14) require(fraction==.5f,"mid-stroke");
            if (fraction==0) continue;
            var pose = new PoseStack();
            RotorRenderer.extend(pose,span,length+1,fraction);
            var matrix = pose.last().pose();
            var near = matrix.transformPosition(x,1,z,new Vector3f());
            var far = matrix.transformPosition(x+dx,1,z+dz,new Vector3f());
            require(near.distance(cell.getX()+x,cell.getY()+1,cell.getZ()+z)<.0001f,"moving hinge");
            require(far.distance(near.x+dx*fraction,near.y,near.z+dz*fraction)<.0001f,"deck discontinuity");
        }
        require(previous==(motion>0?1:0),"stroke end");
    }
}
