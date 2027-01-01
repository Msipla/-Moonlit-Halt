package dev.mispla.wayfarer;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.core.BlockPos;
import org.joml.FrustumIntersection;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector3f;

/** Clip in keel space, using the actual draw transform (including the VS render pose). */
final class MachineView {
    private final Matrix4f clip = new Matrix4f();
    private final FrustumIntersection frustum = new FrustumIntersection();

    private final Vector3f eye = new Vector3f();
    private boolean perspective;

    void update(PoseStack pose) {
        update(RenderSystem.getProjectionMatrix(), RenderSystem.getModelViewMatrix(), pose.last().pose());
    }

    void update(Matrix4fc projection, Matrix4fc view, Matrix4fc keel) {
        // Mesh corners already include the keel and joint transforms. Only
        // undo the remaining camera transform, including view bob, once.
        clip.set(projection).mul(view);
        perspective=!clip.isAffine() && clip.determinant()<0 && clip.perspectiveOrigin(eye).isFinite();
        frustum.set(clip.mul(keel));
    }

    // The sheet culls clockwise triangles. Test the actual transformed edges
    // so a mirrored linkage has the same winding here and on the GPU.
    boolean backFacing(Vector3f a,Vector3f b,Vector3f c){
        if(!perspective)return false;
        float ux=b.x-a.x,uy=b.y-a.y,uz=b.z-a.z;
        float vx=c.x-a.x,vy=c.y-a.y,vz=c.z-a.z;
        float nx=uy*vz-uz*vy,ny=uz*vx-ux*vz,nz=ux*vy-uy*vx;
        // Keep edge-on and degenerate faces.
        return nx*(a.x-eye.x)+ny*(a.y-eye.y)+nz*(a.z-eye.z)
            > .002f*(Math.abs(nx)+Math.abs(ny)+Math.abs(nz));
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
