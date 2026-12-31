package dev.mispla.wayfarer;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.core.BlockPos;
import org.joml.FrustumIntersection;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;

/** Clip in keel space, using the actual draw transform (including the VS render pose). */
final class MachineView {
    private final Matrix4f clip = new Matrix4f();
    private final FrustumIntersection frustum = new FrustumIntersection();

    void update(PoseStack pose) {
        update(RenderSystem.getProjectionMatrix(), RenderSystem.getModelViewMatrix(), pose.last().pose());
    }

    void update(Matrix4fc projection, Matrix4fc view, Matrix4fc keel) {
        frustum.set(clip.set(projection).mul(view).mul(keel));
    }

    boolean visible(BlockPos root, float radius) {
        float x=root.getX()+.5f, y=root.getY()+.5f, z=root.getZ()+.5f;
        return frustum.testAab(x-radius,y-radius,z-radius,x+radius,y+radius,z+radius);
    }

    // Include the entire stroke in either direction, even when the socket itself
    // is behind the eye. The longest reinforced crown reaches eight cells out.
    boolean visible(RigPlan.Mount m) {
        return visible(m.root(), switch (m.kind()) {
            case FAN -> m.telescopic() ? 10 : 6;
            case ARM -> 6;
            case FOIL -> 5;
            case DUCT, WALK, BELT -> 4;
        });
    }
}
