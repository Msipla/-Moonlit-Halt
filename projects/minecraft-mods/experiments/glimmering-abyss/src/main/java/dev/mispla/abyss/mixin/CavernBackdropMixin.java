package dev.mispla.abyss.mixin;
import com.mojang.blaze3d.systems.RenderSystem;
import dev.mispla.abyss.JourneyClient;
import dev.mispla.abyss.SpaceLighting;
import net.minecraft.client.render.BackgroundRenderer;
import net.minecraft.client.render.Camera;
import net.minecraft.util.math.MathHelper;
import net.minecraft.client.world.ClientWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
/** Match the underground background to the cavern air at render distance. */
@Mixin(BackgroundRenderer.class)
public abstract class CavernBackdropMixin {
    @Shadow private static float red;
    @Shadow private static float green;
    @Shadow private static float blue;
    @Inject(method="render",at=@At("TAIL"))
    private static void abyss$backdrop(Camera camera,float delta,ClientWorld world,int distance,float skyDarkness,CallbackInfo ci){
        float weight = JourneyClient.cavernBackdropActive(camera) ? 1 : SpaceLighting.naturalBackdropWeight(camera);
        if (weight > 0) {
            red = MathHelper.lerp(weight, red, .012f);
            green = MathHelper.lerp(weight, green, .033f);
            blue = MathHelper.lerp(weight, blue, .055f);
            RenderSystem.clearColor(red,green,blue,0);
            RenderSystem.setShaderFogColor(red,green,blue);
        }
    }
}
