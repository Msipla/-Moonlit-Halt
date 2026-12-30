package dev.mispla.wayfarer.mixin;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.mispla.wayfarer.Cabin;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The eye is in air, the horizon is still under water. Keep the controls
 * clear. Use world water above the eye, including in a stationary cabin. */
@Mixin(FogRenderer.class)
abstract class PortholeFogMixin {
    @Shadow private static float fogRed;
    @Shadow private static float fogGreen;
    @Shadow private static float fogBlue;

    @Unique private static float wayfarer$depth(Camera camera){
        if(!(camera.getEntity() instanceof Player p)||!Cabin.dry(p,camera.getPosition())||
            p.hasEffect(MobEffects.BLINDNESS)||p.hasEffect(MobEffects.DARKNESS))return 0;
        var w=p.level();
        var eye=camera.getPosition();
        var pos=BlockPos.containing(eye).mutable();
        if(!w.hasChunkAt(pos))return 0;
        for(int i=0;i<8;i++){
            var fluid=w.getFluidState(pos);
            if(!fluid.is(FluidTags.WATER))return i==0?0:(float)(pos.getY()-eye.y);
            float h=fluid.getHeight(w,pos);
            if(h<1)return Math.max(0,(float)(pos.getY()+h-eye.y));
            pos.move(0,1,0);
        }
        return 7;
    }
    @Unique private static float wayfarer$blend(float depth){
        float x=Math.min(1,depth/2);
        return x*x*(3-2*x);
    }
    @Inject(method="setupColor",at=@At("TAIL"))
    private static void wayfarer$blue(Camera camera,float tick,ClientLevel w,int chunks,float darken,CallbackInfo ci){
        float depth=wayfarer$depth(camera);
        if(depth<=0)return;
        var biome=w.getBiome(camera.getBlockPosition()).value();
        int deep=biome.getWaterFogColor(),surface=biome.getWaterColor();
        float blend=wayfarer$blend(depth);
        float sun=1-w.getSkyDarken()*.055f;
        float scale=sun*(1-darken*.5f)/255;
        float light=Mth.clamp(.42f-depth*.032f,.18f,.42f);
        fogRed=Mth.lerp(blend,fogRed,scale*Mth.lerp(light,deep>>16&255,surface>>16&255));
        fogGreen=Mth.lerp(blend,fogGreen,scale*Mth.lerp(light,deep>>8&255,surface>>8&255));
        fogBlue=Mth.lerp(blend,fogBlue,scale*Mth.lerp(light,deep&255,surface&255));
        RenderSystem.clearColor(fogRed,fogGreen,fogBlue,0);
    }
    @Inject(method="setupFog",at=@At("TAIL"))
    private static void wayfarer$distance(Camera camera,FogRenderer.FogMode mode,float far,boolean thick,float tick,CallbackInfo ci){
        float depth=wayfarer$depth(camera);
        if(depth<=0)return;
        float start=RenderSystem.getShaderFogStart(),end=RenderSystem.getShaderFogEnd();
        float blend=wayfarer$blend(depth);
        RenderSystem.setShaderFogStart(Mth.lerp(blend,start,Math.min(start,3.5f)));
        RenderSystem.setShaderFogEnd(Mth.lerp(blend,end,Math.min(end,32-1.8f*depth)));
    }
}
