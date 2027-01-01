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
 private BlockPos start;
 void site(ServerPlayer p){
    var w=p.serverLevel();
    var at=new BlockPos(-28669952,119,12290048);
    var ship=VSGameUtilsKt.getLoadedShipManagingPos(w,at);
    var unit=(Drive)w.getBlockEntity(at);
    if(ship==null||!ship.isStatic()||unit==null||!unit.ownedBy(p)||!unit.docked()||unit.bridge.out()
       ||p.gameMode.getGameModeForPlayer()!=GameType.SURVIVAL||!p.getInventory().isEmpty())throw new IllegalStateException("old boat");
    var q=ship.getShipToWorld().transformPosition(new Vector3d(at.getX()+7.52,at.getY()+2.03,at.getZ()+17.5));
    start=BlockPos.containing(q.x+2,q.y-1,q.z);
    log("start "+q.x+" "+q.y+" "+q.z+" "+start);
    p.connection.teleport(q.x,q.y,q.z,-90,30);k=at;d=unit;
 }
 void pier(ServerPlayer p,int t){
    var w=p.serverLevel();var post=start.east(2).above();
    if(d.bridge.out())throw new IllegalStateException("bridge still out");
    if(t==326){
       if(!w.isEmptyBlock(post))throw new IllegalStateException("test location taken");
       w.setBlock(post,SMOOTH_QUARTZ.defaultBlockState(),3);
    }else{
       if(!w.getBlockState(post).is(SMOOTH_QUARTZ))throw new IllegalStateException("test post missing");
       w.removeBlock(post,false);
       for(int x=3;x<=6;x++)for(int z=-1;z<=1;z++){
          var a=start.offset(x,0,z);
          if(!w.isEmptyBlock(a))throw new IllegalStateException("test dock taken");
          w.setBlock(a,BIRCH_PLANKS.defaultBlockState(),3);
       }
    }
 }
 void run(Minecraft c){
    if(c.getOverlay()!=null)return;
    if(!boot&&c.screen instanceof TitleScreen){boot=true;c.createWorldOpenFlows().loadLevel(c.screen,world);return;}
    if(c.player==null||c.level==null||c.screen instanceof ReceivingLevelScreen)return;
    tick++;int t=tick;
    if(t==124)server(c,this::site);
    if(t==174&&d==null)c.stop();
    if(k==null)return;
    if(t==326||t==495)server(c,p->pier(p,t));
    if(t==180||t==341||t==509||t==704)gaze(c,k.offset(Whitecap.LANDING),.48,.92,.5);
    if(List.of(204,270,362,426,530,728).contains(t))click(c);
    if(List.of(212,243,309,390,464,564,644,765).contains(t))shoot(c,"span"+t);
    if(List.of(243,309,390,464,564,765).contains(t))server(c,p->{
       int n=t==243?3:t==390?1:t==564?2:0;
       check(n==d.bridge.length&&!d.bridge.moving(),"span "+t+" "+n+" actual "+d.bridge.length);
    });
    if(t>=588&&t<=698){
        c.player.setXRot(20);
        boolean back=t>=646;
        c.player.setYRot(back?90:-90);
        c.options.keyUp.setDown(back?c.player.getX()>7.8:c.player.getX()<13.68);
        if(t==698)c.options.keyUp.setDown(false);
        server(c,p->log("walk "+t+" "+p.getX()+" "+p.getY()+" "+p.getZ()+" "+p.onGround()+" "+p.isInWater()
           +" "+p.getHealth()+" "+(Drive.aboard(p)==d)));
    }
    if(t==796)c.stop();
 }
}
