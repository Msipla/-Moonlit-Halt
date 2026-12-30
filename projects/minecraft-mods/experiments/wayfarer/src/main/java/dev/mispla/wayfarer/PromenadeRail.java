package dev.mispla.wayfarer;

import net.minecraft.core.*;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.phys.shapes.*;

/** A slim toe board with two rails. Keep the walking side of the cell clear. */
final class PromenadeRail extends HorizontalDirectionalBlock {
    private static final VoxelShape[] EDGE={
        box(0,0,11,16,16,16),box(0,0,0,5,16,16),box(0,0,0,16,16,5),box(11,0,0,16,16,16)};
    PromenadeRail(){
        super(Properties.of().strength(1.8f).sound(SoundType.METAL).noOcclusion());
        registerDefaultState(defaultBlockState().setValue(FACING,Direction.NORTH));
    }
    protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){b.add(FACING);}
    public BlockState getStateForPlacement(BlockPlaceContext c){return defaultBlockState().setValue(FACING,c.getHorizontalDirection());}
    public VoxelShape getShape(BlockState s,BlockGetter w,BlockPos p,CollisionContext ctx){
        return EDGE[s.getValue(FACING).get2DDataValue()];
    }
}
