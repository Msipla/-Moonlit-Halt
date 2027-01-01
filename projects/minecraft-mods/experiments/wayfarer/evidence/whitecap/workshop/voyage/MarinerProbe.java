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
 void site(ServerPlayer p){
    var unit=Drive.aboard(p);
    if(unit==null||!unit.getBlockPos().equals(saved)||unit.bridge.out()||!unit.docked())throw new IllegalStateException("old berth "+p.position());
    check(unit.ownedBy(p)&&p.gameMode.getGameModeForPlayer()==GameType.SURVIVAL,"survival owner");
    check(p.getInventory().countItem(Items.COOKED_SALMON)==1&&p.getInventory().countItem(Items.GLOW_BERRIES)==1,"supper");
    check(((Container)p.serverLevel().getBlockEntity(saved.offset(plate))).countItem(Items.COOKED_SALMON)==1,"served");
    var w=p.serverLevel();
    check(p.getInventory().getItem(2).isEmpty()&&p.getInventory().countItem(Items.LANTERN)==1,"spare slot");
    check(w.getBlockState(new BlockPos(12,71,-15)).is(LANTERN),"lamp on pier");
    var press=(PatternPress.Bed)w.getBlockEntity(saved.offset(-5,2,16));
    check(press.taught()&&press.callsForParts()&&press.stowed()&&press.isEmpty(),"taught");
    d=unit;k=saved;
 }
 void sample(ServerPlayer p){
    var w=p.serverLevel();
    var ship=VSGameUtilsKt.getLoadedShipManagingPos(w,k);
    if(ship==null){log("FAIL missing ship");return;}
    var center=ship.getTransform().getPositionInWorld();
    var local=ship.getWorldToShip().transformPosition(new Vector3d(p.getX(),p.getY(),p.getZ())).sub(k.getX(),k.getY(),k.getZ());
    var tray=(Container)w.getBlockEntity(k.offset(plate));
    var hand=p.getInventory();
    if(d.cruising())moving++;
    var bin=(Container)w.getBlockEntity(k.offset(-6,2,16));
    var press=(PatternPress.Bed)w.getBlockEntity(k.offset(-5,2,16));
    log("hold "+w.getGameTime()+" "+hand.countItem(Items.LANTERN)+" "+bin.countItem(Items.LANTERN)
       +" "+press.callsForParts()+" "+press.taught()+" "+press.paused()+" "+press.stowed()+" "+p.isInWater()+" "+p.onGround());
    log("sea "+w.getGameTime()+" "+tick+" "+center.x()+" "+center.y()+" "+center.z()+" "+ship.getVelocity().length()
       +" "+local.x+" "+local.y+" "+local.z+" "+(Drive.aboard(p)==d)+" "+p.getHealth()+" "+d.cruising()+" "+ship.isStatic()
       +" "+d.bridge.length+" "+d.bridge.moving()+" "+hand.countItem(Items.GLOW_BERRIES)+" "+hand.countItem(Items.COOKED_SALMON)
       +" "+tray.countItem(Items.COOKED_SALMON)+" "+p.getX()+" "+p.getY()+" "+p.getZ());
 }
 record Stop(double x,double z,String name){}
 Stop[] path={
    new Stop(7.51,14.51,"freight"),new Stop(5.45,14.51,"passage"),new Stop(5.45,9.52,"ovenDoor"),
    new Stop(3.43,9.52,"dining"),new Stop(3.47,1.55,"galley"),new Stop(.5,1.45,"aisle"),
    new Stop(.5,-9.45,"door"),new Stop(.5,-17,"depart"),
    new Stop(.5,-5.5,"away"),new Stop(.5,1.45,"walk"),new Stop(3.46,1.45,"cross"),
    new Stop(3.46,7.46,"oven"),new Stop(2.34,7.45,"meal"),new Stop(3.46,7.46,"back"),
    new Stop(3.46,1.45,"mid"),new Stop(.5,1.45,"port"),new Stop(.5,-17,"return"),
    new Stop(.5,-5.48,"in"),new Stop(.5,1.46,"through"),new Stop(3.46,1.47,"turn"),
    new Stop(3.46,9.45,"counter"),new Stop(5.46,9.45,"pass"),new Stop(5.46,14.5,"aft"),
    new Stop(-4.50,14.48,"beam"),new Stop(-4.50,14.89,"spares"),new Stop(-4.50,13.54,"out"),
    new Stop(7.52,13.57,"cargo"),new Stop(7.53,17.5,"landing"),
    new Stop(11.42,17.5,"lip"),new Stop(12.61,17.5,"ashore"),new Stop(14.50,17.5,"awning"),
    new Stop(11.45,17.5,"tread"),new Stop(7.55,17.5,"retract")
 };
 int next,walked,rest,finish;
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
        else if(c.screen instanceof Chart)press(c,c.screen.width/2-154+5+96,c.screen.height/2-113+19+96-88);
        else log("FAIL chart");
    }
    if(t==62)shoot(c,home?"homeMap":"outMap");
    if(t==53)key(c,home?"沿航点返航":"开始直航");
    if(!home&&t==39){
       log("ready "+tick+" "+Cockpit.running+" "+Cockpit.notice);
       shoot(c,"latch");
    }
    if(!home&&t==32&&!Cockpit.running&&c.screen instanceof Chart)key(c,"开始直航");
    if(t==18&&c.screen instanceof Chart)c.screen.onClose();
    if(t==13&&c.screen!=null)c.screen.onClose();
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
 void swap(Minecraft c,int slot,int bar){
    var menu=c.player.containerMenu;
    if(bar<0||!(menu instanceof net.minecraft.world.inventory.ChestMenu||menu instanceof net.minecraft.world.inventory.HopperMenu||menu instanceof net.minecraft.world.inventory.SmokerMenu)){
      log("FAIL inventory "+menu+" "+bar);return;
    }
    log("swap "+tick+" "+slot+" "+bar+" "+menu.getSlot(slot).getItem()+" "+c.player.getInventory().getItem(bar));
    c.gameMode.handleInventoryMouseClick(menu.containerId,slot,bar,net.minecraft.world.inventory.ClickType.SWAP,c.player);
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
    }else if(name.equals("meal")){
       c.player.getInventory().selected=8;gaze(c,k.offset(plate),.62,.642,.83);
       if(t==78||t==41)click(c);
       if(t==56)shoot(c,"taken");
       if(t==12)shoot(c,"served");
    }else if(name.equals("spares")){
       c.player.getInventory().selected=8;gaze(c,k.offset(-6,2,16),.5,.5,.02);
       if(t==109)click(c);
       if(t==88||t==46)swap(c,0,2);
       if(t==70)shoot(c,"underway");
       if(t==31&&c.screen!=null)c.screen.onClose();
       if(t==20)server(c,p->check(p.getInventory().countItem(Items.LANTERN)==1&&((Container)p.serverLevel().getBlockEntity(k.offset(-6,2,16))).countItem(Items.LANTERN)==1,"spare restored"));
    }else if(name.equals("retract")){
       c.player.getInventory().selected=8;gaze(c,k.offset(Whitecap.LANDING),.48,.92,.5);
       if(t==65)click(c);
       if(t==12)server(c,p->check(!d.bridge.out()&&d.docked()&&Drive.aboard(p)==d&&p.serverLevel().getBlockState(new BlockPos(12,71,-15)).is(LANTERN),"returned with quay light"));
    }else if(name.equals("landing")){
       c.player.getInventory().selected=8;gaze(c,k.offset(Whitecap.LANDING),.48,.92,.5);
       if(t==128&&Cockpit.running){
          if(walked%170==0)shoot(c,"coast"+walked);
          if(++walked>1900)failed(c,"return timeout");
          else rest++;
          return;
       }
       if(t==97)click(c);
       if(t==55)shoot(c,"berth");
       if(t==30)server(c,p->check(d.bridge.length==2&&!d.bridge.moving(),"bridge relocked"));
    }
    if(t==4)shoot(c,name);
 }
 void go(Minecraft c){
    if(next>=path.length){
       c.options.keyUp.setDown(false);if(++finish==56){log("done "+tick+" "+moving);c.stop();}return;
    }
    var ship=VSGameUtilsKt.getLoadedShipManagingPos(c.level,k);
    if(ship==null){failed(c,"missing client ship");return;}
    Stop dest=path[next];
    var target=ship.getRenderTransform().getShipToWorld().transformPosition(new Vector3d(k.getX()+dest.x,k.getY()+2,k.getZ()+dest.z));
    var q=c.player.position();double dx=target.x-q.x,dz=target.z-q.z;
    if(rest>0){perform(c,dest.name,rest);if(--rest==0){next++;walked=0;}return;}
    if(Math.hypot(dx,dz)<.21){
       c.options.keyUp.setDown(false);
       rest=switch(dest.name){case "depart","return"->160;case "meal"->104;case "landing","spares"->128;case "retract"->92;case "ashore","tread","lip","awning"->26;case "door"->42;default->6;};
       log("arrive "+tick+" "+dest.name+" "+q+" "+Cockpit.running);return;
    }
    c.player.setYRot((float)Math.toDegrees(-Math.atan2(dx,dz)));c.player.setXRot(12);
    c.options.keyUp.setDown(true);
    if(q.y<69.25||++walked>230)failed(c,"stuck "+dest.name+" "+q+" "+dx+" "+dz);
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
