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
    static Chart.Fix fix;
    private static Design design=Design.ROVER;
    static int ticks, mode, gear, cooldown;
    static boolean running, sealed;
    static float speed, height,heading,course,altitude;
    static boolean pilot;
    static int engines,noticeTicks;
    static String notice="";
    private static String deg(float v){return Math.round(v)%360+"°";}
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
        faster=key("faster",GLFW.GLFW_KEY_UNKNOWN);
        slower=key("slower",GLFW.GLFW_KEY_UNKNOWN);
        left=key("left",GLFW.GLFW_KEY_UNKNOWN);
        right=key("right",GLFW.GLFW_KEY_UNKNOWN);
        up=key("up",GLFW.GLFW_KEY_UNKNOWN);
        down=key("down",GLFW.GLFW_KEY_UNKNOWN);
        brake=key("brake",GLFW.GLFW_KEY_UNKNOWN);
        panel=key("panel",GLFW.GLFW_KEY_G);
        ClientPlayNetworking.registerGlobalReceiver(Wayfarer.NOTICE,(client,handler,buf,sender)->{
            String msg=buf.readUtf();
            client.execute(()->{
                if(client.screen instanceof Panel || client.screen instanceof Chart){notice=msg;noticeTicks=45;}
                else if(client.player!=null)client.player.displayClientMessage(Component.literal(msg),true);
            });
        });
        ClientPlayNetworking.registerGlobalReceiver(Wayfarer.OPEN,(client,handler,buf,sender)->
            client.execute(()->{if(client.player!=null)client.setScreen(new Panel());}));
        ClientPlayNetworking.registerGlobalReceiver(Wayfarer.YARD,(client,handler,buf,sender)->
            client.execute(()->{if(client.player!=null)client.setScreen(new Shipyard(Design.settings(client.player.getMainHandItem())));}));
        ClientPlayNetworking.registerGlobalReceiver(Wayfarer.PREVIEW,(client,handler,buf,sender)->{
            var blocks=new java.util.LinkedHashMap<net.minecraft.core.BlockPos,net.minecraft.world.level.block.state.BlockState>();
            int n=buf.readVarInt();
            if(n<1||n>Assembly.LIMIT)return;
            for(int j=0;j<n;j++)blocks.put(buf.readBlockPos(),net.minecraft.world.level.block.Block.stateById(buf.readVarInt()));
            int power=buf.readVarInt();
            boolean marked=buf.readBoolean();
            var bounds=org.valkyrienskies.mod.common.assembly.ShipAssembler.findMinAndMax(blocks.keySet());
            var shape=new Hull.Blueprint(blocks,bounds.getFirst(),bounds.getSecond());
            client.execute(()->{if(client.player!=null)client.setScreen(new Shipyard(shape,power,marked));});
        });
        ClientPlayNetworking.registerGlobalReceiver(Wayfarer.STATUS,(client,handler,buf,sender)->{
            int m=buf.readByte(), g=buf.readByte();
            boolean active=buf.readBoolean(), dry=buf.readBoolean();
            float v=buf.readFloat(), h=buf.readFloat();
            var pos=buf.readBlockPos();
            var hull=Design.from(buf.readByte());
            var room=Room.read(buf);
            float dir=buf.readFloat(),target=buf.readFloat(),level=buf.readFloat();
            int count=buf.readByte();
            boolean owner=buf.readBoolean();
            var nav=Chart.Fix.decode(buf);
            client.execute(()->{
                fix=nav;heading=dir;course=target;altitude=level;engines=count;pilot=owner;
                design=hull;mode=m;gear=g;running=active;sealed=dry;speed=v;height=h;ticks=9;
                if(client.player!=null)Cabin.update(client.player,pos,dry,room);
            });
        });
        ClientTickEvents.END_CLIENT_TICK.register(mc->{
            if(mc.player==null) ticks=0;
            if(ticks>0)ticks--;
            if(noticeTicks>0)noticeTicks--;
            Machinery.update(mc);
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
            g.drawString(mc.font,deg(heading)+"    "+(fix.progress().isEmpty()?"右击控制台或龙骨  /  "+panel.getTranslatedKeyMessage().getString()+" 驾驶台":fix.progress()),x+8,24,0xffc5d1da);
        });
    }
    private static class Panel extends Screen {
        private int x,y;
        private final Button[] modes=new Button[4];
        private final java.util.List<Button> vertical=new java.util.ArrayList<>();
        Panel() {super(Component.literal("航行控制台"));}
        public boolean isPauseScreen(){return false;}
        private Button keycap(int dx,int dy,int w,String label,int code) {
            var button=new Button(x+dx,y+dy,w,18,Component.literal(label),b->{
                if(code==-2)minecraft.setScreen(new Chart(this));else if(code<0)onClose();else send(code);
            },narration->narration.get()){
                @Override public void renderWidget(GuiGraphics g,int mx,int my,float delta){
                    int bg=code==0?0xff873e36:0xff244453;
                    boolean chosen=code>=10&&code<=13&&code==10+mode || code>=30&&code<=36&&gear==code-32;
                    if(chosen)bg=0xff256b68;
                    if(!active && !chosen)bg=0xff152a34;
                    int color=chosen?0xff9bfff0:active?0xfff3f3de:0xff6f8b92;
                    int a=getX(),b=getY();
                    g.fill(a,b,a+getWidth(),b+18,isHoveredOrFocused()&&active?0xff407786:bg);
                    if(chosen || isHoveredOrFocused()&&active)g.fill(a,b+16,a+getWidth(),b+18,0xff82e3cd);
                    g.drawCenteredString(font,getMessage(),a+getWidth()/2,b+5,color);
                }
            };
            if(code>=0)button.active=pilot;
            if(code==20||code==21||code==26||code==27)vertical.add(button);
            return addRenderableWidget(button);
        }
        protected void init() {
            x=(width-308)/2;y=(height-226)/2;
            vertical.clear();
            for(var m:Hull.Mode.values()){
                int i=m.ordinal();
                modes[i]=keycap(10+73*i,62,69,m.title,10+i);
            }
            for(int i=-2;i<=4;i++)
                keycap(10+41*(i+2),99,38,i==0?"空挡":i<0?"倒 "+(-i):"前 "+i,32+i);
            int[] codes={24,22,23,25};
            String[] labels={"左 45°","左 15°","右 15°","右 45°"};
            String[] rise={"降 10","降 3","升 3","升 10"};
            int[] climb={27,21,20,26};
            for(int j=0;j<4;j++) {
                keycap(64+59*j,124,56,labels[j],codes[j]);
                keycap(64+59*j,146,56,rise[j],climb[j]);
            }
            keycap(10,198,90,"制动驻停",0);
            keycap(105,198,92,"航图  /  直航",-2);
            keycap(202,198,96,"离开控制台",-1);
        }
        public void tick(){if(ticks<=0)onClose();}
        private void label(GuiGraphics g,String msg,int dx,int dy,int color){
            g.drawString(font,msg,x+dx,y+dy,color,false);
        }
        public void render(GuiGraphics g,int mx,int my,float delta) {
            for(int i=0;i<4;i++)modes[i].active=pilot&&!running&&mode!=i&&design.modes.contains(Hull.Mode.values()[i]);
            for(var b:vertical)b.active=pilot&&(mode==2||mode==3);
            int mint=0xff98f5dc,white=0xffe5efea,gold=0xffffca84,muted=0xff96b3bd;
            g.fillGradient(x,y,x+308,y+226,0xf310222d,0xf30e1b23);
            g.fill(x,y,x+308,y+2,mint);
            label(g,"航 行 控 制 台   /   "+design.title,11,10,mint);
            label(g,running?"航行中":"已驻停",214,10,running?mint:gold);
            label(g,sealed?"密封":"通风",266,10,sealed?mint:gold);
            g.fill(x+10,y+26,x+298,y+55,0xff091820);
            label(g,"航速  m/s",16,29,muted);
            label(g,"航向  北 0°",101,29,muted);
            label(g,"高度  Y",211,29,muted);
            label(g,String.format(Locale.ROOT,"%.2f",speed),16,42,white);
            label(g,deg(heading)+(Float.isFinite(course)?" → "+deg(course):""),101,42,white);
            label(g,String.format(Locale.ROOT,"%.1f",Cockpit.height)+(Float.isFinite(altitude)?" → "+Math.round(altitude):""),211,42,white);
            label(g,"巡航挡位     关面板后保持航行",11,85,muted);
            label(g,"转向",15,129,white);
            label(g,"升降",15,151,white);
            String tip=!pilot?"仅部署者可以驾驶":engines==0?"推进器缺失，请补回原安装位":
                mode==3&&!sealed?"舱室失密，请立即上浮或修补":
                design==Design.CUSTOM?"推进器 × "+engines+"    "+(engines==1?"单机 75%":"全速")+"    "+(sealed?"可潜航":"潜航需密封舱"):
                design==Design.AURORA?"从两侧舱门可通往观景甲板":"停稳后切换形态，驾驶员离船自动制动";
            label(g,noticeTicks>0?notice:!fix.progress().isEmpty()?fix.progress():tip,11,175,gold);
            super.render(g,mx,my,delta);
        }
    }
}
