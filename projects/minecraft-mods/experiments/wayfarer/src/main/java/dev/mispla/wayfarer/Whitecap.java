package dev.mispla.wayfarer;

import java.util.Map;
import net.minecraft.core.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import static net.minecraft.core.Direction.*;
import static net.minecraft.world.level.block.Blocks.*;
import static dev.mispla.wayfarer.Furnishing.*;

/** North-facing expedition home. Keep the freight landing independent of all
 * moving bays. Everything aboard, including the dining line, starts empty. */
final class Whitecap extends Yacht {
    static final int ID=29;
    static final String TITLE="白桅号", PURPOSE="远洋花园";
    static final Room BRIDGE=new Room(new BlockPos(-5,1,-21),new BlockPos(5,5,-11));
    static final SlidePlan LIBRARY=new SlidePlan(new BlockPos(5,1,-7),new BlockPos(9,5,-2),EAST,4);
    static final SlidePlan GARDEN_LIFT=new SlidePlan(new BlockPos(-3,6,3),new BlockPos(3,10,9),UP,3,true);
    static final Terrace.Bay PORCH=new Terrace.Bay(new BlockPos(-8,1,5),WEST);
    static final BlockPos FREIGHT=new BlockPos(9,2,16);
    static final BlockPos BERTH=FREIGHT.north(3);
    static final BlockPos LANDING=FREIGHT.south().below();
    private static final Block WHITE=SMOOTH_QUARTZ, LIP=SMOOTH_QUARTZ_SLAB, KEEL=POLISHED_DEEPSLATE,
        SEA=DARK_PRISMARINE, GLINT=SEA_LANTERN, WARM=OCHRE_FROGLIGHT, STRIPE=WARPED_PLANKS,
        INK=BLACK_STAINED_GLASS, SKY=LIGHT_BLUE_STAINED_GLASS, GLASS_BAND=CYAN_STAINED_GLASS,
        OAK=STRIPPED_DARK_OAK_WOOD;
    private static final int[] SIDES={-1,1};

    static Hull.Blueprint build(){
        var h=new Whitecap();
        h.body(); h.wheelhouse(); h.living(); h.library(); h.supper();
        h.aft(); h.sundeck(); h.conservatory(); h.rigging();
        return h.finish();
    }

    static void fit(Drive d,Map<BlockPos,BlockState> stock){
        equip(d,BRIDGE,stock);
        for(var room:new SlidePlan[]{LIBRARY,GARDEN_LIFT})d.slide.rooms.fit(room,room.low().below());
        d.terrace.bay=PORCH;
        var panel=(OrderPanel.Face)d.getLevel().getBlockEntity(d.getBlockPos().offset(MENU));
        if(panel==null)throw new IllegalStateException("Missing galley order panel");
        panel.point(WHEEL.subtract(MENU));
        panel.teach(0,false);
    }

    private void body(){
        for(int z=-32;z<=30;z++){
            int beam=Math.min(9,Math.min((z+33)*2/3,35-z));
            for(int x=-beam;x<=beam;x++){
                int a=Math.abs(x);
                if(z<29&&z>-32)put(x,0,z,a==beam?SEA:KEEL);
                if(x==-9&&z>=3&&z<=7)continue;
                put(x,1,z,a==beam?WHITE:a==beam-1?STRIPE:TEAK.block());
            }
            if(z>-23&&z<21)continue;
            for(int s:SIDES){
                int x=s*beam;
                if(z<=-23){
                    int rise=z<-27?3:2;
                    for(int y=2;y<=rise;y++)put(x,y,z,z==-30||z==-24?GLINT:WHITE);
                    put(x,rise+1,z,SPRUCE_SLAB);
                }else if(z<=27){
                    put(x,2,z,z==24||z==27?WARM:WHITE);
                    put(x,3,z,GLASS_BAND);
                }
            }
        }
        put(0,0,0,Wayfarer.CORE);
        for(int s:SIDES){
            for(int z=-20;z<=20;z+=4)put(s*3,0,z,Wayfarer.MOTOR);
            for(int z=-22;z<=20;z++){
                if(s<0&&z>=3&&z<=7||s>0&&(z>=14&&z<=18||z>=-7&&z<=-2))continue;
                int x=s*Math.min(9,(z+33)*2/3);
                guard(x,2,z,s<0?WEST:EAST);
            }
            for(int z=-26;z<=-24;z++){
                place(s*2,2,z,CHAIR,s>0?WEST:EAST);
                if(z!=-25)place(s,2,z,GARDEN,SOUTH);
            }
            put(s,2,-25,TEAK);
            for(int z=23;z<=26;z++)place(s*4,2,z,BUNK,s<0?EAST:WEST);
            for(int x=1;x<=4;x++)put(x*s,1,29,x==4?GLINT:SPRUCE_PLANKS);
        }
        // A rail against the sliding wall would be torn off on its first stroke.
        for(int z:new int[]{-8,-1})put(9,2,z,WHITE);
        put(0,2,-29,SEA);put(0,3,-29,GLINT);put(0,4,-29,LIGHTNING_ROD);
        for(int x=-2;x<=2;x++){
            put(x,0,29,SEA);
            stock.remove(new BlockPos(x,1,30));
            put(x,0,30,LADDER.defaultBlockState().setValue(LadderBlock.FACING,SOUTH));
            put(x,1,30,LADDER.defaultBlockState().setValue(LadderBlock.FACING,SOUTH));
        }
        stock.put(BERTH,BerthLamp.LAMP.defaultBlockState().setValue(BerthLamp.FACING,EAST));
        stock.put(FREIGHT,BARREL.defaultBlockState().setValue(BarrelBlock.FACING,EAST));
        // The step lane is aft of the freight line. The gangway itself checks each span against shore.
        stock.put(LANDING,Wayfarer.GANGWAY.defaultBlockState().setValue(DeckMount.FACING,EAST));
    }

    private void wheelhouse(){
        for(int z=-21;z<=-11;z++)for(int x=-5;x<=5;x++){
            boolean end=z==-21||z==-11, side=Math.abs(x)==5;
            put(x,5,z,end||side?WHITE:CEILING.block());
            if(!end&&!side)continue;
            boolean post=side&&(end||z==-16)||end&&Math.abs(x)==3;
            put(x,2,z,post?WHITE:SEA);
            put(x,3,z,post?WHITE:SKY);
            put(x,4,z,post?WHITE:GLASS_BAND);
        }
        stock.put(BRIDGE.min(),Wayfarer.BEACON.defaultBlockState());
        stock.put(BRIDGE.max(),Wayfarer.BEACON.defaultBlockState());
        var door=WARPED_DOOR.defaultBlockState().setValue(DoorBlock.FACING,NORTH);
        put(0,2,-11,door);put(0,3,-11,door.setValue(DoorBlock.HALF,DoubleBlockHalf.UPPER));
        put(0,2,-19,Wayfarer.HELM);
        put(-2,2,-19,CARTOGRAPHY_TABLE);put(2,2,-19,Wayfarer.RECORDER);
        for(int s:SIDES){
            for(int z=-21;z<=-11;z++)put(6*s,5,z,z==-18||z==-13?WARM:LIP);
            for(int z=-20;z<=-17;z++)for(int y=0;y<=1;y++)put(s,y,z,GLASS);
            place(s*2,2,-18,CHAIR,NORTH);
            box(s*4,2,-12,NORTH);place(s*4,3,-12,JOURNALS,NORTH);
            watchBerth(s*4,s>0?WEST:EAST);
            put(s*2,2,-14,SEA_RUG);light(s*2,4,-14);
        }
    }

    // Face each wall from the centre aisle. The clock leads the two privacy
    // blinds, then the bedside light comes on only after both slats settle.
    private void watchBerth(int x,Direction face){
        int step=face.getCounterClockWise().getStepZ();
        int clock=step>0?-16:-13;
        place(x,3,clock,CLOCK,face);
        put(x,3,clock+3*step,SCONCE.state(SCONCE.start+face.get2DDataValue()));
        var header=Wayfarer.VALANCE.defaultBlockState().setValue(Valance.FACING,face);
        for(int z=-16;z<=-13;z++){
            boolean bed=z==-15||z==-14;
            put(x,4,z,header.setValue(Valance.REVERSE,bed));
            if(bed){
                place(x,2,z,BUNK,face);
                put(x,3,z,BLIND.state(BLIND.start+4+face.get2DDataValue()));
            }
        }
    }

    private void living(){
        // The outboard walk passes the pilot house; two cross passages lead outside.
        for(int z=-10;z<=13;z++){
            for(int x=-7;x<=7;x++)put(x,5,z,CEILING);
            for(int s:SIDES){
                if(z==-10||z==13||s>0&&z>=-7&&z<=-2)continue;
                int wall=s<0&&z>=2&&z<=8?-9:7*s;
                if(wall==-9&&z>=3&&z<=7)continue;
                boolean rib=z==-9||z==-1||z==2||z==8||z==12;
                for(int y=2;y<=5;y++)put(wall,y,z,rib?WHITE:y==2?SEA:y==5?INK:GLASS_BAND);
            }
        }
        for(int z:new int[]{-9,-1,12})for(int x=-6;x<=6;x++){
            if(Math.abs(x)<2||z==12&&Math.abs(x)==5)continue;
            for(int y=2;y<=4;y++)put(x,y,z,Math.abs(x)==2||y==4?OAK:y==2?TEAK.block():SKY);
        }
        for(int z=-8;z<=-2;z++){
            if(z!=-5&&z!=-6)for(int y=2;y<=4;y++)put(-2,y,z,y==4?OAK:PANEL.block());
            put(0,2,z,SEA_RUG);
        }
        for(int z:new int[]{-8,-7,-3,-2}){
            place(-6,2,z,BUNK,EAST);place(-6,3,z,BLIND,EAST);
        }
        put(-6,2,-5,Wayfarer.DESK.defaultBlockState().setValue(Interior.FRONT,EAST));
        place(-5,2,-5,CHAIR,WEST);
        box(-3,2,-8,SOUTH);place(-3,3,-8,CLOCK,SOUTH);
        box(-3,2,-2,NORTH);place(-3,3,-2,JOURNALS,NORTH);
        light(-4,4,-5);light(0,4,-4);
        // A full-height fold in the port shell opens the table to the sea.
        put(-8,1,5,Wayfarer.SILL.defaultBlockState().setValue(DeckMount.FACING,WEST));
        for(int i=0;i<Terrace.COUNT;i++)stock.put(PORCH.at(i,false),Loft.material(i<10?101:10));
        for(int z:new int[]{2,8}){
            put(-8,2,z,TEAK);put(-8,3,z,WHITE);put(-8,4,z,WARM);put(-8,5,z,WHITE);
            place(-7,2,z,GARDEN,EAST);
        }
    }

    private void library(){
        for(int z=-7;z<=-2;z++){
            boolean end=z==-7||z==-2;
            for(int x=5;x<=9;x++){
                put(x,0,z,Wayfarer.RAIL);
                put(x,1,z,TEAK);
                put(x,5,z,x==9?WHITE:CEILING.block());
                if(x!=9&&!end)continue;
                boolean post=x==9&&end;
                put(x,2,z,post?WHITE:x==9?STRIPE:BOOKSHELF);
                put(x,3,z,post?WHITE:SKY);put(x,4,z,post?WHITE:GLASS_BAND);
            }
        }
        for(int z:new int[]{-6,-3}){
            place(8,2,z,GARDEN,WEST);place(8,4,z,SCONCE,WEST);
            put(6,2,z,SEA_RUG);
        }
        for(int z:new int[]{-5,-4}){
            place(8,2,z,CHAIR,WEST);place(7,2,z,TABLE,EAST);
        }
        place(6,3,-7,JOURNALS,SOUTH);place(6,3,-2,JOURNALS,NORTH);
    }

    // Three-page lectern. The centre mark raises two tables. The second
    // gauge reads the last valance, so a blocked table cannot order a meal.
    static final BlockPos BOOK=new BlockPos(-3,3,6);
    static final BlockPos MENU=new BlockPos(1,3,4), WHEEL=new BlockPos(5,2,6);
    private void gauge(int x,int z,Direction front,int mark){
        put(x,3,z,Wayfarer.GAUGE.defaultBlockState().setValue(SignalGauge.FACING,front).setValue(SignalGauge.MARK,mark));
    }
    private void rail(int x,int z,Direction front){
        put(x,3,z,Wayfarer.VALANCE.defaultBlockState().setValue(Valance.FACING,front));
    }
    private void supper(){
        put(-3,2,6,TEAK);stock.put(BOOK,LECTERN.defaultBlockState().setValue(LecternBlock.FACING,SOUTH));
        gauge(-2,6,EAST,8);
        for(int x=-1;x<=0;x++){
            put(x,2,6,TABLE.state(TABLE.start+4));rail(x,6,SOUTH);place(x,2,7,CHAIR,NORTH);
        }
        put(1,2,6,Wayfarer.COUNTER.defaultBlockState().setValue(ServingCounter.FACING,WEST));
        rail(1,6,SOUTH);gauge(1,5,NORTH,15);
        stock.put(MENU,OrderPanel.BLOCK.defaultBlockState().setValue(Interior.FRONT,EAST));
        put(1,2,4,TEAK);
        put(4,2,6,Shuttle.TRAY.defaultBlockState().setValue(Shuttle.FACE,WEST));
        stock.put(WHEEL,Carousel.BLOCK.defaultBlockState().setValue(Interior.FRONT,WEST));
        // Low reading light on the last page, a writing desk on the first.
        gauge(-4,6,WEST,15);rail(-5,6,WEST);put(-5,2,6,Wayfarer.LAMP);
        gauge(-3,5,NORTH,1);rail(-3,4,NORTH);
        put(-3,2,4,TABLE.state(TABLE.start+4+NORTH.get2DDataValue()));
        place(-3,2,3,CHAIR,SOUTH);place(-4,2,3,CHAIR,SOUTH);
        for(int z:new int[]{1,9}){
            for(int x=-4;x<=3;x++)put(x,2,z,(x+z)%2==0?SEA_RUG:SUN_RUG);
            light(-3,4,z);light(3,4,z);
        }
        for(int z=2;z<=10;z++){
            if(z==6)continue;
            if(z==4||z==8)box(6,2,z,WEST);
            else put(6,2,z,z==5||z==7?Wayfarer.GALLEY.defaultBlockState().setValue(SmokerBlock.FACING,WEST):
                z==9?CRAFTING_TABLE.defaultBlockState():TEAK.block().defaultBlockState());
            if(z%2==0)place(6,3,z,z==4||z==8?HATCH:CUPS,WEST);
        }
        for(int x=-5;x<=-3;x++){
            if(x==-3)place(x,2,11,CLOCK,NORTH);
            else put(x,2,11,Wayfarer.LAMP);
            rail(x,11,NORTH);
        }
    }

    private void aft(){
        for(int s:SIDES){
            // Leave a two-wide cross passage from the cargo bay to the workbench.
            for(int z=13;z<=14;z++)put(3*s,5,z,OAK);
            for(int z=15;z<=16;z++){
                box(s*3,2,z,s<0?EAST:WEST);
                if(z==16){
                    for(int y=3;y<=5;y++)put(s*3,y,z,s>0&&y==4?WARM:OAK);
                }else place(s*3,3,z,HATCH,s<0?EAST:WEST);
            }
            // Twin broad stairs. Freight enters between the starboard stair
            // and the galley, clear of anyone coming down from the sun deck.
            for(int step=0;step<5;step++){
                int z=21-step;
                for(int x=4;x<=5;x++){
                    for(int y=2;y<2+step;y++)put(x*s,y,z,y==2?SEA:TEAK.block());
                    stair(x*s,step+2,z,SPRUCE_STAIRS,NORTH);
                }
                for(int x:new int[]{3,6}){
                    for(int y=2;y<=2+step;y++)put(x*s,y,z,y==step+2?WHITE:SEA);
                    put(x*s,step+3,z,step==0||step==4?WARM:GLASS_BAND);
                }
            }
            // Keep the port passage lit without washing out the adjustable bench light.
            int overhead=s<0?13:15;
            for(int z=13;z<=16;z++)put(s*6,5,z,z==overhead?WARM:WHITE);
            place(s*3,2,22,GARDEN,SOUTH);place(s*6,2,22,GARDEN,SOUTH);
        }
        put(-7,2,14,SMITHING_TABLE);put(-7,2,15,CRAFTING_TABLE);put(-7,2,16,STONECUTTER);
        // Feed from the back, collect on the left. Keep the whole north edge
        // open so the player can reach all nine squares and the upright plate.
        put(-4,2,16,Carousel.BLOCK.defaultBlockState().setValue(Interior.FRONT,WEST));
        put(-5,2,16,PatternPress.BLOCK.defaultBlockState().setValue(PatternPress.FRONT,WEST));
        put(-6,2,16,BARREL.defaultBlockState().setValue(BarrelBlock.FACING,NORTH));
        // The hatch above the feeder opens the adjacent port locker from
        // this side too. Leave one clear block above each working surface.
        place(-4,4,16,HATCH,NORTH);
        place(-5,4,16,SCONCE,NORTH);
        place(-6,4,16,CLOCK,NORTH);
        put(0,2,19,Wayfarer.HELM);
        light(0,5,15);
        for(int z=14;z<=18;z++)put(8,1,z,z==16?GLINT:STRIPE);
    }

    private void sundeck(){
        for(int z=-21;z<=16;z++){
            int beam=Math.min(z<-11?5:7,Math.min(z+24,22-z));
            for(int x=-beam;x<=beam;x++){
                boolean edge=Math.abs(x)==beam;
                put(x,6,z,edge?WHITE:TEAK.block());
                if(edge||z==-21||z==16&&Math.abs(x)<4)
                    guard(x,7,z,z==-21?NORTH:z==16?SOUTH:x<0?WEST:EAST);
            }
        }
        // Forward saloon with continuous view over the foredeck.
        for(int z=-16;z<=0;z++){
            int b=z==-16?3:z<-11?4:5;
            for(int x=-b;x<=b;x++){
                boolean end=z==-16||z==0,rim=Math.abs(x)==b;
                put(x,10,z,end||rim?WHITE:CEILING.block());
                if(!end&&!rim||end&&Math.abs(x)<=1)continue;
                boolean pillar=rim&&(end||z==-12||z==-7||z==-2);
                put(x,7,z,pillar?WHITE:SEA);
                put(x,8,z,pillar?WHITE:SKY);put(x,9,z,pillar?WHITE:INK);
            }
            for(int s:SIDES)put(s*(b+1),10,z,z==-12||z==-2?GLINT:LIP);
        }
        for(int s:SIDES){
            for(int z=-13;z<=-3;z+=5){
                place(s*2,7,z,TABLE,s<0?EAST:WEST);
                for(int i:SIDES)place(s*2,7,z+i,CHAIR,i<0?SOUTH:NORTH);
                light(s*2,9,z);
            }
            for(int z=-9;z<=-4;z++){
                if(z==-9||z==-4)place(s*4,7,z,GARDEN,s<0?EAST:WEST);
                else box(s*4,7,z,s<0?EAST:WEST);
            }
            for(int z=-16;z<=-4;z++)put(s,11,z,Wayfarer.SOLAR);
            place(s*3,7,14,GARDEN,SOUTH);
        }
        put(0,7,-19,Wayfarer.HELM);
        for(int z=-15;z<=-1;z++)put(0,7,z,SEA_RUG);
        // The short central stair reaches the raised garden. At its lower
        // stop both side doors lead straight out to the promenade.
        for(int x=-1;x<=1;x++){
            for(int z=11;z<=13;z++){
                for(int y=7;y<20-z;y++)put(x,y,z,TEAK);
                stair(x,20-z,z,SPRUCE_STAIRS,NORTH);
            }
            for(int y=7;y<=9;y++)put(x,y,10,TEAK);
        }
    }

    private void conservatory(){
        // Four warm posts keep the starboard bench lit. Leave the port
        // bench in shade after dusk so glow berries can ripen without meal.
        for(int z=3;z<=9;z++)for(int x=-3;x<=3;x++){
            int a=Math.abs(x),b=Math.abs(z-6);
            boolean edge=a==3||b==3;
            put(x,6,z,a+b==0||edge?STRIPE:TEAK.block());
            put(x,10,z,edge?WHITE:a==0||b==0?GLASS:SKY);
            if(a==3&&b==3){
                // Only the inner posts move. Dark prismarine belongs on the fixed frame.
                put(x,5,z,Wayfarer.RAIL);put(x,7,z,STRIPE);put(x,8,z,WHITE);put(x,9,z,x<0?STRIPE:WARM);
            }else if(edge&&!(b==0||z==9&&a<=1)){
                put(x,7,z,GLASS_BAND);
            }
        }
        for(int s:SIDES){
            for(int z:new int[]{3,9}){
                for(int y=7;y<=9;y++)put(6*s,y,z,y<9?WHITE:s<0?SEA:WARM);
            }
            for(int z=4;z<=8;z++){
                if(z==6)continue;
                place(2*s,7,z,GARDEN,s>0?WEST:EAST);
            }
            for(int z=4;z<=8;z++)put(6*s,9,z,SEA);
            place(s,7,4,CHAIR,SOUTH);
        }
        place(0,7,5,TABLE,NORTH);
    }

    private void rigging(){
        // The two swept-back white fins carry the signal yard. A ribbon of
        // dark glass separates the lit edge from the white skin at dusk.
        for(int s:SIDES){
            Direction face=s>0?EAST:WEST;
            for(int y=11;y<=16;y++){
                int x=s*(y<=12?4:y<=14?3:2), z=-9+(y-11)/2;
                for(int i=0;i<4;i++)put(x,y,z+i,i==0||i==3?WHITE:i==1?GLASS_BAND:SEA);
                if(y==13||y==15)for(int i=0;i<3;i++)put(x+s,y,z+i,WHITE);
            }
            for(int x=1;x<=4;x++)put(x*s,16,-6,x==4?WARM:WHITE);
            for(int z:new int[]{-18,-10,0,11,21})put(s*9,0,z,Loft.material(RigPlan.Kind.WALK.code(face)));
            var foil=Loft.material(RigPlan.Kind.FOIL.code(face));
            put(s*9,0,-14,foil.setValue(RigSocket.LINK,RigPlan.Link.SURFACE.ordinal()));
            put(s*9,0,16,foil.setValue(RigSocket.LINK,RigPlan.Link.DEPTH.ordinal()));
            for(int z:new int[]{-17,-10,0,11}){
                for(int j=-1;j<=1;j++){
                    for(int x=6;x<=9;x++)put(s*x,5,z+j,x==9||j!=0?WHITE:SEA);
                    put(s*9,6,z+j,j==0?GLINT:LIP);
                }
                put(s*9,5,z,Loft.material(RigPlan.Kind.DUCT.code(face)));
            }
        }
        put(0,16,-6,WHITE);put(0,17,-6,GLINT);put(0,18,-6,LIGHTNING_ROD);
    }
}
