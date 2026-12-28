package dev.mispla.wayfarer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import com.mojang.blaze3d.systems.RenderSystem;
import static dev.mispla.wayfarer.Instruments.*;

/** Shared joinery, chart cloth, material swatches and tools for the two drawing desks. */
final class Brass {
    static final ResourceLocation ATLAS=Wayfarer.id("textures/gui/loft.png");
    private static final ResourceLocation[] TILES=java.util.stream.Stream.of("teak","tile","window","crest","honey")
        .map(s->Wayfarer.id("textures/block/p_"+s+".png")).toArray(ResourceLocation[]::new);
    static final int PAPER=0xfff6d69e,LINE=0xffa87a49,BROWN=0xff422820;
    static void patch(GuiGraphics g,int x,int y,int w,int h,int u,int v,int a,int b){
        g.blit(ATLAS,x,y,w,h,u,v,a,b,512,512);
    }
    static void tile(GuiGraphics g,int x,int y,int w,int h,int n){
        g.blit(TILES[n-1],x,y,w,h,0,0,16,16,16,16);
    }
    static void stamp(GuiGraphics g,int x,int y,int id) {
        RenderSystem.enableBlend();
        patch(g,x,y,16,16,64+id*16,416,16,16);
    }
    static void border(GuiGraphics g,int x,int y,int w,int h,int ink){
        g.fill(x,y,x+w,y+1,ink);g.fill(x,y+h-1,x+w,y+h,ink);
        g.fill(x,y+1,x+1,y+h-1,ink);g.fill(x+w-1,y+1,x+w,y+h-1,ink);
    }
    static void base(GuiGraphics g,int x,int y,int w,int h){
        g.fill(x-2,y-1,x+w+3,y+h+4,0x9206070a);
        patch(g,x,y,w,h,0,256,256,64);
        patch(g,x+5,y+5,w-10,h-10,192,320,192,96);
        patch(g,x+5,y+4,w-10,19,0,258,240,18);
        border(g,x+4,y+3,w-8,h-7,0xff29191a);
        border(g,x,y,w,h,LINE);
        g.fill(x+4,y+23,x+w-4,y+24,LINE);
        for(int i=0;i<4;i++)patch(g,x+((i==1||i==2)?w-16:0),y+(i>=2?h-16:0),16,16,i*16,416,16,16);
        stamp(g,x+9,y+6,0);
    }
    static void chart(GuiGraphics g,int x,int y,int w,int h){
        patch(g,x,y,w,h,0,0,512,254);
        border(g,x-1,y-1,w+2,h+2,0xff856845);
        border(g,x,y,w,h,0xff0c1c21);
        for(int i=0;i<w-20;i+=5)g.fill(x+10+i,y+1,x+11+i,y+(i%25==0?5:3),0x90659a9d);
    }
    static class Key extends Instruments.Key {
        int icon=-1;
        Key(int x,int y,int w,int h,String text,Runnable action){super(x,y,w,h,text,action);}
        @Override public void renderWidget(GuiGraphics g,int mx,int my,float dt) {
            int x=getX(),y=getY(),w=getWidth(),h=getHeight();
            var f=Minecraft.getInstance().font;
            boolean hot=active&&isHoveredOrFocused();
            boolean gold=active&&accent==GOLD;
            boolean lit=selected||hot;
            int u=gold?384:lit?384:192, v=gold?320:lit?352:326;
            g.fill(x,y+2,x+w,y+h+1,0xff0a161a);
            patch(g,x+1,y+1,w-2,h-2,u,v,Math.min(124,w*2),23);
            int edge=lit?PAPER:gold?LINE:active?0xff446466:0xff273c3f;
            border(g,x,y,w,h,edge);
            g.fill(x+2,y+1,x+w-2,y+2,lit||gold?0x50fff4bb:0x224c9e95);
            if(icon>=0)stamp(g,x+(w-16)/2,y+(h-16)/2,icon);
            else{
                String s=fit(f,getMessage().getString(),w-4);
                g.drawString(f,s,x+(w-f.width(s))/2,y+(h-8)/2,!active?0xff839590:gold?0xffffefc3:accent==FOAM?IVORY:accent,false);
            }
            if(selected)g.fill(x+2,y+h-2,x+w-2,y+h-1,GOLD);
            if(!active&&icon>=0)g.fill(x+1,y+1,x+w-1,y+h-1,0x9a13242b);
        }
    }
}
