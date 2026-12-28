package dev.mispla.wayfarer;

import java.util.List;
import net.minecraft.core.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.*;

final class WingPanel extends HorizontalDirectionalBlock {
    static final IntegerProperty BEND=IntegerProperty.create("bend",0,2);
    static final IntegerProperty INK=IntegerProperty.create("ink",1,WingPlan.FINISHES);
    private static final VoxelShape FLOOR=box(0,13,0,16,16,16), ROOF=box(0,0,0,16,3,16);
    private static final VoxelShape[] WALL={
        box(0,0,13,16,16,16),box(0,0,0,3,16,16),box(0,0,0,16,16,3),box(13,0,0,16,16,16)
    };

    WingPanel() {
        super(Properties.of().strength(-1,3600000).sound(SoundType.WOOD).noLootTable().noOcclusion()
            .pushReaction(PushReaction.BLOCK).lightLevel(s->s.getValue(INK)==5?14:0));
    }
    protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b) {b.add(FACING,BEND,INK);}
    static BlockState state(WingPlan.Tile tile,Direction side) {
        return Wayfarer.WING.defaultBlockState().setValue(FACING,side).setValue(BEND,tile.stage()).setValue(INK,tile.ink());
    }
    public VoxelShape getShape(BlockState s,BlockGetter w,BlockPos pos,CollisionContext c) {
        return switch(s.getValue(BEND)){
            case 0->FLOOR;case 1->WALL[s.getValue(FACING).get2DDataValue()];default->ROOF;
        };
    }

    // A brush copies a finish, not a block. No placing, breaking or issuing items.
    @Override public InteractionResult use(BlockState state,Level w,BlockPos pos,Player player,InteractionHand hand,BlockHitResult hit){
        if(hand!=InteractionHand.MAIN_HAND||!player.getMainHandItem().is(Items.BRUSH))return InteractionResult.PASS;
        if(player instanceof ServerPlayer p){
            var d=Drive.aboard(p);
            if(d!=null)d.wings.sample(d,p,pos);
        }
        return InteractionResult.sidedSuccess(w.isClientSide);
    }
    static final class Spindle extends HorizontalDirectionalBlock {
        Spindle() {
            super(Properties.of().strength(3).sound(SoundType.METAL).pushReaction(PushReaction.BLOCK));
            registerDefaultState(defaultBlockState().setValue(FACING,Direction.NORTH));
        }
        protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){b.add(FACING);}
        public BlockState getStateForPlacement(BlockPlaceContext ctx){return defaultBlockState().setValue(FACING,ctx.getHorizontalDirection());}
        public void appendHoverText(ItemStack item,Level w,List<Component> lines,TooltipFlag flags) {
            lines.add(Component.translatable("tooltip.wayfarer.spindle.edit").withStyle(net.minecraft.ChatFormatting.AQUA));
            lines.add(Component.translatable("tooltip.wayfarer.spindle.use").withStyle(net.minecraft.ChatFormatting.GOLD));
        }
        public InteractionResult use(BlockState s,Level w,BlockPos pos,Player player,InteractionHand hand,BlockHitResult hit) {
            if(hand!=InteractionHand.MAIN_HAND || !player.getMainHandItem().isEmpty())return InteractionResult.PASS;
            if(player instanceof ServerPlayer p) {
                var d=Drive.aboard(p);
                if(d==null)p.displayClientMessage(Component.literal("装配基地后，在基地上操作折翼枢轴"),true);
                else d.wings.use(d,p,pos,s.getValue(FACING),p.isShiftKeyDown());
            }
            return InteractionResult.sidedSuccess(w.isClientSide);
        }
    }
}
