package dev.mispla.wayfarer;

import java.util.Locale;
import org.valkyrienskies.mod.common.VSGameUtilsKt;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.client.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import static dev.mispla.wayfarer.Instruments.*;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import com.mojang.blaze3d.platform.InputConstants;

public final class Cockpit implements ClientModInitializer {
    static Chart.Fix fix;
    static Room.Fault breach;
    static ClearanceView obstruction;

    static boolean leaking() { return mode == Hull.Mode.DIVE.ordinal() && !sealed; }

    static String alarm() {
        return breach == null ? "舱室失密，请上浮或修补" : "失密  ·  " + breach.describe() + "  ·  可紧急上浮";
    }

    static BlockPos keel;
    private static Design design=Design.ROVER;
    // A status normally arrives every 3 ticks. After three missed updates
    // bridge one short stall only while the local player is still on board.
    private static final int STATUS_TICKS=9, GRACE_TICKS=7;
    static int ticks, mode, gear, cooldown;
    static final RunLog log=new RunLog();
    private static float along,request,heave;
    static boolean running, sealed;
    static final Telegraph.Motion instruments=new Telegraph.Motion();
    static float rudder;
    static float speed, height,heading,course,altitude;
    static boolean pilot;
    private static boolean waitForRelease;

    // A saved pilot can be playable before the first keel status arrives.
    // Remember only the request to look at the panel, never a driving input.
    private record PanelRequest(net.minecraft.client.player.LocalPlayer player,
                                net.minecraft.world.phys.Vec3 feet, net.minecraft.world.item.Item held, long start) {
        boolean valid(Minecraft mc) {
            return mc.player==player && player.isAlive() && mc.screen==null && !mc.isPaused()
                && !player.isShiftKeyDown() && player.getMainHandItem().is(held)
                && player.distanceToSqr(feet)<.25 && net.minecraft.Util.getMillis()-start<3000;
        }
    }
    private PanelRequest opening;

    // A dimension change can replace the player between two ticks without
    // exposing a null frame. Never lend the new world the previous helm.
    private void leaveHelm(){
        ticks=brakeTicks=noticeTicks=bridge=patio=0;
        pilot=running=sealed=railReady=terraceReady=false;
        keel=null;fix=null;opening=null;obstruction=null;
    }

    private static int brakeTicks;
    static boolean railReady,terraceReady;
    static Power power=Power.FACTORY;
    static int engines,noticeTicks,bridge,patio;
    private static String wall(){
        var d=ShiftDisplay.currentDrive();
        return d==null||d.terrace.bay==null?"露台":d.terrace.bay.style().title;
    }
    static String annex() {return patio>=10?wall():patio>=7?"滑舱":patio>=5?"折翼":patio>=3?"花厅":"阳台";}
    static boolean folding() {return patio==2 || patio==4 || patio==6 || patio==8 || patio==11;}
    static boolean deckOut() {return bridge!=0 || patio!=0;}
    static boolean deckBusy() {return bridge==4 || folding();}
    static int stowAction() {return patio==1 || patio==3 || patio==5 || patio==7 || patio==10 ? 39 : bridge>0 && bridge<=3 ? 38 : 0;}
    static String notice="";
    private static KeyMapping faster, slower, left, right, up, down, brake, panel;
    private static KeyMapping key(String name,int code) {
        return KeyBindingHelper.registerKeyBinding(new KeyMapping("key.wayfarer."+name,code,"category.wayfarer"));
    }
    static void holdBrake(){waitForRelease=true;}
    static void send(int action) {
        if (action < 40 && (!pilot || keel == null || fix == null ||
                !Wayfarer.Control.current(action,ticks,brakeTicks,fix.enhanced()))) return;
        if (action == 0) holdBrake();
        var packet=PacketByteBufs.create();
        packet.writeByte(action);
        if (action < 40 && fix.enhanced()) packet.writeBlockPos(keel);
        if(action>=10 && action<=13)obstruction=null;
        ClientPlayNetworking.send(Wayfarer.CONTROL,packet);
    }
    static boolean paperInHand(Minecraft mc) {
        return running && ticks > 0 && fix != null && fix.enhanced() && !leaking()
            && mc.player != null && !mc.player.isSpectator() && VoyageSlip.blank(mc.player.getMainHandItem());
    }

    static String jotKey() {
        return panel.isUnbound() ? "打开航图记录" : "记录  潜行 + " + panel.getTranslatedKeyMessage().getString();
    }

    static boolean writeSlip(Minecraft mc) {
        if (!paperInHand(mc) || keel == null || mc.player.getCooldowns().isOnCooldown(net.minecraft.world.item.Items.PAPER))
            return false;
        var buf = PacketByteBufs.create();
        buf.writeByte(SailingPlan.NOTE);
        buf.writeBlockPos(keel);
        ClientPlayNetworking.send(Wayfarer.NAV, buf);
        return true;
    }

    private final SurveyPages pages=new SurveyPages();
    private void survey(Minecraft client,net.minecraft.network.FriendlyByteBuf buf,
                               Long receipt,boolean applied,String reason) {
        if(!buf.isReadable()){
            client.execute(()->{
                if(client.screen instanceof LoftDesk old&&old.awaiting(receipt))
                    old.unavailable(applied,reason);
            });
            return;
        }
        var blocks=pages.read(buf);
        if(blocks==null)return;
        int power=buf.readVarInt();
        boolean marked=buf.readBoolean();
        boolean surveyed=marked && buf.isReadable();
        Room.Fault fault = surveyed && buf.readBoolean() ? Room.Fault.read(buf) : null;
        boolean rail=buf.readableBytes()==Assembly.Revision.BYTES+SlidePlan.BYTES;
        boolean site=buf.readableBytes()==16;
        if (!rail && !site && buf.isReadable() && buf.readableBytes()!=8 && buf.readableBytes()!=Assembly.Revision.BYTES) return;
        var revision=rail || buf.readableBytes()==Assembly.Revision.BYTES ? Assembly.Revision.read(buf) : null;
        var bytes=new byte[SlidePlan.BYTES];
        if(rail)buf.readBytes(bytes);
        Long ticket=revision!=null?Long.valueOf(revision.ticket()):buf.isReadable()?Long.valueOf(buf.readLong()):null;
        var anchor=site?buf.readBlockPos():revision!=null?revision.keel():null;
        var bounds=org.valkyrienskies.mod.common.assembly.ShipAssembler.findMinAndMax(blocks.keySet());
        var shape=new Hull.Blueprint(blocks,bounds.getFirst(),bounds.getSecond());
        client.execute(()->{
            if(client.player==null)return;
            var old=client.screen instanceof LoftDesk desk?desk:null;
            if(receipt!=null&&(old==null||!old.awaiting(receipt)))return;
            var screen=new Shipyard(shape,power,marked,surveyed,fault,revision).desk(ticket,SlidePlan.decode(bytes));
            if(screen instanceof LoftDesk next){
                next.site(client.level,anchor,receipt==null);
                if(receipt!=null)next.resume(old,applied,reason);
            }
            client.setScreen(screen);
        });
    }

    public void onInitializeClient() {
        ClientTickEvents.START_CLIENT_TICK.register(DeckArrival.INSTANCE::tick);
        net.minecraft.client.renderer.blockentity.BlockEntityRenderers.register(Carousel.TYPE,ctx->new CarouselRenderer());
        net.minecraft.client.renderer.blockentity.BlockEntityRenderers.register(OrderPanel.TYPE,ctx->new OrderPanelRenderer());
        net.minecraft.client.renderer.blockentity.BlockEntityRenderers.register(BerthLamp.TYPE,ctx->new BerthRenderer());
        net.minecraft.client.renderer.blockentity.BlockEntityRenderers.register(Shuttle.TYPE,ctx->new ShuttleRenderer());
        net.minecraft.client.renderer.blockentity.BlockEntityRenderers.register(PatternPress.TYPE,ctx->new PressRenderer());
        net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin.register(ctx->
            ctx.addModels(RotorRenderer.BODY,RotorRenderer.LEAF,RotorRenderer.SLEEVE,RotorRenderer.ROD));
        net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin.register(ctx->ctx.addModels(FurnitureRenderer.PARTS));
        net.minecraft.client.renderer.blockentity.BlockEntityRenderers.register(Wayfarer.PIVOT_TYPE,ctx->new FurnitureRenderer());
        CounterRenderer.register();
        net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap.INSTANCE.putBlock(
            Wayfarer.PANE,net.minecraft.client.renderer.RenderType.cutout());
        net.minecraft.client.renderer.blockentity.BlockEntityRenderers.register(Wayfarer.RECORDER_TYPE,ctx->new RecorderRenderer());
        net.minecraft.client.renderer.blockentity.BlockEntityRenderers.register(Wayfarer.TYPE,ctx->new RotorRenderer());
        net.minecraft.client.renderer.blockentity.BlockEntityRenderers.register(Wayfarer.HELM_TYPE,ctx->new HelmRenderer());
        net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientBlockEntityEvents.BLOCK_ENTITY_LOAD.register((be,w)->{
            if(be instanceof Drive d)Waterline.visible.add(d);
        });
        net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientBlockEntityEvents.BLOCK_ENTITY_UNLOAD.register((be,w)->{
            if(be instanceof Drive d)Waterline.visible.remove(d);
        });
        faster=key("faster",InputConstants.UNKNOWN.getValue());
        slower=key("slower",InputConstants.UNKNOWN.getValue());
        left=key("left",InputConstants.UNKNOWN.getValue());
        right=key("right",InputConstants.UNKNOWN.getValue());
        up=key("up",InputConstants.UNKNOWN.getValue());
        down=key("down",InputConstants.UNKNOWN.getValue());
        brake=key("brake",InputConstants.UNKNOWN.getValue());
        panel=key("panel",InputConstants.KEY_G);
        net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback.EVENT.register((stack,context,lines)->{
            if(stack.is(Shuttle.RULE)&&!panel.isUnbound())
                lines.add(Component.translatable("tooltip.wayfarer.link_rule.build",panel.getTranslatedKeyMessage())
                    .withStyle(net.minecraft.ChatFormatting.GOLD));
        });
        net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap.INSTANCE.putBlock(
            Wayfarer.WING,net.minecraft.client.renderer.RenderType.cutout());
        ClientPlayNetworking.registerGlobalReceiver(Wayfarer.WING_EDIT,(client,handler,buf,sender)->{
            if(buf.readableBytes()!=16+WingPlan.BYTES+WingPlan.CELLS)return;
            var station=buf.readBlockPos();
            long ticket=buf.readLong();
            var bytes=new byte[WingPlan.BYTES];buf.readBytes(bytes);
            var mask=new byte[WingPlan.CELLS];buf.readBytes(mask);
            var draft=WingPlan.decode(bytes);
            if(draft!=null)client.execute(()->{
                if(client.player!=null)client.setScreen(new WingStudio(station,ticket,draft,mask));
            });
        });
        ClientPlayNetworking.registerGlobalReceiver(Wayfarer.NOTICE,(client,handler,buf,sender)->{
            String msg=buf.readUtf();
            // Plain notices have no tail. An obstruction is private to its helm.
            var station=buf.isReadable()?buf.readBlockPos():null;
            var hit=station==null?null:Clearance.read(buf);
            client.execute(()->{
                if(hit!=null){
                    if(ticks<=0||!pilot||!station.equals(keel)||running)return;
                    obstruction=new ClearanceView(keel,hit,design);
                    noticeTicks=0;
                    if(client.screen instanceof Panel panel)panel.inspect=true;
                    return;
                }
                if(client.screen instanceof Panel || client.screen instanceof Chart||client.screen instanceof RoomPanel){notice=msg;noticeTicks=45;}
                else if(client.player!=null)client.player.displayClientMessage(Component.literal(msg),true);
            });
        });
        ClientPlayNetworking.registerGlobalReceiver(Wayfarer.OPEN,(client,handler,buf,sender)->
            client.execute(() -> {
                if (client.player == null || fix == null || ticks <= 0) return;
                var panel = new Panel();
                var held = client.player.getMainHandItem();
                if (running ? VoyageSlip.blank(held) : BerthCompass.accepts(held) || VoyageBook.isGuide(held)
                        || VoyageSlip.marked(held) || held.is(net.minecraft.world.item.Items.BOOK) && !fix.track().isEmpty())
                    client.setScreen(new Chart(panel));
                else client.setScreen(panel);
            }));
        ClientPlayNetworking.registerGlobalReceiver(Wayfarer.YARD,(client,handler,buf,sender)->
            client.execute(()->{if(client.player!=null)client.setScreen(new Shipyard(Design.settings(client.player.getMainHandItem())));}));
        ClientPlayNetworking.registerGlobalReceiver(Wayfarer.ROAD,(client,handler,buf,sender)->{
            var core=buf.readBlockPos();long id=buf.readLong();
            int page=buf.readVarInt(),columns=buf.readVarInt(),pages=buf.readVarInt();
            if(page<0||page>=pages||columns<1)return;
            var face=Road.Face.read(buf);
            if(face==null||buf.isReadable())return;
            client.execute(()->{
                if(core.equals(keel)&&(client.screen instanceof Panel||client.screen instanceof RoadView))
                    client.setScreen(new RoadView(core,id,face,page,columns,pages));
            });
        });
        ClientPlayNetworking.registerGlobalReceiver(Wayfarer.LAUNCH,(client,handler,buf,sender)->{
            if(buf.readableBytes()!=9&&buf.readableBytes()!=17)return;
            long ticket=buf.readLong();
            if(buf.readBoolean()!=(buf.readableBytes()==8))return;
            Long id=buf.isReadable()?buf.readLong():null;
            client.execute(()->{if(client.screen instanceof Shipyard yard)yard.accept(ticket,id);});
        });
        ClientPlayNetworking.registerGlobalReceiver(Wayfarer.PREVIEW,(client,handler,buf,sender)->
            survey(client,buf,null,false,""));
        ClientPlayNetworking.registerGlobalReceiver(Wayfarer.BUILD,(client,handler,buf,sender)->
            survey(client,buf,buf.readLong(),buf.readBoolean(),buf.readUtf()));
        ClientPlayNetworking.registerGlobalReceiver(Wayfarer.STATUS,(client,handler,buf,sender)->{
            int m=buf.readByte(), g=buf.readByte();
            boolean active=buf.readBoolean(), dry=buf.readBoolean();
            float v=buf.readFloat(), h=buf.readFloat();
            var pos=buf.readBlockPos();
            var hull=Design.from(buf.readByte());
            var room=Room.read(buf);
            float dir=buf.readFloat(),target=buf.readFloat(),level=buf.readFloat();
            int count=buf.readVarInt();
            boolean owner=buf.readBoolean();
            var nav=Chart.Fix.decode(buf);
            var fault = !dry && m == Hull.Mode.DIVE.ordinal() && buf.isReadable() ? Room.Fault.read(buf) : null;
            int span=buf.isReadable()?buf.readUnsignedByte():0;
            int balcony=buf.isReadable()?buf.readUnsignedByte():0;
            float input=buf.isReadable()?Telegraph.fraction(buf.readByte()):0;
            boolean detailed=buf.readableBytes()>=2;
            float signed=detailed?RunLog.decode(buf.readByte()):g<0?-v:v;
            float commanded=detailed?RunLog.decode(buf.readByte()):g*.25f*Hull.Mode.values()[m].speed;
            float upSpeed=buf.isReadable()?RunLog.decode(buf.readByte()):0;
            var plant=new Power(count,buf.isReadable()?buf.readUnsignedByte():0);
            client.execute(()->{
                if(client.getConnection()!=handler || client.player==null)return;
                railReady=balcony==9||balcony==13;
                terraceReady=balcony==12||balcony==13;
                if (deckOut() && span==0 && (balcony==0||railReady)) waitForRelease=true;
                bridge=span;
                patio=railReady?0:balcony==12?7:balcony;
                boolean sameShip = ticks > 0 && pos.equals(keel);
                if (sameShip && sealed && fault != null && client.player != null)
                    client.player.playSound(net.minecraft.sounds.SoundEvents.IRON_TRAPDOOR_CLOSE, .42f, .64f);
                breach = fault;
                rudder=input;along=signed;request=commanded;heave=upSpeed;
                if(sameShip && active && running && g!=gear && g!=0 && client.player!=null && nav.target()==null)
                    Machinery.latch(client,false,.19f,g<0?1.1f:1.18f+.05f*g);
                if (!sameShip) {
                    instruments.reset();log.reset();
                    if(!pos.equals(keel))obstruction=null;
                    waitForRelease = true;
                    noticeTicks = 0;
                }
                keel=pos;
                fix=nav;heading=dir;course=target;altitude=level;power=plant;engines=count;pilot=owner;
                design=hull;mode=m;gear=g;running=active;sealed=dry;speed=v;height=h;ticks=STATUS_TICKS+GRACE_TICKS;
                brakeTicks=40;
                Cabin.update(client.player,pos,dry,room);
            });
        });
        net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientEntityEvents.ENTITY_LOAD.register((entity,world)->{
            if(entity instanceof net.minecraft.client.player.LocalPlayer)leaveHelm();
        });
        net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.DISCONNECT.register((handler,mc)->{
            leaveHelm();Lamplight.clear();MovingSurfaces.clear();
        });
        ClientTickEvents.END_CLIENT_TICK.register(mc->{
            if(mc.player==null && keel!=null)leaveHelm();
            if (brakeTicks>0 && !mc.isPaused()) brakeTicks--;
            if (ticks>0 && !mc.isPaused()) ticks--;
            if (ticks>0 && ticks<=GRACE_TICKS && !mc.isPaused()) {
                var drive=ShiftDisplay.currentDrive();
                var ship=drive==null?null:VSGameUtilsKt.getLoadedShipManagingPos(mc.level,keel);
                if(ship==null || !drive.contains(ship,mc.player))ticks=0;
            }
            if(noticeTicks>0)noticeTicks--;
            if(obstruction!=null){
                // A final clearance failure can arrive before the reverse animation.
                if(!obstruction.valid())obstruction=null;
                else if(!mc.isPaused())obstruction.tick(mc.screen instanceof Panel);
            }
            if (!mc.isPaused()){
                if(ticks>0){
                    // A vertical handover moves the cabin without enabling the throttle.
                    if(!running&&heave!=0)log.tick(Hull.Mode.AIR,true,Math.abs(heave),0,0,0,heave);
                    else log.tick(Hull.Mode.values()[mode],running,speed,along,request,rudder,heave);
                }
                Instruments.update();
            }
            Machinery.update(mc);
            LaunchPreview.update(mc);
            boolean ready=ticks>0 && mc.screen==null;
            boolean ahead = pressed(faster), astern = pressed(slower), stop = pressed(brake);
            boolean open = pressed(panel);
            if (opening!=null && (!opening.valid(mc) || stop || open))opening=null;
            if (opening!=null && ready) {
                var drive=ShiftDisplay.currentDrive();
                var ship=drive==null?null:VSGameUtilsKt.getLoadedShipManagingPos(mc.level,keel);
                if (ship!=null && drive.contains(ship,mc.player)) {
                    opening=null;
                    mc.setScreen(new Panel());
                    return;
                }
            }
            if (mc.screen==null && pilot && stop) { send(0); return; }
            if (open && mc.screen==null && mc.player!=null) {
                var held=mc.player.getMainHandItem();
                if (ready && mc.player.isShiftKeyDown() && paperInHand(mc)) {
                    writeSlip(mc);
                    return;
                }
                if(ready)mc.setScreen(new Panel());
                else if(held.is(Wayfarer.KIT))mc.setScreen(new Shipyard(Design.settings(held)));
                else if(held.is(Shuttle.RULE))mc.setScreen(Shipyard.guide());
                else if(keel==null && mc.player.tickCount<=100 && !mc.player.isShiftKeyDown())
                    opening=new PanelRequest(mc.player,mc.player.position(),held.getItem(),net.minecraft.Util.getMillis());
            }
            // Braking takes priority even if a turn or lift key remains held.
            if(ShiftDisplay.current()!=null||ShiftDisplay.approach()!=null){waitForRelease=true;return;}
            if (!ready || !pilot || deckOut() || mc.screen != null || brake.isDown()) return;
            if (waitForRelease) {
                waitForRelease = faster.isDown() || slower.isDown() || left.isDown() || right.isDown()
                    || up.isDown() || down.isDown();
                if (waitForRelease) return;
            }
            if (ahead != astern) send(ahead ? 1 : 2);
            if (++cooldown%2==0) {
                if(left.isDown()!=right.isDown())send(left.isDown()?3:4);
                if(up.isDown()!=down.isDown())send(up.isDown()?5:6);
            }
        });
        net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents.AFTER_ENTITIES.register(LaunchPreview::render);
        net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents.START.register(ctx->MovingSurfaces.update());
        net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents.LAST.register(Wash::render);
        net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents.LAST.register(Lamplight::render);
        net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents.AFTER_ENTITIES.register(ctx->{
            if(obstruction!=null)obstruction.mark(ctx);
        });
        HudRenderCallback.EVENT.register(Instruments::hud);
    }

    private static boolean pressed(KeyMapping key) {
        boolean any = false;
        while (key.consumeClick()) any = true;
        return any;
    }

    private static class Panel extends Screen {
        private final BlockPos station = keel;
        private int x,y;
        private final Key[] modes=new Key[4], gears=new Key[7];
        private final java.util.List<Key> vertical=new java.util.ArrayList<>();
        private final java.util.List<Key> turns=new java.util.ArrayList<>();
        private static boolean precise;
        private Key layout;
        private Key brake, view, stowBridge, stowPatio, rail, leave, map, survey, plant;
        private long releaseUntil;
        private boolean inspect,enginesOpen;
        private final EnginePanel room=new EnginePanel();
        private final BridgePanel desk=new BridgePanel();
        private boolean canDrive(){
            return station!=null&&station.equals(keel)&&ticks>0&&pilot&&!inspect&&!enginesOpen&&!deckOut()&&ShiftDisplay.current()==null&&ShiftDisplay.approach()==null;
        }
        @Override public boolean mouseScrolled(double mx,double my,double delta){
            if(enginesOpen&&room.scroll(delta))return true;
            return super.mouseScrolled(mx,my,delta);
        }
        @Override public boolean mouseClicked(double mx,double my,int button){
            if(button==0 && canDrive() && desk.begin(mx-x,my-y))return true;
            return super.mouseClicked(mx,my,button);
        }
        @Override public boolean mouseDragged(double mx,double my,int button,double dx,double dy){
            return button==0&&desk.dragging() || super.mouseDragged(mx,my,button,dx,dy);
        }
        @Override public boolean mouseReleased(double mx,double my,int button){
            if(button!=0 || !desk.dragging())return super.mouseReleased(mx,my,button);
            int code=desk.release(mx-x,my-y);
            if(code>=0 && canDrive())send(code);
            return true;
        }
        private void railAction(){
            if(!pilot||station==null||!station.equals(keel)||ticks<=0)return;
            if(roomsMenu()&&!hasShiftDown()){
                minecraft.setScreen(new RoomPanel(this,station));return;
            }
            if(terraceReady&&!(patio==7&&hasShiftDown())){releaseUntil=0;send(14);return;}
            if(patio==7){
                long now=net.minecraft.Util.getMillis();
                if(now>=releaseUntil){releaseUntil=now+4000;return;}
                if(releaseUntil-now>3500)return;
                releaseUntil=0;send(15);
            }else if(railReady&&!deckOut()&&!running&&mode!=3)send(14);
        }
        private boolean roomsMenu(){
            var d=ShiftDisplay.currentDrive();
            return d!=null&&d.slide.rooms.multiple();
        }
        private int shownAction=-1;
        private boolean railReturning(){
            var d=ShiftDisplay.currentDrive();
            return d!=null&&d.slide.returning();
        }
        private int dockAction() {
            if(patio==11)return 0;
            if(patio==8)return railReturning()?-1:0;
            if(ShiftDisplay.current()!=null||ShiftDisplay.approach()!=null)return 0;
            if (running) return 0;
            if (deckOut()) return deckBusy() || bridge!=0 && patio!=0 ? -1 : stowAction();
            return design==Design.CUSTOM && mode!=3 ? 37 : -1;
        }
        Panel() {super(Component.literal("航行控制台"));inspect=obstruction!=null;}
        public boolean isPauseScreen(){return false;}

        private Key keycap(int dx, int dy, int w, String label, int code) {
            var key = new Brass.Key(x + dx, y + dy, w, 18, label, () -> {
                if (station == null || !station.equals(keel) || ticks <= 0) { onClose(); return; }
                if (code == -2) minecraft.setScreen(new Chart(this));
                else if (code < 0) onClose();
                else send(code);
            });
            if (code == 20 || code == 21 || code == 26 || code == 27) vertical.add(key);
            if (code == 0) key.accent = ALERT;
            if (code == -2) key.accent = GOLD;
            if (code >= 0) key.active = pilot;
            return addRenderableWidget(key);
        }

        protected void init() {
            x=(width-308)/2;y=(height-226)/2;
            vertical.clear();turns.clear();desk.cancel();
            java.util.Arrays.fill(gears,null);
            layout=addRenderableWidget(new Key(x+166,y+5,33,16,precise?"简洁":"精调",()->{
                precise=!precise;
                rebuildWidgets();
            }));
            view = addRenderableWidget(new Brass.Key(x+100, y+5, 33, 16, scenic ? "仪表" : "观景", () -> {
                scenic = !scenic;
                view.setMessage(Component.literal(scenic ? "仪表" : "观景"));
                notice = scenic ? "隐藏航行仪表，保留失密与抵达等提醒" : "已恢复航行仪表";
                noticeTicks = 45;
            }));
            survey=addRenderableWidget(new Brass.Key(x+134,y+5,29,16,"勘路",()->{
                if(station!=null&&station.equals(keel)&&ticks>0)send(16);
            }));
            for(var m:Hull.Mode.values()){
                int i=m.ordinal();
                modes[i]=addRenderableWidget(new ModeDial(x+10+73*i,y+69,m,()->{
                    if(station==null||!station.equals(keel)||ticks<=0||ShiftDisplay.current()!=null)return;
                    obstruction=null;
                    enginesOpen=false;
                    if(i==mode){inspect=!inspect;return;}
                    inspect=false;
                    send(10+i);
                }));
            }
            if(precise){
                for(int i=-2;i<=4;i++)
                    gears[i+2]=keycap(131+24*(i+2),104,21,i==0?"N":i<0?""+i:"+"+i,32+i);
                int[] codes={24,22,23,25};
                String[] labels={"45°","15°","15°","45°"};
                String[] rise={"降 10","降 3","升 3","升 10"};
                int[] climb={27,21,20,26};
                for(int j=0;j<4;j++) {
                    turns.add(keycap(j<2?12:94,j==0||j==3?136:113,27,labels[j],codes[j]));
                    keycap(129+42*j,146,40,rise[j],climb[j]);
                }
            }else{
                gears[1]=keycap(130,104,52,"倒车",31);
                gears[4]=keycap(187,104,52,"缓行",34);
                gears[6]=keycap(244,104,52,"全速",36);
                turns.add(keycap(12,124,27,"左转",22));
                turns.add(keycap(94,124,27,"右转",23));
                keycap(129,146,82,"下降",21);
                keycap(214,146,82,"上升",20);
            }
            brake=addRenderableWidget(new Key(x+10,y+198,90,18,"制动驻停",()->{
                if (station==null || !station.equals(keel) || ticks<=0) { onClose();return; }
                if(inspect&&ShiftDisplay.current()==null){inspect=false;obstruction=null;return;}
                // A delayed click can only invoke the action that was drawn.
                if (shownAction>=0 && shownAction==dockAction()) send(shownAction);
            }));
            brake.active=false;
            stowPatio=keycap(10,198,44,"收阳台",39);
            stowBridge=keycap(56,198,44,"收舷桥",38);
            stowPatio.accent=stowBridge.accent=GOLD;
            stowPatio.visible=stowBridge.visible=false;
            map=keycap(105,198,50,"航图",-2);
            plant=addRenderableWidget(new Brass.Key(x+160,y+198,77,18,"动力舱",()->{
                if(station==null || !station.equals(keel) || ticks<=0 || ShiftDisplay.current()!=null)return;
                enginesOpen=!enginesOpen;
                desk.cancel();
            }));
            leave=keycap(242,198,56,"离开",-1);
            rail=addRenderableWidget(new Key(x+194,y+198,62,18,"展开滑舱",this::railAction));
            rail.visible=false;
        }

        public void tick(){if(ticks<=0 || station == null || !station.equals(keel))onClose();}

        private void label(GuiGraphics g,String msg,int dx,int dy,int color){
            g.drawString(font,msg,x+dx,y+dy,color,false);
        }

        public void render(GuiGraphics g,int mx,int my,float dt) {
            var shift=ShiftDisplay.current();
            var leg=ShiftDisplay.approach();
            boolean free=leg==null;
            if(running||deckOut()||shift!=null||!free)inspect=false;
            else if(obstruction!=null)inspect=true;
            if(!free||shift!=null||inspect||leaking())enginesOpen=false;
            boolean model=shift!=null||inspect||enginesOpen;
            for(int i=0;i<4;i++){
                modes[i].selected=shift!=null&&!shift.returning()?shift.to().ordinal()==i:mode==i;
                modes[i].active=free&&shift==null&&!running&&!deckOut()&&(mode==i?design!=Design.AURORA:pilot)&&design.modes.contains(Hull.Mode.values()[i]);
            }
            for(int i=0;i<gears.length;i++){
                if(gears[i]==null)continue;
                gears[i].selected=running&&gear==i-2;
                gears[i].accent=gears[i].selected?GOLD:FOAM;
                gears[i].visible=!model;
                gears[i].active=free && !model && pilot && !deckOut();
            }
            survey.visible=!model&&pilot&&mode==0&&!running&&!deckOut();
            layout.visible=layout.active=!model;
            view.setX(x+(survey.visible?102:128));view.setWidth(survey.visible?29:35);
            view.selected=scenic;
            boolean railSlot=free&&shift==null&&!inspect&&pilot&&!running&&mode!=3&&(patio==7||railReady&&!deckOut());
            rail.visible=railSlot&&!enginesOpen;
            plant.visible=free&&shift==null&&!inspect&&!leaking();
            plant.selected=enginesOpen;
            String plantLabel=enginesOpen?(railSlot?"返回":"返回驾驶"):"动力舱";
            if(!plant.getMessage().getString().equals(plantLabel))plant.setMessage(Component.literal(plantLabel));
            map.setWidth(railSlot?38:50);
            plant.setX(x+(railSlot?148:160));plant.setWidth(railSlot?41:77);
            leave.setX(x+(railSlot?260:242));leave.setWidth(railSlot?38:56);
            if(patio!=7)releaseUntil=0;
            boolean confirm=releaseUntil>net.minecraft.Util.getMillis();
            var drive=ShiftDisplay.currentDrive();
            String extend=drive!=null&&drive.slide.plan!=null&&drive.slide.plan.vertical()?drive.slide.plan.title():"展开滑舱";
            String caption=roomsMenu()&&!hasShiftDown()?"停驻布局":terraceReady&&!(patio==7&&hasShiftDown())?"展开"+wall():confirm?"确认原地固定":patio==7?"原地固定…":extend;
            if(!rail.getMessage().getString().equals(caption))rail.setMessage(Component.literal(caption));
            rail.accent=confirm?ALERT:FOAM;
            boolean pair=bridge!=0 && patio!=0;
            if (pair && !stowPatio.getMessage().getString().equals("收"+annex()))
                stowPatio.setMessage(Component.literal("收"+annex()));
            stowBridge.visible=stowPatio.visible=pair;
            stowBridge.active=stowPatio.active=pair && pilot && !deckBusy();
            brake.visible=!pair;
            String action=!free?"中止升降":shift!=null?shift.returning()?"正在复位":"取消变形":inspect?"返回驾驶":running?"制动驻停":patio==11?"中止翻舷":patio==8?railReturning()?"正在退回":"中止滑动":folding()?"折叠中":patio!=0?"收起"+annex():bridge==4?"伸缩中":
                bridge>0?"收回舷桥":design==Design.CUSTOM?"基地整备":"制动驻停";
            if (!brake.getMessage().getString().equals(action)) brake.setMessage(Component.literal(action));
            brake.accent=running||!free ? ALERT : GOLD;
            shownAction=dockAction();
            brake.active=inspect||!pair && pilot && shownAction>=0 && (shift==null||!shift.returning());
            map.visible=!model;
            for(var b:turns)b.visible=!model;
            for(var b:vertical)b.visible=!model&&mode>=2;
            if(!canDrive())desk.cancel();
            for(var b:turns)b.active=free&&!model&&pilot&&!deckOut();
            for(var b:vertical)b.active=free&&!model&&pilot&&!deckOut()&&(mode==2||mode==3);
            Brass.base(g,x,y,308,226);
            label(g,design==Design.CUSTOM?"基地驾驶台":design.title+"驾驶台",29,10,IVORY);
            boolean lifting=shift!=null&&shift.groundFlight();
            String state=shift!=null?(shift.returning()?"复位中":"变形中"):running?mode==0?"行驶中":mode==2?"飞行中":"航行中":"驻停";
            right(g,font,state+"    "+(sealed?"舱室密封":"舱室通风"),x+297,y+10,
                mode==3&&!sealed?ALERT:running?FOAM:GOLD);
            g.fill(x+10,y+24,x+298,y+64,INK);
            g.fill(x+77,y+30,x+78,y+58,EDGE);
            g.fill(x+229,y+30,x+230,y+58,EDGE);
            label(g,lifting?"升降  m/s":mode==0?"车速  m/s":"航速  m/s",16,30,MUTED);
            label(g,lifting?String.format(Locale.ROOT,"%+.1f",heave):String.format(Locale.ROOT,"%.2f",speed),16,44,FOAM);
            float ratio=lifting?Math.abs(heave)/1.2f:speed/Hull.Mode.values()[mode].speed;
            for(int i=0;i<10;i++)g.fill(x+16+i*5,y+56,x+20+i*5,y+58,
                ratio>i*.1f?FOAM:EDGE);
            tape(g,font,x+153,y+32,68,dt);
            String compass=degrees(heading)+(Float.isFinite(course)?"  →  "+degrees(course):"");
            label(g,compass,153-font.width(compass)/2,51,IVORY);
            label(g,"高度  Y",237,30,MUTED);
            label(g,String.format(Locale.ROOT,"%.1f",Cockpit.height),237,42,IVORY);
            if(Float.isFinite(altitude))label(g,"→ "+Math.round(altitude),237,52,GOLD);
            if(model){
                if(obstruction!=null&&shift==null)obstruction.panel(g,x,y,design,dt);
                else if(enginesOpen)room.draw(g,x,y,mx,my,dt,design);
                else ShiftDisplay.render(g,x,y,shift,design==Design.BELUGA,dt);
                super.render(g,mx,my,dt);
                return;
            }
            desk.render(g,x,y,mx,my,dt);
            String tip=patio==11?"让开舷侧  ·  锁定后才可通行":
                patio==10?"露台已开放  ·  回到固定甲板后再收起":
                patio==8?(railReturning()?"滑舱正沿原路退回  ·  请留在固定甲板":"请留在固定甲板  ·  中止后沿原路退回"):
                folding()?annex()+"正在变形，请等待锁定":
                pair && bridge!=4?annex()+"和舷桥已展开  ·  离港前分别收起":
                patio==7&&terraceReady?"滑舱落锁 · 可展开"+wall()+"  /  按住 Shift 可固定滑舱":
                patio==7?"滑舱已锁定  ·  收回前请清空滑道":
                patio==5?"折翼已锁定  ·  驾驶台按展开的逆序收回":
                patio==3 && bridge==0?"窗前书桌  ·  合成、制图、储物":
                patio==1 && bridge==0?"阳台已展开  ·  外排九宫格可合成物品":
                bridge==4?"舷桥正在伸缩，请等待锁定":bridge>0?"舷桥 "+bridge+" 格  ·  清空桥面，船主可空手右击桥座收回":
                !pilot?"仅部署者可以驾驶":
                design==Design.CUSTOM && mode==3 && !running?"浮航可自动上浮 · 机组受阻时先上升 3 格":
                !running&&railReady&&mode!=3?"驻泊可展开 · 站在固定甲板上，落锁后再走入":
                engines==0?"动力缺失，请补装机组并在基地整备":
                !running && design!=Design.CUSTOM && fix.track().isEmpty() && fix.unfinished().isEmpty()?
                    (mode==2?"先上升，再缓行":"点缓行出发")+"  ·  离开可走动，制动后停稳":
                !running && fix.shortApproach()?"清障后打开航图，预览靠泊再确认":
                !running && !fix.unfinished().isEmpty()?"航图保留了未走完的航点，载入后可重新规划":
                !running && !fix.track().isEmpty()?"手持普通书打开航图，可誊写本次航行手记":
                power.flags()!=0||design==Design.CUSTOM?power.display(Hull.Mode.values()[mode])+
                    (design==Design.CUSTOM&&!sealed?"  ·  潜航需密封":""):
                design==Design.AURORA?"从两侧舱门可通往观景甲板":"停稳后切换形态，驾驶员离开基地自动制动";
            for(int n=0;n<modes.length;n++)if(modes[n].isMouseOver(mx,my)){
                var form=Hull.Mode.values()[n];
                tip=!design.modes.contains(form)?"当前预设不支持这种形态":running?"请先制动停稳":
                    deckOut()?"请先收起停驻部件":n==mode&&design!=Design.AURORA?"查看变形机构 · 再点一次返回驾驶":switch(form){
                        case LAND -> mode==2?"平地上方 8 格内慢降，停稳后落轮":mode==3?"先浮航上浮，再到浅滩落轮":
                            mode==1?"靠近一格深的浅滩再落轮":"陆巡  ·  行驶中跟随地势";
                        case SEA -> mode==3?"自动上浮，到水面再换形  ·  制动可中止":"水面上方 32 格内减速入水  ·  接水后换形";
                        case AIR -> mode==1||mode==3?"水面展桨后自动升 3 格  ·  制动可中止":"先展桨，再点上升  ·  制动可悬停";
                        case DIVE -> "密封后在深水上方切换  ·  接水后按下降潜入";
                    };
            }
            if(survey.visible&&survey.isMouseOver(mx,my))tip="查看正前方五格  ·  基地可直接清理岩土";
            if(layout.isMouseOver(mx,my))tip=precise?"回到日常驾驶，保留当前挡位":"展开七挡、大角度转舵与升降微调";
            if(view.isMouseOver(mx,my))tip=scenic?"恢复仪表":"观景时只保留重要提醒";
            String progress = fix.progress(gear, heading, course);
            String aim=pilot&&!deckOut()?desk.hint(mx-x,my-y,precise):null;
            if(aim!=null&&fix.target()!=null)aim="接管航线  ·  "+aim;
            String msg=confirm?"解除定程，舱体留在当前位置。再次确认或等待取消。":leaking()?alarm():
                leg!=null?leg.label(Hull.Mode.values()[mode],Cockpit.height)+"  ·  "+(leg.lift(Hull.Mode.values()[mode])?
                    "升高后悬停":"到位转"+leg.target().title)+"，可中止":
                noticeTicks>0?notice:deckOut()?tip:aim!=null?aim:!progress.isEmpty()?progress:tip;
            g.fill(x+10,y+172,x+298,y+191,INK);
            label(g,fit(font,msg,274),16,178,mode==3&&!sealed?ALERT:GOLD);
            legs(g, x + 11, y + 192, 288, dt);
            super.render(g,mx,my,dt);
        }
    }
}
