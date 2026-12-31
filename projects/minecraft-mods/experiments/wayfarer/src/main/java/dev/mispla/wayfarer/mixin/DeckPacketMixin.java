package dev.mispla.wayfarer.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.mispla.wayfarer.DeckPacket;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.valkyrienskies.mod.mixinducks.world.entity.PlayerDuck;

@Mixin(ServerGamePacketListenerImpl.class)
abstract class DeckPacketMixin implements DeckPacket.Receiver {
    @Shadow public ServerPlayer player;
    @Shadow private Vec3 awaitingPositionFromClient;
    @Shadow private int awaitingTeleport;
    @Unique private DeckPacket wayfarer$pending;

    @Override public void wayfarer$shipMotion(long ship){
        wayfarer$pending=null;
        if(awaitingPositionFromClient!=null||!DeckPacket.aboard(player,ship))return;
        var state=(PlayerDuck)player;
        if(!state.vs_handledMovePacket())
            wayfarer$pending=new DeckPacket(player,player.serverLevel(),ship,player.server.getTickCount(),
                    awaitingTeleport,state.vs_getQueuedPositionUpdate());
    }

    // VS 2.4.11 sends ship motion first, but afterHandleMovePlayer leaves
    // handled=true even when the matching move has already consumed the queue.
    // Wrap the original (including VS's RETURN hook) and retire just that receipt.
    @WrapMethod(method="handleMovePlayer",require=1)
    private void wayfarer$consume(ServerboundMovePlayerPacket packet,Operation<Void> original){
        if(!player.server.isSameThread()||wayfarer$pending==null){
            original.call(packet);
            return;
        }
        var pair=wayfarer$pending;
        wayfarer$pending=null;
        var state=(PlayerDuck)player;
        boolean matches=awaitingPositionFromClient==null && pair.current(player,awaitingTeleport)
                && pair.queued()==state.vs_getQueuedPositionUpdate() && !state.vs_handledMovePacket();
        original.call(packet);
        if(matches && awaitingPositionFromClient==null && pair.current(player,awaitingTeleport)
                && state.vs_getQueuedPositionUpdate()==null && state.vs_handledMovePacket())
            state.vs_setHandledMovePacket(false);
    }
}
