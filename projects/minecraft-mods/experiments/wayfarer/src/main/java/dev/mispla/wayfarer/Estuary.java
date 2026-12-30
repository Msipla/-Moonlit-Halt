package dev.mispla.wayfarer;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import static net.minecraft.world.level.block.Blocks.*;
import static net.minecraft.core.Direction.*;
import static dev.mispla.wayfarer.Furnishing.*;

/** The long-distance tender. A kit is just a starting arrangement of real
 * building materials. After launching it uses the normal owner's refit path. */
final class Estuary {
    static final int ID=27;
    static final String TITLE="长汐号", PURPOSE="四栖行宫";
    static final Room WATCH=new Room(new BlockPos(-3,1,-10),new BlockPos(3,5,-4));
    static final SlidePlan SALON=new SlidePlan(new BlockPos(-5,1,1),new BlockPos(-3,5,6),WEST,2);
    static final Terrace.Bay LANDING=new Terrace.Bay(new BlockPos(4,1,4),EAST);
    private static final Block TEAL=DARK_PRISMARINE, WHITE=SMOOTH_QUARTZ, GLINT=WAXED_CUT_COPPER,
        SMOKE=CYAN_STAINED_GLASS, SHADE=POLISHED_DEEPSLATE, RIM=SMOOTH_QUARTZ_SLAB;
    private final Map<BlockPos,BlockState> stock=new LinkedHashMap<>();

    static Hull.Blueprint build(){
        var s=new Estuary();
        s.hull();s.observatory();s.saloon();s.landing();s.flybridge();s.plant();
        var ends=org.valkyrienskies.mod.common.assembly.ShipAssembler.findMinAndMax(s.stock.keySet());
        return new Hull.Blueprint(s.stock,ends.getFirst(),ends.getSecond());
    }
    static void fit(Drive d,Map<BlockPos,BlockState> stock){
        var motors=stock.entrySet().stream().filter(e->Engine.motor(e.getValue())).map(Map.Entry::getKey).toList();
        d.custom(WATCH,motors);
        d.rig=RigPlan.survey(stock);
        d.slide.plan=SALON;
        d.terrace.bay=LANDING;
    }
    private void put(int x,int y,int z,BlockState s){stock.put(new BlockPos(x,y,z),s);}
    private void put(int x,int y,int z,Block b){put(x,y,z,b.defaultBlockState());}
    private void put(int x,int y,int z,Furnishing b){put(x,y,z,b.block());}
    private void place(int x,int y,int z,Furnishing part,Direction face){
        put(x,y,z,part.state(part.start+face.get2DDataValue()+(part==SCONCE?8:0)));
    }
    private void box(int x,int y,int z,Direction face){
        put(x,y,z,Wayfarer.CABINET.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING,face));
    }
    private void guard(int x,int y,int z,Direction face){
        put(x,y,z,Wayfarer.GUARD.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING,face));
    }
    private void stair(int x,int y,int z,Block wood,Direction side){
        put(x,y,z,wood.defaultBlockState().setValue(StairBlock.FACING,side));
    }
    private void light(int x,int y,int z){put(x,y,z,PENDANT.state(62));}

    // Two chines, a raised prow, a stepped bathing platform and a single
    // clear strip down the middle from the transom to the pressure door.
    private void hull(){
        for(int z=-15;z<=13;z++){
            int beam=z<-10?15+z:z<-5?4:z>11?3:z>8?4:5;
            for(int x=-beam;x<=beam;x++){
                int r=Math.abs(x);
                if(z>=-13&&z<=12&&r<=Math.min(4,beam))put(x,0,z,r==beam||r==4?TEAL:SHADE);
                if(x==5&&z>=2&&z<=6)continue;
                if(z==13&&r<=1){stair(x,0,z,SPRUCE_STAIRS,NORTH);continue;}
                if(r==beam)put(x,1,z,z<-10?WHITE:TEAL);
                else put(x,1,z,TEAK);
            }
            if(z<-10)for(int sign:new int[]{-1,1}){
                stair(sign*beam,2,z,SMOOTH_QUARTZ_STAIRS,z<-14?SOUTH:sign>0?EAST:WEST);
                if(z==-11)put(sign*beam,3,z,SEA_LANTERN);
                if(z<=-12&&z>=-14)put(sign*beam,0,z,TEAL);
            }
        }
        for(int x=-1;x<=1;x++)stair(x,1,12,SPRUCE_STAIRS,NORTH);
        for(int i:new int[]{-1,1}){
            for(int z=8;z<=12;z++){
                int edge=z>11?3:z>8?4:5;
                put(i*edge,2,z,z==11?OCHRE_FROGLIGHT:z>=10?RIM:WHITE);
                if(z==8||z==9)put(i*edge,3,z,SMOKE);
                if(z==10||z==12)guard(i*edge,2,z,i<0?WEST:EAST);
            }
            put(2*i,2,12,SPRUCE_SLAB);
            put(3*i,2,10,TEAK);
            place(3*i,3,10,GARDEN,SOUTH);
            put(2*i,1,13,SEA_LANTERN);
        }
        put(0,0,0,Wayfarer.CORE);
    }

    private void observatory(){
        for(int z=-10;z<=-4;z++)for(int x=-3;x<=3;x++){
            boolean end=z==-10||z==-4;
            boolean side=Math.abs(x)==3;
            if(z<-7&&Math.abs(x)==1)put(x,1,z,GLASS);
            put(x,5,z,end||side?WHITE:CEILING.block());
            if(!end&&!side)continue;
            for(int y=2;y<=4;y++){
                boolean post=end&&side||z==-4&&Math.abs(x)==1;
                put(x,y,z,post?(y==2?GLINT:WHITE):y==2&&z!=-10?TEAL:y==4?SMOKE:LIGHT_BLUE_STAINED_GLASS);
            }
        }
        // Keel windows look down through the forward floor.
        for(int x:new int[]{-1,1})for(int z=-9;z<=-8;z++)put(x,0,z,GLASS);
        put(-3,1,-10,Wayfarer.BEACON);put(3,5,-4,Wayfarer.BEACON);
        var hatch=WARPED_DOOR.defaultBlockState().setValue(DoorBlock.FACING,NORTH);
        put(0,2,-4,hatch);put(0,3,-4,hatch.setValue(DoorBlock.HALF,DoubleBlockHalf.UPPER));
        put(0,2,-8,Wayfarer.HELM);
        place(0,2,-6,CHAIR,NORTH);
        put(2,2,-8,Wayfarer.RECORDER);
        put(-2,2,-8,CARTOGRAPHY_TABLE);
        place(-2,3,-5,CLOCK,NORTH);
        box(-2,2,-5,NORTH);
        place(2,2,-5,GARDEN,NORTH);
        light(0,4,-7);
        for(int i:new int[]{-1,1})for(int z=-10;z<=-4;z++){
            if(z==-10||z==-4)put(i*4,2,z,WHITE);
            else guard(i*4,2,z,i<0?WEST:EAST);
            put(i*4,5,z,z==-6?OCHRE_FROGLIGHT:RIM);
        }
    }

    private void saloon(){
        for(int z=-3;z<=8;z++){
            for(int x=-4;x<=4;x++)put(x,6,z,Math.abs(x)==4?WHITE:TEAK.block());
            for(int sign:new int[]{-1,1}){
                if(sign>0&&z>=2&&z<=6||sign<0&&z>=1&&z<=6)continue;
                int x=(z<=-3?4:5)*sign;
                for(int y=2;y<=5;y++)put(x,y,z,z==-3||z==7||z==0&&sign<0||z==1&&sign>0?
                    (y==2?GLINT:WHITE):y==2||y==5?TEAL:SMOKE);
                if(z<7)put(x,6,z,RIM);
            }
        }
        for(int x=-3;x<=3;x++)if(x!=0)put(x,5,-3,CEILING);
        for(int x=-3;x<=3;x++){
            if(x>-2&&x<1)continue;
            for(int y=2;y<=5;y++)put(x,y,8,Math.abs(x)==3?PANEL.block():SMOKE);
        }
        // Workshop by the pressure door. The port engine cabinet and the
        // chart desk stay accessible with both sides stowed.
        put(-3,2,-3,SMITHING_TABLE);put(-3,2,-2,CRAFTING_TABLE);
        put(-3,2,-1,Wayfarer.DESK.defaultBlockState().setValue(Interior.FRONT,EAST));
        box(-3,2,0,EAST);
        place(-3,3,-3,JOURNALS,EAST);
        place(-4,4,-2,SCONCE,EAST);
        place(-1,3,-3,CLOCK,SOUTH);
        put(-2,2,-1,SEA_RUG);
        // Galley with the pantry on the water side of the aisle.
        box(3,2,-3,SOUTH);put(3,2,-2,Wayfarer.GALLEY);
        put(3,2,-1,TEAK);place(3,3,-1,CUPS,WEST);
        put(3,2,0,CRAFTING_TABLE);
        box(3,2,1,WEST);
        put(4,2,1,TEAK);
        put(4,2,0,PANEL);put(4,3,0,BOOKSHELF);put(4,4,0,TEAK);
        put(4,2,7,TEAK);put(4,3,7,PANEL);put(4,4,7,TEAK);
        place(4,2,2,TABLE,SOUTH);
        place(3,2,2,CHAIR,EAST);
        place(4,3,1,CUPS,SOUTH);
        place(4,4,1,SCONCE,SOUTH);
        place(3,3,1,GARDEN,WEST);
        place(3,3,-3,HATCH,SOUTH);
        place(4,4,-2,SCONCE,WEST);
        for(int z:new int[]{-1,3,7})light(0,5,z);
        for(int z=-2;z<=6;z++){
            put(-2,6,z,CEILING);
            put(2,6,z,CEILING);
            if(z!=0&&z!=5)put(-1,2,z,SEA_RUG);
        }
        for(int z:new int[]{-1,0,1})put(1,2,z,SEA_RUG);
        place(3,2,6,GARDEN,WEST);place(4,2,6,CHAIR,WEST);
        place(4,4,6,SCONCE,NORTH);
        box(-2,2,7,NORTH);place(-2,3,7,GARDEN,NORTH);
        for(int z=1;z<=6;z++){
            for(int x=-5;x<=-3;x++){
                put(x,1,z,TEAK);
                put(x,5,z,x==-5?SMOOTH_QUARTZ:CEILING.block());
            }
            for(int y=2;y<=4;y++){
                put(-5,y,z,z==1||z==6?PANEL.block():y==2?WARPED_PLANKS:CYAN_STAINED_GLASS);
                if(z==1||z==6)put(-4,y,z,y==2?WARPED_PLANKS:LIGHT_BLUE_STAINED_GLASS);
            }
            // The outer bearing holds the carriage. The two banks inboard
            // lift their planked tops only when the carriage clears them.
            put(-3,0,z,Wayfarer.RAIL);put(-4,0,z,Wayfarer.RAIL);
        }
        for(int z=2;z<=5;z++)place(-4,2,z,z==3||z==4?CHAIR:GARDEN,EAST);
        for(int z:new int[]{1,6}){
            put(-3,2,z,TEAK);
            place(-3,3,z,z==1?JOURNALS:CUPS,z==1?SOUTH:NORTH);
        }
        place(-3,2,2,TABLE,SOUTH);place(-3,2,5,TABLE,NORTH);
        place(-4,4,3,SCONCE,EAST);
        put(-5,0,4,Wayfarer.RAIL);
        put(1,2,3,SUN_RUG);put(1,2,4,SUN_RUG);
        put(4,1,4,Wayfarer.SILL.defaultBlockState().setValue(DeckMount.FACING,EAST));
        for(int i=0;i<Terrace.COUNT;i++)
            stock.put(LANDING.at(i,false),Loft.material(i<10?101:10));
    }

    private void landing(){
        // Rise five steps from the stern, with a two-wide through stair.
        for(int i=0;i<5;i++)for(int x=1;x<=2;x++){
            for(int y=2;y<2+i;y++)put(x,y,11-i,y==2?TEAL:TEAK.block());
            stair(x,2+i,11-i,SPRUCE_STAIRS,NORTH);
            if(i!=4)stock.remove(new BlockPos(x,6,11-i));
            for(int y=3+i;y<=5;y++)stock.remove(new BlockPos(x,y,11-i));
        }
        for(int z=7;z<=10;z++){
            put(3,12-z,z,WHITE);
            put(3,13-z,z,SMOKE);
        }
        box(-2,2,9,SOUTH);
        place(-2,3,9,CUPS,SOUTH);
        place(-2,4,9,SCONCE,SOUTH);
        place(-2,2,11,CHAIR,NORTH);
        place(-1,2,11,TABLE,NORTH);
        for(int x=-3;x<=-1;x++)put(x,6,9,RIM);
        for(int z=7;z<=8;z++)guard(-4,7,z,WEST);
        for(int x=-3;x<=0;x++)guard(x,7,8,SOUTH);
        place(-2,7,6,CHAIR,SOUTH);
        place(-1,7,6,CHAIR,SOUTH);
        place(-2,7,5,GARDEN,SOUTH);
        place(2,7,5,GARDEN,SOUTH);
    }

    private void flybridge(){
        for(int z=-9;z<=-4;z++){
            int span=z==-9?2:3;
            for(int x=-span;x<=span;x++){
                put(x,6,z,TEAK);
                if(z==-9)guard(x,7,z,NORTH);
                else if(Math.abs(x)==span)put(x,7,z,SMOKE);
            }
        }
        put(0,7,-7,Wayfarer.HELM);
        for(int x:new int[]{-1,1})place(x,7,-6,CHAIR,NORTH);
        // The low windscreen steps back into a more sheltered upper house.
        for(int z=-5;z<=6;z++)for(int sign:new int[]{-1,1}){
            if(Math.abs(z)==4)put(4*sign,7,z,OCHRE_FROGLIGHT);
            else guard(sign*4,7,z,sign<0?WEST:EAST);
            if(z>=-3&&z<=4){
                put(3*sign,7,z,WHITE);
                for(int y=8;y<=9;y++)put(3*sign,y,z,z==-3||z==4?WHITE:SMOKE);
                put(4*sign,10,z,RIM);
            }
        }
        for(int z:new int[]{-3,4})for(int x=-2;x<=2;x++)if(x!=(z==4?1:0)){
            for(int y=7;y<=9;y++)put(x,y,z,y==7?TEAL:LIGHT_BLUE_STAINED_GLASS);
        }
        // Paired beds are across the grain of the aisle. The writing nook
        // faces the eastern windows. A narrow bypass leads out to the bow.
        for(int z=-1;z<=0;z++)place(-2,7,z,BUNK,EAST);
        place(-2,8,-2,SCONCE,EAST);
        box(-2,7,1,EAST);place(-2,8,1,JOURNALS,EAST);
        put(-2,7,2,BOOKSHELF);put(-2,8,2,BOOKSHELF);
        place(-2,9,1,BLIND,EAST);
        put(2,7,0,Wayfarer.DESK.defaultBlockState().setValue(Interior.FRONT,WEST));
        place(1,7,0,CHAIR,EAST);place(2,7,-1,GARDEN,WEST);
        place(2,8,1,CLOCK,WEST);
        put(0,7,2,SEA_RUG);put(-1,7,2,SEA_RUG);
        light(0,9,0);
        for(int z=-5;z<=5;z++){
            int w=z==-5||z==5?2:3;
            for(int x=-w;x<=w;x++)put(x,10,z,z==-5||z==5?RIM:
                Math.abs(x)==3||Math.abs(z)>=3?WHITE:CEILING.block());
        }
        for(int x=-2;x<=2;x++){
            put(x,11,2,TEAL);
            if(x!=0)put(x,11,1,WAXED_CUT_COPPER_SLAB);
            if(Math.abs(x)<=1)put(x,12,2,x==0?WHITE:RIM);
        }

        put(0,14,2,LIGHTNING_ROD);
        for(int x=-2;x<=2;x++)put(x,13,2,x==0?OCHRE_FROGLIGHT:POLISHED_BLACKSTONE_SLAB);
    }

    private void plant(){
        for(int i:new int[]{-1,1}){
            var side=i<0?WEST:EAST;
            for(int z:new int[]{-10,10})put(4*i,0,z,Loft.material(RigPlan.Kind.ARM.code(side)));
            for(int z:new int[]{-6,7})put(4*i,0,z,Loft.material(RigPlan.Kind.BELT.code(side)));
            for(int z:new int[]{-7,8}){
                put(4*i,6,z,Loft.material(RigPlan.Kind.FAN.code(side)));
                put(3*i,6,z,CUT_COPPER);
                put(4*i,5,z,TEAL);
            }
            for(int z:new int[]{-8,-2,3,9})put(2*i,0,z,Wayfarer.MOTOR);
            put(2*i,11,-1,Wayfarer.SOLAR);
            put(2*i,11,0,Wayfarer.SOLAR);
        }
    }
}
