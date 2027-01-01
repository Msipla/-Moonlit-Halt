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
 void tally(ServerPlayer player,int t){
    var w=player.serverLevel();
    var sb=new StringBuilder("row "+t+" "+w.getGameTime());
    for(var pos:List.of(new BlockPos(4,70,2),new BlockPos(4,70,3),new BlockPos(4,70,4))){
        var be=w.getBlockEntity(pos);
        if(be instanceof Container cm)sb.append(" ").append(cm.countItem(Items.FISHING_ROD));
        else sb.append(" -");
    }
    sb.append(" ").append(player.getInventory().countItem(Items.FISHING_ROD))
    .append(" ").append(player.getMainHandItem()).append(" ").append(player.fishing!=null)
    .append(" ").append(w.getBlockState(new BlockPos(1,70,3)).getValue(RedstoneLampBlock.LIT));
    log(sb.toString());
 }
 void site(ServerPlayer p,Item ruler){
    var w=p.serverLevel();
    var origin=new BlockPos(0,67,0);
    var id=new net.minecraft.resources.ResourceLocation("wayfarer","fishing");
    var template=w.getServer().getStructureManager().get(id).orElseThrow();
    var settings=new net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings().setIgnoreEntities(true).setKeepLiquids(false);
    check(template.placeInWorld(w,origin,origin,settings,w.random,Block.UPDATE_CLIENTS),"bench "+template.getSize());
    w.setDayTime(11360);
    p.setGameMode(GameType.SURVIVAL);
    p.connection.teleport(3.41,70.02,5.98,180,26);
    ItemStack rod=new ItemStack(Items.FISHING_ROD);
    rod.setHoverName(net.minecraft.network.chat.Component.literal("海萤"));
    rod.setDamageValue(7);
    p.getInventory().setItem(1,rod);
    p.getInventory().setItem(2,new ItemStack(ruler));
    p.inventoryMenu.broadcastChanges();
    log("ruler "+ruler);
 }
 void pose(Minecraft c,double x,double y,double z){
    server(c,p->p.connection.teleport(x,y,z,180,40));
 }
 void swap(Minecraft c,int slot){
    var menu=c.player.containerMenu;
    log("swap "+tick+" "+menu+" "+menu.getSlot(0).getItem()+" "+c.player.getInventory().getItem(slot));
    if(menu instanceof net.minecraft.world.inventory.ChestMenu||menu instanceof net.minecraft.world.inventory.HopperMenu)
       c.gameMode.handleInventoryMouseClick(menu.containerId,0,slot,net.minecraft.world.inventory.ClickType.SWAP,c.player);
    else log("FAIL no container "+tick);
 }
 void run(Minecraft c){
   if(c.getOverlay()!=null)return;
   if(!boot&&c.screen instanceof TitleScreen){boot=true;c.createWorldOpenFlows().loadLevel(c.screen,world);return;}
   if(c.player==null||c.level==null||c.screen instanceof ReceivingLevelScreen)return;
   int t=++tick;
   if(t==65)for(Item i:net.minecraft.core.registries.BuiltInRegistries.ITEM)
     if(i.getDefaultInstance().getHoverName().getString().equals("联动尺")){
       server(c,p->site(p,i));break;
     }
   if(t<90)return;
   if(t<750)server(c,p->tally(p,t));
   if(t==139)pose(c,4.5,71.04,3.5);
   if(t==288||t==553)pose(c,3.41,70.02,5.98);
   if(t==354||t==694)pose(c,5.38,70.02,2.71);
   if(t==435)pose(c,8.52,69.03,3.55);
   if(t<139||t>=288&&t<354||t>=623&&t<694){
      c.player.getInventory().selected=t<139?2:0;
      aim(c,3.27,70.72,3.996);
      if(t==115||t==324||t==658)click(c);
   }else if(t<288){
      c.player.getInventory().selected=t<188?2:t<219?1:2;
      if(t<188||t>=253)aim(c,4.50,70.55,3.50);
      else aim(c,4.24,70.58,3.24);
      if(t==167||t==201||t==237||t==270)click(c);
   }else if(t<435||t>=694&&t<772){
      c.player.getInventory().selected=0;
      aim(c,4.5,70.85,2.55);
      if(t==382||t==712)click(c);
      if(t==405)swap(c,7);
      if(t==421||t==753)if(c.screen!=null)c.screen.onClose();
   }else if(t<553){
      c.player.getInventory().selected=7;
      aim(c,24,68,3.56);
      if(t==463||t==530)click(c);
   }else if(t<623){
      c.player.getInventory().selected=0;
      aim(c,4.52,70.68,4.53);
      if(t==575)click(c);
      if(t==595)swap(c,7);
      if(t==611&&c.screen!=null)c.screen.onClose();
   }
   if(List.of(125,184,215,248,340,397,490,585,645,730).contains(t))shoot(c,"try"+t);
   if(t==763)server(c,p->{
     var barrel=(Container)p.serverLevel().getBlockEntity(new BlockPos(4,70,2));
     var item=barrel.getItem(0);
     log("final "+item+" "+item.getHoverName().getString()+" "+item.getDamageValue());
     check(item.is(Items.FISHING_ROD)&&item.getHoverName().getString().equals("海萤"),"rod returned and borrowed again");
   });
   if(t>=775&&t<820){view(c,10.83,73.87,11.54,3.72,70.8,4);if(t==811)shoot(c,"wide");}
   if(t>=820&&t<857){view(c,2.41,71.97,6.23,3.68,70.57,3.66);if(t==853)shoot(c,"work");}
   if(t==860){c.setCameraEntity(c.player);c.options.hideGui=false;}
   if(t==871)c.stop();
 }
}
