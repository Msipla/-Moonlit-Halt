package dev.mispla.wayfarer.probes;

import dev.mispla.wayfarer.ContactTrace;
import dev.mispla.wayfarer.DeckUse;
import net.minecraft.client.Minecraft;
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
    @Unique private boolean probe$echo,probe$done;

    @Inject(method="method_2883",at=@At("HEAD"),remap=false,require=1)
    private void hold(Packet<?> packet,CallbackInfo ci){
        if(probe$done||ContactTrace.stage!=1||!(packet instanceof ServerboundMovePlayerPacket))return;
        probe$done=true;
        long deadline=System.nanoTime()+600_000_000;
        while(ContactTrace.stage==1 && System.nanoTime()<deadline)
            java.util.concurrent.locks.LockSupport.parkNanos(500_000);
        probe$echo=ContactTrace.stage==2;
    }

    @Inject(method="method_2883",at=@At("RETURN"),remap=false,require=1)
    private void echo(Packet<?> packet,CallbackInfo ci){
        if(!probe$echo||!(packet instanceof ServerboundMovePlayerPacket))return;
        probe$echo=false;
        var p=Minecraft.getInstance().player;
        System.out.println("CHECK/ extra before confirm "+p.position());
        DeckUse.report(p);
        p.connection.send(new ServerboundMovePlayerPacket.PosRot(
            p.getX(),p.getY(),p.getZ(),p.getYRot(),p.getXRot(),p.onGround()));
    }
}
