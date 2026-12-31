package dev.mispla.wayfarer;
import java.util.*;import org.valkyrienskies.mod.common.VSGameUtilsKt;import org.joml.Vector3d;
import net.fabricmc.api.ClientModInitializer;import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.*;import net.minecraft.client.gui.screens.*;import net.minecraft.world.level.*;import net.minecraft.core.*;
import net.minecraft.server.level.*;import net.minecraft.world.*;import net.minecraft.world.level.block.*;import net.minecraft.world.level.block.state.*;import net.minecraft.world.item.*;
import net.minecraft.world.phys.*;import static net.minecraft.world.level.block.Blocks.*;import static dev.mispla.wayfarer.Wayfarer.*;
import org.valkyrienskies.core.api.ships.LoadedServerShip;
public class MarinerProbe implements ClientModInitializer{
 int tick,warm,grace;boolean boot;
 static final BlockPos base=new BlockPos(0,72,0),desk=new BlockPos(2,2,0),cab=new BlockPos(-1,2,-1),hatch=new BlockPos(1,2,-1),pivot=new BlockPos(3,0,-1),fan=new BlockPos(3,2,2);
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
 public void onInitializeClient(){ClientTickEvents.END_CLIENT_TICK.register(this::run);net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents.GAME.register((msg,overlay)->log("notice "+tick+" "+msg.getString()));}
 void shoot(Minecraft c,String name){shot(c,world+"-"+name);}
 void aim(Minecraft c,double x,double y,double z){
  Vec3 v=c.player.getEyePosition();
  double dx=x-v.x,dy=y-v.y,dz=z-v.z;
  c.player.setYRot((float)Math.toDegrees(-Math.atan2(dx,dz)));
  c.player.setXRot((float)Math.toDegrees(-Math.atan2(dy,Math.hypot(dx,dz))));
 }

 void gaze(Minecraft c,BlockPos seat,double x,double y,double z){
    var ship=VSGameUtilsKt.getLoadedShipManagingPos(c.level,k);
    if(ship==null)return;
    var point=ship.getRenderTransform().getShipToWorld().transformPosition(new Vector3d(seat.getX()+x,seat.getY()+y,seat.getZ()+z));
    aim(c,point.x,point.y,point.z);
 }

 void click(Minecraft c){
  if(c.hitResult instanceof BlockHitResult h && c.options.keyUse.matchesMouse(1)){
   log("RMB "+tick+" "+h.getBlockPos().toShortString()+" "+h.getDirection()+" held="+c.player.getMainHandItem());
   KeyMapping.click(com.mojang.blaze3d.platform.InputConstants.Type.MOUSE.getOrCreate(1));
  }else log("FAIL missed ray "+c.hitResult);
 }


 void count(ServerPlayer p){
   var w=p.serverLevel();var src=(Container)w.getBlockEntity(Pier.QUAY);
   var dst=(Container)w.getBlockEntity(k.offset(Whitecap.FREIGHT));
   var bed=(PatternPress.Bed)w.getBlockEntity(Pier.QUAY.east());

   var wheel=(Carousel.Wheel)w.getBlockEntity(Pier.QUAY.east(2));
   int a=src.countItem(Items.BONE_MEAL),b=dst.countItem(Items.BONE_MEAL),staging=bed.countItem(Items.BONE_MEAL);
   int u=p.getInventory().countItem(Items.BONE),v=wheel.countItem(Items.BONE),s=bed.countItem(Items.BONE);
   int samples=p.getInventory().countItem(Items.BONE_MEAL);
   log("feeds "+tick+" "+w.getGameTime()+" "+a+" "+b+" "+staging+" "+u+" "+v+" "+s+" "+samples+" "+bed.stowed()+" "+wheel.stowed());
   if(a+b+staging+3*(u+v+s)+samples!=29)log("FAIL bone conservation");
 }
 void run(Minecraft c){
  if(c.getOverlay()!=null)return;
  if(!boot&&c.screen instanceof TitleScreen){boot=true;c.createWorldOpenFlows().loadLevel(c.screen,world);return;}
  if(c.player==null||c.level==null||c.screen instanceof ReceivingLevelScreen)return;
  tick++;
  if(tick==95)server(c,p->{
    d=Drive.aboard(p);
    if(d==null){log("FAIL boarding");return;}
    k=d.getBlockPos();
    check(d.ownedBy(p)&&p.gameMode.getGameModeForPlayer()==GameType.SURVIVAL,"survival aboard retained");
  });
  if(tick<=100)return;
  if(k==null){if(tick>150)c.stop();return;}
  if(tick%2==0)server(c,this::count);
  if(tick<190||tick>=308&&tick<695)gaze(c,k.offset(Whitecap.FREIGHT),.45,.57,.3);
  if(tick>=210&&tick<303)gaze(c,k.offset(Whitecap.BERTH),.6,.63,.51);
  switch(tick){
    case 115,317,607 -> c.player.getInventory().selected=4;
    case 130,335,632 -> click(c);
    case 146,350,648 -> {
       log("screen "+tick+" "+(c.screen==null?"-":c.screen.getTitle().getString()));
       shoot(c,"receipt"+tick);
    }
    case 165,380,659 -> {if(c.screen!=null)c.screen.onClose();}
    case 181 -> c.player.getInventory().selected=2;
    case 194 -> KeyMapping.click(c.options.keySwapOffhand.getDefaultKey());
    case 205 -> c.player.getInventory().selected=0;
    case 223 -> c.options.keyShift.setDown(true);
    case 237 -> click(c);
    case 256 -> shoot(c,"raise");
    case 270 -> c.options.keyShift.setDown(false);
    case 365 -> {
       var menu=c.player.containerMenu;
       if(menu instanceof net.minecraft.world.inventory.ChestMenu&&menu.getSlot(0).getItem().getCount()==6&&c.player.getInventory().getItem(5).isEmpty()){
           log("take "+menu.getSlot(0).getItem());
           c.gameMode.handleInventoryMouseClick(menu.containerId,0,5,net.minecraft.world.inventory.ClickType.SWAP,c.player);
       }else log("FAIL menu "+menu);
    }
    case 700 -> {server(c,p->p.serverLevel().setDayTime(12350));view(c,25,79,12,5,74,-17);}
    case 744 -> shoot(c,"quay");
    case 746 -> view(c,30,78,8,9,74,-20);
    case 778 -> shoot(c,"dusk");
    case 780 -> view(c,-24,78,8,6,74,-26);
    case 815 -> shoot(c,"ship");
    case 820 -> {server(c,p->p.serverLevel().setDayTime(13650));view(c,30,77,8,9,73,-20);}
    case 865 -> shoot(c,"night");
    case 870 -> view(c,17,75,4,8,72,-17);
    case 913 -> shoot(c,"moored");
    case 915 -> {c.setCameraEntity(c.player);c.options.hideGui=false;}
    case 940 -> c.stop();
  }
 }
}
