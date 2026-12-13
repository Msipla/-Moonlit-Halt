package dev.mispla.wayfarer;

import java.util.Locale;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.client.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

public final class Cockpit implements ClientModInitializer {
    private static Design design=Design.ROVER;
    private static int ticks, mode, gear, cooldown;
    private static boolean running, sealed;
    private static float speed, height;
    private static KeyMapping faster, slower, left, right, up, down, brake, panel;
    private static KeyMapping key(String name,int code) {
        return KeyBindingHelper.registerKeyBinding(new KeyMapping("key.wayfarer."+name,code,"category.wayfarer"));
    }
    static void send(int action) {
        var packet=PacketByteBufs.create();
        packet.writeByte(action);
        ClientPlayNetworking.send(Wayfarer.CONTROL,packet);
    }
    public void onInitializeClient() {
        net.minecraft.client.renderer.blockentity.BlockEntityRenderers.register(Wayfarer.TYPE,ctx->new RotorRenderer());
        net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientBlockEntityEvents.BLOCK_ENTITY_LOAD.register((be,w)->{
            if(be instanceof Drive d)Waterline.visible.add(d);
        });
        net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientBlockEntityEvents.BLOCK_ENTITY_UNLOAD.register((be,w)->{
            if(be instanceof Drive d)Waterline.visible.remove(d);
        });
        faster=key("faster",GLFW.GLFW_KEY_UP);
        slower=key("slower",GLFW.GLFW_KEY_DOWN);
        left=key("left",GLFW.GLFW_KEY_LEFT);
        right=key("right",GLFW.GLFW_KEY_RIGHT);
        up=key("up",GLFW.GLFW_KEY_U);
        down=key("down",GLFW.GLFW_KEY_O);
        brake=key("brake",GLFW.GLFW_KEY_B);
        panel=key("panel",GLFW.GLFW_KEY_G);
        ClientPlayNetworking.registerGlobalReceiver(Wayfarer.STATUS,(client,handler,buf,sender)->{
            int m=buf.readByte(), g=buf.readByte();
            boolean active=buf.readBoolean(), dry=buf.readBoolean();
            float v=buf.readFloat(), h=buf.readFloat();
            var pos=buf.readBlockPos();
            var hull=Design.from(buf.readByte());
            client.execute(()->{
                design=hull;mode=m;gear=g;running=active;sealed=dry;speed=v;height=h;ticks=9;
                if(client.player!=null)Cabin.update(client.player,pos,dry,hull);
            });
        });
        ClientTickEvents.END_CLIENT_TICK.register(mc->{
            if(mc.player==null) ticks=0;
            if(ticks>0)ticks--;
            boolean ready=ticks>0 && mc.screen==null;
            if(faster.consumeClick() && ready)send(1);
            if(slower.consumeClick() && ready)send(2);
            if(brake.consumeClick() && ready)send(0);
            if(panel.consumeClick() && mc.screen==null && mc.player!=null) {
                var held=mc.player.getMainHandItem();
                if(ready)mc.setScreen(new Panel());
                else if(held.is(Wayfarer.KIT))mc.setScreen(new Shipyard(Design.settings(held)));
            }
            if(ready && ++cooldown%2==0) {
                if(left.isDown()!=right.isDown())send(left.isDown()?3:4);
                if(up.isDown()!=down.isDown())send(up.isDown()?5:6);
            }
        });
        HudRenderCallback.EVENT.register((g,t)->{
            Minecraft mc=Minecraft.getInstance();
            if(ticks<=0 || mc.options.hideGui || mc.screen!=null || mc.options.renderDebug)return;
            int x=g.guiWidth()/2-111;
            g.fill(x,7,x+222,35,0xb5122029);
            g.fill(x,7,x+2,35,running?0xff69edd6:0xfff8c77b);
            g.drawString(mc.font,Hull.Mode.values()[mode].title+"  "+(running?"巡航 "+gear:"驻停"),x+8,12,0xff9befdc);
            g.drawString(mc.font,String.format(Locale.ROOT,"%.1f m/s   Y %.1f",speed,height),x+80,12,0xfff5f5e9);
            g.drawString(mc.font,sealed?"密封":"通风",x+190,12,sealed?0xff98f3dc:0xffffc578);
            g.drawString(mc.font,"方向键 调速转向    B 制动    G 驾驶台",x+8,24,0xffc5d1da);
        });
    }
    private static class Panel extends Screen {
        Panel() { super(Component.literal("远行屋")); }
        public boolean isPauseScreen(){return false;}
        protected void init() {
            int x=width/2-122,y=height/2;
            for(var m:Hull.Mode.values()){
                int i=m.ordinal();
                var b=addRenderableWidget(Button.builder(Component.literal((i==mode?"◆ ":"")+m.title),btn->{send(10+i);onClose();})
                    .bounds(x+i*62,y-25,58,20).build());
                b.active=!running && i!=mode && design.modes.contains(m);
            }
            addRenderableWidget(Button.builder(Component.literal("制动并驻停"),btn->{send(0);onClose();}).bounds(x,y+48,114,20).build());
            addRenderableWidget(Button.builder(Component.literal("返回舱内"),btn->onClose()).bounds(x+130,y+48,114,20).build());
        }
        public void render(GuiGraphics g,int mx,int my,float delta) {
            int x=width/2-122,y=height/2;
            g.fill(x-14,y-80,x+258,y+81,0xf012212c);
            g.fill(x-14,y-80,x+258,y-78,0xff82ead5);
            g.drawString(font,design.title+"    /    WAYFARER     02",x,y-65,0xff89eddb);
            String hint=switch(design){
                case AURORA -> "从两侧舱门可通往观景甲板";
                case BELUGA -> sealed?"艇舱密封 · 停稳后可切换潜航或浮航":"请关门并补齐外壁再潜航";
                case ROVER -> running?"制动后可切换形态":"浮航、潜航需要下方有水";
            };
            g.drawString(font,(running?"巡航中 · ":"驻停中 · ")+hint,x,y-45,0xffefcd92);
            g.drawString(font,"↑ ↓  加减挡 / 倒车       ← →  按住转向",x,y+5,0xfff9f5ef);
            g.drawString(font,up.getTranslatedKeyMessage().getString()+" / "+down.getTranslatedKeyMessage().getString()+"  升降或潜浮     驾驶员离船自动制动",x,y+21,0xffc5d1da);
            super.render(g,mx,my,delta);
        }
    }
}
