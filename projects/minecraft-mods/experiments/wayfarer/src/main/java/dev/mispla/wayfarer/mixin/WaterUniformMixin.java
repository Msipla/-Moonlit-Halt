package dev.mispla.wayfarer.mixin;

import dev.mispla.wayfarer.Waterline;
import net.minecraft.client.renderer.ShaderInstance;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ShaderInstance.class)
abstract class WaterUniformMixin {
    @Inject(method="apply",at=@At("RETURN"))
    private void wayfarer$volumes(CallbackInfo ci) {
        ShaderInstance shader=(ShaderInstance)(Object)this;
        var layer=Waterline.layer(shader.getName());
        if(layer!=null) layer.upload(shader);
    }
}
