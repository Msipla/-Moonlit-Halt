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
 BlockPos origin;
 void site(ServerPlayer p){
    var unit=Drive.aboard(p);
    if(Math.abs(p.getY()-69.929)>.1||unit==null||!unit.getBlockPos().equals(saved)||unit.bridge.out()||!unit.docked())throw new IllegalStateException("old berth "+p.position());
    check(unit.ownedBy(p)&&p.gameMode.getGameModeForPlayer()==GameType.SURVIVAL,"survival owner");
    var w=p.serverLevel();
    check(p.getInventory().getItem(4).getCount()==7&&p.getInventory().countItem(Items.TORCH)==7,"seven torches");
    check(w.getBlockState(new BlockPos(14,73,-13)).is(TORCH),"pier torch");
    var press=(PatternPress.Bed)w.getBlockEntity(saved.offset(-5,2,16));
    check(press.taught()&&!press.callsForParts()&&press.stowed()&&press.isEmpty(),"taught");
    origin=p.getRespawnPosition();
    check(unit.form()==Hull.Mode.SEA&&Whitecap.BRIDGE.sealed(w,saved),"initial sea and dry room");
    d=unit;k=saved;
 }
 static final BlockPos locker=new BlockPos(4,2,-12);
 volatile double height;
 volatile String locked="";volatile int age;
 void sample(ServerPlayer p){
    var w=p.serverLevel();var ship=VSGameUtilsKt.getLoadedShipManagingPos(w,k);
    if(ship==null){log("FAIL no ship");return;}
    var home=ship.getShipToWorld().transformPosition(new Vector3d(k.getX()+.5,k.getY()+.5,k.getZ()+.5));
    var local=ship.getWorldToShip().transformPosition(new Vector3d(p.getX(),p.getY(),p.getZ())).sub(k.getX(),k.getY(),k.getZ());
    var press=(PatternPress.Bed)w.getBlockEntity(k.offset(-5,2,16));
    var hand=p.getInventory();
    var state=ship.isStatic()?d.form().name():"moving";age=locked.equals(state)?age+1:1;locked=state;
    height=home.y;
    var desk=((ParlorDesk.Locker)w.getBlockEntity(k.offset(locker))).contents;
    log("locker "+w.getGameTime()+" "+desk.countItem(Items.TORCH)+" "+p.isUnderWater());
    log("trim "+w.getGameTime()+" "+tick+" "+d.form()+" "+ship.isStatic()+" "+home.x+" "+home.y+" "+home.z
       +" "+local.x+" "+local.y+" "+local.z+" "+(Drive.aboard(p)==d)+" "+p.isInWater()+" "+p.onGround()
       +" "+p.getHealth()+" "+Whitecap.BRIDGE.sealed(w,k)+" "+p.getAirSupply()+" "+hand.countItem(Items.TORCH)
       +" "+hand.countItem(Shuttle.RULE)+" "+press.taught()+" "+press.isEmpty()+" "+p.getY()+" "+Objects.equals(origin,p.getRespawnPosition()));
 }
 record Stop(double x,double z,String name){}
 Stop[] path={
    new Stop(.5,-17.29,"down"),new Stop(.5,-13.2,"aisle"),new Stop(3.51,-13.21,"locker"),
    new Stop(.5,-13.19,"turn"),new Stop(.5,-17.28,"up")
 };
 int next,walked,rest,finish;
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
 int order,elapsed;
 void perform(Minecraft c,String name,int t){
    c.player.getInventory().selected=8;
    if(name.equals("locker")){
       gaze(c,k.offset(locker),.47,.5,.015);
       if(t==166)click(c);
       if(t==144||t==87)swap(c,0,4);
       if(t==114)shoot(c,"stored");
       if(t==73)shoot(c,"taken");
       if(t==58&&c.screen!=null)c.screen.onClose();
       if(t<=47)gaze(c,k.offset(4,3,-15),.5,.4,.5);
       if(t==25)server(c,p->check(p.getInventory().countItem(Items.TORCH)==7,"seven back"));
    }else if(name.equals("down")||name.equals("up")){
       boolean down=name.equals("down");
       gaze(c,k.offset(0,2,-19),.5,.83,.51);
       if(t==125)click(c);
       if(t==96)shoot(c,name+"controls");
       if(t==80){
          if(c.screen==null){failed(c,"no panel");return;}
          if(elapsed==0){
             String action=order==0?"潜航":order==1?"精调":order==2?"降 10":"浮航";
             log("order "+order+" "+tick+" "+action+" "+locked);
             key(c,action);
          }
          if(++elapsed==30||elapsed==110)shoot(c,name+order+"-"+elapsed);
          if(elapsed%30==0)log("display "+tick+" "+Cockpit.mode+" "+Cockpit.running+" "+height+" "+Cockpit.notice);
          if(elapsed>620){failed(c,"timeout "+order+" "+locked+" "+height+" "+Cockpit.notice);return;}
          boolean settled=age>=45&&!Cockpit.running&&ShiftDisplay.approach()==null&&ShiftDisplay.current()==null;
          boolean done=switch(order){
              case 0 -> settled&&locked.equals("DIVE");
              case 1 -> elapsed>=20;
              case 2 -> settled&&locked.equals("DIVE")&&height<58.55;
              default -> settled&&locked.equals("SEA")&&height>68.3;
          };
          if(done){
             log("settled "+order+" "+tick+" "+locked+" "+height);
             shoot(c,"settled"+order);
             order++;elapsed=0;
          }
          if(order<(down?3:4))rest++;
       }
       if(t==60&&c.screen!=null)c.screen.onClose();
       if(t<55)gaze(c,k.offset(0,4,-21),.5,.08,.55);
       if(t==23)server(c,p->check(Drive.aboard(p)==d&&d.form()==(down?Hull.Mode.DIVE:Hull.Mode.SEA)&&Whitecap.BRIDGE.sealed(p.serverLevel(),k),"room "+name));
    }
    if(t==4)shoot(c,name);
 }
 void go(Minecraft c){
    if(next>=path.length){
       c.options.keyUp.setDown(false);if(++finish==56){log("done "+tick+" "+order);c.stop();}return;
    }
    var ship=VSGameUtilsKt.getLoadedShipManagingPos(c.level,k);
    if(ship==null){failed(c,"missing client ship");return;}
    Stop dest=path[next];
    var target=ship.getRenderTransform().getShipToWorld().transformPosition(new Vector3d(k.getX()+dest.x,k.getY()+2,k.getZ()+dest.z));
    var q=c.player.position();double dx=target.x-q.x,dz=target.z-q.z;
    if(rest>0){perform(c,dest.name,rest);if(--rest==0){next++;walked=0;}return;}
    if(Math.hypot(dx,dz)<.21){
       c.options.keyUp.setDown(false);
       rest=switch(dest.name){case "down","up"->151;case "locker"->195;default->21;};
       log("arrive "+tick+" "+dest.name+" "+q+" "+Cockpit.running);return;
    }
    c.player.setYRot((float)Math.toDegrees(-Math.atan2(dx,dz)));c.player.setXRot(12);
    c.options.keyUp.setDown(true);
    if(q.y<58.25||++walked>230)failed(c,"stuck "+dest.name+" "+q+" "+dx+" "+dz);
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
