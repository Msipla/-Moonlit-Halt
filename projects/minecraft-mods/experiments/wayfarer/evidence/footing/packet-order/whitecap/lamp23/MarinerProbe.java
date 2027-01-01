package dev.mispla.wayfarer;
import java.util.*;import org.valkyrienskies.mod.common.VSGameUtilsKt;import org.joml.Vector3d;
import net.fabricmc.api.ClientModInitializer;import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.*;import net.minecraft.client.gui.screens.*;import net.minecraft.world.level.*;import net.minecraft.core.*;
import net.minecraft.server.level.*;import net.minecraft.world.*;import net.minecraft.world.level.block.*;import net.minecraft.world.level.block.state.*;import net.minecraft.world.item.*;
import net.minecraft.world.phys.*;import static net.minecraft.world.level.block.Blocks.*;import static dev.mispla.wayfarer.Wayfarer.*;
import org.valkyrienskies.core.api.ships.LoadedServerShip;
public class MarinerProbe implements ClientModInitializer{
 volatile int tick;int warm;boolean boot;
 volatile Drive d;volatile BlockPos k;
 static void log(String v){System.out.println("CHECK/ "+v);}
 void server(Minecraft c,java.util.function.Consumer<ServerPlayer> action){var id=c.player.getUUID();var srv=c.getSingleplayerServer();srv.execute(()->{try{action.accept(srv.getPlayerList().getPlayer(id));}catch(Throwable t){log("FAIL "+t);t.printStackTrace();}});}
 void check(boolean v,String label){log((v?"OK ":"FAIL ")+label);}
 void shot(Minecraft c,String name){Screenshot.grab(c.gameDirectory,name+".png",c.getMainRenderTarget(),m->log(m.getString()));}
 final String world=System.getenv("SCENE");
 public void onInitializeClient(){
    ContactTrace.listen(this);
    net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents.START.register(ctx->{if(tick>0)log("frame "+tick+" "+System.nanoTime());});
    net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.START_SERVER_TICK.register(s->log("start "+s.overworld().getGameTime()+" "+System.nanoTime()));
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
 void press(Minecraft c,int x,int y){if(c.screen==null){log("FAIL no screen at "+tick);return;}var screen=c.screen; boolean ok=screen.mouseClicked(x,y,0);log("press "+x+" "+y+" "+screen.getTitle().getString()+" "+ok);if(c.screen==screen)screen.mouseReleased(x,y,0);}
 void key(Minecraft c,String name){if(c.screen!=null)for(var widget:c.screen.children())if(widget instanceof net.minecraft.client.gui.components.AbstractWidget a&&a.getMessage().getString().equals(name)){press(c,a.getX()+a.getWidth()/2,a.getY()+a.getHeight()/2);return;}log("FAIL Missing "+name+" screen "+c.screen);}
 static final BlockPos helm = new BlockPos(0,2,-19), plate = new BlockPos(1,2,6);
 volatile int moving;
 static final BlockPos box=new BlockPos(12,70,-103),lamp=box.north(3);
 volatile int span;
 void site(ServerPlayer p){
    var w=p.serverLevel();
    var unit=(Drive)w.getBlockEntity(saved);
    if(unit==null||unit.bridge.out()||!unit.docked()||!unit.ownedBy(p)||Drive.aboard(p)!=unit
       ||Math.abs(p.getY()-69.92)>.01||p.gameMode.getGameModeForPlayer()!=GameType.SURVIVAL)
        throw new IllegalStateException("wrong berth "+p.position());
    var rack=(Container)w.getBlockEntity(box);
    var hand=p.getInventory();
    if(!hand.getItem(2).is(Shuttle.RULE)||!hand.getItem(0).isEmpty()||!p.getOffhandItem().is(Items.LANTERN)
       ||rack.countItem(Items.LANTERN)!=1||!w.getBlockState(box.east(2).above(3)).is(LANTERN)
       ||((Container)w.getBlockEntity(saved.offset(Whitecap.FREIGHT))).countItem(Items.LANTERN)!=1)
        throw new IllegalStateException("not stocked");
    for(int dx:new int[]{1,3}){
       var bed=(PatternPress.Bed)w.getBlockEntity(box.east(dx));
       if(!bed.taught()||!bed.callsForParts()||bed.paused())throw new IllegalStateException("offline press "+dx);
    }
    log("ready "+w.getGameTime()+" "+w.getDayTime());
    d=unit;k=saved;
 }
 void sample(ServerPlayer p){
    var w=p.serverLevel();
    var ship=VSGameUtilsKt.getLoadedShipManagingPos(w,k);
    if(ship==null){log("FAIL missing ship");return;}
    var center=ship.getTransform().getPositionInWorld();
    var local=ship.getWorldToShip().transformPosition(new Vector3d(p.getX(),p.getY(),p.getZ())).sub(k.getX(),k.getY(),k.getZ());
    var freight=(Container)w.getBlockEntity(k.offset(Whitecap.FREIGHT));
    var hand=p.getInventory();
    var rack=w.getChunkSource().getChunkNow(box.getX()>>4,box.getZ()>>4)!=null &&
            w.getBlockEntity(box) instanceof Container bin ? bin:null;
    log("lamps "+w.getGameTime()+" "+(rack==null?-1:rack.countItem(Items.LANTERN))+" "+freight.countItem(Items.LANTERN)
       +" "+hand.getItem(0).is(Items.LANTERN)+" "+p.getOffhandItem().is(Items.LANTERN)
       +" "+(p.containerMenu instanceof net.minecraft.world.inventory.ChestMenu)+" "+p.containerMenu.getCarried().getCount()
       +" "+d.docked()+" "+ship.isStatic()+" "+hand.countItem(Items.LANTERN));
    if(d.cruising())moving++;
    log("sea "+w.getGameTime()+" "+tick+" "+center.x()+" "+center.y()+" "+center.z()+" "+ship.getVelocity().length()
       +" "+local.x+" "+local.y+" "+local.z+" "+(Drive.aboard(p)==d)+" "+p.getHealth()+" "+d.cruising()+" "+ship.isStatic()
       +" "+d.bridge.length+" "+d.bridge.moving()+" "+hand.countItem(Items.GLOW_BERRIES)+" "+hand.countItem(Items.COOKED_SALMON)
       +" "+freight.countItem(Items.LANTERN)+" "+p.getX()+" "+p.getY()+" "+p.getZ());
 }
 record Stop(double x,double z,String name){}
 Stop[] path={
    new Stop(7.52,17.50,"start"),new Stop(7.52,14.50,"fore"),new Stop(5.46,14.5,"passage"),
    new Stop(5.46,9.46,"doorstep"),new Stop(3.46,9.46,"dining"),new Stop(3.46,1.46,"galley"),
    new Stop(.5,1.45,"aisle"),new Stop(.5,-9.45,"door"),new Stop(.5,-17,"depart"),
    new Stop(.5,-5.5,"away"),new Stop(.5,1.45,"walk"),new Stop(3.46,1.45,"cross"),
    new Stop(3.46,9.45,"counter"),new Stop(5.46,9.45,"pass"),new Stop(5.46,14.5,"aft"),
    new Stop(7.52,14.5,"cargo"),new Stop(8.55,14.49,"use"),
    new Stop(7.52,14.50,"upper"),new Stop(5.46,14.50,"back"),new Stop(5.46,9.45,"inside"),
    new Stop(3.46,9.45,"desk"),new Stop(3.46,1.45,"mid"),new Stop(.5,1.45,"port"),new Stop(.5,-17,"return"),
    new Stop(.5,-5.48,"in"),new Stop(.5,1.46,"through"),new Stop(3.46,1.47,"turn"),
    new Stop(3.46,9.45,"table"),new Stop(5.46,9.45,"east"),new Stop(5.46,14.5,"pass2"),
    new Stop(7.52,14.5,"hold"),new Stop(8.55,14.49,"land")
 };
 volatile int next;
 int walked,rest,finish;
 boolean started;
 void chart(Minecraft c,boolean home,int t){
    c.player.getInventory().selected=8;
    if(t>130)gaze(c,k.offset(helm),.5,.65,.52);
    if(t==142)click(c);
    if(t==118)shoot(c,home?"helm2":"helm");
    if(t==109)key(c,"航图");
    if(t==79){
        var f=Cockpit.fix;log("nav "+tick+" "+f.x()+" "+f.z()+" "+f.track());
        if(home)key(c,"预览返航");
        else if(c.screen instanceof Chart)press(c,c.screen.width/2-154+5+96,c.screen.height/2-113+19+96+78);
        else log("FAIL chart");
    }
    if(t==62)shoot(c,home?"homeMap":"outMap");
    if(t==53)key(c,home?"沿航点返航":"开始直航");
    if(t==30&&c.screen instanceof Chart)c.screen.onClose();
    if(t==22&&c.screen!=null)c.screen.onClose();
    if(t==4){
       started=Cockpit.running;
       check(started,"started "+(home?"return":"out")+" "+tick+" "+Cockpit.fix.target());
       if(!started)failed(c,"no motion");
    }
 }
 void failed(Minecraft c,String s){
    log("FAIL "+s);
    c.options.keyUp.setDown(false);
    shoot(c,"stop");
    next=path.length;rest=1;
 }
 void perform(Minecraft c,String name,int t){
    if(name.equals("door")){
       c.player.getInventory().selected=8;gaze(c,k.offset(0,2,-11),.5,.74,.5);
       if(t==30)click(c);
    }else if(name.equals("depart")||name.equals("return")){
       if(name.equals("return")&&t==160&&Cockpit.running){
          if(++walked>1600)failed(c,"outbound timeout");
          else rest++;
          return;
       }
       chart(c,name.equals("return"),t);
    }else if(name.equals("use")||name.equals("land")){
       c.player.getInventory().selected=8;
       gaze(c,k.offset(Whitecap.FREIGHT),.43,.6,.28);
       if(name.equals("use")){
          if(t==114){check(Cockpit.running,"open underway");click(c);}
          if(t==89)swap(c,0,0);
          if(t==68)shoot(c,"lift");
          if(t==48&&c.screen!=null)c.screen.onClose();
          if(t==19)server(c,p->check(d.cruising() && p.getInventory().getItem(0).is(Items.LANTERN) &&
             ((Container)p.serverLevel().getBlockEntity(k.offset(Whitecap.FREIGHT))).countItem(Items.LANTERN)==0,
             "underway empty"));
       }else{
          if(t==246&&Cockpit.running){
             if(++walked>1900)failed(c,"unable to settle");else rest++;
             return;
          }
          if(t==115)click(c);
          if(t==72)shoot(c,"restock");
          if(t==47&&c.screen!=null)c.screen.onClose();
          if(t==21)server(c,p->check(p.serverLevel().getChunkSource().getChunkNow(box.getX()>>4,box.getZ()>>4)!=null && d.docked()&&p.getInventory().getItem(0).is(Items.LANTERN)
             &&p.getOffhandItem().is(Items.LANTERN)
             &&((Container)p.serverLevel().getBlockEntity(k.offset(Whitecap.FREIGHT))).countItem(Items.LANTERN)==1
             &&((Container)p.serverLevel().getBlockEntity(box)).countItem(Items.LANTERN)==0,"docked restock"));
       }
    }
    if(t==4)shoot(c,name);
 }
 void swap(Minecraft c,int slot,int bar){
    var menu=c.player.containerMenu;
    if(bar<0||!(menu instanceof net.minecraft.world.inventory.ChestMenu||menu instanceof net.minecraft.world.inventory.HopperMenu||menu instanceof net.minecraft.world.inventory.SmokerMenu)){
      log("FAIL inventory "+menu+" "+bar);return;
    }
    log("swap "+tick+" "+slot+" "+bar+" "+menu.getSlot(slot).getItem()+" "+c.player.getInventory().getItem(bar));
    c.gameMode.handleInventoryMouseClick(menu.containerId,slot,bar,net.minecraft.world.inventory.ClickType.SWAP,c.player);
 }
 void go(Minecraft c){
    if(next>=path.length){
       c.options.keyUp.setDown(false);if(++finish==56){log("done "+tick+" "+moving);c.stop();}return;
    }
    var ship=VSGameUtilsKt.getLoadedShipManagingPos(c.level,k);
    if(ship==null){failed(c,"missing client ship");return;}
    Stop dest=path[next];
    if(rest==0 && (dest.name.equals("away") || dest.name.equals("in")) && walked==5){
       log("leap "+tick+" "+dest.name+" "+Cockpit.running+" "+c.player.onGround());
       c.options.keyJump.setDown(true);
    }else c.options.keyJump.setDown(false);
    var target=ship.getRenderTransform().getShipToWorld().transformPosition(new Vector3d(k.getX()+dest.x,k.getY()+2,k.getZ()+dest.z));
    var q=c.player.position();double dx=target.x-q.x,dz=target.z-q.z;
    if(rest>0){perform(c,dest.name,rest);if(--rest==0){next++;walked=0;}return;}
    if(Math.hypot(dx,dz)<.21){
       c.options.keyUp.setDown(false);
       rest=switch(dest.name){case "depart","return"->160;case "use"->130;case "land"->246;case "door"->42;default->6;};
       log("arrive "+tick+" "+dest.name+" "+q+" "+Cockpit.running);return;
    }
    c.player.setYRot((float)Math.toDegrees(-Math.atan2(dx,dz)));c.player.setXRot(12);
    c.options.keyUp.setDown(true);
    if(++walked>230)failed(c,"stuck "+dest.name+" "+q+" "+dx+" "+dz);
 }
 void run(Minecraft c){
    if(c.getOverlay()!=null)return;
    if(!boot&&c.screen instanceof TitleScreen){boot=true;c.createWorldOpenFlows().loadLevel(c.screen,world);return;}
    if(c.player==null||c.level==null||c.screen instanceof ReceivingLevelScreen)return;
    tick++;
    if(tick<=105)log("arrival "+tick+" "+c.player.position()+" "+c.player.onGround()+" "+c.player.getDeltaMovement().y);
    if(tick==109)server(c,this::site);
    if(tick<=134)return;
    if(k==null){if(tick>182)c.stop();return;}
    if(tick>163)go(c);
    if(tick>4670)c.stop();
 }
}
