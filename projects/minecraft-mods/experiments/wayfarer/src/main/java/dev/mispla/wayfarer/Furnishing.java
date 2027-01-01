package dev.mispla.wayfarer;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import static dev.mispla.wayfarer.Interior.*;

/** Append-only save numbering. Multiple poses spend a single kind of inventory item.
 * No inventories, coordinates or arbitrary block states travel in a slide packet. */
enum Furnishing {
    CHAIR("salon_chair",40,4), TABLE("drop_table",44,8), BUNK("day_berth",52,4),
    HATCH("pantry_hatch",56,4), PENDANT("pendant",60,3), SCONCE("cabin_sconce",63,12),
    BLIND("roller_blind",75,8), CLOCK("tide_clock",83,4),
    GARDEN("herb_box",87,4), CUPS("cup_rail",91,4), JOURNALS("log_shelf",95,4),
    SEA_RUG("sea_rug",99,1), SUN_RUG("sun_rug",100,1),
    TEAK("teak_floor",101,1), PANEL("enamel_panel",102,1), CEILING("ribbed_ceiling",103,1);

    static final Furnishing[] ALL=values();
    static final int FIRST=40,LAST=103;
    private static final Furnishing[] INDEX=new Furnishing[LAST-FIRST+1];
    final String name;
    final int start,count;
    static {
        for(var part:ALL)for(int n=0;n<part.count;n++){
            int i=part.start-FIRST+n;
            if(INDEX[i]!=null)throw new IllegalStateException(part.name);
            INDEX[i]=part;
        }
    }
    Furnishing(String name,int start,int count){this.name=name;this.start=start;this.count=count;}
    static Furnishing of(int id){return INDEX[id-FIRST];}
    boolean moving(){return this==TABLE||this==CLOCK||this==BLIND;}
    Block block(){return Wayfarer.FITTINGS[ordinal()];}
    int encode(BlockState s){
        if(this==GARDEN&&BerryBox.planted(s))return -1;
        int n=start;
        if(count>=4)n+=s.getValue(FRONT).get2DDataValue();
        if(count==8&&s.getValue(Furniture.FOLDED))n+=4;
        if(count==3||count==12)n+=s.getValue(LIGHT)*(count/3);
        return n;
    }
    BlockState state(int id){
        int offset=id-start;
        var s=block().defaultBlockState();
        if(count>=4)s=s.setValue(FRONT,Direction.from2DDataValue(offset%4));
        if(count==8)s=s.setValue(Furniture.FOLDED,offset>=4);
        if(count==3||count==12)s=s.setValue(LIGHT,offset/(count/3));
        return s;
    }
}
