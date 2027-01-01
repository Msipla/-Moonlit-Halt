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
    for(int i=1;i<=5;i++)if(!box.getItem(i).isEmpty())throw new IllegalStateException("stock in pier");
    for(int x=-6;x<=-4;x++)if(!w.isEmptyBlock(saved.offset(x,2,16)))throw new IllegalStateException("workshop occupied");
    box.setItem(1,new ItemStack(PatternPress.BLOCK));box.setItem(2,new ItemStack(Carousel.BLOCK));
    box.setItem(3,new ItemStack(BARREL));box.setItem(4,new ItemStack(Items.IRON_NUGGET,16));
    box.setItem(5,new ItemStack(Items.TORCH,2));box.setChanged();
    log("post "+w.getBlockState(rack.above()));
    w.setDayTime(11600);d=unit;k=saved;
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
    new Stop(5.46,-21.43,"forward"),new Stop(5.48,-16.52,"passage"),
    new Stop(7.54,-16.54,"bay"),new Stop(7.52,-13.5,"open"),new Stop(12.56,-13.5,"stock"),new Stop(7.52,-13.5,"fold"),
    new Stop(7.52,-17.48,"in"),new Stop(-5.38,-17.48,"across"),new Stop(-5.47,-15.65,"install"),
    new Stop(-3.46,-15.51,"load"),new Stop(-4.50,-17.06,"box"),new Stop(-4.50,-16.16,"press"),
    new Stop(-4.5,-17.48,"home"),new Stop(7.52,-17.48,"out"),new Stop(7.52,-13.5,"reopen"),
    new Stop(12.55,-13.5,"lamp"),new Stop(7.52,-13.5,"done")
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
       inv.selected=8;aim(c,12.5,70.5,-14.48);
       if(t==96)click(c);
       if(t==75)swap(c,1,0);
       if(t==67)swap(c,2,1);
       if(t==59)swap(c,3,2);
       if(t==51)swap(c,4,6);
       if(t==43)swap(c,5,7);
       if(t==28&&c.screen!=null)c.screen.onClose();
       if(t==9)server(c,p->check(p.getInventory().countItem(Items.IRON_NUGGET)==16&&p.getInventory().countItem(Items.TORCH)==2&&p.getInventory().countItem(Shuttle.RULE)==1,"supplied"));
    }else if(name.equals("install")){
       inv.selected=0;gaze(c,a.below(),.80,.999,.135);
       if(t==34)click(c);
       if(t==13)server(c,p->check(p.serverLevel().getBlockState(a).is(PatternPress.BLOCK)&&p.serverLevel().getBlockState(a).getValue(PatternPress.FRONT)==Direction.WEST,"west press"));
    }else if(name.equals("load")){
       inv.selected=1;c.options.keyShift.setDown(t>18);gaze(c,a,.998,.65,.28);
       if(t==34)click(c);
       if(t==13)server(c,p->check(p.serverLevel().getBlockState(a.east()).is(Carousel.BLOCK)&&p.serverLevel().getBlockState(a.east()).getValue(Interior.FRONT)==Direction.WEST,"west wheel"));
    }else if(name.equals("box")){
       inv.selected=2;gaze(c,a.west().below(),.45,.999,.68);
       if(t==34)click(c);
       if(t==13)server(c,p->check(p.serverLevel().getBlockState(a.west()).is(BARREL)&&p.serverLevel().getBlockState(a.west()).getValue(BarrelBlock.FACING)==Direction.NORTH,"north box"));
    }else if(name.equals("press")){
       int n=782-t;
       if(n<162){
          int i=n/18;
          inv.selected=i==4?7:6;
          gaze(c,a,.77-(i/3)*.27,.251,.23+(i%3)*.27);
          if(n%18==12)click(c);
       }else if(n<198){inv.selected=8;gaze(c,a,.92,.65,.5);}
       else if(n<228){inv.selected=6;gaze(c,a.east(),.5,.563,.23);}
       else if(n<258){inv.selected=7;gaze(c,a.east(),.75,.563,.5);}
       else if(n<300){inv.selected=4;gaze(c,a,.92,.65,.5);}
       else if(n<681){inv.selected=8;gaze(c,a,.68,.36,.47);}
       else if(n<716){inv.selected=4;gaze(c,a,.92,.65,.5);}
       else {inv.selected=8;gaze(c,a.west(),.5,.52,.02);}
       if(List.of(178,213,243,277,700,733).contains(n))click(c);
       if(n==751)swap(c,0,0);
       if(n==764&&c.screen!=null)c.screen.onClose();
       if(n==488)server(c,p->p.serverLevel().setDayTime(13600));
       if(n==774)server(c,p->{
          var w=p.serverLevel();
          var bed=(PatternPress.Bed)w.getBlockEntity(a);
          check(bed!=null&&!bed.callsForParts()&&bed.taught()&&bed.stowed()&&bed.isEmpty(),"idle with pattern");
          check(p.getInventory().countItem(Items.LANTERN)==2,"2 lanterns collected");
       });
       if(List.of(159,185,196,252,295,321,372,391,440,454,469,490,530,541,560,590,642,748).contains(n))shoot(c,"press"+n);
    }else if(name.equals("lamp")){
       inv.selected=0;c.options.keyShift.setDown(t>51);aim(c,12.5,70.998,-14.49);
       if(t==71)click(c);
       if(t==10)server(c,p->check(p.getInventory().countItem(Items.LANTERN)==1&&p.serverLevel().getBlockState(rack.above()).is(LANTERN),"lamp and spare"));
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
       if(++finish<37){view(c,-2.45,72.61,-17.11,-5.2,70.65,-14.7);if(finish==33)shoot(c,"workshop");}
       else if(finish<75){view(c,19.4,76.4,-10,3,73,-20);if(finish==72)shoot(c,"end");}
       else if(finish==76){c.setCameraEntity(c.player);c.options.hideGui=false;}
       else if(finish==93)c.stop();
       return;
    }
    Stop dest=path[next];var q=c.player.position();double dx=dest.x-q.x,dz=dest.z-q.z;
    if(rest>0){stopAt(c,dest.name);if(--rest==0){next++;walked=0;}return;}
    if(Math.hypot(dx,dz)<.18){
      c.options.keyUp.setDown(false);
      rest=switch(dest.name){case "press"->782;case "install","load","box"->55;case "open","reopen","done","fold","stock","lamp"->112;default->13;};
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
