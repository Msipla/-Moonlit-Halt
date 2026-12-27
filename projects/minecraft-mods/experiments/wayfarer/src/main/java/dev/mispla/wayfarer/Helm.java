package dev.mispla.wayfarer;

import net.fabricmc.fabric.api.networking.v1.*;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.*;
import org.valkyrienskies.mod.common.VSGameUtilsKt;

final class Helm extends Block {
    Helm() {super(Properties.of().strength(2).sound(SoundType.WOOD).lightLevel(s->7).noOcclusion());}
    public VoxelShape getShape(BlockState s,net.minecraft.world.level.BlockGetter w,BlockPos pos,CollisionContext c){
        return box(0,0,1,16,14,15);
    }
    @Override public void appendHoverText(ItemStack stack, net.minecraft.world.level.BlockGetter world,
                                           java.util.List<Component> lines, TooltipFlag flags) {
        lines.add(Component.translatable("tooltip.wayfarer.helm.refit").withStyle(net.minecraft.ChatFormatting.AQUA));
        lines.add(Component.translatable("tooltip.wayfarer.helm.compass").withStyle(net.minecraft.ChatFormatting.GOLD));
        lines.add(Component.translatable("tooltip.wayfarer.helm.slip").withStyle(net.minecraft.ChatFormatting.GREEN));
        lines.add(Component.translatable("tooltip.wayfarer.helm.book").withStyle(net.minecraft.ChatFormatting.AQUA));
        lines.add(Component.translatable("tooltip.wayfarer.helm.replay").withStyle(net.minecraft.ChatFormatting.GRAY));
    }
    public InteractionResult use(BlockState s,Level w,BlockPos pos,Player p,InteractionHand hand,BlockHitResult hit) {
        return open(w,pos,p,hand);
    }
    static InteractionResult open(Level w,BlockPos pos,Player p,InteractionHand hand) {
        if(hand!=InteractionHand.MAIN_HAND)return InteractionResult.PASS;
        if(p instanceof ServerPlayer sp) {
            var ship=VSGameUtilsKt.getLoadedShipManagingPos(w,pos);
            if(ship==null)Assembly.inspect(sp,pos.below());
            else {
                var drive=Drive.aboard(sp);
                if(drive!=null && ship==VSGameUtilsKt.getLoadedShipManagingPos(w,drive.getBlockPos())) {
                    ServerPlayNetworking.send(sp,Wayfarer.OPEN,PacketByteBufs.create());
                } else sp.displayClientMessage(Component.literal("请先登船"),true);
            }
        }
        return InteractionResult.sidedSuccess(w.isClientSide);
    }
}
