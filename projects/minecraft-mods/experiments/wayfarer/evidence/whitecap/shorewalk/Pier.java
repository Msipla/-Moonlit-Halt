package dev.mispla.wayfarer;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.*;
import static net.minecraft.world.level.block.Blocks.*;
import static net.minecraft.core.Direction.*;
import static dev.mispla.wayfarer.Furnishing.*;

final class Pier extends Yacht {
    static final BlockPos QUAY=new BlockPos(12,70,-15);
    static void place(ServerLevel w){
        var pier=new Pier();
        pier.shed();
        pier.stock.keySet().removeIf(p -> p.getX()<2 && Math.abs(p.getZ())>3 && p.getY()<2);
        pier.stock.forEach((p,b)->w.setBlock(QUAY.offset(p),b,Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE));
    }
    void shed(){
        for(int z=-9;z<=9;z++)for(int x=0;x<=16;x++){
            if(x<3&&Math.abs(z)>7)continue;
            boolean rim=x==0||x==16||Math.abs(z)==9;
            put(x,-2,z,rim?DARK_PRISMARINE:SPRUCE_PLANKS);
            put(x,-1,z,rim?STRIPPED_SPRUCE_WOOD:x==5||z==2?BIRCH_PLANKS:TEAK.block());
        }
        for(int z:new int[]{-7,-3,4,7})for(int x:new int[]{1,6,14}){
            if(x==1&&z==-3)continue;
            for(int y=-3;y<=4;y++)put(x,y,z,y==3?OCHRE_FROGLIGHT:y==4?DARK_PRISMARINE:STRIPPED_DARK_OAK_WOOD);
        }
        for(int z=-8;z<=8;z++)for(int x=0;x<=15;x++){
            int y=4+Math.min(3,Math.min(x,15-x)/2);
            if(x==0&&Math.abs(z)<=2)continue;
            put(x,y,z,x==0||x==15?SMOOTH_QUARTZ:Math.abs(z)==8?DARK_PRISMARINE:
                (x==7||x==8)&&z%4!=0?LIGHT_BLUE_STAINED_GLASS:WAXED_OXIDIZED_CUT_COPPER);
            if(y>4&&(x%2==0&&x<=6||(15-x)%2==0&&x>=9))put(x,y-1,z,STRIPPED_SPRUCE_WOOD);
        }
        for(int z:new int[]{-7,-3,4,7}){
            for(int x=1;x<15;x++)put(x,4,z,STRIPPED_DARK_OAK_WOOD);
            light(4,3,z);light(10,3,z);
        }
        // The west lamp sees the vessel. Its open signal releases the counter,
        // then the reading light on the far side of the table.
        put(0,0,-3,BerthLamp.LAMP.defaultBlockState().setValue(BerthLamp.FACING,WEST));
        for(int x=0;x<=3;x++)put(x,1,-3,Wayfarer.VALANCE.defaultBlockState().setValue(Valance.FACING,SOUTH));
        for(int x=1;x<=2;x++)put(x,0,-3,TABLE.state(TABLE.start+4));
        put(3,0,-3,Wayfarer.LAMP);
        place(4,0,-3,GARDEN,SOUTH);
        put(0,0,0,BARREL.defaultBlockState().setValue(BarrelBlock.FACING,WEST));
        put(1,0,0,PatternPress.BLOCK.defaultBlockState().setValue(PatternPress.FRONT,WEST));
        put(2,0,0,Carousel.BLOCK.defaultBlockState().setValue(Interior.FRONT,WEST));
        for(int z=-6;z<=6;z++){
            if(z==-3||z==4)continue;
            box(14,0,z,WEST);
            place(14,1,z,z%2==0?HATCH:JOURNALS,WEST);
            if(z%2==0)put(14,2,z,BOOKSHELF);
        }
        for(int x=7;x<14;x++){
            put(x,0,7,x==9?CRAFTING_TABLE:x==10?SMITHING_TABLE:STRIPPED_SPRUCE_WOOD);
            place(x,1,7,x==9?CLOCK:x%2==0?GARDEN:CUPS,NORTH);
        }
        for(int z:new int[]{-6,4}){
            for(int x=8;x<=11;x++)place(x,0,z,TABLE,SOUTH);
            for(int x:new int[]{8,10})place(x,0,z+1,CHAIR,NORTH);
        }
    }
}
