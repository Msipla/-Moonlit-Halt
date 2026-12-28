package dev.mispla.wayfarer;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.phys.shapes.*;
import net.minecraft.network.chat.Component;

/** A self-contained bulkhead instrument. The paper and linkage are only
 * visual and do not transfer inventory or retain routes in a world. */
final class Recorder extends HorizontalDirectionalBlock implements EntityBlock {
    static final class Unit extends BlockEntity {
        Unit(BlockPos pos,BlockState state){super(Wayfarer.RECORDER_TYPE,pos,state);}
    }
    Recorder(){
        super(Properties.of().strength(1.8f).lightLevel(s->8).sound(SoundType.COPPER).noOcclusion());
        registerDefaultState(defaultBlockState().setValue(FACING,Direction.SOUTH));
    }
    public Unit newBlockEntity(BlockPos p,BlockState state){return new Unit(p,state);}
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){b.add(FACING);}
    @Override public BlockState getStateForPlacement(BlockPlaceContext ctx){
        var face=ctx.getClickedFace();
        return defaultBlockState().setValue(FACING,face.getAxis().isVertical()?ctx.getHorizontalDirection().getOpposite():face);
    }
    private static final VoxelShape[] SHAPES={
        box(.4,0,0,15.6,15.5,4.4),box(11.6,0,.4,16,15.5,15.6),
        box(.4,0,11.6,15.6,15.5,16),box(0,0,.4,4.4,15.5,15.6)};
    @Override public VoxelShape getShape(BlockState s,BlockGetter w,BlockPos pos,CollisionContext c){
        return SHAPES[s.getValue(FACING).get2DDataValue()];
    }
    @Override public void appendHoverText(ItemStack stack,BlockGetter w,java.util.List<Component> lines,TooltipFlag flags){
        lines.add(Component.translatable("tooltip.wayfarer.recorder").withStyle(net.minecraft.ChatFormatting.AQUA));
    }
}
