package dev.mispla.wayfarer;

import java.util.ArrayDeque;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import org.joml.Vector3d;
import org.valkyrienskies.core.api.ships.Ship;

/** Broken crests left in world space as the hull takes weight or lifts.
 * No attached emitter after contact, block changes or fluid simulation. */
final class Wash {
    private static final int LIFE=34, STEPS=64;
    private static final ArrayDeque<Wash> waves=new ArrayDeque<>();
    private final long start;
    private final Vector3d center,axis;
    private final float across,along,strength;
    private long wetMask;
    private int sampled=-1;

    private Wash(Ship ship,long tick,double surface,float force){
        start=tick;strength=force;
        var bounds=ship.getShipAABB();
        var tr=ship.getShipToWorld();
        center=tr.transformPosition(new Vector3d((bounds.minX()+bounds.maxX())*.5,bounds.minY(),
            (bounds.minZ()+bounds.maxZ())*.5));
        center.y=surface-.084;
        axis=tr.transformDirection(new Vector3d(1,0,0)).normalize();
        across=Mth.clamp((bounds.maxX()-bounds.minX())*.46f,1.3f,10);
        along=Mth.clamp((bounds.maxZ()-bounds.minZ())*.46f,1.3f,12);
    }
    static void kick(Ship ship,long tick,double surface,float force){
        if(waves.size()==5)waves.removeFirst();
        waves.addLast(new Wash(ship,tick,surface,force));
    }
    static void clear(){waves.clear();}

    static void render(WorldRenderContext ctx){
        if(waves.isEmpty())return;
        // Submit after the translucent terrain so a fading crest does not
        // hide the water surface with its own depth writes.
        var batch=net.minecraft.client.Minecraft.getInstance().renderBuffers().bufferSource();
        long now=ctx.world().getGameTime();
        var eye=ctx.camera().getPosition();
        var stack=ctx.matrixStack();
        var iterator=waves.iterator();
        VertexConsumer sink=null;
        while(iterator.hasNext()){
            var wave=iterator.next();
            long ticks=now-wave.start;
            if(ticks<0||ticks>=LIFE){iterator.remove();continue;}
            var c=wave.center;
            if(eye.y<c.y||eye.distanceToSqr(c.x,c.y,c.z)>48*48)continue;
            if(sink==null)sink=batch.getBuffer(RenderType.debugQuads());
            stack.pushPose();
            stack.translate(c.x-eye.x,c.y-eye.y,c.z-eye.z);
            wave.draw(ctx,sink,stack.last().pose(),(ticks+ctx.tickDelta())/LIFE);
            stack.popPose();
        }
        if(sink!=null)batch.endBatch(RenderType.debugQuads());
    }

    private void draw(WorldRenderContext ctx,VertexConsumer sink,Matrix4f mat,float t){
        float radius=t*(4.3f-1.6f*t);
        float fade=Mth.clamp(t*8,0,1)*(1-t)*strength;
        float seed=start%37*.93f;
        int tick=(int)(t*LIFE);
        boolean probe=sampled!=tick;
        sampled=tick;
        var pos=probe?new BlockPos.MutableBlockPos():null;
        float lastX=0,lastZ=0,lastDX=0,lastDZ=0;
        boolean wet=false;
        for(int i=0;i<=STEPS;i++){
            float a=i*Mth.TWO_PI/STEPS;
            float u=Mth.cos(a),v=Mth.sin(a);
            float foam=Mth.clamp(.63f+.39f*Mth.sin(9*a+seed)+.32f*Mth.sin(17*a-seed+2*t),0,1);
            float edge=radius+.11f*Mth.sin(5*a+seed)+.09f*foam;
            float x=(float)(axis.x*u*(across+edge)-axis.z*v*(along+edge));
            float z=(float)(axis.z*u*(across+edge)+axis.x*v*(along+edge));
            float width=(.055f+.14f*foam)*(1+.4f*t);
            float dx=(float)(axis.x*u-axis.z*v)*width,dz=(float)(axis.z*u+axis.x*v)*width;
            long bit=1L<<(i%STEPS);
            if(probe&&i<STEPS){
                pos.set(center.x+x,center.y,center.z+z);
                boolean open=ctx.world().hasChunkAt(pos)&&ctx.world().getFluidState(pos).is(FluidTags.WATER)
                    &&ctx.world().isEmptyBlock(pos.move(net.minecraft.core.Direction.UP));
                if(open)wetMask|=bit;else wetMask&=~bit;
            }
            boolean water=(wetMask&bit)!=0;
            if(wet&&water&&foam>.16f){
                float alpha=fade*foam*.88f;
                sink.vertex(mat,lastX-lastDX,0,lastZ-lastDZ).color(.46f,.78f,.93f,0).endVertex();
                sink.vertex(mat,x-dx,0,z-dz).color(.46f,.78f,.93f,0).endVertex();
                sink.vertex(mat,x,0,z).color(.84f,.97f,1,alpha).endVertex();
                sink.vertex(mat,lastX,0,lastZ).color(.84f,.97f,1,alpha).endVertex();
            }
            wet=water;lastX=x;lastZ=z;lastDX=dx;lastDZ=dz;
        }
    }
}
