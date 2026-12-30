package dev.mispla.wayfarer;

import java.util.*;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Matrix4d;
import org.joml.Matrix4f;
import org.joml.Vector3d;
import org.lwjgl.opengl.GL11;
import org.valkyrienskies.mod.common.VSGameUtilsKt;
import static dev.mispla.wayfarer.LightCast.*;

/** Local bounced light, independent of block emission. Every patch lies on a
 * receiver. Screen blending preserves wood grain when two pools overlap. */
final class Lamplight {
    private static final int LIMIT=12;
    private static final Map<Drive,Room> cabins=new WeakHashMap<>();
    private static Room shore=new Room();
    private static java.lang.ref.WeakReference<ClientLevel> level=new java.lang.ref.WeakReference<>(null);
    private static final org.joml.FrustumIntersection frustum=new org.joml.FrustumIntersection();
    private static final Matrix4f clip=new Matrix4f();
    private static final List<Pool> nearby=new ArrayList<>();
    static void clear(){
        shore=new Room();
        cabins.clear();nearby.clear();
    }

    private static final class Room {
        private Map<BlockPos,Pool> lamps=Map.of();
        private long next;
        private SlidePlan plan;
        private Map<BlockPos,Integer> contents=Map.of();
        private BlockPos last;
        private void locate(ClientLevel w,BlockPos center,Drive d){
            var slide=d==null?null:d.slide;
            var current=slide==null?null:slide.plan;
            var cargo=current==null?Map.<BlockPos,Integer>of():RotorRenderer.room(d);
            boolean changed=!Objects.equals(plan,current);
            if(!changed&&contents==cargo&&w.getGameTime()<next&&last!=null&&last.distSqr(center)<25)return;
            if(changed)lamps=Map.of();
            contents=cargo;plan=current;
            last=center;next=w.getGameTime()+6;
            var found=new LinkedHashMap<BlockPos,Pool>();
            int lowY=center.getY()-15;
            int highY=center.getY()+15;
            int x=center.getX(),z=center.getZ();
            // Skip every section whose palette has no fittings, as well as
            // unloaded chunks. No forced loads and no block-entity per bulb.
            for(int cx=x-15>>4;cx<=x+15>>4;cx++)for(int cz=z-15>>4;cz<=z+15>>4;cz++){
                var chunk=w.getChunkSource().getChunk(cx,cz,false);
                if(chunk==null)continue;
                for(int cy=lowY>>4;cy<=highY>>4;cy++){
                    int index=w.getSectionIndexFromSectionY(cy);
                    if(index<0||index>=w.getSectionsCount())continue;
                    var section=chunk.getSection(index);
                    if(section.hasOnlyAir()||!section.maybeHas(LightCast::lamp))continue;
                    for(int j=0;j<16;j++)for(int k=0;k<16;k++)for(int i=0;i<16;i++){
                        var s=section.getBlockState(i,j,k);
                        if(!lamp(s))continue;
                        var pos=new BlockPos(cx*16+i,cy*16+j,cz*16+k);
                        if(plan!=null&&MovingSurfaces.managed(pos)&&MovingSurfaces.carries(s))continue;
                        add(found,pos,false);
                    }
                }
            }
            contents.forEach((at,id)->{
                if(lamp(SlidePlan.material(id)))add(found,d.getBlockPos().offset(at),true);
            });
            lamps=found;
        }
        private void add(Map<BlockPos,Pool> found,BlockPos at,boolean carriage){
            Pool pool=lamps.get(at);
            if(pool==null||pool.carriage!=carriage)pool=new Pool(at,carriage);
            found.put(at,pool);
        }
        void gather(WorldRenderContext ctx,Drive d,Matrix4d frame,Vector3d eye){
            var w=ctx.world();
            locate(w,BlockPos.containing(eye.x,eye.y,eye.z),d);
            float mx=0,my=0,mz=0;
            if(plan!=null){
                var slide=d.slide;
                float step=slide.position(w.getGameTime()+(double)ctx.tickDelta());
                mx=step*slide.plan.face().getStepX();my=step*slide.plan.face().getStepY();mz=step*slide.plan.face().getStepZ();
            }
            for(var pool:lamps.values()){
                var pos=pool.pos;
                float u=pool.carriage?mx:0,h=pool.carriage?my:0,v=pool.carriage?mz:0;
                pool.ex=(float)(eye.x-pos.getX())-u;
                pool.ey=(float)(eye.y-pos.getY())-h;
                pool.ez=(float)(eye.z-pos.getZ())-v;
                float d2=pool.ex*pool.ex+pool.ey*pool.ey+pool.ez*pool.ez;
                if(d2>=144)continue;
                BlockState state=pool.read(w,d,pos);
                if(!lamp(state)||state.getValue(Interior.LIGHT)==0)continue;
                float gain=state.getValue(Interior.LIGHT)==1?.32f:1;
                if(state.getBlock() instanceof RigSocket.Crown){
                    if(d==null||!d.rig.manual())continue;
                    float progress=d.shift==null?0:RotorRenderer.progress(d,d.shift,w.getGameTime()+(double)ctx.tickDelta());
                    gain*=1-Joinery.ease((RigMotion.sample(d.form(),d.shift,progress).reach()-1.04f)*4);
                }
                if(gain<=0)continue;
                pool.distance=d2;
                pool.gain=gain*Joinery.ease((144-d2)/80);
                pool.model=new Matrix4f(ctx.matrixStack().last().pose()).mul(
                    new Matrix4f(new Matrix4d(frame).translate(pos.getX()+(double)u,pos.getY()+(double)h,pos.getZ()+(double)v)));
                pool.drive=d;
                nearby.add(pool);
            }
        }
    }
    private static final class Pool {
        final BlockPos pos;
        final boolean carriage;
        Drive drive;
        float ex,ey,ez,gain,distance;
        Matrix4f model;
        long next;
        LightCast cast;
        LightCast[] stops;
        final long[] refresh=new long[7];
        BlockState[] grid;
        Pool(BlockPos pos,boolean carriage){this.pos=pos;this.carriage=carriage;}
        BlockState read(ClientLevel w,Drive d,BlockPos at){
            if(carriage){
                Integer id=RotorRenderer.room(d).get(at.subtract(d.getBlockPos()));
                return id==null?Loft.EMPTY:SlidePlan.material(id);
            }
            if(!w.hasChunkAt(at))return Loft.EMPTY;
            var s=w.getBlockState(at);
            return s.is(Wayfarer.SHOE)||d!=null&&d.slide.plan!=null&&MovingSurfaces.managed(at)
                &&MovingSurfaces.carries(s)?Loft.EMPTY:s;
        }
        boolean update(ClientLevel w){
            long now=w.getGameTime();
            if(next>now&&cast!=null&&grid[ORIGIN]==read(w,drive,pos))return false;
            if(grid==null)grid=new BlockState[SIZE];
            var probe=new BlockPos.MutableBlockPos();
            boolean changed=false;
            for(int j=-R;j<=R;j++)for(int k=-R;k<=R;k++)for(int i=-R;i<=R;i++){
                int slot=index(i,j,k);
                var s=read(w,drive,probe.setWithOffset(pos,i,j,k));
                if(grid[slot]!=s){grid[slot]=s;changed=true;}
            }
            next=now+3+Math.floorMod(pos.hashCode(),3);
            if(changed||cast==null){
                cast=new LightCast(grid);
                cast.bake();
                if(carriage)stops=new LightCast[drive.slide.plan.travel()+1];
                return true;
            }
            return false;
        }
        void draw(VertexConsumer out,float intensity,double time){
            project(out,model,cast,intensity,ex,ez,carriage?null:pos,time);
            if(!carriage)return;
            // The light inside rides on the carriage. On the fixed deck,
            // interpolate fields on the two sides of the current rail cell.
            var slide=drive.slide;
            float distance=Mth.clamp(slide.position(time),0,slide.plan.travel());
            int first=Mth.floor(distance);
            float fraction=distance-first;
            landing(out,intensity*(1-fraction),first,-fraction,time);
            if(fraction>0)landing(out,intensity*fraction,first+1,1-fraction,time);
        }
        private void landing(VertexConsumer out,float strength,int stop,float offset,double time){
            if(strength<.005f)return;
            var axis=drive.slide.plan.face();
            if(stops[stop]==null||drive.getLevel().getGameTime()>=refresh[stop]){
                refresh[stop]=drive.getLevel().getGameTime()+12;
                var state=grid.clone();
                var source=pos.relative(axis,stop);
                var w=drive.getLevel();
                var at=new BlockPos.MutableBlockPos();
                for(int j=-R;j<=R;j++)for(int k=-R;k<=R;k++)for(int i=-R;i<=R;i++){
                    int slot=index(i,j,k);
                    if(!state[slot].isAir())continue;
                    at.setWithOffset(source,i,j,k);
                    if(!w.hasChunkAt(at))continue;
                    var real=w.getBlockState(at);
                    if(!real.is(Wayfarer.SHOE)&&!(MovingSurfaces.managed(at)&&MovingSurfaces.carries(real)))state[slot]=real;
                }
                stops[stop]=new LightCast(state);
                stops[stop].bake(grid);
            }
            float x=offset*axis.getStepX(),z=offset*axis.getStepZ();
            project(out,new Matrix4f(model).translate(x,offset*axis.getStepY(),z),stops[stop],strength,ex-x,ez-z,pos.relative(axis,stop),time);
        }
        // Virtual image of the bulb below a polished top. A broad lobe
        // follows the eye, bounded by the same occluded diffuse samples.
        private final float[] reflection=new float[(MAX_GRID+1)*(MAX_GRID+1)];
        private float[] polish(Face f,LightCast source,float ex,float ez){
            float h=source.y-f.b();
            if(h<=0||f.normal()!=net.minecraft.core.Direction.UP)return f.values();
            float t=h/(h+ey-f.b());
            float x=source.x+(ex-source.x)*t,z=source.z+(ez-source.z)*t;
            if(x<f.a()-.75f||x>f.px(f.n())+.75f||z<f.c()-.75f||z>f.pz(f.n())+.75f)return f.values();
            int q=0;
            for(int j=0;j<=f.n();j++)for(int i=0;i<=f.n();i++){
                float u=x-f.px(i),v=z-f.pz(j),r=1+8*(u*u+v*v);
                reflection[q]=Math.min(1.24f,f.values()[q]*(1+(f.furniture()?.67f:.36f)/(r*r)));
                q++;
            }
            return reflection;
        }
        private void project(VertexConsumer out,Matrix4f model,LightCast cast,float strength,float ex,float ez,BlockPos source,double time){
            if(strength<.004f)return;
            var t=drive==null||source==null?null:drive.terrace;
            var bay=t==null?null:t.bay;
            var origin=bay==null?null:source.subtract(drive.getBlockPos());
            float phase=bay==null?0:t.progress(time);
            Matrix4f[] turns=null;
            frustum.set(clip.set(RenderSystem.getProjectionMatrix()).mul(RenderSystem.getModelViewMatrix()).mul(model));
            for(var f:cast.faces){
                var dir=f.normal();
                var frame=model;
                float gain=strength;
                if(bay!=null){
                    int q=f.receiver();
                    int leaf=bay.leaf(origin.getX()+q%SIDE-R,origin.getY()+q/(SIDE*SIDE)-R,origin.getZ()+q/SIDE%SIDE-R);
                    if(leaf>=0&&phase!=(leaf>=2?1:0)){
                        boolean upper=(leaf&1)!=0;
                        float angle=Terrace.angle(phase,upper)-Terrace.angle(leaf>=2?1:0,upper);
                        // Old incident light vanishes edge-on. Never project an
                        // obsolete receiver across the opening, even on a cache hit.
                        if(Math.abs(angle)>=89.99f)continue;
                        if(angle!=0){
                            if(turns==null)turns=new Matrix4f[4];
                            if(turns[leaf]==null)turns[leaf]=TerraceRenderer.receiver(model,bay,origin,upper,angle);
                            frame=turns[leaf];
                            gain*=Mth.cos(angle*Mth.DEG_TO_RAD);
                        }
                    }
                }
                int n=f.n(),stride=n+1;
                if(frame==model){
                    if((ex-f.a())*dir.getStepX()+(ey-f.b())*dir.getStepY()+(ez-f.c())*dir.getStepZ()<=0)continue;
                    if(!frustum.testAab(f.a(),f.b(),f.c(),f.px(n),f.py(n,n),f.pz(n)))continue;
                }
                float[] a=polish(f,cast,ex,ez);
                for(int j=0;j<n;j++)for(int i=0;i<n;i++){
                    int q=i+stride*j;
                    if((a[q]+a[q+1]+a[q+stride]+a[q+stride+1])*gain<.014f)continue;
                    vertex(out,frame,f,i,j,a[q]*gain);
                    vertex(out,frame,f,i+1,j,a[q+1]*gain);
                    vertex(out,frame,f,i+1,j+1,a[q+stride+1]*gain);
                    vertex(out,frame,f,i,j+1,a[q+stride]*gain);
                }
            }
        }
    }
    // A sectioned model on the bench uses the same optics as the room.
    // Bake lazily, once per draft/cut. Prefer the edited fittings.
    static final class Proof {
        private final List<Pool> pools=new ArrayList<>();
        Proof(Map<BlockPos,BlockState> model,Collection<BlockPos> edited,int cut,boolean onlyEdits){
            var lamps=new LinkedHashSet<>(edited);
            if(!onlyEdits)lamps.addAll(model.keySet());
            for(var at:lamps){
                var s=model.get(at);
                if(at.getY()>cut||s==null||!lamp(s)||s.getBlock() instanceof RigSocket||s.getValue(Interior.LIGHT)==0)continue;
                var pool=new Pool(at,false);
                pool.grid=new BlockState[SIZE];
                pool.gain=s.getValue(Interior.LIGHT)==2?1:.32f;
                for(int j=-R;j<=R;j++)for(int k=-R;k<=R;k++)for(int i=-R;i<=R;i++){
                    if(at.getY()+j<=cut)pool.grid[index(i,j,k)]=model.get(at.offset(i,j,k));
                }
                pool.cast=new LightCast(pool.grid);
                pool.cast.bake();
                pools.add(pool);
                if(pools.size()==LIMIT)break;
            }
        }
        void draw(Matrix4f frame,float amount){
            if(pools.isEmpty())return;
            var out=Tesselator.getInstance().getBuilder();
            out.begin(VertexFormat.Mode.QUADS,DefaultVertexFormat.POSITION_COLOR);
            for(var pool:pools){
                var p=pool.pos;
                pool.model=new Matrix4f(frame).translate(p.getX(),p.getY(),p.getZ());
                pool.ex=frame.m02()*1000;pool.ey=frame.m12()*1000;pool.ez=frame.m22()*1000;
                pool.draw(out,pool.gain*amount,0);
            }
            submit(out);
        }
    }

    private static void vertex(VertexConsumer out,Matrix4f matrix,Face f,int i,int j,float amount){
        out.vertex(matrix,f.px(i),f.py(i,j),f.pz(j)).color((int)(amount*155),(int)(amount*87),(int)(amount*34),255).endVertex();
    }

    static void render(WorldRenderContext ctx){
        var w=ctx.world();
        if(level.get()!=w){clear();level=new java.lang.ref.WeakReference<>(w);}
        var eye=ctx.camera().getPosition();
        nearby.clear();
        var world=new Matrix4d().translation(-eye.x,-eye.y,-eye.z);
        shore.gather(ctx,null,world,new Vector3d(eye.x,eye.y,eye.z));
        for(var d:Waterline.visible){
            if(d.isRemoved()||d.getLevel()!=w)continue;
            var ship=VSGameUtilsKt.getLoadedShipManagingPos(w,d.getBlockPos());
            if(ship==null)continue;
            var transform=ship.getRenderTransform();
            var local=transform.getWorldToShip().transformPosition(new Vector3d(eye.x,eye.y,eye.z));
            var k=d.getBlockPos();
            if(local.distanceSquared(k.getX(),k.getY(),k.getZ())>40*40)continue;
            cabins.computeIfAbsent(d,key->new Room()).gather(ctx,d,new Matrix4d(world).mul(transform.getShipToWorld()),local);
        }
        if(nearby.isEmpty())return;
        nearby.sort(Comparator.comparingDouble(p->p.distance));
        int count=Math.min(LIMIT,nearby.size()),budget=2;
        var out=Tesselator.getInstance().getBuilder();
        out.begin(VertexFormat.Mode.QUADS,DefaultVertexFormat.POSITION_COLOR);
        double time=w.getGameTime()+(double)ctx.tickDelta();
        for(int i=0;i<count;i++){
            var pool=nearby.get(i);
            if(budget>0&&pool.update(w))budget--;
            else if(pool.cast!=null&&pool.grid[ORIGIN]!=pool.read(w,pool.drive,pool.pos))continue;
            if(pool.cast!=null)pool.draw(out,pool.gain,time);
        }
        for(var pool:nearby)pool.drive=null;
        nearby.clear();
        submit(out);
    }
    private static void submit(BufferBuilder out){
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.enableBlend();
        RenderSystem.disableCull();
        RenderSystem.blendFuncSeparate(GL11.GL_ONE_MINUS_DST_COLOR,GL11.GL_ONE,GL11.GL_ZERO,GL11.GL_ONE);
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        BufferUploader.drawWithShader(out.end());
        RenderSystem.enableCull();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
        RenderSystem.depthMask(true);
    }
}
