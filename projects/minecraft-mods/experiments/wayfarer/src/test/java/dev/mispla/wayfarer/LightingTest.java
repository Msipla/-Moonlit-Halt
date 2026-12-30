package dev.mispla.wayfarer;

import java.util.Map;
import net.minecraft.core.*;
import net.minecraft.world.level.block.state.BlockState;
import static net.minecraft.world.level.block.Blocks.*;
import static dev.mispla.wayfarer.LightCast.*;

final class LightingTest {
    private static void require(boolean yes,String why){if(!yes)throw new AssertionError(why);}
    static void check(){
        var grid=new BlockState[SIZE];
        var lamp=new LightCast(grid,Form.SHADE,Direction.SOUTH);
        float pool=lamp.sample(1,-.26f,.5f,Direction.UP);
        require(pool>lamp.sample(.5f,-.4f,.5f,Direction.UP),"shadow under the stem");
        require(pool>3*lamp.sample(.5f,.61f,1.51f,Direction.NORTH),"shade cuts side spill");
        require(lamp.sample(.5f,-.4f,.5f,Direction.DOWN)==0,"no backfaces");
        require(lamp.sample(.5f,-4,.5f,Direction.UP)==0,"local only");
        for(var side:Direction.Plane.HORIZONTAL){
            int x=side.getStepX(),z=side.getStepZ();
            int near=index(x,0,z),far=index(2*x,0,2*z);
            float a=.5f+1.49f*x,c=.5f+1.49f*z;
            grid[near]=SPRUCE_PLANKS.defaultBlockState();
            grid[far]=STONE.defaultBlockState();
            var cast=new LightCast(grid,Form.PENDANT,side);
            require(cast.through(a,.5f,c)==0,"wood blocks "+side);
            cast.bake();
            require(cast.faces.size()==1,"occluded face excluded");
            grid[near]=GLASS.defaultBlockState();
            cast=new LightCast(grid,Form.PENDANT,side);
            float pass=cast.through(a,.5f,c);
            require(pass>.8f&&pass<1,"glass transmits "+side);
            grid[far]=null;
            grid[index(x,-1,z)]=SPRUCE_PLANKS.defaultBlockState();
            cast=new LightCast(grid,Form.PENDANT,side);
            cast.bake();
            require(cast.faces.stream().anyMatch(face->face.normal()==side&&face.n()==3),"sunlit edge on sill");
            grid[index(x,-1,z)]=null;
            grid[near]=SPRUCE_SLAB.defaultBlockState();
            cast=new LightCast(grid,Form.SCONCE,side);
            require(cast.through(a,.12f,c)==0&&cast.through(a,.9f,c)==1,"light clears slab "+side);
            grid[near]=grid[far]=null;
        }
        // At each crossing, carried geometry blocks but never receives
        // the second (stationary) contribution a second time.
        var cargo=new BlockState[SIZE];
        java.util.Arrays.fill(cargo,AIR.defaultBlockState());
        grid[index(0,-1,0)]=cargo[index(0,-1,0)]=OAK_PLANKS.defaultBlockState();
        grid[index(1,0,0)]=OAK_PLANKS.defaultBlockState();
        var deck=new LightCast(grid,Form.PENDANT,Direction.SOUTH);
        deck.bake(cargo);
        require(deck.faces.size()==1&&deck.faces.get(0).normal()==Direction.WEST,"one receiver per frame");
        var start=BlockPos.ZERO.above();
        var rail=SlidePlan.between(start,start.east(3),Direction.SOUTH,2);
        var clear=RailView.roomLight(rail,Map.of(start,14,start.east(),9));
        var solid=RailView.roomLight(rail,Map.of(start,14,start.east(),1));
        require(clear.get(start.east(3))==12&&clear.size()==4,"light travels in moving room");
        require(solid.size()==2,"solid stops carried light");
    }
}
