package dev.mispla.wayfarer.probes;

import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;
import dev.mispla.wayfarer.Probe;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@org.spongepowered.asm.mixin.Pseudo
@Mixin(targets="dev.mispla.wayfarer.DeckArrival",remap=false)
abstract class ArrivalHooks {
    @Inject(method="candidates",at=@At("RETURN"),remap=false,require=1)
    private void returned(Iterable<?> raw, Entity e, CallbackInfoReturnable<Iterable<?>> ci){
        if(e instanceof LocalPlayer p)
            Probe.observe(p,raw.iterator().hasNext(),ci.getReturnValue().iterator().hasNext());
    }
    @Shadow private Long originalDeck;
    @Unique private void contact(LocalPlayer p,String when){
        if(p.tickCount>100)return;
        var ride=((org.valkyrienskies.mod.common.util.IEntityDraggingInformationProvider)p).getDraggingInformation();
        System.out.println("CHECK/ touch,"+System.nanoTime()+","+p.tickCount+","+when+","+p.onGround()+","+
            ride.getLastShipStoodOn()+","+ride.getTicksSinceStoodOnShip()+","+originalDeck+","+p.input.jumping+","+done);
    }

    @Inject(method="candidates",at=@At("HEAD"),remap=false,require=1)
    private void inSolve(Iterable<?> raw,Entity e,CallbackInfoReturnable<Iterable<?>> ci){
        if(e instanceof LocalPlayer p)contact(p,"solve");
    }
    @Shadow private Vec3 held;
    @Shadow private boolean done;
    @Unique private Vec3 before,velocity;
    @Unique private boolean retired;
    @Inject(method="tick",at=@At("HEAD"),remap=false,require=1)
    private void start(Minecraft mc,CallbackInfo ci){
        var p=mc.player;
        if(p==null)return;
        contact(p,"start");
        before=p.position();
        velocity=p.getDeltaMovement();
        retired=done;
    }
    @Inject(method="tick",at=@At("RETURN"),remap=false,require=1)
    private void end(Minecraft mc,CallbackInfo ci){
        var p=mc.player;
        if(p==null||p.tickCount>105)return;
        var after=p.getDeltaMovement();
        System.out.println("CHECK/ arrival,"+System.nanoTime()+","+p.tickCount+","+mc.isPaused()+","+
            retired+","+done+","+(held==null?-1:before.distanceToSqr(held))+","+
            before.distanceToSqr(p.position())+","+velocity.x+","+velocity.y+","+velocity.z+","+
            after.x+","+after.y+","+after.z);
    }
}
