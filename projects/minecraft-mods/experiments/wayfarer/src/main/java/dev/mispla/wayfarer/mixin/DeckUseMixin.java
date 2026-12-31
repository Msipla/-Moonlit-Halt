package dev.mispla.wayfarer.mixin;

import dev.mispla.wayfarer.DeckUse;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(MultiPlayerGameMode.class)
abstract class DeckUseMixin {
    @Inject(method="useItem", at=@At(value="INVOKE",
            target="Lnet/minecraft/client/multiplayer/ClientPacketListener;send(Lnet/minecraft/network/protocol/Packet;)V"),
            require=1, allow=1)
    private void wayfarer$use(Player player, InteractionHand hand, CallbackInfoReturnable<InteractionResult> ci) {
        DeckUse.report(player);
    }
}
