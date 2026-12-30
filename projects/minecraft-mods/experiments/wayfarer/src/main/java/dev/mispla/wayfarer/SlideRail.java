package dev.mispla.wayfarer;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.util.RandomSource;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.*;

final class SlideRail extends Block {
    SlideRail(){super(Properties.of().strength(3).sound(SoundType.METAL).pushReaction(PushReaction.BLOCK));}
    public void appendHoverText(ItemStack stack,BlockGetter w,List<Component> lines,TooltipFlag flags){
        lines.add(Component.translatable("tooltip.wayfarer.rail.place").withStyle(ChatFormatting.AQUA));
        lines.add(Component.translatable("tooltip.wayfarer.rail.use").withStyle(ChatFormatting.GOLD));
    }
    public InteractionResult use(BlockState state,Level w,BlockPos pos,Player p,InteractionHand hand,BlockHitResult hit){
        if(hand!=InteractionHand.MAIN_HAND||!p.getMainHandItem().isEmpty())return InteractionResult.PASS;
        if(p instanceof ServerPlayer sp){
            var d=Drive.aboard(sp);
            if(d!=null&&d.ownedBy(sp)&&d.slide.plan!=null&&d.slide.plan.contains(pos.above().subtract(d.getBlockPos()))
                &&pos.getY()+1==d.getBlockPos().getY()+d.slide.plan.low().getY())
                d.slide.toggle(d,sp);
            else sp.displayClientMessage(Component.literal("请在「基地整备」中选「滑轨」，框出滑轨座上方的房间"),true);
        }
        return InteractionResult.sidedSuccess(w.isClientSide);
    }

    /** Captive top of a rail jack, with no inventory item of its own. */
    static final class Riser extends Block {
        Riser(){super(Properties.of().strength(2).noLootTable().sound(SoundType.WOOD).pushReaction(PushReaction.BLOCK));}
        public BlockState updateShape(BlockState state,net.minecraft.core.Direction side,BlockState neighbor,
                                      LevelAccessor w,BlockPos p,BlockPos n){
            if(side==net.minecraft.core.Direction.DOWN&&!neighbor.is(Wayfarer.RAIL)&&!neighbor.is(this))return Loft.EMPTY;
            return state;
        }
    }

    /** Retain a solid source, its exact material and no item drop while the renderer moves.
     * Even if the controller is broken or unloaded, the block itself can recover. */
    static final class Shoe extends Block {
        static final IntegerProperty ID=IntegerProperty.create("stock",1,Loft.LAST);
        Shoe(){super(Properties.of().strength(-1,3600000).noOcclusion()
            .lightLevel(s->SlidePlan.material(s.getValue(ID)).getLightEmission())
            .noLootTable().pushReaction(PushReaction.BLOCK));}
        protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){b.add(ID);}
        public VoxelShape getShape(BlockState s,BlockGetter w,BlockPos p,CollisionContext ctx){return Shapes.empty();}
        public VoxelShape getCollisionShape(BlockState s,BlockGetter w,BlockPos p,CollisionContext ctx){
            int id=s.getValue(ID);
            return id>=Loft.DESK?SlidePlan.material(id).getCollisionShape(w,p,ctx):Shapes.block();
        }
        public RenderShape getRenderShape(BlockState state){return RenderShape.INVISIBLE;}
        public void onPlace(BlockState state,Level w,BlockPos pos,BlockState old,boolean moving){
            if(!w.isClientSide)w.scheduleTick(pos,this,100);
        }
        public void tick(BlockState state,ServerLevel w,BlockPos pos,RandomSource random){
            if(Slide.busy(w,pos)){w.scheduleTick(pos,this,100);return;}
            w.setBlock(pos,SlidePlan.material(state.getValue(ID)),Block.UPDATE_ALL);
        }
    }
}
