package dev.mispla.wayfarer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

import static dev.mispla.wayfarer.Instruments.*;

/** Match the spoon under the crosshair to its key, even after the table turns. */
final class PocketHint {
    private static String text(String key,Object... args){
        return I18n.get("hint.wayfarer.pocket."+key,args);
    }
    private static String direction(String a,String b,int distance){
        return distance==0?"":"  "+text(distance>0?a:b,Math.abs(distance));
    }

    static void draw(GuiGraphics g,Minecraft mc){
        if(mc.player==null||mc.level==null||mc.player.isSpectator()||!mc.player.mayBuild()
                ||!(mc.hitResult instanceof BlockHitResult hit)||hit.getType()!=HitResult.Type.BLOCK)return;
        hit=localHit(mc,hit);
        var pos=hit.getBlockPos();
        var state=mc.level.getBlockState(pos);
        if(!state.is(Carousel.BLOCK)&&!state.is(OrderPanel.BLOCK)){
            WorkshopHint.draw(g,mc,hit,state);
            return;
        }
        var at=mc.level.getBlockEntity(pos);
        var held=mc.player.getMainHandItem();
        boolean ruler=held.is(Shuttle.RULE);
        if(at instanceof OrderPanel.Face panel){
            int slot=panel.key(hit);
            if(slot<0||!held.isEmpty()&&!ruler)return;
            var stock=panel.source();
            if(stock==null){
                label(g,mc,-1,ALERT,text(panel.readyForAssembly()?"pair":"lost"));
            }else if(ruler){
                var d=panel.bearing();
                label(g,mc,slot,GOLD,text("source")+direction("right","left",d.getX())+
                        direction("in","out",d.getZ())+direction("up","down",d.getY()));
            }else if(stock.waiting()){
                label(g,mc,stock.target(),ALERT,text("blocked"));
            }else if(stock.clipped(slot)&&stock.available(slot)==0){
                label(g,mc,slot,GOLD,text("reserve"));
            }
            return;
        }
        if(!(at instanceof Carousel.Wheel wheel))return;
        if(wheel.waiting()){
            label(g,mc,wheel.target(),ALERT,text("blocked"));
            return;
        }
        if(!wheel.stowed())return;
        int slot=wheel.at(hit.getLocation());
        if(slot<0){
            if(held.isEmpty()&&!mc.player.isShiftKeyDown()&&wheel.next()>=0)
                label(g,mc,wheel.next(),FOAM,text("next"));
            return;
        }
        var item=wheel.getItem(slot);
        if(item.isEmpty()){
            label(g,mc,slot,GOLD,text("empty"));
            return;
        }
        int n=wheel.available(slot);
        String name=fit(mc.font,item.getHoverName().getString(),82);
        label(g,mc,slot,n>0?FOAM:GOLD,text(wheel.clipped(slot)?"pinned":"stock",name,n));
    }

    static int card(GuiGraphics g,Minecraft mc,int tint,String title){
        String line=fit(mc.font,title,g.guiWidth()-48);
        int width=mc.font.width(line)+27, x=(g.guiWidth()-width)/2, y=g.guiHeight()/2+18;
        g.fill(x,y,x+width,y+17,0xe10c1b1f);
        g.fill(x,y,x+1,y+17,tint);
        g.drawString(mc.font,line,x+19,y+4,IVORY,false);
        return x+5;
    }

    private static void label(GuiGraphics g,Minecraft mc,int key,int tint,String title){
        int x=card(g,mc,tint,title),y=g.guiHeight()/2+18;
        for(int i=0;i<4;i++){
            int u=x+(i%2)*5,v=y+4+(i/2)*5;
            g.fill(u,v,u+4,v+4,i==key?tint:EDGE);
        }
    }
}
