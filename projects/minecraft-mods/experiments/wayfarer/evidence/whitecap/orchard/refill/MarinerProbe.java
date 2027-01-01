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
   check(p.gameMode.getGameModeForPlayer()==GameType.SURVIVAL,"survival");
   check(w.getBlockState(bed).getValue(BerryBox.CROP)==BerryBox.Crop.VINE,"saved cutting");
   check(p.getInventory().countItem(Items.GLOW_BERRIES)==2,"saved fruit");
   check(p.getInventory().countItem(Items.BONE_MEAL)==0 && p.getInventory().getItem(7).isEmpty(),"no meal");
   check(p.getInventory().getItem(4).isEmpty() && p.getInventory().getItem(5).isEmpty(),"empty hands");
   for(var q:List.of(bed.west(),bed.west().south(),bed.west().south().above())){
      if(!(w.getBlockEntity(q) instanceof Container box)||!box.isEmpty())throw new IllegalStateException("not empty "+q);
   }
   log("spawn "+p.position());
   // Retrofit only the dry pier. Do not touch crops, the dispenser, gauges or inventories.
   var a=bed.west().north();
   if(!w.getBlockState(a).is(REPEATER))throw new IllegalStateException("missing repeater");
   var b=a.west();
   var c=b.west();
   for(var q:List.of(b,b.south(),c,c.south(),c.below(),c.south().below()))
      if(!w.getBlockState(q).isAir())throw new IllegalStateException("occupied "+q);
   w.removeBlock(a,false);
   w.setBlockAndUpdate(c.below(),DARK_OAK_PLANKS.defaultBlockState());
   w.setBlockAndUpdate(c.south().below(),DARK_OAK_PLANKS.defaultBlockState());
   w.setBlockAndUpdate(c.south(),SPRUCE_PLANKS.defaultBlockState());
   w.setBlockAndUpdate(b.south(),COMPARATOR.defaultBlockState().setValue(ComparatorBlock.FACING,Direction.EAST));
   w.setBlockAndUpdate(c,REDSTONE_WALL_TORCH.defaultBlockState().setValue(WallTorchBlock.FACING,Direction.NORTH));
   w.setBlockAndUpdate(b,REPEATER.defaultBlockState().setValue(RepeaterBlock.FACING,Direction.WEST));
   w.setBlockAndUpdate(a,COMPARATOR.defaultBlockState().setValue(ComparatorBlock.FACING,Direction.NORTH)
     .setValue(ComparatorBlock.MODE,net.minecraft.world.level.block.state.properties.ComparatorMode.SUBTRACT));
   p.getInventory().setItem(6,new ItemStack(Items.BONE_MEAL,1));
   p.getInventory().setItem(7,new ItemStack(Items.BONE_MEAL,1));
   p.inventoryMenu.broadcastChanges();
 }
 static final BlockPos bed=new BlockPos(14,70,-8);
 void watch(ServerPlayer p,int t){
    var w=p.serverLevel();
    String counts="";
    for(var q:List.of(bed.west().south().above(),bed.west().south(),bed.west()))
       counts+=" "+((Container)w.getBlockEntity(q)).countItem(Items.BONE_MEAL);
    log("line "+t+" "+w.getGameTime()+" "+p.getInventory().countItem(Items.BONE_MEAL)+counts+" "+p.getInventory().countItem(Items.GLOW_BERRIES)+" "+w.getBlockState(bed).getValue(BerryBox.CROP)+" "+w.getBlockState(bed.north()).getValue(RedstoneLampBlock.LIT)+" "+w.getBlockState(bed.north().west()).getValue(DiodeBlock.POWERED)+" "+w.getBlockState(bed.south(2)).getValue(RedstoneLampBlock.LIT)+" "
      +w.getBlockState(bed.west(2)).getValue(DiodeBlock.POWERED)+" "
      +w.getBlockState(bed.west(3).north()).getValue(RedstoneTorchBlock.LIT)+" "
      +w.getBlockState(bed.west(2).north()).getValue(DiodeBlock.POWERED)+" "
      +w.getBlockState(bed.west().south()).getValue(HopperBlock.ENABLED));
 }
 void run(Minecraft c){
  if(c.getOverlay()!=null)return;
  if(!boot&&c.screen instanceof TitleScreen){boot=true;c.createWorldOpenFlows().loadLevel(c.screen,world);return;}
  if(c.player==null||c.level==null||c.screen instanceof ReceivingLevelScreen)return;
  int t=++tick;
  if(t==111)server(c,this::site);
  if(t<140)return;
  if(t<=531)server(c,p->watch(p,t));
  if(t<230 || t>=365 && t<450){
      int phase=t<230?t:t-220;
      int slot=t<230?7:6;
      aim(c,13.72,71.54,-6.54);
      c.player.getInventory().selected=0;
      if(phase==165)click(c);
      if(t==181)shoot(c,"barrel");
      if(phase==190){
        var menu=c.player.containerMenu;
        if(menu instanceof net.minecraft.world.inventory.ChestMenu&&menu.getSlot(0).getItem().isEmpty()&&c.player.getInventory().getItem(slot).is(Items.BONE_MEAL)){
            c.gameMode.handleInventoryMouseClick(menu.containerId,0,slot,net.minecraft.world.inventory.ClickType.SWAP,c.player);
        }else log("FAIL store stock "+menu);
      }
      if(phase==206&&c.screen!=null)c.screen.onClose();
      return;
  }
  aim(c,14.53,70.5,-7.5);
  c.player.getInventory().selected=t<450?4:5;
  if(t==286||t==487)click(c);
  if(t==260||t==332||t==470||t==523)shoot(c,"stage"+t);
  if(t==526)server(c,p->{
     check(p.getInventory().countItem(Items.GLOW_BERRIES)==4,"two additional fruits");
     check(p.serverLevel().getBlockState(bed).getValue(BerryBox.CROP)==BerryBox.Crop.VINE,"cutting retained");
  });
  if(t>=535&&t<580){view(c,10.38,74.7,-10.74,13.56,70,-8.46);if(t==573)shoot(c,"wiring");}
  if(t>=580&&t<628){view(c,13.12,76.1,-8.02,13.12,70,-8);if(t==617)shoot(c,"plan");}
  if(t==630){c.setCameraEntity(c.player);c.options.hideGui=false;}
  if(t==650)c.stop();
 }
}
