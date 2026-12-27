package dev.mispla.wayfarer;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.chunk.ChunkStatus;

/** Client-only longitudinal section through the chart fix, referenced to keel Y.
 *  Stops at the first return, not a cutaway through the terrain or a hull sweep. */
final class Sounder extends Screen {
    private static final int RANGE=34, UP=12, DOWN=43, WIDTH=(RANGE*2+1)*4, HEIGHT=(UP+DOWN+1)*2;
    private static final int MINT=0xff9af4da,GOLD=0xffffc37a,FOG=0xffa9c3cd;
    private static final ResourceLocation IMAGE=Wayfarer.id("dynamic/sounder");
    private final Chart chart;
    private final String[] readings=new String[RANGE*2+1];
    private final BlockPos.MutableBlockPos cell=new BlockPos.MutableBlockPos();
    private DynamicTexture plot;
    private Instruments.Key brake;
    private int left,top,level,heading,age;

    Sounder(Chart chart){super(Component.literal("中线测深"));this.chart=chart;}
    public boolean isPauseScreen(){return false;}
    public void onClose(){minecraft.setScreen(chart);}
    public void removed(){
        if(plot!=null)minecraft.getTextureManager().release(IMAGE);
        plot=null;
    }
    protected void init(){
        left=width/2-154;top=height/2-112;
        if(plot==null){
            plot=new DynamicTexture(WIDTH,HEIGHT,false);
            minecraft.getTextureManager().register(IMAGE,plot);
        }
        brake = addRenderableWidget(new Instruments.Key(left+143, top+198, 75, 18, "制动驻停", () -> { if (chart.connected()) Cockpit.send(0); }));
        brake.accent = Instruments.ALERT;
        addRenderableWidget(new Instruments.Key(left+222, top+198, 75, 18, "返回航图", this::onClose));
        sample();
    }
    public void tick(){
        if(Cockpit.ticks<=0 || minecraft.level==null || !chart.connected()){minecraft.setScreen(null);return;}
        if(++age%5==0)sample();
    }

    private void sample(){
        level=Mth.floor(Cockpit.height);
        heading=Math.round(Cockpit.heading)%360;
        double rad=Math.toRadians(Cockpit.heading);
        double dx=Math.sin(rad),dz=-Math.cos(rad);
        boolean clear=column(0,dx,dz,true);
        for(int s=-1;s<=1;s+=2){
            boolean visible=clear;
            for(int i=1;i<=RANGE;i++)visible=column(i*s,dx,dz,visible);
        }
        plot.upload();
    }

    private boolean column(int distance,double dx,double dz,boolean visible){
        int index=distance+RANGE;
        int x=Mth.floor(Cockpit.fix.x()+dx*distance),z=Mth.floor(Cockpit.fix.z()+dz*distance);
        var world=minecraft.level;
        var chunk=visible && world!=null
            ? world.getChunkSource().getChunk(x>>4,z>>4,ChunkStatus.FULL,false) : null;
        for(int y=-DOWN;y<=UP;y++)paint(index,y,((distance+y)&3)==0?0x20313b:0x162732);
        if(chunk==null || world.isOutsideBuildHeight(level)){
            readings[index]=visible?"无数据":"回波遮挡";
            return false;
        }
        // At the instrument plane, the first solid or lava return hides farther columns.
        int below=0,above=0;
        for(int s=-1;s<=1;s+=2){
            int limit=s<0?DOWN:UP;
            for(int n=s<0?0:1;n<=limit;n++){
                int y=n*s;
                if(world.isOutsideBuildHeight(level+y))break;
                var block=chunk.getBlockState(cell.set(x,level+y,z));
                var fluid=block.getFluidState();
                if(block.blocksMotion() || fluid.is(FluidTags.LAVA)){
                    paint(index,y,n==0?0xff785c:0xefa758);
                    if(n==0){
                        readings[index]="基准层受阻";
                        return false;
                    }
                    break;
                }
                boolean water=fluid.is(FluidTags.WATER);
                int color=water?0x163e50+Math.max(0,32+y)*0x010101:0x10212d;
                paint(index,y,color);
                if(y<0)below++;
                if(y>0)above++;
            }
        }
        readings[index]="下 "+below+(below==DOWN?"+":"")+" 格   上 "+above+(above==UP?"+":"")+" 格";
        return true;
    }
    private void paint(int i,int y,int rgb){
        int abgr=0xff000000|(rgb>>16)|(rgb&0xff00)|((rgb&255)<<16);
        for(int x=i*4;x<i*4+4;x++){
            plot.getPixels().setPixelRGBA(x,(UP-y)*2,abgr);
            plot.getPixels().setPixelRGBA(x,(UP-y)*2+1,abgr);
        }
    }

    public void render(GuiGraphics g,int mx,int my,float dt){
        int x=left+16,y=top+40,cx=x+WIDTH/2,cy=y+UP*2+1;
        Instruments.frame(g, left, top, 225);
        g.drawString(font,"中线测深   /   龙骨 Y "+level,left+10,top+9,MINT,false);
        g.drawString(font,"航向 "+heading+"°",left+153,top+9,FOG,false);
        var nav=Cockpit.fix;
        String state=nav.target()!=null?"余 "+nav.remaining()+" 格":Cockpit.running?"航行中":"已驻停";
        g.drawString(font,state,left+294-font.width(state),top+9,Cockpit.running?MINT:GOLD,false);
        g.drawString(font,"船尾",x,top+26,FOG,false);
        g.drawCenteredString(font,"船位",cx,top+26,MINT);
        g.drawString(font,"船首",x+WIDTH-22,top+26,FOG,false);
        g.blit(IMAGE,x,y,0,0,WIDTH,HEIGHT,WIDTH,HEIGHT);
        for(int i=-30;i<=30;i+=10){
            int px=cx+4*i;
            g.fill(px,y,px+1,y+HEIGHT,i==0?0x9c98f4dc:0x25cef5e8);
            g.drawCenteredString(font,String.valueOf(Math.abs(i)),px,y+HEIGHT+3,i==0?MINT:FOG);
        }
        for(int i=-40;i<=10;i+=10){
            int py=cy-i*2;
            g.fill(x,py,x+WIDTH,py+1,i==0?0x8398f4dc:0x25cef5e8);
        }
        g.fill(cx-4,cy-2,cx+5,cy+3,MINT);
        g.fill(cx-2,cy-4,cx+2,cy-2,MINT);
        int d=0;
        if(mx>=x && mx<x+WIDTH && my>=y && my<y+HEIGHT){
            d=(mx-x)/4-RANGE;
            int line=cx+d*4;
            g.fill(line-2,y,line+2,y+HEIGHT,0x55ffda88);
        }
        String offset=d==0?"船位":(d<0?"船尾 ":"船首 ")+Math.abs(d)+" 格";
        g.drawString(font,offset+"    "+readings[d+RANGE],x,top+171,GOLD,false);
        if (Cockpit.leaking()) g.drawString(font, Instruments.fit(font, Cockpit.alarm(), WIDTH), x, top+184, Instruments.ALERT, false);
        else g.drawString(font,"蓝 水域    橙 回波    斜纹 未知    悬停读数",x,top+184,FOG,false);
        g.drawString(font,"仅中线，不代表船底净空",left+10,top+203,FOG,false);
        brake.active=Cockpit.pilot && Cockpit.running;
        super.render(g,mx,my,dt);
    }
}
