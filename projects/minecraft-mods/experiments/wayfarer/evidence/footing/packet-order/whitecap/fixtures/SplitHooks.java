package dev.mispla.wayfarer.probes;
import dev.mispla.wayfarer.ContactTrace;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPacketListener.class)
abstract class SplitHooks {
    @Unique private int probe$moves;
    @Inject(method="method_2883", at=@At("HEAD"), remap=false, require=1)
    private void waitForNextTick(Packet<?> packet,CallbackInfo ci) {
        if (packet instanceof ServerboundMovePlayerPacket && ContactTrace.turning() && ++probe$moves%7==0) {
            System.out.println("CHECK/ pause "+probe$moves);
            try { Thread.sleep(45); }
            catch(InterruptedException e) { Thread.currentThread().interrupt(); }
        }
    }
}
