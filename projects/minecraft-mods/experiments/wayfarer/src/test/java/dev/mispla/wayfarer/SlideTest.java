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
    static void check(){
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
                require(step==0||step==1||fold==1,"translate only after securing");
                var jack=CabinMotion.jack(40*fold);
                require(jack.length()>10&&jack.length()<14&&jack.endY()<15,"piston stroke");
            }
            for(int t=0;t<=p.duration();t++)
                require(Math.abs(motion.leaf(t)-motion.leaf(p.duration()-t))<.001,"symmetric lift");
            for(int id=Loft.DESK;id<=Loft.LAST;id++){
                live.putByteArray("RailStock",new byte[]{(byte)rail.getX(),1,(byte)rail.getZ(),(byte)id});
                restart.read(live,false);
                require(restart.moving()&&restart.cargo().containsValue(id),"furniture state");
            }
            live.putByteArray("RailStock",new byte[]{(byte)rail.getX(),1,(byte)rail.getZ(),104});
            restart.read(live,true);
            require(!restart.moving(),"invalid stock");
        }
        require(SlidePlan.decode(new byte[0])==null,"old saves");
        require(SlidePlan.decode(new byte[]{1,1,1,2,2,2,4,1})==null,"direction");
        require(SlidePlan.decode(new byte[]{1,1,1,12,6,12,1,1})==null,"volume");
        require(SlidePlan.decode(new byte[]{0,0,0,2,2,2,1,1})==null,"keel");
        require(SlidePlan.decode(new byte[]{1,1,1,15,2,2,3,1})==null,"border");
        require(SlidePlan.decode(new byte[]{1,1,1,2,2,2,1,7})==null,"travel");
        System.out.println("Slide checks passed: 24 tracks, return survey, bounds, obstacles, materials and recovery tags");
    }
}
