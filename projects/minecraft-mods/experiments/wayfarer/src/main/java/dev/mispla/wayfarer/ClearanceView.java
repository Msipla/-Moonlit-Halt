package dev.mispla.wayfarer;

import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import static dev.mispla.wayfarer.Instruments.*;
import static dev.mispla.wayfarer.Clearance.Kind.*;

/** One short-lived inspection pinned to the vessel that requested it. */
final class ClearanceView {
    private final Clearance hit;
    private final BlockPos keel;
    private final java.util.Set<BlockPos> outline;
    private final net.minecraft.client.multiplayer.ClientLevel level;
    private int remaining=260;
    private boolean vacated;

    ClearanceView(BlockPos keel,Clearance hit,Design design){
        this.keel=keel;
        this.hit=hit;
        level=Minecraft.getInstance().level;
        outline=Hull.frame(hit.target(),design).keySet();
    }
    boolean valid(){
        var mc=Minecraft.getInstance();
        if(level==null || level!=mc.level || mc.player==null || !mc.player.isAlive() ||
            !keel.equals(Cockpit.keel) || remaining<=0 || !Cockpit.pilot || Cockpit.running ||
            Cockpit.deckOut() || Cockpit.mode==hit.target().ordinal())return false;
        // Only a world obstacle stays put if the pilot steps ashore to remove it.
        return Cockpit.ticks>0 || hit.kind()==TERRAIN && hit.contact().closerToCenterThan(mc.player.position(),28);
    }
    void tick(boolean inside){
        if(!inside)remaining--;
        var cell=hit.kind()==FITTING?keel.offset(hit.part()):hit.contact();
        vacated=(hit.kind()==TERRAIN||hit.kind()==FITTING) && level.hasChunkAt(cell) && level.isEmptyBlock(cell);
    }
    private String title(){return hit.target()==Hull.Mode.LAND?"房车":hit.target().title;}
    private int colour(){return vacated?FOAM:ALERT;}
    private String name(){
        return switch(hit.kind()){
            case FRAME -> "检查"+hit.object().getString();
            case FITTING -> "船上 · "+hit.object().getString();
            default -> hit.object().getString();
        };
    }
    void panel(GuiGraphics g,int x,int y,Design design,float dt){
        var f=Minecraft.getInstance().font;
        int c=colour();
        Brass.chart(g,x+10,y+93,288,98);
        int cx=x+61,cy=y+142;
        // Same local axes as construction. The bow points up even facing south.
        g.fill(x+14,y+100,x+109,y+187,0xb00b1a21);
        for(int i=-4;i<=4;i++){
            int u=i*10;
            g.fill(cx+u,cy-40,cx+u+1,cy+41,0x503d6668);
            g.fill(cx-40,cy+u,cx+41,cy+u+1,0x503d6668);
        }
        int scale=design==Design.CUSTOM?2:design==Design.BELUGA?4:5;
        int w=design.width*scale+2,h=design.length*scale+1;
        if(design==Design.CUSTOM){
            var drive=ShiftDisplay.currentDrive();
            if(drive!=null)for(var mount:drive.rig.mounts()){
                int a=cx+mount.root().getX()*scale,b=cy+mount.root().getZ()*scale;
                g.fill(a-1,b-1,a+2,b+2,FOAM);
            }
        }
        g.fill(cx-w,cy-h,cx+w+1,cy+h+1,0xff254346);
        Brass.border(g,cx-w,cy-h,2*w+1,2*h+1,0xff639d98);
        if(design!=Design.CUSTOM)g.fill(cx-w+2,cy-h+4,cx+w-1,cy-h+7,FOAM);
        g.fill(cx,cy-h+10,cx+1,cy+h-2,EDGE);
        for(int i=0;i<4;i++)g.fill(cx-i,cy-h-6+i,cx+i+1,cy-h-5+i,GOLD);
        for(var b:outline){
            int u=cx+b.getX()*scale,v=cy+b.getZ()*scale;
            if(Math.abs(b.getX())>design.width)
                g.fill(u-2,v-2,u+scale-3,v+scale-3,b.getY()>0?BRASS:0xff688283);
        }
        int u=cx+hit.part().getX()*scale,v=cy+hit.part().getZ()*scale;
        int radius=5+(int)(1.5+1.5*Math.sin((level.getGameTime()%40+dt)*Math.PI/20));
        Brass.border(g,u-radius,v-radius,radius*2+1,radius*2+1,c);
        g.fill(u-2,v-2,u+3,v+3,INK);
        g.fill(u-1,v-1,u+2,v+2,c);
        int l=x+117;
        g.drawString(f,title()+"  /  "+(design==Design.CUSTOM?hit.side()+"机座":hit.station()),l,y+103,IVORY,false);
        right(g,f,vacated?"待复查":"受阻",x+289,y+103,c);
        g.fill(l,y+116,x+289,y+117,EDGE);
        var p=hit.contact();
        int indent=0;
        if(!vacated && hit.kind()==TERRAIN && level.hasChunkAt(p)){
            var block=level.getBlockState(p).getBlock();
            var icon=block.asItem().getDefaultInstance();
            if(!icon.isEmpty() && block.getName().equals(hit.object())){
                g.renderItem(icon,l,y+118);
                indent=21;
            }
        }
        g.drawString(f,fit(f,vacated?"原处已空，请重新检查":name(),170-indent),l+indent,y+122,c,false);
        g.drawString(f,fit(f,"X "+p.getX()+"   Y "+p.getY()+"   Z "+p.getZ(),172),l,y+137,MUTED,false);
        g.drawString(f,vacated?"其他位置仍需确认":hit.instruction(),l,y+152,IVORY,false);
        g.fill(l,y+168,x+289,y+169,EDGE);
        g.drawString(f,(scenic?"打开仪表定位":"关面板定位")+"  ·  点「"+title()+"」重试",l,y+175,GOLD,false);
    }

    boolean hud(GuiGraphics g,Minecraft mc){
        if(!valid() || mc.player==null || scenic)return false;
        var b=hit.contact();
        var eye=mc.player.getEyePosition();
        double dx=b.getX()+.5-eye.x, dz=b.getZ()+.5-eye.z, dy=b.getY()+.5-eye.y;
        double turn=BerthCompass.relative(dx,dz,mc.player.getYRot());
        String direction=Math.hypot(dx,dz)<.8?"这里":Math.abs(turn)>166?"身后":
            Math.abs(turn)<12?"正前方":(turn<0?"左":"右")+(Math.abs(turn)>98?"后方":"前方");
        String where=direction+" "+Math.round(Math.sqrt(dx*dx+dy*dy+dz*dz))+" 格"+(dy>1?"  抬头":dy< -1?"  低头":"");
        String text=vacated?"原处已空  ·  回舵台重试"+title():
            hit.station()+"  "+fit(mc.font,name(),76)+"    "+where;
        int w=Math.min(g.guiWidth()-12,mc.font.width(text)+22);
        int x=(g.guiWidth()-w)/2;
        g.fill(x,8,x+w,29,0xe00b191d);
        g.fill(x,8,x+2,29,colour());
        g.drawCenteredString(mc.font,fit(mc.font,text,w-12),g.guiWidth()/2,14,IVORY);
        int tip=x+4+(int)((w-9)*Math.min(1,remaining/260f));
        g.fill(x+3,28,tip+1,29,colour());
        return true;
    }

    void mark(WorldRenderContext ctx){
        var mc=Minecraft.getInstance();
        if(!valid()||scenic||mc.screen!=null||mc.options.hideGui||mc.options.renderDebug||
                ctx.consumers()==null || ShiftDisplay.current()!=null || Cockpit.leaking())return;
        var p=hit.contact();
        var eye=ctx.camera().getPosition();
        var pose=ctx.matrixStack();
        var line=ctx.consumers().getBuffer(RenderType.lines());
        double a=.02+.025*Math.sin((level.getGameTime()%40+ctx.tickDelta())*Math.PI/20);
        var box=new AABB(p).move(-eye.x,-eye.y,-eye.z).inflate(.025+a);
        LevelRenderer.renderLineBox(pose,line,box,vacated?.49f:1,vacated?.94f:.46f,vacated?.83f:.23f,.95f);
    }
}
