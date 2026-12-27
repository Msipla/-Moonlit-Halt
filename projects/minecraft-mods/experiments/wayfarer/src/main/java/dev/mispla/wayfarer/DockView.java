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

    void apply(PoseStack pose, Hull.Blueprint shape, int cut, BlockPos target, int width, int height, float zoom) {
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
        pose.scale(scale, -scale, scale);
        pose.mulPose(rotation);
        pose.translate(-x, -y, -z);
    }
}
