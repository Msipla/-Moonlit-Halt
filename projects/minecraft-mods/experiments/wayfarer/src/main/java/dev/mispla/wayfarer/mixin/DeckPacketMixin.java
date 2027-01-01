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
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.valkyrienskies.mod.mixinducks.world.entity.PlayerDuck;

@Mixin(ServerGamePacketListenerImpl.class)
abstract class DeckPacketMixin implements DeckPacket.Receiver {
    @Shadow public ServerPlayer player;
    @Shadow private Vec3 awaitingPositionFromClient;
    @Shadow private int awaitingTeleport;
    @Unique private DeckPacket wayfarer$pending;
    @Unique private long wayfarer$departure=-1;

    // A second ship packet can already be in flight when we clear the first.
    // Vanilla owns the acknowledgement, including retries and timeout.
    @Override public boolean wayfarer$inTransit(long ship){
        return ship>=0 && ship==wayfarer$departure && awaitingPositionFromClient!=null;
    }

    @Override public void wayfarer$shipMotion(long ship){
        wayfarer$pending=awaitingPositionFromClient==null?DeckPacket.receive(player,ship,awaitingTeleport):null;
    }

    // VS consumes its queue even when vanilla returns early for a teleport.
    // Retire only our own point, including a correction issued inside the move.
    @Inject(method="teleport(DDDFFLjava/util/Set;)V",at=@At("HEAD"),require=1)
    private void wayfarer$leave(CallbackInfo ci){
        var pair=wayfarer$pending;
        if(awaitingPositionFromClient==null)
            wayfarer$departure=pair!=null && pair.rider()==player?pair.ship().getId():DeckPacket.departure(player);
        if(pair==null || pair.rider()!=player)return;
        wayfarer$pending=null;
        var state=(PlayerDuck)player;
        if(pair.queued()!=null && pair.queued()==state.vs_getQueuedPositionUpdate())
            state.vs_setQueuedPositionUpdate(null);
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
        var state=(PlayerDuck)player;
        var pair=awaitingPositionFromClient==null?wayfarer$pending.prepare(player,awaitingTeleport,state):null;
        wayfarer$pending=pair;
        try{
            original.call(packet);
            if(pair!=null && pair==wayfarer$pending && awaitingPositionFromClient==null
                    && pair.current(player,awaitingTeleport) && state.vs_getQueuedPositionUpdate()==null
                    && state.vs_handledMovePacket())
                state.vs_setHandledMovePacket(false);
        }finally{
            if(pair==wayfarer$pending)wayfarer$pending=null;
        }
    }
}
