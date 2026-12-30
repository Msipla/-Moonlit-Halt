package dev.mispla.wayfarer;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import org.joml.Matrix3f;
import org.joml.Quaternionf;

/** Orthographic view of the portion below the shipyard's current cut plane. */
final class DockView {
    private float yaw = 32, pitch = 19, fromYaw, fromPitch, toYaw, toPitch;
    private long start;
    private boolean turning;

    void turn(float heading, float elevation, long now) {
        update(now);
        fromYaw = yaw;
        fromPitch = pitch;
        toYaw = yaw + Mth.wrapDegrees(heading - yaw);
        toPitch = elevation;
        start = now;
        turning = true;
    }

    // Rotate the chosen edge toward the viewer, keeping the hinge in front of the cabin.
    void faceMount(net.minecraft.core.Direction side, boolean balcony, long now) {
        turn(side.toYRot() - (balcony ? 36 : 0), balcony ? 35 : 62, now);
    }

    void drag(double dx, double dy) {
        turning = false;
        yaw = Mth.wrapDegrees(yaw + (float) dx * .7f);
        pitch = Mth.clamp(pitch + (float) dy * .6f, -45, 90);
    }

    void update(long now) {
        if (!turning) return;
        float t = Mth.clamp((now - start) / 320f, 0, 1);
        float ease = t * t * (3 - 2 * t);
        yaw = Mth.lerp(ease, fromYaw, toYaw);
        pitch = Mth.lerp(ease, fromPitch, toPitch);
        turning = t < 1;
    }

    // Project the same cell as the rotating model. Keep the corner marks legible at low zoom.
    static void mark(net.minecraft.client.gui.GuiGraphics g, org.joml.Matrix4f frame, BlockPos cell, int color) {
        var p=frame.transformPosition(cell.getX()+.5f,cell.getY()+1,cell.getZ()+.5f,new org.joml.Vector3f());
        int x=Math.round(p.x), y=Math.round(p.y);
        int r=Mth.clamp(Math.round(frame.getScale(new org.joml.Vector3f()).x*.46f),4,20);
        int size=Mth.clamp(r/2,2,5);
        for (int corner=0;corner<4;corner++) {
            boolean right=(corner&1)!=0, bottom=(corner&2)!=0;
            int a=right?x+r:x-r, b=bottom?y+r:y-r;
            int u=right?a-size+1:a, v=bottom?b-size+1:b;
            g.fill(u-1,b-1,u+size+1,b+2,Instruments.INK);
            g.fill(a-1,v-1,a+2,v+size+1,Instruments.INK);
            g.fill(u,b,u+size,b+1,color);
            g.fill(a,v,a+1,v+size,color);
        }
    }

    void apply(PoseStack pose, Hull.Blueprint shape, int cut, BlockPos target, int width, int height, float zoom) {
        project(pose,shape,cut,target,width,height,zoom,null,yaw,pitch,1,0);
    }

    void focus(PoseStack pose,Hull.Blueprint shape,int w,int h,float zoom,org.joml.Vector3f point,
               float heading,float elevation,float extent,float fraction){
        project(pose,shape,shape.high().getY(),null,w,h,zoom,point,
            yaw+Mth.wrapDegrees(heading-yaw)*fraction,Mth.lerp(fraction,pitch,elevation),extent,fraction);
    }
    private static void project(PoseStack pose,Hull.Blueprint shape,int cut,BlockPos target,int width,int height,
                                float zoom,org.joml.Vector3f point,float yaw,float pitch,float extent,float fraction){
        var low = shape.low();
        int high = Mth.clamp(cut, low.getY(), shape.high().getY());
        float sx = shape.spanX(), sy = high + 1 - low.getY(), sz = shape.spanZ();
        float x = low.getX() + sx / 2, y = low.getY() + sy / 2, z = low.getZ() + sz / 2;
        var rotation = new Quaternionf().rotationX(pitch * Mth.DEG_TO_RAD).rotateY(yaw * Mth.DEG_TO_RAD);
        var r = new Matrix3f().set(rotation);
        // The absolute row sums give the exact projected spans of an axis-aligned box.
        float wide = Math.abs(r.m00()) * sx + Math.abs(r.m10()) * sy + Math.abs(r.m20()) * sz;
        float tall = Math.abs(r.m01()) * sx + Math.abs(r.m11()) * sy + Math.abs(r.m21()) * sz;
        float scale = Math.min((width - 16) / wide, (height - 16) / tall);
        if (target != null && zoom > 1) {
            // At 1x show the whole hull. Zoom toward the breach, even at the very bow.
            float focus = Math.min(1, 2 * (1 - 1 / zoom));
            x = Mth.lerp(focus, x, target.getX() + .5f);
            y = Mth.lerp(focus, y, target.getY() + .5f);
            z = Mth.lerp(focus, z, target.getZ() + .5f);
        }
        scale *= zoom;
        if(point!=null){
            scale=Mth.lerp(fraction,scale,Math.min(width,height)/extent);
            x=Mth.lerp(fraction,x,point.x);
            y=Mth.lerp(fraction,y,point.y);
            z=Mth.lerp(fraction,z,point.z);
        }
        pose.scale(scale, -scale, scale);
        pose.mulPose(rotation);
        pose.translate(-x, -y, -z);
    }
}
