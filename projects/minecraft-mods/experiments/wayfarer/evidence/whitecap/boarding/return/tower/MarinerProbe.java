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
 final String world=System.getenv("SCENE");
 static final BlockPos saved=new BlockPos(-28669952,119,12290048);
 int seen;
 void login(ServerPlayer p,String phase){
    var w=p.serverLevel();
    var ship=VSGameUtilsKt.getLoadedShipManagingPos(w,saved);
    var v=p.position();
    var local=ship==null?null:ship.getWorldToShip().transformPosition(new Vector3d(v.x,v.y,v.z)).sub(saved.getX(),saved.getY(),saved.getZ());
    String contains="unknown";
    if(ship!=null&&w.hasChunkAt(saved)&&w.getBlockEntity(saved) instanceof Drive unit)
        contains=Boolean.toString(unit.contains(ship,p));
    log("entry "+phase+" "+seen+" "+p.tickCount+" "+w.getGameTime()+" "+v.x+" "+v.y+" "+v.z+" "
       +p.onGround()+" "+p.getDeltaMovement().y+" "+(Drive.aboard(p)!=null)+" "+w.hasChunkAt(saved)+" "
       +contains+" "+p.getAirSupply()+" "+p.getHealth()+" "+(ship==null?"-":ship.getId()+" "+ship.isStatic()+" "+local.x+" "+local.y+" "+local.z));
 }
 volatile boolean departed,lostChunk,restored;
 int away;
 void event(ServerLevel w,net.minecraft.world.level.chunk.LevelChunk chunk,boolean loaded){
    var key=chunk.getPos();
    if(!departed||key.x!=0||key.z!=-1&&key.z!=-2)return;
    if(key.z==-1){if(!loaded)lostChunk=true;else if(lostChunk)restored=true;}
    log("terrain "+w.getGameTime()+" "+key.x+" "+key.z+" "+loaded);
 }
 public void onInitializeClient(){
    net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents.CHUNK_UNLOAD.register((w,chunk)->event(w,chunk,false));
    net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents.CHUNK_LOAD.register((w,chunk)->event(w,chunk,true));
    net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents.JOIN.register((handler,sender,server)->login(handler.player,"join"));
    net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(srv->{
      if(seen>=310||srv.getPlayerList().getPlayers().isEmpty())return;
      ++seen;
      if(seen<=110||seen%5==0)login(srv.getPlayerList().getPlayers().get(0),"end");
    });
    ClientTickEvents.END_CLIENT_TICK.register(this::run);net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents.GAME.register((msg,overlay)->log("notice "+tick+" "+msg.getString()));}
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


 final boolean small=false;
 final BlockPos bridge=new BlockPos(9,1,17);
 static final BlockPos QUAY=new BlockPos(12,70,-15);
 void steps(ServerPlayer p){
    var w=p.serverLevel();
    var end=QUAY.north(3).east(small?2:3);
    StringBuilder b=new StringBuilder();
    for(int i=1;i<=3;i++){
       var q=k.offset(bridge.east(i));
       b.append(w.getBlockState(q).is(Wayfarer.STEP)?"1":w.isEmptyBlock(q)?"0":"X");
    }
    var lamp=w.getBlockState(QUAY.north(3));
    int a=((Container)w.getBlockEntity(QUAY)).countItem(Items.BREAD);
    int h=p.getInventory().countItem(Items.BREAD);
    var box=(Container)w.getBlockEntity(k.offset(Whitecap.FREIGHT));
    int z=box.countItem(Items.BREAD);
    if(a+h+z!=1)log("FAIL stock "+a+" "+h+" "+z);
    var loaf=z>0?box.getItem(0):a>0?((Container)w.getBlockEntity(QUAY)).getItem(0):p.getInventory().getItem(6);
    log("freight "+tick+" "+a+" "+h+" "+z+" "+loaf.getHoverName().getString());
    log("steps "+tick+" "+w.getGameTime()+" "+d.bridge.length+" "+d.bridge.moving()+" "+b+" "+lamp.getValue(BerthLamp.SIGNAL)+" "+w.getBlockState(end)+" "+p.position()+" "+(Drive.aboard(p)==d));
 }
 record Stop(double x,double z,String name){}
 Stop[] path={
   new Stop(7.54,14.39,"cross"),new Stop(7.54,17.5,"turn"),new Stop(8.34,17.42,"ship"),new Stop(7.54,17.5,"open"),
   new Stop(12.47,17.5,"quay"),new Stop(15.53,17.5,"look"),
   new Stop(12.47,17.5,"cargo"),new Stop(7.57,17.5,"return"),
   new Stop(7.55,14.5,"aisle"),new Stop(.52,14.5,"home")
 };
 int next,walked,pause;
 void go(Minecraft c){
    if(next>=path.length){if(++pause>=28)c.stop();return;}
    Stop dest=path[next];var q=c.player.position();double dx=dest.x-q.x,dz=dest.z-31-q.z;
    if(++walked%5==0)log("foot "+tick+" "+next+" "+q+" "+c.player.onGround());
    if(pause>0){
       if(dest.name.equals("open")||dest.name.equals("return")){
          gaze(c,k.offset(bridge),.48,.92,.5);
          if(pause==74)click(c);
          if(pause==66||pause==44||pause==19)shoot(c,dest.name+pause);
          if(pause==36)server(c,p->check(d.bridge.length==(dest.name.equals("open")?2:0)&&!d.bridge.moving(),"bridge "+dest.name));
       }
       if(dest.name.equals("quay")||dest.name.equals("ship")){
          boolean pickup=dest.name.equals("ship");
          if(!pickup)aim(c,12.53,70.65,-14.48);
          else gaze(c,k.offset(Whitecap.FREIGHT),.55,.58,.42);
          if(pause==48)click(c);
          if(pause==27){
             log("screen "+dest.name+" "+(c.screen==null?"-":c.screen.getTitle().getString()));
             shoot(c,dest.name+"27");
          }
          if(pause==23){
             var menu=c.player.containerMenu;
             if(menu instanceof net.minecraft.world.inventory.ChestMenu&&menu.getSlot(0).getItem().isEmpty()!=pickup&&c.player.getInventory().getItem(6).isEmpty()==pickup){
                c.gameMode.handleInventoryMouseClick(menu.containerId,0,6,net.minecraft.world.inventory.ClickType.SWAP,c.player);
             }else log("FAIL inventory "+dest.name+" "+menu);
          }
          if(pause==13)shoot(c,dest.name+"13");
          if(pause==9&&c.screen!=null)c.screen.onClose();
       }
       if(dest.name.equals("look")){
         aim(c,13.54,70.66,-17.49);
         if(pause==6){
            away=1;
            server(c,p->{
               var w=p.serverLevel();
               if(Drive.aboard(p)!=null||!p.onGround())throw new IllegalStateException("not ashore");
               var camp=new BlockPos(416,69,416);
               for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++)
                   if(!w.isEmptyBlock(camp.offset(x,0,z)))throw new IllegalStateException("not clear");
               for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++)
                   w.setBlock(camp.offset(x,0,z),SPRUCE_PLANKS.defaultBlockState(),3);
               departed=true;
               w.setDefaultSpawnPos(camp.above(),0);
               p.connection.teleport(416.5,70.03,416.5,0,10);
               log("away start "+w.getGameTime());
            });
         }
       }
       if(pause==5)shoot(c,dest.name);
       if(--pause==0){next++;walked=0;}
       return;
    }
    if(Math.hypot(dx,dz)<.23){
      c.options.keyUp.setDown(false);
      pause=switch(dest.name){case "open","return"->90;case "quay","ship"->64;default->14;};
      log("arrive "+dest.name+" "+q);return;
    }
    c.player.setYRot((float)Math.toDegrees(-Math.atan2(dx,dz)));c.player.setXRot(14);
    c.options.keyUp.setDown(true);
    if(walked>125){c.options.keyUp.setDown(false);log("FAIL route "+dest.name+" "+q);shoot(c,"stuck");next=path.length;pause=0;}
 }
 void run(Minecraft c){
  if(c.getOverlay()!=null)return;
  if(!boot&&c.screen instanceof TitleScreen){boot=true;c.createWorldOpenFlows().loadLevel(c.screen,world);return;}
  if(c.player==null||c.level==null||c.screen instanceof ReceivingLevelScreen)return;
  tick++;
  if(tick<=105)log("arrival "+tick+" "+c.player.getY()+" "+(VSGameUtilsKt.getLoadedShipManagingPos(c.level,saved)!=null)+" "+c.level.hasChunkAt(saved));
  if(tick==95)server(c,p->{
    d=Drive.aboard(p);
    if(d==null){log("FAIL boarding");return;}
    k=d.getBlockPos();
    check(d.ownedBy(p)&&p.gameMode.getGameModeForPlayer()==GameType.SURVIVAL,"survival aboard retained");
  });
  if(tick<=100)return;
  if(k==null){if(tick==121)shoot(c,"lost");if(tick>=330)c.stop();return;}

  if(away>0){
     int elapsed=away++;
     if(elapsed%20==0)server(c,p->{
        var w=p.serverLevel();
        log("away "+elapsed+" "+w.getGameTime()+" "+p.position()+" "+w.hasChunkAt(QUAY)+" "+w.hasChunkAt(k)+" "+lostChunk+" "+restored);
     });
     if(elapsed==100)shoot(c,"far");
     if(elapsed==500)server(c,p->{
        check(lostChunk&&!p.serverLevel().hasChunkAt(QUAY),"unloaded barrel");
        log("away return "+p.serverLevel().getGameTime());
        p.connection.teleport(15.53,70.03,-13.5,90,20);
     });
     if(elapsed==625)server(c,p->{
         var w=p.serverLevel();
         check(restored&&w.hasChunkAt(QUAY),"reloaded barrel");
         if(!w.hasChunkAt(k)||!(w.getBlockEntity(k) instanceof Drive after))throw new IllegalStateException("core missing");
         d=after;
         check(d.bridge.length==2&&!d.bridge.moving(),"bridge after return");
         var stock=(Container)w.getBlockEntity(QUAY);
         check(stock.countItem(Items.BREAD)==1&&stock.getItem(0).getHoverName().getString().equals("海盐面包"),"loaf after return");
     });
     if(elapsed==655){shoot(c,"back");away=0;}
     return;
  }
  if(tick>105&&tick%2==0)server(c,this::steps);
  if(tick==124)server(c,p->{
     var box=(Container)p.serverLevel().getBlockEntity(k.offset(Whitecap.FREIGHT));
     check(box.getItem(0).is(Items.BREAD)&&box.getItem(0).getHoverName().getString().equals("海盐面包"),"same bread");
     check(!d.bridge.out()&&d.docked()&&k.equals(saved),"same berth");
  });
  if(tick>=170)go(c);
 }
}
