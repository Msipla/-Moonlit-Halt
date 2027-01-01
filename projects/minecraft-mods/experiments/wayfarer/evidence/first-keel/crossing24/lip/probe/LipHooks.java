package dev.mispla.wayfarer.probes;

import dev.mispla.wayfarer.DeckArrival;
import dev.mispla.wayfarer.LipRead;
import net.minecraft.world.phys.Vec3;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.valkyrienskies.core.api.ships.LoadedShip;

@Mixin(value=DeckArrival.class,remap=false)
abstract class LipHooks {
    @Shadow private boolean done;
    @Shadow private Vec3 held;
    @Inject(method="candidates",at=@At("RETURN"),remap=false,require=1)
    private void read(Iterable<LoadedShip> source,Entity who,CallbackInfoReturnable<Iterable<LoadedShip>> ret){
        if(who instanceof LocalPlayer p&&p.tickCount<=100){
            System.out.println("CHECK/ after "+p.tickCount+" "+source.iterator().hasNext()+" "+
                ret.getReturnValue().iterator().hasNext()+" "+done+" "+(held!=null)+" "+LipRead.surface(p));
        }
    }
}
