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
 void click(Minecraft c){
  if(c.hitResult instanceof BlockHitResult h && c.options.keyUse.matchesMouse(1)){
   log("RMB "+tick+" "+h.getBlockPos().toShortString()+" "+h.getDirection()+" held="+c.player.getMainHandItem());
   KeyMapping.click(com.mojang.blaze3d.platform.InputConstants.Type.MOUSE.getOrCreate(1));
  }else log("FAIL missed ray "+c.hitResult);
 }
 void site(ServerPlayer p){
   var w=p.serverLevel();
   var origin=new BlockPos(12,67,-11);
   var id=new net.minecraft.resources.ResourceLocation("wayfarer","berry_pier");
   var template=w.getServer().getStructureManager().get(id).orElseThrow();
   var size=template.getSize();
   var end=origin.offset(size.getX()-1,size.getY()-1,size.getZ()-1);
   for(var q:BlockPos.betweenClosed(origin,end)){
      var state=w.getBlockState(q);
      if(!state.isAir()&&!state.is(WATER))throw new IllegalStateException("occupied "+q);
   }
   var settings=new net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings().setIgnoreEntities(true).setKeepLiquids(false);
   check(template.placeInWorld(w,origin,origin,settings,w.random,Block.UPDATE_CLIENTS),"resource "+id+" "+size);
   int count=0;
   for(var q:BlockPos.betweenClosed(origin,end)){
      var state=w.getBlockState(q);
      if(!state.isAir()&&!state.is(WATER))count++;
   }
   check(count==136,"structure "+count);
   check(p.gameMode.getGameModeForPlayer()==GameType.SURVIVAL,"survival");
   for(var q:List.of(bed.west(),bed.west().south(),bed.west().south().above())){
      if(!(w.getBlockEntity(q) instanceof Container box)||!box.isEmpty())throw new IllegalStateException("not empty "+q);
   }
   check(!BerryBox.planted(w.getBlockState(bed)),"no cutting");
   for(int i=0;i<8;i++)if(!p.getInventory().getItem(i).isEmpty())throw new IllegalStateException("filled slot "+i);
   w.setDayTime(13020);
   p.getInventory().setItem(1,new ItemStack(Items.GLOW_BERRIES));
   p.getInventory().setItem(7,new ItemStack(Items.BONE_MEAL,2));
   p.inventoryMenu.broadcastChanges();
   p.connection.teleport(16.72,70.05,-7.5,90,15);
 }
 static final BlockPos bed=new BlockPos(14,70,-8);
 void watch(ServerPlayer p,int t){
    var w=p.serverLevel();
    String counts="";
    for(var q:List.of(bed.west().south().above(),bed.west().south(),bed.west()))
       counts+=" "+((Container)w.getBlockEntity(q)).countItem(Items.BONE_MEAL);
    log("line "+t+" "+w.getGameTime()+" "+p.getInventory().countItem(Items.BONE_MEAL)+counts+" "+p.getInventory().countItem(Items.GLOW_BERRIES)+" "+w.getBlockState(bed).getValue(BerryBox.CROP)+" "+w.getBlockState(bed.north()).getValue(RedstoneLampBlock.LIT)+" "+w.getBlockState(bed.north().west()).getValue(DiodeBlock.POWERED)+" "+w.getBlockState(bed.south(2)).getValue(RedstoneLampBlock.LIT));
 }
 void run(Minecraft c){
  if(c.getOverlay()!=null)return;
  if(!boot&&c.screen instanceof TitleScreen){boot=true;c.createWorldOpenFlows().loadLevel(c.screen,world);return;}
  if(c.player==null||c.level==null||c.screen instanceof ReceivingLevelScreen)return;
  int t=++tick;
  if(t==111)server(c,this::site);
  if(t<140)return;
  if(t<=531)server(c,p->watch(p,t));
  if(t<230){
      aim(c,13.72,71.54,-6.54);
      c.player.getInventory().selected=0;
      if(t==165)click(c);
      if(t==181)shoot(c,"barrel");
      if(t==190){
        var menu=c.player.containerMenu;
        if(menu instanceof net.minecraft.world.inventory.ChestMenu&&menu.getSlot(0).getItem().isEmpty()&&c.player.getInventory().getItem(7).is(Items.BONE_MEAL)){
            c.gameMode.handleInventoryMouseClick(menu.containerId,0,7,net.minecraft.world.inventory.ClickType.SWAP,c.player);
        }else log("FAIL store stock "+menu);
      }
      if(t==206&&c.screen!=null)c.screen.onClose();
      return;
  }
  if(t<530){
      aim(c,14.53,70.5,-7.5);
      c.player.getInventory().selected=t<300?1:t<390?2:3;
      if(t==254||t==339||t==423)click(c);
      if(t==245||t==292||t==377||t==489)shoot(c,"stage"+t);
  }
  if(t==521)server(c,p->{
     check(p.getInventory().countItem(Items.GLOW_BERRIES)==2,"two harvests");
     check(p.serverLevel().getBlockState(bed).getValue(BerryBox.CROP)==BerryBox.Crop.VINE,"retained after dry run");
  });
  if(t>=535&&t<=569){view(c,22.6,74.1,-2.0,14,71.54,-8.5);if(t==562)shoot(c,"evening");}
  if(t>=570&&t<=605){view(c,24.2,78,-25.9,6,72,-11);if(t==599)shoot(c,"quay");}
  if(t==606)server(c,p->p.serverLevel().setDayTime(9400));
  if(t>=607&&t<=654){view(c,20.9,73.8,-5.4,14.3,71.42,-8.45);if(t==648)shoot(c,"porch");}
  if(t>=655&&t<=703){view(c,12.1,73.4,-9.6,14.4,70.68,-8);if(t==698)shoot(c,"wiring");}
  if(t==705){c.setCameraEntity(c.player);c.options.hideGui=false;}
  if(t==722)c.stop();
 }
}
