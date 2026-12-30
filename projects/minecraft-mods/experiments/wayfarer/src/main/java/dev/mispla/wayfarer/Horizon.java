package dev.mispla.wayfarer;

import java.util.Map;
import net.minecraft.core.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import static net.minecraft.world.level.block.Blocks.*;
import static net.minecraft.core.Direction.*;
import static dev.mispla.wayfarer.Furnishing.*;

/** An observatory at sea. The stair climbs to the reading floor's second
 * stop. The two shutters become sunshades over the side passages. */
final class Horizon extends Yacht {
    static final int ID=28;
    static final String TITLE="星渡号", PURPOSE="巡游星台";
    static final Room PILOT=new Room(new BlockPos(-4,1,-15),new BlockPos(4,5,-7));
    static final SlidePlan CHART=new SlidePlan(new BlockPos(-6,1,4),new BlockPos(-3,5,9),WEST,3);
    static final SlidePlan SKY=new SlidePlan(new BlockPos(-3,6,-5),new BlockPos(3,10,1),UP,3,true);
    static final Terrace.Bay WHARF=new Terrace.Bay(new BlockPos(5,1,6),EAST);
    private static final Block WHITE=SMOOTH_QUARTZ, BLUE=DARK_PRISMARINE, NIGHT=POLISHED_DEEPSLATE,
        LIP=SMOOTH_QUARTZ_SLAB, GOLD=WAXED_CUT_COPPER, COPPER=WAXED_CUT_COPPER_SLAB,
        WINDOW=LIGHT_BLUE_STAINED_GLASS, INK=CYAN_STAINED_GLASS, SUN=OCHRE_FROGLIGHT;

    static Hull.Blueprint build(){
        var h=new Horizon();
        h.hull();h.pilot();h.gallery();h.readingRoom();h.promenade();h.planetarium();h.outboard();
        return h.finish();
    }
    static void fit(Drive d,Map<BlockPos,BlockState> stock){
        equip(d,PILOT,stock);
        d.slide.rooms.fit(CHART,CHART.low().below());
        d.slide.rooms.fit(SKY,SKY.low().below());
        d.terrace.bay=WHARF;
    }
    private void hull(){
        // Flared bow, dark waterline, two stepped sponsons and a low tail.
        for(int z=-22;z<=20;z++){
            int beam=Math.min(6,Math.min(22+z,24-z));
            for(int x=-beam;x<=beam;x++){
                int a=Math.abs(x);
                if(z<20&&z>-22)put(x,0,z,a==beam?BLUE:NIGHT);
                if(z==20&&a<=1){stair(x,0,z,SPRUCE_STAIRS,NORTH);continue;}
                if(x==6&&z>=4&&z<=8)continue;
                put(x,1,z,a==beam?WHITE:a==beam-1?BLUE:TEAK.block());
            }
            for(int sign:new int[]{-1,1}){
                int x=sign*beam;
                if(z<-15){
                    stair(x,2,z,SMOOTH_QUARTZ_STAIRS,z<-20?SOUTH:sign<0?WEST:EAST);
                    if(z==-17||z==-21)put(x,3,z,SEA_LANTERN);
                }else if(z>13){
                    put(x,2,z,z==17||z==20?SUN:LIP);
                    if(z<17)put(x,3,z,INK);
                }else if(z<=-6){
                    guard(x,2,z,sign<0?WEST:EAST);
                }
            }
        }
        for(int x=-1;x<=1;x++)stair(x,1,19,SPRUCE_STAIRS,NORTH);
        put(0,0,0,Wayfarer.CORE);
        for(int i:new int[]{-1,1}){
            for(int z=-17;z<=16;z++){
                if(z>=3&&z<=9)continue;
                put(i*7,0,z,z==-17||z==16?SEA_LANTERN:BLUE);
                if(z<-13||z>13)put(i*7,1,z,LIP);
                else if(z%4==0)put(i*7,1,z,COPPER);
            }
            for(int z:new int[]{-14,-9,-5,0,5,10,15})put(i*2,0,z,Wayfarer.MOTOR);
            box(i*2,2,18,SOUTH);
            place(i*2,3,18,i>0?CUPS:GARDEN,SOUTH);
        }
        put(0,1,-19,SUN);put(0,2,-19,BLUE);put(0,3,-19,COPPER);
    }

    private void pilot(){
        for(int z=-15;z<=-7;z++)for(int x=-4;x<=4;x++){
            boolean end=z==-15||z==-7,edge=Math.abs(x)==4;
            put(x,5,z,edge||end?WHITE:CEILING.block());
            if(!edge&&!end)continue;
            for(int y=2;y<5;y++){
                boolean post=edge&&end||end&&Math.abs(x)==2||edge&&z==-11;
                put(x,y,z,post?(y==2?GOLD:WHITE):y==4?INK:y==2&&!end?BLUE:WINDOW);
            }
        }
        for(int side:new int[]{-1,1}){
            for(int z=-14;z<=-11;z++)for(int y=0;y<=1;y++)put(side,y,z,GLASS);
            for(int z=-15;z<=-7;z++){
                put(side*5,5,z,z==-13||z==-8?SUN:LIP);
                if(z<-13||z>-9)put(side*4,6,z,COPPER);
            }
            place(side*2,2,-12,CHAIR,NORTH);
            box(side*3,2,-8,NORTH);
            place(side*3,3,-8,side>0?CLOCK:JOURNALS,NORTH);
            place(side*3,4,-11,SCONCE,side>0?WEST:EAST);
            put(side*2,2,-9,SEA_RUG);
        }
        put(-4,1,-15,Wayfarer.BEACON);put(4,5,-7,Wayfarer.BEACON);
        var door=WARPED_DOOR.defaultBlockState().setValue(DoorBlock.FACING,NORTH);
        put(0,2,-7,door);put(0,3,-7,door.setValue(DoorBlock.HALF,DoubleBlockHalf.UPPER));
        put(0,2,-13,Wayfarer.HELM);
        put(2,2,-13,Wayfarer.RECORDER);put(-2,2,-13,CARTOGRAPHY_TABLE);
        light(0,4,-10);
        // Forward, open-air bridge.
        for(int z=-15;z<=-6;z++)for(int x=-3;x<=3;x++)
            put(x,6,z,z==-15||Math.abs(x)==3?BLUE:TEAK.block());
        for(int x=-3;x<=3;x++)guard(x,7,-15,NORTH);
        put(0,7,-13,Wayfarer.HELM);
        for(int i:new int[]{-1,1}){
            place(i,7,-12,CHAIR,NORTH);
            for(int z=-14;z<-6;z++)guard(3*i,7,z,i>0?EAST:WEST);
            place(2*i,7,-9,TABLE,NORTH);place(i,7,-9,CHAIR,i>0?EAST:WEST);
        }
    }

    private void gallery(){
        for(int z=-6;z<=13;z++){
            for(int x=-5;x<=5;x++){
                put(x,6,z,Math.abs(x)==5?WHITE:TEAK.block());
                if(Math.abs(x)<=3&&(z<4||z>9||x>-3))put(x,5,z,CEILING);
            }
            if(z>=4&&z<=9)continue;
            for(int i:new int[]{-1,1}){
                int w=z<=-5||z==13?5:6;
                for(int y=2;y<=5;y++)put(i*w,y,z,z==-6||z==3||z==10||z==13?
                    (y==2?GOLD:WHITE):y==2?BLUE:y==5?INK:WINDOW);
                if(w==6)put(i*6,6,z,LIP);
            }
        }
        for(int x=-4;x<=4;x++)if(Math.abs(x)>1){
            for(int y=2;y<=5;y++)put(x,y,13,Math.abs(x)==2?PANEL.block():y==2?BLUE:INK);
        }
        for(int z=-5;z<=12;z++){
            if(z%4==0)light(0,4,z);
            if(z%3!=0)put(0,2,z,SUN_RUG);
        }
        for(int sign:new int[]{-1,1}){
            for(int z:new int[]{-5,2,11}){
                put(4*sign,2,z,TEAK);put(4*sign,3,z,PANEL);
                place(4*sign,4,z,SCONCE,sign>0?WEST:EAST);
            }
            place(3*sign,2,12,GARDEN,SOUTH);
            box(4*sign,2,12,SOUTH);
        }
        // Sleeping alcove and a workshop. Keep the central aisle through to the hatch.
        place(-4,2,-4,BUNK,EAST);place(-4,2,-3,BUNK,EAST);
        place(-4,3,-4,BLIND,EAST);place(-4,3,-3,BLIND,EAST);
        put(-4,2,-2,BOOKSHELF);place(-4,3,-2,CLOCK,EAST);
        put(-4,2,-1,Wayfarer.DESK.defaultBlockState().setValue(Interior.FRONT,EAST));
        place(-3,2,-1,CHAIR,WEST);put(-4,2,0,CRAFTING_TABLE);put(-4,2,1,SMITHING_TABLE);
        place(-4,3,1,JOURNALS,EAST);
        box(4,2,-4,WEST);put(4,2,-3,Wayfarer.GALLEY);put(4,2,-2,TEAK);
        place(4,3,-2,CUPS,WEST);put(4,2,-1,CRAFTING_TABLE);
        place(4,2,0,TABLE,WEST);place(3,2,0,CHAIR,EAST);
        place(4,3,-4,HATCH,WEST);place(4,2,1,GARDEN,WEST);
        for(int z:new int[]{4,8}){
            box(4,2,z,WEST);place(4,3,z,z==4?CUPS:GARDEN,WEST);
            place(3,2,z,CHAIR,z==4?SOUTH:NORTH);
        }
        place(3,2,5,TABLE,SOUTH);
        for(int y=2;y<=5;y++)put(6,y,9,WHITE);
        put(5,1,6,Wayfarer.SILL.defaultBlockState().setValue(DeckMount.FACING,EAST));
        for(int i=0;i<Terrace.COUNT;i++)stock.put(WHARF.at(i,false),Loft.material(i<10?101:10));
    }

    private void readingRoom(){
        for(int z=4;z<=9;z++){
            for(int x=-6;x<=-3;x++){
                put(x,1,z,TEAK);put(x,5,z,x==-6?SMOOTH_QUARTZ:CEILING.block());
                put(x,0,z,Wayfarer.RAIL);
            }
            boolean end=z==4||z==9;
            for(int y=2;y<=4;y++){
                put(-6,y,z,end?PANEL.block():y==2?WARPED_PLANKS:INK);
                if(end)for(int x=-5;x<=-4;x++)put(x,y,z,y==2?BOOKSHELF:WINDOW);
            }
            if(end){
                put(-3,2,z,BOOKSHELF);put(-3,3,z,BOOKSHELF);
                place(-3,4,z,JOURNALS,z==4?SOUTH:NORTH);
            }
        }
        place(-5,2,5,GARDEN,EAST);place(-5,2,6,CHAIR,EAST);place(-5,2,7,CHAIR,EAST);
        place(-5,2,8,GARDEN,EAST);place(-4,2,6,TABLE,WEST);
        place(-5,4,6,SCONCE,EAST);put(-3,2,7,SEA_RUG);
    }

    private void promenade(){
        for(int i:new int[]{-1,1}){
            Direction side=i>0?EAST:WEST;
            for(int z=2;z<=12;z++){
                guard(i*5,7,z,side);
                if(z%4==3){
                    put(i*4,7,z,TEAK);place(i*4,8,z,GARDEN,side.getOpposite());
                    put(i*5,6,z,SUN);
                }
            }
            for(int n=0;n<5;n++)for(int x=3;x<=4;x++){
                int z=17-n;
                for(int y=2;y<n+2;y++)put(i*x,y,z,y==2?BLUE:TEAK.block());
                stair(i*x,2+n,z,SPRUCE_STAIRS,NORTH);
                for(int y=n+3;y<=6;y++)stock.remove(new BlockPos(i*x,y,z));
            }
            for(int z=14;z<18;z++){
                put(i*5,19-z,z,WHITE);put(i*5,20-z,z,INK);
            }
            place(i*2,7,10,CHAIR,NORTH);
            place(i*2,7,9,TABLE,SOUTH);
            place(i*3,7,8,GARDEN,SOUTH);
            for(int x=1;x<=2;x++)guard(i*x,7,13,SOUTH);
            // Raked copper shoulders and horizontal signal bars.
            for(int z=5;z<=7;z++){
                int x=i*4;
                for(int y=7;y<=10;y++)put(x,y,z,y==10?WHITE:z==6?INK:BLUE);
                put(x,11,z,z==5?LIP:GOLD);
                put(x,12,z,z==5?COPPER:z==6?SUN:BLUE);
                if(z==7){put(x,13,z,WHITE);put(x,14,z,LIGHTNING_ROD);}
                put(i*3,7,z,Wayfarer.SOLAR);
            }
        }
        put(0,7,13,SUN);
        for(int z=6;z<=11;z++)put(0,7,z,SEA_RUG);
        for(int z=3;z<=5;z++)for(int x=-1;x<=1;x++){
            stair(x,12-z,z,SPRUCE_STAIRS,NORTH);
            for(int y=7;y<12-z;y++)put(x,y,z,TEAK);
        }
        for(int x=-1;x<=1;x++)put(x,9,2,TEAK);
        for(int i:new int[]{-1,1}){
            for(int y=7;y<=9;y++)put(2*i,y,2,y==9?SUN:BLUE);
            for(int z=3;z<=5;z++)put(2*i,12-z,z,WHITE);
        }
    }

    private void planetarium(){
        for(int z=-5;z<=1;z++)for(int x=-3;x<=3;x++){
            int a=Math.abs(x),b=Math.abs(z+2);
            boolean edge=a==3||b==3,post=a==3&&b==3;
            // An eight-point wind rose, with an oculus above the table.
            int r=a+b;
            put(x,6,z,r==0?SEA_LANTERN:r==2?CUT_COPPER:r==3&&a*b==0?SMOOTH_QUARTZ:
                r<3||edge?WARPED_PLANKS:TEAK.block());
            put(x,10,z,post?CUT_COPPER:edge?SMOOTH_QUARTZ:r<2?GLASS:r==2?WINDOW:WARPED_PLANKS);
            if(post){
                put(x,5,z,Wayfarer.RAIL);
                put(x,7,z,CUT_COPPER);put(x,8,z,WHITE);put(x,9,z,SUN);
            }else if(edge&&!(z==1&&a<=1)&&!(a==3&&b==0)){
                put(x,7,z,INK);
            }
        }
        for(int i:new int[]{-1,1}){
            for(int z=-5;z<=1;z++){
                put(i*4,6,z,TEAK);
                put(i*5,6,z,WHITE);
                guard(i*5,7,z,i>0?EAST:WEST);
                if(z==-5||z==1){
                    put(i*5,7,z,BLUE);put(i*5,8,z,WHITE);put(i*5,9,z,SUN);
                }else put(i*5,9,z,GOLD);
            }
            place(i*2,7,-4,CHAIR,NORTH);
            place(i*2,7,0,GARDEN,NORTH);
        }
        put(0,7,-4,CARTOGRAPHY_TABLE);
        place(0,8,-4,CLOCK,SOUTH);
        place(1,7,-3,CHAIR,NORTH);
        place(-1,7,-3,CHAIR,NORTH);
    }

    private void outboard(){
        for(int i:new int[]{-1,1}){
            var side=i>0?EAST:WEST;
            for(int z:new int[]{-14,-2,11})put(i*7,0,z,Loft.material(RigPlan.Kind.WALK.code(side)));
            var foil=Loft.material(RigPlan.Kind.FOIL.code(side));
            put(i*7,0,-8,foil.setValue(RigSocket.LINK,RigPlan.Link.SURFACE.ordinal()));
            put(i*7,0,15,foil.setValue(RigSocket.LINK,RigPlan.Link.DEPTH.ordinal()));
            for(int z:new int[]{-12,-7,12}){
                for(int n=-1;n<=1;n++){
                    put(i*6,5,z+n,BLUE);
                    put(i*7,5,z+n,n==0?GOLD:WHITE);
                    put(i*7,6,z+n,n==0?SUN:LIP);
                }
                put(i*7,5,z,Loft.material(RigPlan.Kind.DUCT.code(side)));
            }
        }
    }
}
