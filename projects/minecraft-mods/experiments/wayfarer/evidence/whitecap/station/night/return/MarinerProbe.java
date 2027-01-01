package dev.mispla.wayfarer;
import java.util.*;import org.valkyrienskies.mod.common.VSGameUtilsKt;import org.joml.Vector3d;
import net.fabricmc.api.ClientModInitializer;import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.*;import net.minecraft.client.gui.screens.*;import net.minecraft.world.level.*;import net.minecraft.core.*;
import net.minecraft.server.level.*;import net.minecraft.world.*;import net.minecraft.world.level.block.*;import net.minecraft.world.level.block.state.*;import net.minecraft.world.item.*;
import net.minecraft.world.phys.*;import static net.minecraft.world.level.block.Blocks.*;import static dev.mispla.wayfarer.Wayfarer.*;
import org.valkyrienskies.core.api.ships.LoadedServerShip;
import net.minecraft.nbt.*;
import net.minecraft.world.level.levelgen.structure.templatesystem.*;
public class MarinerProbe implements ClientModInitializer{
 volatile int tick;int warm;boolean boot;
 volatile Drive d;volatile BlockPos k;
 static void log(String v){System.out.println("CHECK/ "+v);}
 void server(Minecraft c,java.util.function.Consumer<ServerPlayer> action){var id=c.player.getUUID();var srv=c.getSingleplayerServer();srv.execute(()->{try{action.accept(srv.getPlayerList().getPlayer(id));}catch(Throwable t){log("FAIL "+t);t.printStackTrace();}});}
 void check(boolean v,String label){log((v?"OK ":"FAIL ")+label);}
 void shot(Minecraft c,String name){Screenshot.grab(c.gameDirectory,name+".png",c.getMainRenderTarget(),m->log(m.getString()));}
 final String world=System.getenv("SCENE");
 public void onInitializeClient(){
    net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents.START.register(ctx->{if(tick>0)log("frame "+tick+" "+System.nanoTime());});
    net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.START_SERVER_TICK.register(s->log("start "+s.overworld().getGameTime()+" "+System.nanoTime()));
    net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(s->log("end "+s.overworld().getGameTime()+" "+System.nanoTime()));
    net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(s->{if(k!=null&&!s.getPlayerList().getPlayers().isEmpty()){var p=s.getPlayerList().getPlayers().get(0);sample(p);}});
    net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(srv->{
       if(warm>=125||srv.getPlayerList().getPlayers().isEmpty())return;
       var p=srv.getPlayerList().getPlayers().get(0);
       log("entry "+(++warm)+" "+p.position()+" "+p.onGround()+" "+(Drive.aboard(p)!=null)+" "+p.getDeltaMovement().y);
    });
    ClientTickEvents.END_CLIENT_TICK.register(this::run);net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents.GAME.register((msg,overlay)->log("notice "+tick+" "+msg.getString()));}
 void shoot(Minecraft c,String name){shot(c,world+"-"+name);}
 void aim(Minecraft c,double x,double y,double z){
  Vec3 v=c.player.getEyePosition();
  double dx=x-v.x,dy=y-v.y,dz=z-v.z;
  c.player.setYRot((float)Math.toDegrees(-Math.atan2(dx,dz)));
  c.player.setXRot((float)Math.toDegrees(-Math.atan2(dy,Math.hypot(dx,dz))));
 }
 void click(Minecraft c){
  if(c.hitResult instanceof BlockHitResult h && c.options.keyUse.matchesMouse(1)){
   log("RMB "+tick+" "+h.getBlockPos().toShortString()+" "+h.getDirection()+" held="+c.player.getMainHandItem());
   KeyMapping.click(com.mojang.blaze3d.platform.InputConstants.Type.MOUSE.getOrCreate(1));
  }else log("FAIL missed ray "+c.hitResult);
 }
 void gaze(Minecraft c,BlockPos seat,double x,double y,double z){
    var ship=VSGameUtilsKt.getLoadedShipManagingPos(c.level,k);
    if(ship==null)return;
    var point=ship.getRenderTransform().getShipToWorld().transformPosition(new Vector3d(seat.getX()+x,seat.getY()+y,seat.getZ()+z));
    aim(c,point.x,point.y,point.z);
 }
 static final BlockPos saved=new BlockPos(-28669952,119,12290048);
 static final BlockPos box=new BlockPos(12,70,-103),lamp=box.north(3);
 volatile int span;
 void site(ServerPlayer p){
    var w=p.serverLevel();
    var unit=(Drive)w.getBlockEntity(saved);
    if(unit==null||!unit.bridge.out()||!unit.docked()||!unit.ownedBy(p)||Drive.aboard(p)!=null
       ||Math.abs(p.getY()-70)>.01||p.gameMode.getGameModeForPlayer()!=GameType.SURVIVAL)
        throw new IllegalStateException("wrong berth "+p.position());
    var barrel=(Container)w.getBlockEntity(saved.offset(Whitecap.FREIGHT));
    if(!world.equals("Whitecap101")||barrel.countItem(Items.LANTERN)!=1||p.getOffhandItem().getCount()!=2||!p.getInventory().getItem(0).isEmpty()
       ||!w.getBlockState(lit).is(LANTERN)||!w.getBlockState(lit.above()).is(SPRUCE_PLANKS)
       ||!w.getBlockState(lit.east().south()).is(LADDER)||!w.isNight())
       throw new IllegalStateException("wrong pier or cargo");
    log("ready "+w.getGameTime()+" "+w.getDayTime());
    d=unit;k=saved;
 }
 static final BlockPos lit=new BlockPos(16,67,-92);
 void sample(ServerPlayer p){
    var w=p.serverLevel();
    var spot=w.getBlockState(lit);
    var stair=lit.east().south();
    log("tide "+w.getGameTime()+" "+w.getDayTime()+" "+p.getX()+" "+p.getY()+" "+p.getZ()+" "+p.getHealth()
        +" "+p.getAirSupply()+" "+p.isInWater()+" "+p.isUnderWater()+" "+p.onClimbable()
        +" "+spot.is(LANTERN)+" "+w.getBrightness(LightLayer.BLOCK,stair)+" "+w.getBrightness(LightLayer.BLOCK,stair.above())
        +" "+p.getInventory().getItem(0).getCount()+" "+p.getOffhandItem().is(Items.LANTERN)
        +" "+(d.docked()&&d.bridge.length==2)+" "+w.getBrightness(LightLayer.BLOCK,lit)
        +" "+(p.containerMenu instanceof net.minecraft.world.inventory.ChestMenu)
        +" "+w.getBlockState(box).getValue(BarrelBlock.OPEN));
    var shelf=(Container)w.getBlockEntity(k.offset(Whitecap.FREIGHT));
    var shore=(Container)w.getBlockEntity(box);
    log("pier "+w.getGameTime()+" "+(Drive.aboard(p)==d)+" "+p.onGround()+" "
       +w.getBlockState(lamp).getValue(BerthLamp.SIGNAL)+" "+shelf.countItem(Items.LANTERN)+" "+shore.countItem(Items.LANTERN)
       +" "+p.getOffhandItem().getCount()+" "+p.getInventory().countItem(Items.TORCH)+" "+p.containerMenu.getCarried().getCount());
 }
 record Stop(double x,double z,String name,int duration){}
 Stop[] path={
    new Stop(17.46,-92.59,"jetty",28),new Stop(16.48,-92.48,"edge",30),
    new Stop(16.48,-87.62,"dive",105),new Stop(17.48,-87.65,"turn",48),
    new Stop(17.48,-92.36,"climb",38),new Stop(17.46,-101.51,"hall",31),
    new Stop(13.49,-101.50,"deposit",212),new Stop(8.43,-101.51,"ship",34),
    new Stop(8.33,-104.53,"hold",132),new Stop(8.40,-101.51,"guard",20),
    new Stop(13.50,-101.50,"goods",110),new Stop(17.46,-101.51,"home",46)
 };
 void dropAtDesk(Minecraft c){
    var menu=c.player.containerMenu;
    if(!(menu instanceof net.minecraft.world.inventory.ChestMenu)||menu.slots.size()!=63
       ||!menu.getSlot(0).getItem().isEmpty()||!c.player.getOffhandItem().is(Items.LANTERN)
       ||c.player.getOffhandItem().getCount()!=2){failed(c,"wrong barrel or hand");return;}
    log("swap "+tick+" "+menu.getSlot(0).getItem()+" "+c.player.getOffhandItem());
    c.gameMode.handleInventoryMouseClick(menu.containerId,0,40,net.minecraft.world.inventory.ClickType.SWAP,c.player);
 }
 void perform(Minecraft c,String name,int t){
    var p=c.player;
    p.getInventory().selected=8;
    switch(name){
        case "hold","goods","deposit" -> {
            if(name.equals("hold"))gaze(c,k.offset(Whitecap.FREIGHT),.43,.6,.28);
            else aim(c,12.53,70.63,-102.25);
            if(name.equals("deposit")){
                if(t==191)click(c);
                if(t==161)dropAtDesk(c);
                if(t==95)shoot(c,"depositopen");
                if(t==69&&c.screen!=null)c.screen.onClose();
            }else{
                if(t==93)click(c);
                if(t==47)shoot(c,name+"open");
                if(t==23&&c.screen!=null)c.screen.onClose();
            }
        }
        case "ship" -> {
            aim(c,3.4,71,-111);
            if(t==18)server(c,p1->check(Drive.aboard(p1)==d,"aboard"));
        }
        case "guard" -> aim(c,14.56,70.75,-101.45);
        case "hall","home" -> {
            aim(c,17.46,70.10,-94.50);
            if(t==12)server(c,p1->check(Drive.aboard(p1)==null&&p1.getY()>=69.99,"ashore"));
        }
        case "jetty","edge","climb" -> aim(c,16.52,68.20,-90.9);
        case "dive" -> {
            aim(c,17.46,68.03,-91.36);
            if(t==102)c.options.hideGui=true;
            if(t==21)c.options.hideGui=false;
            if(t==98||t==92||t==84||t==79||t==74||t==63||t==52)shoot(c,"under"+t);
            c.options.keyJump.setDown(t<76||p.getY()<65.4);
            c.options.keyShift.setDown(t>=76&&p.getY()>66.45);
        }
        case "turn" -> {
            c.options.keyJump.setDown(true);
            aim(c,17.56,69.92,-93.23);
            if(t==45)c.options.hideGui=true;
            if(t==28||t==37||t==22)shoot(c,"sea"+t);
            if(t==12)c.options.hideGui=false;
        }
    }
    if(t==6)shoot(c,name);
 }
 int next,walked,rest,finish;
 void failed(Minecraft c,String s){
    log("FAIL "+s);
    c.options.keyUp.setDown(false);
    c.options.keyShift.setDown(false);c.options.keyJump.setDown(false);shoot(c,"stop");
    next=path.length;rest=1;
 }
 void go(Minecraft c){
    if(next>=path.length){
       c.options.keyUp.setDown(false);
       if(++finish==36){log("done "+tick);c.stop();}
       return;
    }
    var dest=path[next];
    var q=c.player.position();double dx=dest.x-q.x,dz=dest.z-q.z;
    if(rest>0){perform(c,dest.name,rest);if(--rest==0){next++;walked=0;}return;}
    c.options.keyShift.setDown(false);
    c.options.keyJump.setDown((next==3||next==4)&&q.y<68.25&&!c.player.onClimbable());
    if(next==4&&walked%9==0)shoot(c,"approach"+walked);
    if(Math.hypot(dx,dz)<.21){
       c.options.keyUp.setDown(false);
       rest=dest.duration;
       log("arrive "+tick+" "+dest.name+" "+q+" "+Cockpit.running);return;
    }
    c.player.setYRot((float)Math.toDegrees(-Math.atan2(dx,dz)));c.player.setXRot(12);
    c.options.keyUp.setDown(true);
    if(q.y<(next>=6?69.3:64.5)||++walked>130||c.player.getAirSupply()<150)failed(c,"stuck "+dest.name+" "+q+" "+dx+" "+dz);
 }
 void run(Minecraft c){
    if(c.getOverlay()!=null)return;
    if(!boot&&c.screen instanceof TitleScreen){boot=true;c.createWorldOpenFlows().loadLevel(c.screen,world);return;}
    if(c.player==null||c.level==null||c.screen instanceof ReceivingLevelScreen)return;
    tick++;
    if(tick==1)log("renderer "+com.mojang.blaze3d.platform.GlUtil.getRenderer());
    if(tick<=105)log("arrival "+tick+" "+c.player.position()+" "+c.player.onGround()+" "+c.player.getDeltaMovement().y);
    if(tick==109)server(c,this::site);
    if(tick<=134)return;
    if(k==null){if(tick>230)c.stop();return;}
    if(c.player.getAirSupply()<140||c.player.getHealth()<20){log("FAIL health");c.stop();return;}
    if(tick>163)go(c);
    if(tick>2700)c.stop();
 }
}
