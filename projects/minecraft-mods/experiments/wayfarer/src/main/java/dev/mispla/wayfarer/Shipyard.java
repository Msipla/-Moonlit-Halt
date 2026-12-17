package dev.mispla.wayfarer;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.math.Axis;
import java.util.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.state.BlockState;

final class Shipyard extends Screen {
    private static final String[] COLORS={"潮汐青","夕照红","深海蓝"};
    private static final String[] FIT={"精装    随船家具","空舱    自行布置","骨架    自建外壁"};
    private int type,color,fit;
    private int motors;
    private boolean marked;
    Shipyard(Hull.Blueprint shape,int motors,boolean marked) {
        this(0);
        this.preview=shape;
        this.motors=motors;
        this.marked=marked;
    }
    private boolean open;
    private Hull.Blueprint preview;
    private List<Map.Entry<BlockPos,BlockState>> surface;
    private int left,top,w,h,split;
    private float yaw=32, pitch=19;
    private double zoom=1;
    private int inspectMode;
    private static final String[] INSPECTIONS={"外观", "逐层", "部件"};
    private int deck;
    private boolean deckInitialized;
    private Button deckDown,deckUp;
    Shipyard(int settings) {
        super(Component.literal("远行屋 · 船坞"));
        type=settings%3;
        color=settings/3%3;
        fit=settings/9;
    }
    private int settings(){return type+3*color+9*fit;}
    private Button option(int x,int y,int size,String text,Runnable action) {
        return addRenderableWidget(Button.builder(Component.literal(text),b->action.run()).bounds(x,y,size,19).build());
    }
    private void changeDeck(int delta) {
        deck=Math.max(preview.low().getY(),Math.min(preview.high().getY(),deck+delta));
        deckDown.active=deck>preview.low().getY();
        deckUp.active=deck<preview.high().getY();
    }
    private void resetView() {yaw=32;pitch=19;zoom=1;}
    private boolean viewport(double x,double y) {return x>=left && x<split && y>=top+27 && y<top+h-36;}
    @Override public boolean mouseScrolled(double x,double y,double delta) {
        if(motors>0 && viewport(x,y)) {
            zoom=Math.max(.65,Math.min(3,zoom*Math.pow(1.16,delta)));
            return true;
        }
        return super.mouseScrolled(x,y,delta);
    }
    private boolean visible(Map.Entry<BlockPos,BlockState> entry) {
        var state=entry.getValue();
        return switch(inspectMode) {
            case 1 -> entry.getKey().getY()<=deck;
            case 2 -> entry.getKey().equals(BlockPos.ZERO) || state.is(Wayfarer.MOTOR)
                || state.is(Wayfarer.HELM) || state.is(Wayfarer.BEACON);
            default -> true;
        };
    }
    private void select(int value) {type=value;rebuildWidgets();}
    protected void init() {
        w=Math.min(558,width-12);h=Math.min(308,height-12);
        left=(width-w)/2;top=(height-h)/2;split=left+w-130;
        if(motors==0)preview=Hull.build(settings());
        surface=new ArrayList<>(preview.blocks().entrySet());
        var row=split+9;
        if(motors!=0) {
            if(!deckInitialized){deck=preview.high().getY();deckInitialized=true;}
            if(h>=177)option(row,top+101,112,"查看 · "+INSPECTIONS[inspectMode],()->{
                inspectMode=(inspectMode+1)%INSPECTIONS.length;
                if(inspectMode==1 && h<201)inspectMode=2;
                rebuildWidgets();
            });
            if(inspectMode==1 && h>=201){
                deckDown=option(row,top+125,53,"下一层",()->changeDeck(-1));
                deckUp=option(row+59,top+125,53,"上一层",()->changeDeck(1));
                changeDeck(0);
            }
            if(h>=229)option(row,top+149,112,"还原视角",this::resetView);
            option(row,top+h-53,112,"取消",this::onClose);
            option(row,top+h-29,112,"确认装配",()->{Cockpit.send(40);onClose();});
            return;
        }
        for(int i=0;i<3;i++) {
            int n=i;
            var d=Design.from(i);
            option(row,top+37+i*22,112,(type==i?"◆  ":"")+d.title+"  ·  "+d.purpose,()->select(n));
        }
        option(row,top+112,112,"涂装    "+COLORS[color],()->{color=(color+1)%3;rebuildWidgets();});
        option(row,top+135,112,FIT[fit],()->{fit=(fit+1)%FIT.length;rebuildWidgets();});
        option(row,top+158,112,open?"返回外观":"俯看舱内",()->{
            open=!open;
            yaw=open?86:32;
            pitch=open?68:19;
            rebuildWidgets();
        });
        option(row,top+h-29,112,"装入展开器",()->{Cockpit.send(50+settings());onClose();});
    }
    public boolean mouseDragged(double x,double y,int button,double dx,double dy) {
        if(button==0 && viewport(x,y)) {
            yaw+=(float)dx*.7f;
            pitch=Math.max(-45,Math.min(70,pitch+(float)dy*.6f));
            return true;
        }
        return super.mouseDragged(x,y,button,dx,dy);
    }
    public void render(GuiGraphics g,int mx,int my,float delta) {
        g.fill(0,0,width,height,0x90061118);
        int bottom=top+h;
        g.fillGradient(left,top,split,bottom,0xff10232e,0xff24515a);
        g.fill(split,top,left+w,bottom,0xff10212b);
        g.fill(left,top,left+w,top+2,0xff8ae7da);
        for(int x=left+14;x<split;x+=20)for(int y=top+38;y<bottom-34;y+=20)g.fill(x,y,x+1,y+1,0x406fc1c2);
        g.drawString(font,"远 行 屋    /    船 坞",left+13,top+13,0xffb9fff1);
        g.drawString(font,motors>0?"自造船   /   预览":"0"+(type+1)+"   "+Design.from(type).title,split+11,top+14,0xffffd794);
        g.drawString(font,motors>0?"拖动旋转 · 滚轮缩放":"长按拖动旋转",left+13,bottom-31,0xffa7cfce);
        g.drawString(font,"宽 × 长 × 高    "+preview.size(),left+13,bottom-17,0xffe3faf6);
        if(motors>0){
            String[] lines={"船体 "+surface.size()+" 格  ·  桨 "+motors,marked?"已设定舱室边界":"开放式甲板","船头向北 · 桨向南","装配后不可还原"};
            for(int i=0;i<lines.length;i++)g.drawString(font,lines[i],split+11,top+35+i*15,i<3?0xffaff5eb:0xffffc98a);
            String subtitle=switch(inspectMode) {
                case 1 -> "从龙骨向上 · 显示至第 "+(deck-preview.low().getY()+1)+" 层";
                case 2 -> "龙骨 · 控制台 · 推进器 · 舱界灯";
                default -> "完整船体  /  "+Math.round(zoom*100)+"%";
            };
            g.drawString(font,subtitle,left+13,top+27,0xffa7cfce);
        } else if(h>=252) {
            g.drawString(font,switch(type){case 1 ->"浮航  /  潜航";case 2 ->"飞行  /  观景甲板";default ->"陆  /  海  /  空  /  潜";},split+12,top+188,0xffaaf2dc);
            g.drawString(font,fit==2?"未封舱 · 无法隔水":type==1?"从码头北缘下水":"面向北方预留净空",split+12,top+202,0xffb7c5c7);
        }
        g.flush();
        g.enableScissor(left,motors>0?top+39:top+27,split,bottom-36);
        var pose=g.pose();
        pose.pushPose();
        pose.translate((left+split)*.5,(top+bottom)*.5-4,170);
        float scale=Math.min((split-left-20f)/(preview.spanZ()+2),(h-68f)/(open?preview.spanX()+3:preview.spanY()+8));
        if(motors>0)scale=(float)(Math.min(split-left-16,h-70)/Math.sqrt(
                preview.spanX()*preview.spanX()+preview.spanZ()*preview.spanZ()+preview.spanY()*preview.spanY()));
        if(motors>0)scale*=(float)zoom;
        pose.scale(scale,-scale,scale);
        pose.mulPose(Axis.XP.rotationDegrees(pitch));
        pose.mulPose(Axis.YP.rotationDegrees(yaw));
        pose.translate(-(preview.low().getX()+preview.high().getX()+1)*.5,
            open?-1:-(preview.low().getY()+preview.high().getY()+1)*.5,
            -(preview.low().getZ()+preview.high().getZ()+1)*.5);
        Lighting.setupFor3DItems();
        var renderer=minecraft.getBlockRenderer();
        for(var entry:surface) {
            var pos=entry.getKey();
            if(open && pos.getY()>2 || motors>0 && !visible(entry))continue;
            pose.pushPose();
            pose.translate(pos.getX(),pos.getY(),pos.getZ());
            renderer.renderSingleBlock(entry.getValue(),pose,g.bufferSource(),LightTexture.FULL_BRIGHT,OverlayTexture.NO_OVERLAY);
            pose.popPose();
        }
        g.flush();
        pose.popPose();
        g.disableScissor();
        super.render(g,mx,my,delta);
    }
}
