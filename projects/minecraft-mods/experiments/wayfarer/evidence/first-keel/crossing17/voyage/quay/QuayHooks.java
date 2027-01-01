package dev.mispla.clock;
import dev.mispla.wayfarer.QuayRequests;
import java.util.concurrent.CompletableFuture;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkStatus;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
/** Client test JAR only. Never change arguments, return values, or scheduling. */
@Mixin(value=ServerChunkCache.class,remap=false)
abstract class QuayHooks {
    @Inject(method="method_12121",at=@At("HEAD"))
    private void begin(int x,int z,ChunkStatus st,boolean load,CallbackInfoReturnable<ChunkAccess> reply){
        if(QuayRequests.watching(this,x,z))QuayRequests.enter(x,z,st,load);
    }
    @Inject(method="method_14134",at=@At("RETURN"))
    private void future(int x,int z,ChunkStatus st,boolean load,CallbackInfoReturnable<CompletableFuture<?>> reply){
        if(QuayRequests.watching(this,x,z))QuayRequests.future(x,z,reply.getReturnValue().isDone());
    }
    @Inject(method="method_12121",at=@At("RETURN"))
    private void finish(int x,int z,ChunkStatus st,boolean load,CallbackInfoReturnable<ChunkAccess> reply){
        if(QuayRequests.watching(this,x,z))QuayRequests.leave(x,z,reply.getReturnValue()!=null);
    }
}
