package dev.mispla.wayfarer.probes;

import dev.mispla.wayfarer.Probe;
import org.joml.Matrix4d;
import org.joml.Matrix4fc;
import org.joml.Vector3f;
import org.joml.Vector4d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets="dev.mispla.wayfarer.MachineView",remap=false)
abstract class FaceHooks {
    @Unique private final Matrix4d clipCheck=new Matrix4d(),cameraCheck=new Matrix4d();
    @Unique private final Vector4d x0=new Vector4d(),x1=new Vector4d(),x2=new Vector4d();

    @Inject(method="update(Lorg/joml/Matrix4fc;Lorg/joml/Matrix4fc;Lorg/joml/Matrix4fc;)V",at=@At("HEAD"),remap=false,require=1)
    private void camera(Matrix4fc lens,Matrix4fc view,Matrix4fc keel,CallbackInfo ci){
        clipCheck.set(lens).mul(cameraCheck.set(view));
    }

    @Inject(method="backFacing",at=@At("RETURN"),cancellable=true,remap=false,require=1)
    private void winding(Vector3f a,Vector3f b,Vector3f c,CallbackInfoReturnable<Boolean> result){
        if(!result.getReturnValueZ())return;
        if(Probe.bypass){result.setReturnValue(false);return;}
        // Homogeneous signed area. No perspective divide, including vertices behind the eye.
        var p=clipCheck.transform(x0.set(a.x,a.y,a.z,1));
        var q=clipCheck.transform(x1.set(b.x,b.y,b.z,1));
        var r=clipCheck.transform(x2.set(c.x,c.y,c.z,1));
        double area=p.x*(q.y*r.w-q.w*r.y)+p.y*(q.w*r.x-q.x*r.w)+p.w*(q.x*r.y-q.y*r.x);
        Probe.rejects++;
        if(!(area<0))Probe.bad++;
    }
}
