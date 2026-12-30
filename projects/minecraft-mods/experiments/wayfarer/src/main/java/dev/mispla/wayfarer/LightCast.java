package dev.mispla.wayfarer;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import static dev.mispla.wayfarer.Interior.*;

/**
 * A little photometric study in the lamp's own block coordinates. No level,
 * GL state, light engine or clock here. Trace once onto actual surfaces,
 * then carry the result on the same rigid frame as the lamp.
 */
final class LightCast {
    static final int R=4, SIDE=2*R+1, SIZE=SIDE*SIDE*SIDE;
    static final int ORIGIN=SIZE/2;
    static int index(int x,int y,int z){return ORIGIN+x+SIDE*(z+SIDE*y);}
    static boolean lamp(BlockState s){
        return s.hasProperty(LIGHT)&&(s.getBlock() instanceof Interior.Lamp||
            s.getBlock() instanceof RigSocket.Crown||s.getBlock() instanceof Furniture);
    }
    private static final byte WOOD=1,GLAZING=2,DESK=3,TABLE=4,SLATS=5,LOW=6,HIGH=7;
    enum Form { SHADE, PENDANT, SCONCE, CROWN }
    private final Form form;
    final float x,y,z;
    private final int dx,dz;
    private final byte[] media=new byte[SIZE];
    private final BlockState[] grid;
    static final int MAX_GRID=10;
    private final boolean lines;
    final List<Face> faces=new ArrayList<>();

    private static Form shape(BlockState lamp){
        return lamp.getBlock() instanceof RigSocket?Form.CROWN:
            lamp.getBlock() instanceof Interior.Lamp?Form.SHADE:
            lamp.hasProperty(FRONT)?Form.SCONCE:Form.PENDANT;
    }
    LightCast(BlockState[] states){
        this(states,shape(states[ORIGIN]),states[ORIGIN].hasProperty(FRONT)?states[ORIGIN].getValue(FRONT):Direction.SOUTH);
    }
    LightCast(BlockState[] states,Form form,Direction facing){
        grid=states;
        this.form=form;
        dx=facing.getStepX();dz=facing.getStepZ();
        float reach=form==Form.CROWN?1.04f:form==Form.SCONCE?-.24f:0;
        x=.5f+dx*reach;z=.5f+dz*reach;
        y=switch(form){case SHADE->.61f;case SCONCE->.5f;case PENDANT->.45f;case CROWN->1.29f;};
        boolean blind=false;
        for(int i=0;i<SIZE;i++){
            var s=grid[i];
            if(s==null||s.isAir())continue;
            var b=s.getBlock();
            if(b instanceof AbstractGlassBlock){
                media[i]=b instanceof TintedGlassBlock?WOOD:GLAZING;
            }else if(b instanceof Interior.Desk)media[i]=DESK;
            else if(b instanceof Furniture f){
                switch(f.kind){
                    case TABLE -> {if(!s.getValue(Furniture.FOLDED))media[i]=TABLE;}
                    case BLIND -> {if(!s.getValue(Furniture.FOLDED)){media[i]=SLATS;blind=true;}}
                    case TEAK,PANEL,CEILING -> media[i]=WOOD;
                    default -> {}
                }
            }else if(b instanceof SlabBlock){
                media[i]=switch(s.getValue(SlabBlock.TYPE)){case BOTTOM->LOW;case TOP->HIGH;default->WOOD;};
            }else if(s.isSolidRender(net.minecraft.world.level.EmptyBlockGetter.INSTANCE,BlockPos.ZERO))media[i]=WOOD;
        }
        lines=blind;
    }

    // Traverse the segment at exact voxel boundaries. A ray through a
    // blind meets the laths in the wall's frame, irrespective of yaw.
    float through(float a,float b,float c){
        float u=a-x,v=b-y,w=c-z;
        int i=Mth.floor(x),j=Mth.floor(y),k=Mth.floor(z);
        int sx=u<0?-1:1,sy=v<0?-1:1,sz=w<0?-1:1;
        float rx=1/Math.max(1e-7f,Math.abs(u)),ry=1/Math.max(1e-7f,Math.abs(v)),rz=1/Math.max(1e-7f,Math.abs(w));
        float tx=(u<0?x-i:i+1-x)*rx,ty=(v<0?y-j:j+1-y)*ry,tz=(w<0?z-k:k+1-z)*rz;
        float trans=1,enter=0;
        for(int n=0;n<20;n++){
            if(Math.abs(i)>R||Math.abs(j)>R||Math.abs(k)>R)return 0;
            int slot=index(i,j,k);
            float end=Math.min(1,Math.min(tx,Math.min(ty,tz)));
            if(end>enter+.00001f)switch(media[slot]){
                case WOOD -> {return 0;}
                case GLAZING -> trans*=.90f;
                case LOW,HIGH,DESK,TABLE -> {
                    float first=y+enter*v-j,last=y+end*v-j;
                    float min=Math.min(first,last),max=Math.max(first,last);
                    if(media[slot]==DESK&&max>.62f){
                        var side=grid[slot].getValue(FRONT);
                        // The books and inkstand on the fixed return interrupt
                        // the reading pool before the inked leather leaf.
                        float t=v==0?enter:Mth.clamp((j+.83f-y)/v,enter,end);
                        float lx=x+t*u-i-.5f,lz=z+t*w-k-.5f;
                        float across=.5f+lx*side.getStepZ()-lz*side.getStepX();
                        float along=.5f+lx*side.getStepX()+lz*side.getStepZ();
                        if(min<.88f&&across>.06f&&across<.32f&&along>.10f&&along<.30f)trans*=.20f;
                        if(min<.75f&&across>.11f&&across<.245f&&along>.43f&&along<.58f)trans*=.35f;
                    }
                    if(switch(media[slot]){
                        case LOW -> min<.5f;
                        case HIGH -> max>.5f;
                        default -> min<.625f&&max>.54f;
                    })return 0;
                }
                case SLATS -> {
                    var side=grid[slot].getValue(FRONT);
                    float projection=(i+.5f-x)*side.getStepX()+(k+.5f-z)*side.getStepZ()-.4f;
                    float t=projection/(side.getStepX()*u+side.getStepZ()*w);
                    if(t>=enter&&t<=end){
                        float h=16*(y+t*v-j);
                        float gap=(h-1.4f)/1.48f;
                        trans*=h<.8||h>14.2?.06f:.06f+.81f*smooth((Math.abs(gap-Math.round(gap))-.17f)*4);
                    }
                }
            }
            if(end>=1)return trans;
            if(tx<=end){i+=sx;tx+=rx;}
            if(ty<=end){j+=sy;ty+=ry;}
            if(tz<=end){k+=sz;tz+=rz;}
            enter=end;
        }
        return 0;
    }
    private static float smooth(float f){
        f=Mth.clamp(f,0,1);return f*f*(3-2*f);
    }
    // Incident cosine, a finite source and the actual aperture of each shade.
    float sample(float a,float b,float c,Direction normal) {
        float u=a-x,v=b-y,w=c-z;
        float d2=u*u+v*v+w*w;
        if(d2>16||d2<.00001f)return 0;
        float d=Mth.sqrt(d2);
        float dot=-(u*normal.getStepX()+v*normal.getStepY()+w*normal.getStepZ())/d;
        if(dot<=0)return 0;
        float down=-v/d;
        float aperture=switch(form){
            case SHADE -> {
                float stem=.42f+.58f*smooth((1-down)*19);
                yield (.18f+.95f*smooth((down-.38f)*3.65f))*stem*smooth((3.05f-d)*.94f);
            }
            case PENDANT -> {
                // Frosted belt, four ribs and a narrower lower opening.
                float rib=.79f+.21f*smooth(Math.min(Math.abs(u),Math.abs(w))*9/d);
                yield (.46f+.56f*smooth((down-.16f)*2.05f))*rib*smooth((4-d)*.74f);
            }
            case SCONCE -> {
                float front=(u*dx+w*dz)/d;
                float edge=Math.abs(u*dz-w*dx)/d;
                yield (.21f+.59f*smooth((Math.abs(down)-.28f)*2.4f)*(1-edge)+
                    .45f*smooth((front+.15f)*1.3f))*smooth(3.8f-d);
            }
            case CROWN -> {
                float cross=Math.abs(u*w)/(u*u+w*w+.0001f);
                yield (.25f+.83f*smooth((cross-.34f)*7))*smooth(4-d);
            }
        };
        if(aperture<.004f)return 0;
        return Math.min(1,aperture*(.31f+.69f*Mth.sqrt(dot))*1.35f/(1+.34f*d2))*through(a,b,c);
    }
    /** Each face stores just one grid of scalar irradiance, shared corners included. */
    private int receiver;
    record Face(int receiver,Direction normal,float a,float b,float c,float du,float dv,int n,float[] values,boolean furniture){
        float px(int i){return normal.getAxis()==Direction.Axis.X?a:a+du*i;}
        float py(int i,int j){return switch(normal.getAxis()){case X->b+du*i;case Z->b+dv*j;default->b;};}
        float pz(int j){return normal.getAxis()==Direction.Axis.Z?c:c+dv*j;}
    }
    private void face(Direction side,float a,float b,float c,float width,float height,boolean moving){
        float nx=side.getStepX(),ny=side.getStepY(),nz=side.getStepZ();
        if((x-a)*nx+(y-b)*ny+(z-c)*nz<.006f)return;
        a+=nx*.004f;b+=ny*.004f;c+=nz*.004f;
        float d2=(a-x)*(a-x)+(b-y)*(b-y)+(c-z)*(c-z);
        if(d2>27)return;
        int n=moving?MAX_GRID:lines&&d2<10?9:d2<2?7:d2<7?4:3;
        var f=new Face(receiver,side,a,b,c,width/n,height/n,n,new float[(n+1)*(n+1)],moving);
        boolean any=false;
        for(int j=0;j<=n;j++)for(int i=0;i<=n;i++){
            // Move the sample (never the vertices) away from a shared cell seam.
            float insetU=(i==0?1:i==n?-1:0)*.001f,insetV=(j==0?1:j==n?-1:0)*.001f;
            float q=sample(f.px(i)+(nx==0?insetU:0),f.py(i,j)+(nx!=0?insetU:nz!=0?insetV:0),
                f.pz(j)+(nz==0?insetV:0),side);
            f.values[j*(n+1)+i]=q;
            any|=q>.009f;
        }
        if(any)faces.add(f);
    }
    private void top(BlockState state,int i,int j,int k,float left,float back,float right,float front,float h,boolean folding){
        int turns=state.hasProperty(FRONT)?state.getValue(FRONT).get2DDataValue():0;
        for(int n=0;n<turns;n++){
            float old=left;left=16-front;front=right;right=16-back;back=old;
        }
        face(Direction.UP,i+left/16,j+h/16,k+back/16,(right-left)/16,(front-back)/16,folding);
    }
    // Light caught in the narrow border of a window. Keep the pane clear.
    // Only the outer face backed by a sill or jamb can pick up this line.
    private void rim(int i,int j,int k){
        float u=i+.5f-x,w=k+.5f-z;
        boolean east=Math.abs(u)>Math.abs(w);
        if(Math.max(Math.abs(u),Math.abs(w))<.8f||u*u+w*w>8)return;
        Direction side=east?(u>0?Direction.EAST:Direction.WEST):(w>0?Direction.SOUTH:Direction.NORTH);
        if(solid(i+side.getStepX(),j,k+side.getStepZ()))return;
        float a=i+(east?(u>0?1.004f:-.004f):0),c=k+(east?0:w>0?1.004f:-.004f);
        // Corners meet without double exposure, even for continuous glazing.
        for(int edge=0;edge<4;edge++){
            boolean vertical=edge>=2;
            int s=edge%2==0?-1:1;
            if(!solid(i+(vertical&&!east?s:0),j+(vertical?0:s),k+(vertical&&east?s:0)))continue;
            float band=s<0?0:.947f;
            float offset=vertical?band:0,height=vertical?.894f:.053f,width=vertical?.053f:1;
            float du=east?height:width,dv=east?width:height;
            var f=new Face(receiver,side,a+(east?0:offset),j+(vertical?.053f:band),c+(east?offset:0),
                du/3,dv/3,3,new float[16],false);
            boolean lit=false;
            for(int q=0;q<16;q++){
                float value=sample(f.px(q%4),f.py(q%4,q/4),f.pz(q/4),side.getOpposite());
                f.values[q]=Math.min(.52f,value*1.45f);
                lit|=value>.03f;
            }
            if(lit)faces.add(f);
        }
    }
    private boolean solid(int i,int j,int k){
        return Math.abs(i)<=R&&Math.abs(j)<=R&&Math.abs(k)<=R&&media[index(i,j,k)]==WOOD;
    }
    void bake(){bake(null);}
    // Fixed receivers seen from a moving source can share the room's
    // occluders without projecting anything onto the room twice.
    void bake(BlockState[] exclude){
        faces.clear();
        for(int j=-R;j<=R;j++)for(int k=-R;k<=R;k++)for(int i=-R;i<=R;i++){
            int slot=index(i,j,k);
            var s=grid[slot];
            if(s==null||s.isAir()||exclude!=null&&!exclude[slot].isAir())continue;
            receiver=slot;
            switch(media[slot]){
                case GLAZING -> rim(i,j,k);
                case WOOD,LOW,HIGH -> {
                    float lo=j+(media[slot]==HIGH?.5f:0),h=media[slot]==WOOD?1:.5f;
                    if(!solid(i-1,j,k))face(Direction.WEST,i,lo,k,h,1,false);
                    if(!solid(i+1,j,k))face(Direction.EAST,i+1,lo,k,h,1,false);
                    if(!solid(i,j,k-1))face(Direction.NORTH,i,lo,k,1,h,false);
                    if(!solid(i,j,k+1))face(Direction.SOUTH,i,lo,k+1,1,h,false);
                    if(h<1||!solid(i,j+1,k))face(Direction.UP,i,lo+h,k,1,1,false);
                    if(h<1||!solid(i,j-1,k))face(Direction.DOWN,i,lo,k,1,1,false);
                }
                case DESK -> {
                    top(s,i,j,k,.3f,.85f,15.7f,5.85f,10,false);
                    top(s,i,j,k,.5f,5.85f,5,15.1f,10,false);
                    top(s,i,j,k,5.05f,6,15.7f,15.1f,10.1f,true);
                }
                case TABLE -> top(s,i,j,k,.55f,2,15.45f,10.55f,9.78f,true);
                default -> {
                    if(s.getBlock() instanceof Furniture f)switch(f.kind){
                        case SEA_RUG,SUN_RUG -> top(s,i,j,k,0,0,16,16,.75f,false);
                        case CHAIR -> top(s,i,j,k,1.5f,2.5f,14.5f,14.5f,6,false);
                        case BUNK -> top(s,i,j,k,.06f,.58f,15.94f,15.45f,6.95f,true);
                        default -> {}
                    }
                }
            }
        }
    }
}
