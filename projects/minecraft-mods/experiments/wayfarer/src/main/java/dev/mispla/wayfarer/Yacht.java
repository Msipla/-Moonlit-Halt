package dev.mispla.wayfarer;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import static net.minecraft.world.level.block.Blocks.*;
import static net.minecraft.core.Direction.*;
import static dev.mispla.wayfarer.Furnishing.*;

/** Palette and placement rules shared by the editable starter homes. */
abstract class Yacht {
    final Map<BlockPos,BlockState> stock=new LinkedHashMap<>();

    final Hull.Blueprint finish(){
        var ends=org.valkyrienskies.mod.common.assembly.ShipAssembler.findMinAndMax(stock.keySet());
        return new Hull.Blueprint(stock,ends.getFirst(),ends.getSecond());
    }
    static void equip(Drive d,Room room,Map<BlockPos,BlockState> stock){
        var motors=stock.entrySet().stream().filter(e->Engine.motor(e.getValue())).map(Map.Entry::getKey).toList();
        d.custom(room,motors);
        d.rig=RigPlan.survey(stock);
    }
    final void put(int x,int y,int z,BlockState s){stock.put(new BlockPos(x,y,z),s);}
    final void put(int x,int y,int z,Block b){put(x,y,z,b.defaultBlockState());}
    final void put(int x,int y,int z,Furnishing b){put(x,y,z,b.block());}
    final void place(int x,int y,int z,Furnishing part,Direction face){
        put(x,y,z,part.state(part.start+face.get2DDataValue()+(part==SCONCE?8:0)));
    }
    final void box(int x,int y,int z,Direction face){
        put(x,y,z,Wayfarer.CABINET.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING,face));
    }
    final void guard(int x,int y,int z,Direction face){
        put(x,y,z,Wayfarer.GUARD.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING,face));
    }
    final void stair(int x,int y,int z,Block wood,Direction side){
        put(x,y,z,wood.defaultBlockState().setValue(StairBlock.FACING,side));
    }
    final void light(int x,int y,int z){put(x,y,z,PENDANT.state(62));}
}
