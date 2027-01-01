package dev.mispla.wayfarer;
import java.util.*;import org.valkyrienskies.mod.common.VSGameUtilsKt;import org.joml.Vector3d;
import net.fabricmc.api.ClientModInitializer;import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.*;import net.minecraft.client.gui.screens.*;import net.minecraft.world.level.*;import net.minecraft.core.*;
import net.minecraft.server.level.*;import net.minecraft.world.*;import net.minecraft.world.level.block.*;import net.minecraft.world.level.block.state.*;import net.minecraft.world.item.*;
import net.minecraft.world.phys.*;import static net.minecraft.world.level.block.Blocks.*;import static dev.mispla.wayfarer.Wayfarer.*;
import org.valkyrienskies.core.api.ships.LoadedServerShip;
import net.minecraft.nbt.*;
import net.minecraft.world.level.levelgen.structure.templatesystem.*;
public class MarinerProbe implements ClientModInitializer{
 volatile int tick;int warm;boolean boot;
 volatile Drive d;volatile BlockPos k;
 static void log(String v){System.out.println("CHECK/ "+v);}
 void server(Minecraft c,java.util.function.Consumer<ServerPlayer> action){var id=c.player.getUUID();var srv=c.getSingleplayerServer();srv.execute(()->{try{action.accept(srv.getPlayerList().getPlayer(id));}catch(Throwable t){log("FAIL "+t);t.printStackTrace();}});}
 void check(boolean v,String label){log((v?"OK ":"FAIL ")+label);}
 void shot(Minecraft c,String name){Screenshot.grab(c.gameDirectory,name+".png",c.getMainRenderTarget(),m->log(m.getString()));}
 final String world=System.getenv("SCENE");
 void chunk(String event,ServerLevel w,net.minecraft.world.level.chunk.LevelChunk chunk){
    var pos=chunk.getPos();
    if(w.dimension()==Level.OVERWORLD&&pos.x>=0&&pos.x<=2&&pos.z>=-7&&pos.z<=-6)
       log("port "+w.getGameTime()+" "+event+" "+pos.x+" "+pos.z);
 }
 public void onInitializeClient(){
    net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents.CHUNK_UNLOAD.register((w,chunk)->chunk("out",w,chunk));
    net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents.CHUNK_LOAD.register((w,chunk)->chunk("in",w,chunk));
    net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents.START.register(ctx->{if(tick>0)log("frame "+tick+" "+System.nanoTime());});
    net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.START_SERVER_TICK.register(s->log("start "+s.overworld().getGameTime()+" "+System.nanoTime()));
    net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(s->log("end "+s.overworld().getGameTime()+" "+System.nanoTime()));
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
 static final BlockPos box=new BlockPos(12,70,-103),lamp=box.north(3);
 volatile int span;
 void site(ServerPlayer p){
    var w=p.serverLevel();
    log("spawn "+w.getSharedSpawnPos().toShortString());
    var unit=(Drive)w.getBlockEntity(saved);
    var hand=p.getInventory();
    if(unit==null||!unit.bridge.out()||!unit.docked()||!unit.ownedBy(p)||Drive.aboard(p)!=unit
       ||p.gameMode.getGameModeForPlayer()!=GameType.SURVIVAL||Math.abs(p.getX()-11.7)>.05
       ||Math.abs(p.getY()-69.92)>.05||Math.abs(p.getZ()+101.94)>.05
       ||!hand.getItem(2).is(Shuttle.RULE)||hand.countItem(Items.LANTERN)!=2
       ||!((Container)w.getBlockEntity(box)).isEmpty()
       ||((Container)w.getBlockEntity(saved.offset(Whitecap.FREIGHT))).countItem(Items.LANTERN)!=2)
       throw new IllegalStateException("not at the old stop "+p.position());
    log("obstacle "+w.getBlockState(box)+" "+p.getBoundingBox());
    log("ready "+w.getGameTime()+" "+w.getDayTime());
    d=unit;k=saved;
 }
 volatile int green;
 void sample(ServerPlayer p){
    var w=p.serverLevel();
    var ship=VSGameUtilsKt.getLoadedShipManagingPos(w,k);
    if(ship==null){log("FAIL missing ship");return;}
    var home=ship.getShipToWorld().transformPosition(new Vector3d(k.getX()+.5,k.getY()+.5,k.getZ()+.5));
    var local=ship.getWorldToShip().transformPosition(new Vector3d(p.getX(),p.getY(),p.getZ())).sub(k.getX(),k.getY(),k.getZ());
    var to=(Container)w.getBlockEntity(k.offset(Whitecap.FREIGHT));
    var hand=p.getInventory();
    var cursor=p.containerMenu.getCarried();
    int light=-1,stock=-1,press=-1,mid=-1,coal=-1;
    // Only peek at the two work chunks if both are in memory.
    if(w.getChunkSource().getChunkNow(0,-7)!=null&&w.getChunkSource().getChunkNow(1,-7)!=null){
       light=w.getBlockState(lamp).getValue(BerthLamp.SIGNAL);
       stock=((Container)w.getBlockEntity(box)).countItem(Items.LANTERN);
       press=((Container)w.getBlockEntity(box.east())).countItem(Items.TORCH);
       mid=((Container)w.getBlockEntity(box.east(2))).countItem(Items.TORCH);
       coal=((Container)w.getBlockEntity(box.east(4))).countItem(Items.COAL);
    }
    green=light==2?green+1:0;span=d.bridge.moving()?-1:d.bridge.length;
    log("edge "+w.getGameTime()+" "+p.getX()+" "+p.getZ()+" "+p.getBoundingBox().minZ);
    log("cargo "+w.getGameTime()+" "+light+" "+span+" "+stock+" "+to.countItem(Items.LANTERN)
       +" "+hand.countItem(Items.LANTERN)+" "+(p.getOffhandItem().is(Items.LANTERN)?p.getOffhandItem().getCount():0)
       +" "+(cursor.is(Items.LANTERN)?cursor.getCount():0)+" "+press+" "+mid+" "+coal);
    log("trim "+w.getGameTime()+" "+tick+" "+d.form()+" "+ship.isStatic()+" "+home.x+" "+home.y+" "+home.z
       +" "+local.x+" "+local.y+" "+local.z+" "+(Drive.aboard(p)==d)+" "+p.isInWater()+" "+p.onGround()
       +" "+p.getHealth()+" "+Whitecap.BRIDGE.sealed(w,k)+" "+p.getAirSupply()+" "+hand.countItem(Items.TORCH)
       +" "+hand.countItem(Shuttle.RULE)+" "+d.cruising()+" "+d.docked()+" "+p.getY());
 }
 record Stop(double x,double z,String name){}
 Stop[] path={
    new Stop(11.70,-101.47,"step"),new Stop(13.44,-101.44,"work"),new Stop(16.55,-101.48,"hall"),
    new Stop(13.42,-101.54,"lane"),new Stop(11.55,-101.56,"lip"),new Stop(8.44,-101.92,"deck"),
    new Stop(11.41,-101.58,"turn"),new Stop(13.44,-101.46,"quay"),new Stop(16.55,-101.50,"hall2")
 };
 int next,walked,rest,finish;
 void perform(Minecraft c,String name,int t){
    if(name.startsWith("hall")){
       aim(c,5,72,-113);
       if(t==13)server(c,p->check(Drive.aboard(p)==null&&span==2&&green>25,"ashore"));
    }else if(name.equals("deck")){
       aim(c,15,70,-101);
       if(t==13)server(c,p->check(Drive.aboard(p)==d&&span==2&&green>25,"aboard"));
    }else aim(c,13.92,70.64,-102.5);
    if(t==7)shoot(c,name);
 }
 void failed(Minecraft c,String s){
    log("FAIL "+s);
    c.options.keyUp.setDown(false);
    shoot(c,"stop");
    next=path.length;rest=1;
 }
 void go(Minecraft c){
    if(next>=path.length){
       c.options.keyUp.setDown(false);if(++finish==56){log("done "+tick+" "+green);c.stop();}return;
    }
    Stop dest=path[next];
    var q=c.player.position();double dx=dest.x-q.x,dz=dest.z-q.z;
    if(rest>0){perform(c,dest.name,rest);if(--rest==0){next++;walked=0;}return;}
    if(Math.hypot(dx,dz)<.21){
       c.options.keyUp.setDown(false);
       rest=31;
       log("arrive "+tick+" "+dest.name+" "+q+" "+Cockpit.running);return;
    }
    c.player.setYRot((float)Math.toDegrees(-Math.atan2(dx,dz)));c.player.setXRot(12);
    c.options.keyUp.setDown(true);
    if(q.y<69.3||++walked>230)failed(c,"stuck "+dest.name+" "+q+" "+dx+" "+dz);
 }
 void run(Minecraft c){
    if(c.getOverlay()!=null)return;
    if(!boot&&c.screen instanceof TitleScreen){boot=true;c.createWorldOpenFlows().loadLevel(c.screen,world);return;}
    if(c.player==null||c.level==null||c.screen instanceof ReceivingLevelScreen)return;
    tick++;
    if(tick==1)log("renderer "+com.mojang.blaze3d.platform.GlUtil.getRenderer());
    if(tick<=105)log("arrival "+tick+" "+c.player.position()+" "+c.player.onGround()+" "+c.player.getDeltaMovement().y);
    if(tick==109)server(c,this::site);
    if(tick<=134)return;
    if(k==null){if(tick>500)c.stop();return;}
    if(tick>163)go(c);
    if(tick>1150)c.stop();
 }
}
