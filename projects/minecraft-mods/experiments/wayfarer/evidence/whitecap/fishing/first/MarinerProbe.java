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
 void site(ServerPlayer p){
   var w=p.serverLevel();
   var origin=new BlockPos(0,68,0);
   var id=new net.minecraft.resources.ResourceLocation("wayfarer","shift");
   var template=w.getServer().getStructureManager().get(id).orElseThrow();
   var settings=new net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings().setIgnoreEntities(true).setKeepLiquids(false);
   check(template.placeInWorld(w,origin,origin,settings,w.random,Block.UPDATE_CLIENTS),"bench "+template.getSize());
   p.setGameMode(GameType.SURVIVAL);
   p.connection.teleport(3.55,70.02,6.22,180,44);
   p.getInventory().setItem(1,new ItemStack(Items.FISHING_ROD));
   p.getInventory().setItem(2,new ItemStack(Items.PAPER,3));
   p.getInventory().setItem(3,new ItemStack(Items.BREAD,2));
   p.inventoryMenu.broadcastChanges();
 }
 void run(Minecraft c){
   if(c.getOverlay()!=null)return;
   if(!boot&&c.screen instanceof TitleScreen){boot=true;c.createWorldOpenFlows().loadLevel(c.screen,world);return;}
   if(c.player==null||c.level==null||c.screen instanceof ReceivingLevelScreen)return;
   int t=++tick;
   if(t==60)server(c,this::site);
   if(t<95)return;
   if(t==103){
     for(var item:net.minecraft.core.registries.BuiltInRegistries.ITEM){
       if(!net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item).getNamespace().equals("wayfarer"))continue;
       var stack=item.getDefaultInstance();
       String name=stack.getHoverName().getString();
       var lines=stack.getTooltipLines(c.player,net.minecraft.world.item.TooltipFlag.Default.NORMAL);
       StringBuilder desc=new StringBuilder();
       for(var line:lines)desc.append(line.getString()+" | ");
       if(desc.toString().matches(".*(转盘|取物|物料|轮班|交班|归还|归还口|打结|订单|值班|锁定物品|借出|领用|备料|换班|签收|借用|清单|联动尺|工具牌).*"))
          log("hint "+desc);
     }
   }
   if(t<340){
      c.player.getInventory().selected=t<160?0:t<219?2:t<283?1:0;
      aim(c,t<283?3.52:4.42,69.79,3.68);
      if(t==120||t==182||t==243||t==311)click(c);
      if(t==138||t==198||t==267||t==325){
          shoot(c,"try"+t);
          log("hand "+c.player.getMainHandItem()+" "+c.screen);
      }
      if(t==149||t==210||t==278||t==336)if(c.screen!=null)c.screen.onClose();
   }
   if(t>=345&&t<=390){view(c,6.81,72.3,7.4,3.9,69.34,3.72);if(t==378)shoot(c,"desk");}
   if(t==393){c.setCameraEntity(c.player);c.options.hideGui=false;}
   if(t==405)c.stop();
 }
}
