package dev.mispla.wayfarer;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.state.BlockState;
import static net.minecraft.world.level.block.Blocks.*;

final class SlideTest {
    private static void require(boolean value,String desc){
        if(!value)throw new AssertionError(desc);
    }
    private static void viewBounds(){
        for(var face:List.of(Direction.NORTH,Direction.SOUTH,Direction.EAST,Direction.WEST,Direction.UP)){
            for(boolean split:new boolean[]{false,true}){
                if(split&&face!=Direction.UP)continue;
                var plan=new SlidePlan(new BlockPos(-3,2,5),new BlockPos(3,6,10),face,6,split);
                var view=new org.joml.FrustumIntersection();
                var clip=new org.joml.Matrix4f();
                // An orthographic camera looking down a tiny box at each cell.
                for(var p:plan.sweep()){
                    view.set(clip.translation(-p.getX()-.5f,-p.getY()-.5f,-p.getZ()-.5f).scaleLocal(4));
                    require(RailView.inView(plan,view),"lost swept cell "+p);
                }
                view.set(clip.translation(0,-1,-6).scaleLocal(4));
                require(RailView.inView(plan,view),"lost fixed floor");
                view.set(clip.translation(-90,0,0));
                require(!RailView.inView(plan,view),"off-screen bay");
            }
        }
    }
    private static void nightWatch(){
        var lamp=REDSTONE_LAMP.defaultBlockState();
        require(!Slide.unchanged(lamp,lamp.cycle(net.minecraft.world.level.block.RedstoneLampBlock.LIT)),
            "vanilla light change still protected");
        require(!Slide.unchanged(RAIL.defaultBlockState(),AIR.defaultBlockState()),"removed rail");
        require(!Slide.unchanged(OAK_STAIRS.defaultBlockState(),OAK_STAIRS.defaultBlockState()
            .cycle(net.minecraft.world.level.block.StairBlock.FACING)),"turned stair");
    }
    static void check(){
        nightWatch();
        viewBounds();
        sky();
        rooms();
        for(int id=1;id<=32;id++)require(SlidePlan.code(SlidePlan.material(id))==id,"shoe material "+id);
        require(SlidePlan.code(BARREL.defaultBlockState())<0,"container");
        for(var step:List.of(SPRUCE_SLAB,SPRUCE_STAIRS)){
            var state=step.defaultBlockState();
            require(Loft.fixedStep(state)&&SlidePlan.code(state)<0,"fixed landing only");
            require(!Loft.fixedStep(state.setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.WATERLOGGED,true)),"wet landing");
        }
        for(var unsafe:List.of(WALL_TORCH,OAK_WALL_SIGN,SPRUCE_DOOR,SAND))
            require(!Loft.fixedStep(unsafe.defaultBlockState()),"retain support guard");
        for(var side:Direction.Plane.HORIZONTAL)for(int n=1;n<=6;n++){
            var model=new HashMap<BlockPos,BlockState>();
            var root=BlockPos.ZERO;
            var rail=root.relative(side,n+1);
            for(int i=0;i<=n;i++)model.put(root.relative(side,i),SPRUCE_PLANKS.defaultBlockState());
            model.put(rail,IRON_BLOCK.defaultBlockState());
            for(int i=0;i<=n;i++)model.put(rail.above().relative(side,-i),GLASS.defaultBlockState());
            model.put(rail.above(2),BOOKSHELF.defaultBlockState());
            require(SlidePlan.suggest(model,rail,side,n,Room.OPEN,IRON_BLOCK)==null,"no guess without walls");
            var box=new HashMap<>(model);
            for(int i=0;i<=n;i++)for(int j=-1;j<=1;j++)for(int y=1;y<=4;y++)
                box.put(rail.above(y).relative(side,-i).relative(side.getClockWise(),j),GLASS.defaultBlockState());
            var proposed=SlidePlan.suggest(box,rail,side,n,Room.OPEN,IRON_BLOCK);
            require(proposed!=null&&proposed.survey(box,false,IRON_BLOCK).cargo().size()==12*(n+1),"fitted room "+side+n);
            var sealed=new Room(new BlockPos(-8,0,-8),new BlockPos(8,6,8));
            require(SlidePlan.suggest(box,rail,side,n,sealed,IRON_BLOCK)==null,"keep fixed cabin");
            var p=SlidePlan.between(rail.above(2),root.above().relative(side),side,n);
            require(p.equals(SlidePlan.decode(p.encode())),"plan round trip");
            var result=p.survey(model,false,IRON_BLOCK);
            require(result.error()==null&&result.cargo().size()==n+2&&rail.equals(result.rail()),"support "+side+" "+n);
            var deployed=new HashMap<>(model);
            result.cargo().keySet().forEach(deployed::remove);
            result.cargo().forEach((pos,id)->deployed.put(p.at(pos,true),SlidePlan.material(id)));
            require(result.equals(p.survey(deployed,true,IRON_BLOCK)),"reverse survey");
            deployed.put(rail.above().relative(side,-n),GLASS.defaultBlockState());
            require(p.survey(deployed,true,IRON_BLOCK).error()!=null,"occupied return");
            var stop=rail.above().relative(side);
            model.put(stop,GLASS.defaultBlockState());
            require(stop.equals(p.survey(model,false,IRON_BLOCK).fault()),"sweep");
            model.remove(stop);model.put(rail.above(2),CHEST.defaultBlockState());
            require(p.survey(model,false,IRON_BLOCK).error()!=null,"non-movable");
            model.remove(rail.above(2));
            model.put(rail.above(2).relative(side.getClockWise()),GLASS.defaultBlockState());
            require(p.survey(model,false,IRON_BLOCK).error()!=null,"unsupported remaining structure");
            model.remove(rail.above(2).relative(side.getClockWise()));model.remove(rail);
            require(p.survey(model,false,IRON_BLOCK).error()!=null,"missing support");
            var tag=new CompoundTag();tag.putByteArray("Rail",p.encode());tag.putBoolean("RailOpen",true);
            var motion=new Slide();motion.read(tag,false);
            require(motion.open&&!motion.moving()&&motion.out(),"deployed state");
            tag.putByteArray("RailStock",new byte[]{(byte)rail.getX(),1,(byte)rail.getZ(),9});
            motion.read(tag,true);
            require(motion.moving()&&motion.position(0)==n&&motion.position(p.duration())==0,"return motion");
            for(int t=1;t<=p.duration();t++)require(motion.position(t)<=motion.position(t-1),"backward");
            var live=new CompoundTag();motion.write(live);
            var restart=new Slide();restart.read(live,false);
            require(restart.cargo().equals(motion.cargo())&&restart.plan.equals(p)&&restart.open,"recovery data");
            require(motion.leaf(0)==0&&motion.leaf(p.duration())==0&&motion.leaf(p.duration()*.5)==40,"leaf stops");
            for(double t=0;t<=p.duration();t+=.125){
                float fold=CabinMotion.fold(t,p.duration());
                float step=CabinMotion.travel(t,p.duration());
                float lift=CabinMotion.floor(t,p.duration());
                require(lift==0||step==1,"raise the floor only after the wall clears");
                require(Math.abs(lift-motion.floor(p.duration()-t))<.00001,"preview matches returning floor");
                require(step==0||step==1||fold==1,"translate only after securing");
                var jack=CabinMotion.jack(40*fold);
                require(jack.length()>10&&jack.length()<14&&jack.endY()<15,"piston stroke");
            }
            for(int t=0;t<=p.duration();t++)
                require(Math.abs(motion.leaf(t)-motion.leaf(p.duration()-t))<.001,"symmetric lift");
            for(int veto=1;veto<=p.duration();veto++){
                var interrupted=live.copy();interrupted.putLong("RailBrake",veto);
                restart.read(interrupted,true);
                require(restart.returning()&&motion.position(veto)==restart.position(veto)
                    &&motion.leaf(veto)==restart.leaf(veto),"reverse at the same pose");
                for(double t=veto;t<2*veto+3;t+=.25){
                    require(restart.position(t)>=restart.position(t-.25)||t==veto,"no movement into obstruction");
                    require(restart.position(t)==n||restart.position(t)==0||restart.leaf(t)==40,"secure cargo reversing");
                }
                require(restart.position(2*veto+2)==n&&restart.leaf(2*veto+2)==0,"reverse completes");
                var returning=new CompoundTag();restart.write(returning);
                require(returning.getLong("RailBrake")==veto,"synchronise reversal");
            }
            live.remove("RailLoad");
            for(int id=Loft.DESK;id<=Loft.LAST;id++){
                live.putByteArray("RailStock",new byte[]{(byte)rail.getX(),1,(byte)rail.getZ(),(byte)id});
                restart.read(live,false);
                require(restart.moving()&&restart.cargo().containsValue(id),"furniture state");
            }
            live.putByteArray("RailStock",new byte[]{(byte)rail.getX(),1,(byte)rail.getZ(),104});
            restart.read(live,true);
            require(!restart.moving(),"invalid stock");
            // Only the modern cargo format can carry cuttings. The old
            // four-byte record must still reject everything above 103.
            for(int id=Loft.LAST+1;id<=SlidePlan.LAST+1;id++){
                live.putByteArray("RailLoad",java.nio.ByteBuffer.allocate(9)
                    .putLong(rail.above().asLong()).put((byte)id).array());
                restart.read(live,false);
                require(restart.moving()==(id<=SlidePlan.LAST),"live cutting bounds");
                if(restart.moving())require(restart.cargo().get(rail.above())==id,"live cutting state");
            }
        }
        // Same stroke at 20 and 80 fps, including the free swing after the latch.
        var coarse=new CabinMotion.Pendulum();
        var fine=new CabinMotion.Pendulum();
        float peak=0,tail=0;
        int duration=CabinMotion.duration(2);
        for(int i=0;i<=4*(duration+100);i++){
            double now=i/4.;
            float step=2*CabinMotion.travel(now,duration);
            float tilt=fine.sample(now,step);
            if(i%4==0)require(Math.abs(tilt-coarse.sample(now,step))<2,"frame-rate dependence");
            peak=Math.max(peak,Math.abs(tilt));
            if(now>=duration)tail=Math.max(tail,Math.abs(tilt));
        }
        require(peak>7&&peak<=20&&tail>.6&&tail<peak,"pendulum impulse and damping");
        require(Math.abs(fine.sample(duration+101,2))<.02,"comes to rest");
        require(fine.sample(3,0)==0,"rewind resets pendulum");
        require(SlidePlan.decode(new byte[0])==null,"old saves");
        require(SlidePlan.decode(new byte[]{1,1,1,2,2,2,4,1})==null,"direction");
        require(SlidePlan.decode(new byte[]{1,1,1,12,6,12,1,1})==null,"volume");
        require(SlidePlan.decode(new byte[]{0,0,0,2,2,2,1,1})==null,"keel");
        require(SlidePlan.decode(new byte[]{1,1,1,15,2,2,3,1})!=null,"old border no longer blocks travel");
        require(SlidePlan.decode(new byte[]{1,1,1,2,2,2,1,7})==null,"travel");
        System.out.println("Slide checks passed: 24 tracks, return survey, bounds, obstacles, materials and recovery tags");
    }

    private static void sky(){
        for(int width:new int[]{3,4,9})for(int travel=1;travel<=6;travel++){
            var plan=new SlidePlan(new BlockPos(1,1,0),new BlockPos(width,4,7),Direction.UP,travel,true);
            require(plan.equals(SlidePlan.decode(plan.encode())),"roof plan");
            var model=new HashMap<BlockPos,BlockState>();
            for(int x=0;x<=width+1;x++){
                model.put(new BlockPos(x,0,0),(x==1?IRON_BLOCK:STONE).defaultBlockState());
                if(x==0||x==width+1)for(int y=1;y<=3;y++)
                    model.put(new BlockPos(x,y,0),STONE.defaultBlockState());
                else for(int z=0;z<=7;z++){
                    model.put(new BlockPos(x,1,z),SPRUCE_PLANKS.defaultBlockState());
                    model.put(new BlockPos(x,4,z),GLASS.defaultBlockState());
                }
            }
            var result=plan.survey(model,false,IRON_BLOCK);
            require(result.error()==null&&result.cargo().size()==16*width,"roof survey "+result.error());
            var swept=new HashSet<BlockPos>();
            for(var pos:plan.sweep())require(swept.add(pos.immutable()),"overlap in sweep");
            var target=new HashSet<BlockPos>();
            for(var pos:result.cargo().keySet()){
                var to=plan.at(pos,true);
                require(swept.contains(to)&&target.add(to)&&plan.home(to,true).equals(pos),"roof bijection");
            }
            for(double t=0;t<=plan.duration();t+=.25)
                require(plan.roof(t)==1||plan.stroke(t)==0,"roof before lift");
            var stop=plan.at(plan.high(),true);
            model.put(stop,STONE.defaultBlockState());
            require(stop.equals(plan.survey(model,false,IRON_BLOCK).fault()),"rain canopy obstruction");
            model.remove(stop);
            model.remove(new BlockPos(0,3,0));
            require(plan.survey(model,false,IRON_BLOCK).error()!=null,"no unsupported roof");
        }
    }

    private static void rooms(){
        var controller=new Slide();
        var group=controller.rooms;
        var lift=new SlidePlan(new BlockPos(20,1,0),new BlockPos(23,4,6),Direction.UP,4,true);
        var study=new SlidePlan(new BlockPos(-10,2,12),new BlockPos(-4,5,17),Direction.WEST,3);
        group.fit(lift,lift.low().below());
        group.fit(study,study.low().below());
        require(group.multiple()&&group.at(lift.low().below()).equals(lift),"independent controls");
        controller.open=true;
        var tag=new CompoundTag();
        controller.write(tag);
        var copy=new Slide();
        copy.read(tag,false);
        require(copy.rooms.open(study)&&!copy.rooms.open(lift)&&copy.out(),"multiple room save");
        copy.rooms.remove(study);
        require(!copy.out()&&!copy.rooms.multiple()&&copy.plan.equals(lift),"remove preserves neighbours");
        var retuned=new SlidePlan(lift.low(),lift.high(),Direction.UP,2,false);
        copy.rooms.fit(retuned,lift.low().below());
        require(copy.plan.equals(retuned)&&!copy.rooms.known(lift),"retune existing bearing");
    }
}
