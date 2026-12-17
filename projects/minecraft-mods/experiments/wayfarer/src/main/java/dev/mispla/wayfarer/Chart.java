package dev.mispla.wayfarer;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.Heightmap;

final class Chart extends Screen {
    record Fix(double x,double z,BlockPos target,BlockPos[] marks,String warning,int elapsed) {
        static Fix decode(FriendlyByteBuf b){
            double x=b.readDouble(),z=b.readDouble();
            var point=b.readNullable(FriendlyByteBuf::readBlockPos);
            var slots=new BlockPos[Passage.SLOTS];
            for(int i=0;i<slots.length;i++)slots[i]=b.readNullable(FriendlyByteBuf::readBlockPos);
            return new Fix(x,z,point,slots,b.readUtf(),b.readVarInt());
        }
        int range(BlockPos p){return (int)Math.round(Math.hypot(p.getX()+.5-x,p.getZ()+.5-z));}
        String progress(){return target==null?warning:"直航  "+range(target)+" 格    "+elapsed+" 秒";}
    }
    private static final ResourceLocation MAP=Wayfarer.id("dynamic/chart");
    private static final int SIZE=192,MINT=0xff9af4da,GOLD=0xffffc37a;
    private final Screen bridge;
    private int left,top,x0,z0,slot=-1;
    private BlockPos point;
    private Button go,save;
    private final Button[] marks=new Button[Passage.SLOTS];

    Chart(Screen previous){super(Component.literal("近岸航图"));bridge=previous;point=Cockpit.fix.target();}
    public boolean isPauseScreen(){return false;}
    public void onClose(){minecraft.setScreen(bridge);}
    public void removed(){minecraft.getTextureManager().release(MAP);}
    private Button button(int dy,String name,Runnable action){
        return addRenderableWidget(Button.builder(Component.literal(name),b->action.run()).bounds(left+202,top+dy,96,17).build());
    }
    protected void init(){
        left=width/2-154;top=height/2-112;
        project();
        addRenderableWidget(Button.builder(Component.literal("中线测深"),b->minecraft.setScreen(new Sounder(this)))
            .bounds(left+118,top+3,80,16).build());
        for(int i=0;i<marks.length;i++){
            int index=i;
            marks[i]=button(41+i*19,"",()->{
                slot=index;
                point=Cockpit.fix.marks[index];
            });
        }
        save=button(120,"记录此泊位",()->{send(slot,BlockPos.ZERO);point=null;});
        go=button(162,"开始直航",()->{
            if(Cockpit.running)Cockpit.send(0);
            else if(point!=null)send(10,point);
        });
        button(182,"返回驾驶台",this::onClose);
    }
    private static void send(int action,BlockPos p){
        var buf=PacketByteBufs.create();
        buf.writeByte(action);buf.writeBlockPos(p);
        ClientPlayNetworking.send(Wayfarer.NAV,buf);
    }
    // Use only loaded columns. The chart never forces terrain generation.
    private void project(){
        var world=minecraft.level;
        x0=Mth.floor(Cockpit.fix.x)-96;z0=Mth.floor(Cockpit.fix.z)-96;
        var tile=new DynamicTexture(SIZE,SIZE,false);
        var pos=new BlockPos.MutableBlockPos();
        for(int x=0;x<SIZE;x++)for(int z=0;z<SIZE;z++){
            int a=x+x0,b=z+z0;
            var chunk=world.getChunkSource().getChunk(a>>4,b>>4,net.minecraft.world.level.chunk.ChunkStatus.FULL,false);
            int rgb=0x172d39;
            if(chunk!=null){
                int h=chunk.getHeight(Heightmap.Types.WORLD_SURFACE,a&15,b&15);
                var state=chunk.getBlockState(pos.set(a,h,b));
                if(state.getFluidState().is(FluidTags.WATER)){
                    int depth=0;
                    while(depth<20 && !chunk.getBlockState(pos.set(a,h-depth,b)).blocksMotion())depth++;
                    rgb=depth>14?0x174457:depth>6?0x225e70:0x367c85;
                }else{
                    int color=state.getMapColor(world,pos).col;
                    rgb=color==0?0x4a6964:color;
                }
            }
            tile.getPixels().setPixelRGBA(x,z,0xff000000|(rgb>>16)|(rgb&0xff00)|((rgb&255)<<16));
        }
        tile.upload();
        minecraft.getTextureManager().register(MAP,tile);
    }
    public void tick(){
        if(Cockpit.ticks<=0){minecraft.setScreen(null);return;}
        if(Cockpit.fix.target!=null){slot=-1;point=Cockpit.fix.target;}
    }
    public boolean mouseClicked(double x,double y,int b){
        int i=(int)x-left-6,j=(int)y-top-20;
        if(b==0&&!Cockpit.running&&i>=0&&j>=0&&i<SIZE&&j<SIZE){
            slot=-1;
            point=new BlockPos(x0+i,0,z0+j);return true;
        }
        return super.mouseClicked(x,y,b);
    }
    private void label(GuiGraphics g,String msg,int dx,int dy,int color){
        g.drawString(font,msg,left+dx,top+dy,color,false);
    }
    public void render(GuiGraphics g,int mx,int my,float dt){
        var nav=Cockpit.fix;
        g.fill(left,top,left+308,top+225,0xfb0e222c);
        g.fill(left,top,left+308,top+2,MINT);
        label(g,"近岸航图  上北右东",8,7,MINT);
        label(g,"泊位记录",204,7,GOLD);
        int x=left+6,y=top+20;
        g.blit(MAP,x,y,0,0,SIZE,SIZE,SIZE,SIZE);
        g.enableScissor(x,y,x+SIZE,y+SIZE);
        for(int i=0;i<SIZE;i+=24){
            g.fill(x+i,y,x+i+1,y+SIZE,0x248fe8db);
            g.fill(x,y+i,x+SIZE,y+i+1,0x248fe8db);
        }
        int cx=x+Mth.floor(nav.x)-x0,cy=y+Mth.floor(nav.z)-z0;
        for(int i=0;i<marks.length;i++){
            var mark=nav.marks[i];
            marks[i].active=!Cockpit.running;
            marks[i].setMessage(Component.literal((slot==i?"◆ ":"")+(i+1)+"  "+(mark==null?"未记录":mark.getX()+"  "+mark.getZ())));
            if(mark!=null){
                int a=x+mark.getX()-x0,b=y+mark.getZ()-z0;
                g.fill(a-2,b-2,a+3,b+3,GOLD);
                g.drawString(font,""+(i+1),a+4,b-4,GOLD);
            }
        }
        if(point!=null){
            int tx=x+point.getX()-x0,ty=y+point.getZ()-z0;
            int n=Math.max(1,Math.max(Math.abs(tx-cx),Math.abs(ty-cy)));
            for(int i=0;i<Math.min(n,400);i+=5){
                int u=cx+(tx-cx)*i/n,v=cy+(ty-cy)*i/n;g.fill(u,v,u+2,v+2,GOLD);
            }
            g.fill(tx-5,ty,tx+6,ty+1,GOLD);g.fill(tx,ty-5,tx+1,ty+6,GOLD);
        }
        double r=Math.toRadians(Cockpit.heading);
        for(int i=0;i<9;i++){
            int a=cx+(int)(Math.sin(r)*i),b=cy-(int)(Math.cos(r)*i);
            g.fill(a-1,b-1,a+2,b+2,MINT);
        }
        g.fill(cx-2,cy-2,cx+3,cy+3,0xffffffff);
        g.disableScissor();
        label(g,"船位 "+Mth.floor(nav.x)+" "+Mth.floor(nav.z),203,24,MINT);
        label(g,point!=null?nav.range(point)+" 格  ·  直线":slot<0?"点选图中位置":"可记录当前船位",204,144,GOLD);
        go.active=Cockpit.pilot&&(Cockpit.running || point!=null && nav.range(point)>=4 && nav.range(point)<=2048);
        go.setMessage(Component.literal(Cockpit.running?"制动并停航":"开始直航"));
        save.active=Cockpit.pilot&&!Cockpit.running&&slot>=0;
        save.setMessage(Component.literal(slot<0?"先选泊位":"写入泊位 "+(slot+1)));
        int i=mx-x,j=my-y;
        String line=i>=0&&j>=0&&i<SIZE&&j<SIZE?"X "+(i+x0)+"    Z "+(j+z0):"每格网 24 米";
        label(g,line,9,214,MINT);
        label(g,Cockpit.noticeTicks>0?Cockpit.notice:"无自动绕障  ·  注意净空",151,211,GOLD);
        super.render(g,mx,my,dt);
    }
}
