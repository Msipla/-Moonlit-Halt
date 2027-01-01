package dev.mispla.wayfarer;
import java.util.*;import org.valkyrienskies.mod.common.VSGameUtilsKt;import org.joml.Vector3d;
import net.fabricmc.api.ClientModInitializer;import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.*;import net.minecraft.client.gui.screens.*;import net.minecraft.world.level.*;import net.minecraft.core.*;
import net.minecraft.server.level.*;import net.minecraft.world.*;import net.minecraft.world.level.block.*;import net.minecraft.world.level.block.state.*;import net.minecraft.world.item.*;
import net.minecraft.world.phys.*;import static net.minecraft.world.level.block.Blocks.*;import static dev.mispla.wayfarer.Wayfarer.*;
import org.valkyrienskies.core.api.ships.LoadedServerShip;
public class MarinerProbe implements ClientModInitializer{
 int tick,warm,grace;boolean boot;
 volatile Drive d;volatile BlockPos k;
 static void log(String v){System.out.println("CHECK/ "+v);}
 void server(Minecraft c,java.util.function.Consumer<ServerPlayer> action){var id=c.player.getUUID();var srv=c.getSingleplayerServer();srv.execute(()->{try{action.accept(srv.getPlayerList().getPlayer(id));}catch(Throwable t){log("FAIL "+t);t.printStackTrace();}});}
 void check(boolean v,String label){log((v?"OK ":"FAIL ")+label);}
 void shot(Minecraft c,String name){Screenshot.grab(c.gameDirectory,name+".png",c.getMainRenderTarget(),m->log(m.getString()));}
 net.minecraft.world.entity.item.ItemEntity cam;
 void view(Minecraft c,double x,double y,double z,double tx,double ty,double tz){
  if(cam==null)cam=new net.minecraft.world.entity.item.ItemEntity(c.level,0,0,0,new ItemStack(Items.CLOCK));double dx=tx-x,dy=ty-y,dz=tz-z;
  float a=(float)Math.toDegrees(-Math.atan2(dx,dz)),b=(float)Math.toDegrees(-Math.atan2(dy,Math.hypot(dx,dz)));
  cam.moveTo(x,y-cam.getEyeHeight(),z,a,b);cam.setYRot(a);cam.setXRot(b);cam.setOldPosAndRot();if(c.getCameraEntity()!=cam)c.setCameraEntity(cam);cam.setYRot(a);cam.setXRot(b);c.options.hideGui=true;}
 final String world=System.getenv("SCENE");
 public void onInitializeClient(){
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
 void site(ServerPlayer p){
    var unit=Drive.aboard(p);
    if(unit==null||!unit.getBlockPos().equals(saved)||unit.bridge.out()||!unit.docked())throw new IllegalStateException("old berth "+p.position());
    check(unit.ownedBy(p)&&p.gameMode.getGameModeForPlayer()==GameType.SURVIVAL,"survival owner");
    check(p.getInventory().countItem(Items.COOKED_SALMON)==1&&p.getInventory().countItem(Items.GLOW_BERRIES)==1,"supper");
    check(((Container)p.serverLevel().getBlockEntity(saved.offset(1,2,6))).countItem(Items.COOKED_SALMON)==1,"served");
    var w=p.serverLevel();var box=(Container)w.getBlockEntity(rack);
    var bed=(PatternPress.Bed)w.getBlockEntity(saved.offset(desk));
    if(!bed.taught()||bed.callsForParts()||!bed.isEmpty()||!w.getBlockState(rack.above()).is(LANTERN)
       ||!box.getItem(1).isEmpty()||!box.getItem(2).isEmpty())throw new IllegalStateException("wrong station");
    check(p.getInventory().countItem(Items.LANTERN)==1&&box.getItem(0).is(Items.BREAD),"original stock");
    box.setItem(1,new ItemStack(Items.IRON_NUGGET,8));box.setItem(2,new ItemStack(Items.TORCH));box.setChanged();
    d=unit;k=saved;
 }
 static final BlockPos rack=new BlockPos(12,70,-15),desk=new BlockPos(-5,2,16);
 String last="";
 void sample(ServerPlayer p,int t){
    var w=p.serverLevel();var a=k.offset(desk);
    var hand=p.getInventory();var dock=(Container)w.getBlockEntity(rack);
    var tray=(Container)w.getBlockEntity(k.offset(1,2,6));
    log("walk "+t+" "+w.getGameTime()+" "+p.getX()+" "+p.getY()+" "+p.getZ()+" "+p.onGround()+" "+(Drive.aboard(p)==d)+" "+d.bridge.length+" "+d.bridge.moving()+" "+hand.countItem(Items.COOKED_SALMON)+" "+tray.countItem(Items.COOKED_SALMON)+" "+hand.countItem(Items.GLOW_BERRIES)+" "+dock.getItem(0).getHoverName().getString());
    if(!(w.getBlockEntity(a) instanceof PatternPress.Bed bed)||!(w.getBlockEntity(a.east()) instanceof Carousel.Wheel wheel)||!(w.getBlockEntity(a.west()) instanceof Container out))return;
    StringBuilder r=new StringBuilder();
    for(Container box:List.of(dock,hand,wheel,bed,out)){
       r.append(' ').append(box.countItem(Items.IRON_NUGGET)).append('/').append(box.countItem(Items.TORCH)).append('/').append(box.countItem(Items.LANTERN));
    }
    boolean lit=w.getBlockState(rack.above()).is(LANTERN);
    String s=r+" "+wheel.front()+" "+wheel.target()+" "+bed.stowed()+" "+bed.taught()+" "+bed.callsForParts()+" "+lit;
    if(!last.equals(s)){
       log("stock "+t+" "+w.getGameTime()+s);
       last=s;
    }
 }
 record Stop(double x,double z,String name){}
 Stop[] path={
    new Stop(7.52,-13.5,"open"),new Stop(12.56,-13.5,"stock"),new Stop(7.52,-13.5,"fold"),
    new Stop(7.52,-17.48,"in"),new Stop(-4.5,-17.48,"across"),new Stop(-4.5,-16.16,"press"),
    new Stop(-4.5,-17.48,"home"),new Stop(7.52,-17.48,"out"),new Stop(7.52,-13.5,"back")
 };
 int next,walked,rest,finish;
 void swap(Minecraft c,int slot,int bar){
    var menu=c.player.containerMenu;
    if(bar<0||!(menu instanceof net.minecraft.world.inventory.ChestMenu||menu instanceof net.minecraft.world.inventory.HopperMenu||menu instanceof net.minecraft.world.inventory.SmokerMenu)){
      log("FAIL inventory "+menu+" "+bar);return;
    }
    log("swap "+tick+" "+slot+" "+bar+" "+menu.getSlot(slot).getItem()+" "+c.player.getInventory().getItem(bar));
    c.gameMode.handleInventoryMouseClick(menu.containerId,slot,bar,net.minecraft.world.inventory.ClickType.SWAP,c.player);
 }
 void stopAt(Minecraft c,String name){
    int t=rest;
    var inv=c.player.getInventory();
    var a=k.offset(desk);
    if(name.equals("stock")){
       inv.selected=8;aim(c,12.5,70.43,-14.015);
       if(t==96)click(c);
       if(t==75)swap(c,1,6);
       if(t==65)swap(c,2,7);
       if(t==54)shoot(c,"delivered");
       if(t==33&&c.screen!=null)c.screen.onClose();
       if(t==9)server(c,p->check(p.getInventory().countItem(Items.IRON_NUGGET)==8&&p.getInventory().countItem(Items.TORCH)==1&&p.serverLevel().getBlockState(rack.above()).is(LANTERN),"stock under light"));
    }else if(name.equals("press")){
       int n=675-t;
       if(n<34){inv.selected=0;gaze(c,a,.92,.65,.5);}
       else if(n<101||n>=280&&n<355){inv.selected=8;gaze(c,a.west(),.5,.52,.02);}
       else if(n<133){inv.selected=6;gaze(c,a.east(),.5,.563,.23);}
       else if(n<165){inv.selected=7;gaze(c,a.east(),.75,.563,.5);}
       else if(n<205){inv.selected=4;gaze(c,a,.92,.65,.5);}
       else {inv.selected=8;gaze(c,a,.68,.36,.47);}
       if(List.of(20,49,117,149,181,299).contains(n))click(c);
       if(n==72||n==324)swap(c,0,0);
       if((n==87||n==338)&&c.screen!=null)c.screen.onClose();
       if(List.of(31,92,222,271,320,349,390,467,512,583,654).contains(n))shoot(c,"reserve"+n);
       if(n==269||n==664)server(c,p->{
          var w=p.serverLevel();
          var bed=(PatternPress.Bed)w.getBlockEntity(a);
          var wheel=(Container)w.getBlockEntity(a.east());
          var bin=(Container)w.getBlockEntity(a.west());
          check(bed.callsForParts()&&bed.stowed()&&bed.isEmpty()&&bin.countItem(Items.LANTERN)==1,"stocked "+n);
          if(n==269)check(wheel.countItem(Items.IRON_NUGGET)==8&&wheel.countItem(Items.TORCH)==1,"untouched");
          else check(wheel.isEmpty()&&p.getInventory().countItem(Items.LANTERN)==1,"one replacement");
       });
    }else if(name.equals("back")){
       inv.selected=8;aim(c,12.53,71.72,-14.47);
    }else if(List.of("open","fold","reopen","done").contains(name)){
       boolean extend=name.endsWith("open");
       inv.selected=8;gaze(c,k.offset(Whitecap.LANDING),.48,.92,.5);
       if(t==74)click(c);
       if(t==23)server(c,p->check(d.bridge.length==(extend?2:0)&&!d.bridge.moving()&&Drive.aboard(p)==d,"bridge "+name));
    }
    if(t==5)shoot(c,name);
 }
 void go(Minecraft c){
    if(next==path.length){
       c.options.keyUp.setDown(false);
       if(++finish<46){view(c,10.14,71.56,-12.53,13.8,71.08,-14.64);if(finish==43)shoot(c,"light");}
       else if(finish<91){view(c,15.94,72.04,-13.12,3.71,72.45,-15.52);if(finish==87)shoot(c,"aboard");}
       else if(finish==92){c.setCameraEntity(c.player);c.options.hideGui=false;}
       else if(finish==107)c.stop();
       return;
    }
    Stop dest=path[next];var q=c.player.position();double dx=dest.x-q.x,dz=dest.z-q.z;
    if(rest>0){stopAt(c,dest.name);if(--rest==0){next++;walked=0;}return;}
    if(Math.hypot(dx,dz)<.18){
      c.options.keyUp.setDown(false);
      rest=switch(dest.name){case "press"->675;case "open","fold","stock","back"->112;default->13;};
      log("arrive "+tick+" "+dest.name+" "+q);return;
    }
    c.player.setYRot((float)Math.toDegrees(-Math.atan2(dx,dz)));c.player.setXRot(14);
    c.options.keyUp.setDown(true);
    if(++walked>140){c.options.keyUp.setDown(false);log("FAIL route "+dest.name+" "+q);shoot(c,"stuck");next=path.length;rest=0;}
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
    int t=tick;
    if(finish==0)server(c,p->sample(p,t));
    if(tick>163)go(c);
 }
}
