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
        pier.lantern();
        System.out.println("CHECK/ shore "+pier.stock.size());
        pier.stock.forEach((p,b)->w.setBlock(QUAY.offset(p),b,Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE));
    }
    void shed(){
        for(int z=-9;z<=9;z++)for(int x=0;x<=16;x++){
            if(x<2&&Math.abs(z)>3||x==2&&Math.abs(z)>7)continue;
            boolean rim=x==0||x==2&&Math.abs(z)>3||x<2&&Math.abs(z)==3||x==16||Math.abs(z)==9;
            put(x,-2,z,rim?DARK_PRISMARINE:SPRUCE_PLANKS);
            put(x,-1,z,rim?STRIPPED_SPRUCE_WOOD:x==5||z==2?BIRCH_PLANKS:TEAK.block());
        }
        for(int z:new int[]{-7,-3,4,7})for(int x:new int[]{3,6,14}){
            if(x==3&&z==-3)continue;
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

    // Walk east along the birch stripe into a square stair tower.
    void lantern(){
        for(int x=17;x<=26;x++)for(int z=-8;z<=5;z++){
            boolean edge=x==26||Math.abs(z+1)>5;
            put(x,-2,z,edge?DARK_PRISMARINE:SPRUCE_PLANKS);
            put(x,-1,z,edge?STRIPPED_SPRUCE_WOOD:z==2?BIRCH_PLANKS:TEAK.block());
            if(z==-8||z==5||x==26)guard(x,0,z,x==26?EAST:z==5?SOUTH:NORTH);
        }
        for(int z:new int[]{-9,9})for(int x=3;x<=16;x++){
            guard(x,0,z,z>0?SOUTH:NORTH);
            if(x%4==0){put(x,0,z,STRIPPED_SPRUCE_WOOD);put(x,1,z,LANTERN);}
        }
        for(int z:new int[]{-7,7})for(int x:new int[]{3,6,14})
            for(int y=-4;y>=-7;y--)put(x,y,z,STRIPPED_DARK_OAK_WOOD);
        int cx=21,cz=-2;
        for(int x=-3;x<=3;x++)for(int z=-3;z<=3;z++){
            int r=Math.max(Math.abs(x),Math.abs(z));
            int d=Math.abs(x)+Math.abs(z);
            if(d==6)continue;
            if(r==3)for(int y=-5;y<=11;y++){
                if(z==3&&Math.abs(x)<=1&&y>=0&&y<=2)continue;
                put(cx+x,y,cz+z,y<0||y==4||y==9?DARK_PRISMARINE:
                    d==3&&y%5>0&&y%5<4?CYAN_STAINED_GLASS:y==5||y==10?WAXED_OXIDIZED_CUT_COPPER:SMOOTH_QUARTZ);
            }
            put(cx+x,12,cz+z,r==3?DARK_PRISMARINE:TEAK.block());
            if(r==3)guard(cx+x,13,cz+z,Math.abs(x)==3?(x>0?EAST:WEST):z>0?SOUTH:NORTH);
            if(r<=1)for(int y=13;y<=16;y++)
                put(cx+x,y,cz+z,y==13||y==16?DARK_PRISMARINE:d==2?STRIPPED_SPRUCE_WOOD:OCHRE_FROGLIGHT);
            if(r==2&&d<4)put(cx+x,16,cz+z,WAXED_OXIDIZED_CUT_COPPER_SLAB);
        }
        // Twelve risers and four level corners terminate on the viewing gallery.
        for(int y=0;y<12;y++)put(cx,y,cz,y%4==2?OCHRE_FROGLIGHT:STRIPPED_DARK_OAK_WOOD);
        for(int i=0;i<4;i++){
            Direction rise=new Direction[]{NORTH,EAST,SOUTH,WEST}[i];
            var corner=new BlockPos(cx,0,cz).relative(rise.getOpposite(),2).relative(rise.getCounterClockWise(),2);
            for(int t=0;t<=3;t++){
                var p=corner.relative(rise,t);
                int y=i*3+t-1;
                stock.put(p.atY(y),t==0?SPRUCE_PLANKS.defaultBlockState():SPRUCE_STAIRS.defaultBlockState().setValue(StairBlock.FACING,rise));
                if(y>=8)stock.remove(p.atY(12));
                if(y>0)stock.put(p.atY(y-1),STRIPPED_SPRUCE_WOOD.defaultBlockState());
            }
        }
        put(cx-2,11,cz+2,SPRUCE_PLANKS);
        put(cx-2,12,cz+2,SPRUCE_STAIRS.defaultBlockState().setValue(StairBlock.FACING,WEST));
        for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++)put(cx+x,17,cz+z,WAXED_OXIDIZED_CUT_COPPER);
        put(cx,18,cz,LIGHTNING_ROD);
    }
}
