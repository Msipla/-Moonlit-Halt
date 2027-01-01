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
 double[][] points={{-4.21,-28.10},{-3.42,-28.15},{-3.92,-27.91},{-3.94,-20.73},{-2.04,-20.64},{-4.29,-20.70},{-4.32,-24.45}};
 int next,steps,elapsed;
 boolean done;
 void site(ServerPlayer p){
    var unit=Drive.aboard(p);
    if(unit==null||!unit.docked()||!unit.ownedBy(p)||p.gameMode.getGameModeForPlayer()!=GameType.SURVIVAL)throw new IllegalStateException("cold "+p.position());
    k=unit.getBlockPos();d=unit;
    log("prewalk "+p.position());
    if(p.getY()<76.7){log("setup restore saved foot after cold load");p.connection.teleport(-4.33,77.04,-24.5,180,0);}
 }
 void lift(ServerPlayer p,int t){
    var w=p.serverLevel();var ship=VSGameUtilsKt.getLoadedShipManagingPos(w,k);
    var stock=Assembly.relative(Assembly.layout(p,k,ship));boolean open=d.slide.rooms.open(Whitecap.GARDEN_LIFT);
    var scan=Whitecap.GARDEN_LIFT.survey(stock,open);
    check(scan.error()==null&&scan.cargo().size()==136&&open==(t==144)&&!d.slide.moving(),"survey "+t+" "+open+" "+scan.error());
    check(p.getInventory().countItem(Items.DARK_PRISMARINE)==2,"dropped pair "+t);
    for(int z:new int[]{3,9})check(w.getBlockState(k.offset(-3,open?12:9,z)).is(WARPED_PLANKS)
          &&w.getBlockState(k.offset(-6,9,z)).is(DARK_PRISMARINE),"post "+t+" "+z);
    if(t==14||t==144){
       d.slide.rooms.order(d,p,Whitecap.GARDEN_LIFT,Cabins.TOGGLE);
       check(d.slide.moving(),"order "+t);
    }
 }
 void run(Minecraft c){
    if(c.getOverlay()!=null)return;
    if(!boot&&c.screen instanceof TitleScreen){boot=true;c.createWorldOpenFlows().loadLevel(c.screen,world);return;}
    if(c.player==null||c.level==null||c.screen instanceof ReceivingLevelScreen)return;
    tick++;
    if(tick==120)server(c,this::site);
    if(tick==150&&d==null)c.stop();
    if(k==null||tick<164)return;
    if(tick%6==0)server(c,p->log("walk "+tick+" "+p.position()+" "+p.getInventory().countItem(Items.DARK_PRISMARINE)+" "+p.getHealth()+" "+p.onGround()));
    if(next<points.length){
       var q=c.player.position();
       double dx=points[next][0]-q.x,dz=points[next][1]-q.z;
       if(++steps>86||q.y<76.7){log("FAIL walk "+next+" "+q);c.options.keyUp.setDown(false);c.stop();return;}
       if(Math.hypot(dx,dz)<.24){
          c.options.keyUp.setDown(false);log("arrive "+next+" "+q);
          next++;steps=0;return;
       }
       c.player.setYRot((float)Math.toDegrees(-Math.atan2(dx,dz)));c.player.setXRot(34);
       c.options.keyUp.setDown(true);return;
    }
    int t=++elapsed;
    if(t==2)gaze(c,k.offset(-3,9,6),.5,.46,.75);
    if(t==14||t==144||t==270)server(c,p->lift(p,t));
    if(t==10||t==80||t==132||t==266)shoot(c,"pair"+t);
    if(t==287)c.stop();
 }
}
