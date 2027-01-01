package dev.mispla.wayfarer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.IdentityHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.world.level.block.Block;
import org.joml.Vector3f;

/** Frame-local scratch for the solid mechanical parts. Resolve each atlas tile once
 * per assembly, transform eight corners per box and submit into the same sheet.
 * No resource references survive an atlas reload. */
final class RigMesh {
    private final IdentityHashMap<Block,TextureAtlasSprite> tiles=new IdentityHashMap<>();
    private final Vector3f[] points=new Vector3f[8];
    private final Vector3f normal=new Vector3f();
    private final VertexConsumer sink;
    private final int overlay;
    private final MachineView view;

    RigMesh(MultiBufferSource buffers,int overlay){
        this(buffers,overlay,null);
    }
    RigMesh(MultiBufferSource buffers,int overlay,MachineView view){
        this.view=view;
        this.overlay=overlay;
        sink=buffers.getBuffer(Sheets.cutoutBlockSheet());
        for(int i=0;i<8;i++)points[i]=new Vector3f();
    }
    void box(PoseStack.Pose pose,Block b,int light,float x,float y,float z,float w,float h,float d){
        var tile=tiles.computeIfAbsent(b,material->Minecraft.getInstance().getBlockRenderer()
            .getBlockModel(material.defaultBlockState()).getParticleIcon());
        for(int i=0;i<8;i++){
            float px=x+((i&1)==0?-w:w)*.5f,py=y+((i&2)==0?-h:h)*.5f,pz=z+((i&4)==0?-d:d)*.5f;
            pose.pose().transformPosition(px,py,pz,points[i]);
        }
        var n=pose.normal();
        face(n.transform(0,0,1,normal),tile,light,6,4,5,7);
        face(n.transform(0,0,-1,normal),tile,light,3,1,0,2);
        face(n.transform(-1,0,0,normal),tile,light,2,0,4,6);
        face(n.transform(1,0,0,normal),tile,light,7,5,1,3);
        face(n.transform(0,1,0,normal),tile,light,2,6,7,3);
        face(n.transform(0,-1,0,normal),tile,light,4,0,1,5);
    }
    // A single quad per ink segment. Overlap ends to hide cracks at steep slopes.
    void stroke(PoseStack.Pose pose,Block ink,int light,float x,float y,float u,float v,float z,float width){
        var tile=tiles.computeIfAbsent(ink,b->Minecraft.getInstance().getBlockRenderer()
            .getBlockModel(b.defaultBlockState()).getParticleIcon());
        float dx=u-x,dy=v-y,k=width*.5f/(float)Math.hypot(dx,dy);
        float a=dx*k,b=dy*k;
        var m=pose.pose();
        m.transformPosition(x-a-b,y-b+a,z,points[0]);
        m.transformPosition(x-a+b,y-b-a,z,points[1]);
        m.transformPosition(u+a+b,v+b-a,z,points[2]);
        m.transformPosition(u+a-b,v+b+a,z,points[3]);
        face(pose.normal().transform(0,0,1,normal),tile,light,0,1,2,3);
    }
    private void face(Vector3f n,TextureAtlasSprite t,int light,int a,int b,int c,int d){
        if(view!=null && view.backFacing(points[a],points[b],points[c])
                      && view.backFacing(points[c],points[d],points[a]))return;
        vertex(points[a],n,t.getU0(),t.getV0(),light);
        vertex(points[b],n,t.getU0(),t.getV1(),light);
        vertex(points[c],n,t.getU1(),t.getV1(),light);
        vertex(points[d],n,t.getU1(),t.getV0(),light);
    }
    private void vertex(Vector3f p,Vector3f n,float u,float v,int light){
        sink.vertex(p.x,p.y,p.z,1,1,1,1,u,v,overlay,light,n.x,n.y,n.z);
    }
}
