package dev.mispla.wayfarer;
import java.util.*;import org.valkyrienskies.mod.common.VSGameUtilsKt;import org.joml.Vector3d;
import net.fabricmc.api.ClientModInitializer;import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.*;import net.minecraft.client.gui.screens.*;import net.minecraft.world.level.*;import net.minecraft.core.*;
import net.minecraft.server.level.*;import net.minecraft.world.*;import net.minecraft.world.level.block.*;import net.minecraft.world.level.block.state.*;import net.minecraft.world.item.*;
import net.minecraft.world.phys.*;import static net.minecraft.world.level.block.Blocks.*;import static dev.mispla.wayfarer.Wayfarer.*;
import org.valkyrienskies.core.api.ships.LoadedServerShip;
public class MarinerProbe implements ClientModInitializer{
 volatile int tick;int warm;boolean boot;
 volatile Drive d;volatile BlockPos k;
 static void log(String v){System.out.println("CHECK/ "+v);}
 void server(Minecraft c,java.util.function.Consumer<ServerPlayer> action){var id=c.player.getUUID();var srv=c.getSingleplayerServer();srv.execute(()->{try{action.accept(srv.getPlayerList().getPlayer(id));}catch(Throwable t){log("FAIL "+t);t.printStackTrace();}});}
 void check(boolean v,String label){log((v?"OK ":"FAIL ")+label);}
 void shot(Minecraft c,String name){Screenshot.grab(c.gameDirectory,name+".png",c.getMainRenderTarget(),m->log(m.getString()));}
 final String world=System.getenv("SCENE");
 public void onInitializeClient(){
    net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents.START.register(ctx->{if(tick>0)log("frame "+tick+" "+System.nanoTime());});
    net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.START_SERVER_TICK.register(s->log("start "+s.overworld().getGameTime()+" "+System.nanoTime()));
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
 void press(Minecraft c,int x,int y){if(c.screen==null){log("FAIL no screen at "+tick);return;}var screen=c.screen; boolean ok=screen.mouseClicked(x,y,0);log("press "+x+" "+y+" "+screen.getTitle().getString()+" "+ok);if(c.screen==screen)screen.mouseReleased(x,y,0);}
 void key(Minecraft c,String name){if(c.screen!=null)for(var widget:c.screen.children())if(widget instanceof net.minecraft.client.gui.components.AbstractWidget a&&a.getMessage().getString().equals(name)){press(c,a.getX()+a.getWidth()/2,a.getY()+a.getHeight()/2);return;}log("FAIL Missing "+name+" screen "+c.screen);}
 BlockPos origin;
 void site(ServerPlayer p){
    var unit=Drive.aboard(p);
    if(Math.abs(p.getY()-72)>.1||unit==null||!unit.getBlockPos().equals(saved)||unit.bridge.out()||!unit.docked())throw new IllegalStateException("old berth "+p.position());
    check(unit.ownedBy(p)&&p.gameMode.getGameModeForPlayer()==GameType.SURVIVAL,"survival owner");
    var w=p.serverLevel();
    check(p.getInventory().getItem(4).getCount()==7&&p.getInventory().countItem(Items.TORCH)==7,"seven torches");
    check(w.getBlockState(new BlockPos(14,73,-13)).is(TORCH),"pier torch");
    var press=(PatternPress.Bed)w.getBlockEntity(saved.offset(-5,2,16));
    check(press.taught()&&!press.callsForParts()&&press.stowed()&&press.isEmpty(),"taught");
    origin=p.getRespawnPosition();
    check(unit.form()==Hull.Mode.LAND,"initial land");
    d=unit;k=saved;
 }
 volatile String locked="";volatile int age;
 void sample(ServerPlayer p){
    var w=p.serverLevel();var ship=VSGameUtilsKt.getLoadedShipManagingPos(w,k);
    if(ship==null){log("FAIL no ship");return;}
    var home=ship.getShipToWorld().transformPosition(new Vector3d(k.getX()+.5,k.getY()+.5,k.getZ()+.5));
    var local=ship.getWorldToShip().transformPosition(new Vector3d(p.getX(),p.getY(),p.getZ())).sub(k.getX(),k.getY(),k.getZ());
    var press=(PatternPress.Bed)w.getBlockEntity(k.offset(-5,2,16));
    var hand=p.getInventory();
    var state=ship.isStatic()?d.form().name():"moving";age=locked.equals(state)?age+1:1;locked=state;
    log("trim "+w.getGameTime()+" "+tick+" "+d.form()+" "+ship.isStatic()+" "+home.x+" "+home.y+" "+home.z
       +" "+local.x+" "+local.y+" "+local.z+" "+(Drive.aboard(p)==d)+" "+p.isInWater()+" "+p.onGround()
       +" "+p.getHealth()+" "+Whitecap.BRIDGE.sealed(w,k)+" "+p.getAirSupply()+" "+hand.countItem(Items.TORCH)
       +" "+hand.countItem(Shuttle.RULE)+" "+press.taught()+" "+press.isEmpty()+" "+p.getY()+" "+Objects.equals(origin,p.getRespawnPosition()));
 }
 record Stop(double x,double z,String name){}
 Stop[] path={
    new Stop(7.51,14.51,"freight"),new Stop(5.45,14.51,"passage"),new Stop(5.45,9.52,"ovenDoor"),
    new Stop(3.45,9.52,"dining"),new Stop(3.47,1.55,"galley"),new Stop(.5,1.45,"aisle"),
    new Stop(.5,-9.45,"open"),new Stop(.5,-12.45,"close"),new Stop(.5,-17.06,"helm")
 };
 int next,walked,rest,finish;
 void failed(Minecraft c,String s){
    log("FAIL "+s);
    c.options.keyUp.setDown(false);
    shoot(c,"stop");
    next=path.length;rest=1;
 }
 String[] keys={"浮航","飞行","浮航","潜航","浮航"}, targets={"SEA","AIR","SEA","DIVE","SEA"};
 int order,elapsed;
 void perform(Minecraft c,String name,int t){
    c.player.getInventory().selected=8;
    if(name.equals("open")||name.equals("close")){
       var pos=k.offset(0,2,-11);
       var state=c.level.getBlockState(pos);
       if(!state.is(WARPED_DOOR)){failed(c,"no door");return;}
       var centre=state.getShape(c.level,pos).bounds().getCenter();
       gaze(c,pos,centre.x,.65,centre.z);
       if(t==34&&(name.equals("close")==state.getValue(DoorBlock.OPEN)))click(c);
       if(t==7)server(c,p->check(Whitecap.BRIDGE.sealed(p.serverLevel(),k)==name.equals("close"),name));
    }else if(name.equals("helm")){
       if(t>=96)gaze(c,k.offset(0,2,-19),.50,.87,.51);
       if(t==103)click(c);
       if(t==73)shoot(c,"controls");
       if(t==55){
          if(c.screen==null){failed(c,"no panel");return;}
          if(elapsed==0){
             log("order "+order+" "+tick+" "+keys[order]+" "+locked);
             key(c,keys[order]);
          }
          if(++elapsed==31||elapsed==93||elapsed==143)shoot(c,"stroke"+order+"-"+elapsed);
          if(elapsed%24==0)log("display "+tick+" "+Cockpit.mode+" "+Cockpit.running+" "+Cockpit.notice);
          if(elapsed>640){failed(c,"timeout "+order+" "+locked+" "+Cockpit.notice);return;}
          if(locked.equals(targets[order])&&age>=45&&!Cockpit.running&&ShiftDisplay.approach()==null&&ShiftDisplay.current()==null){
             log("settled "+order+" "+tick+" "+locked);
             shoot(c,"settled"+order);
             order++;elapsed=0;
          }
          if(order<keys.length)rest++;
       }
       if(t==30&&c.screen!=null)c.screen.onClose();
       if(t==20)server(c,p->check(Drive.aboard(p)==d&&d.docked()&&d.form()==Hull.Mode.SEA&&Whitecap.BRIDGE.sealed(p.serverLevel(),k),"surface"));
    }
    if(t==4)shoot(c,name);
 }
 void go(Minecraft c){
    if(next>=path.length){
       c.options.keyUp.setDown(false);if(++finish==56){log("done "+tick+" "+order);c.stop();}return;
    }
    var ship=VSGameUtilsKt.getLoadedShipManagingPos(c.level,k);
    if(ship==null){failed(c,"missing client ship");return;}
    Stop dest=path[next];
    var target=ship.getRenderTransform().getShipToWorld().transformPosition(new Vector3d(k.getX()+dest.x,k.getY()+2,k.getZ()+dest.z));
    var q=c.player.position();double dx=target.x-q.x,dz=target.z-q.z;
    if(rest>0){perform(c,dest.name,rest);if(--rest==0){next++;walked=0;}return;}
    if(Math.hypot(dx,dz)<.21){
       c.options.keyUp.setDown(false);
       rest=switch(dest.name){case "helm"->131;case "open","close"->56;default->7;};
       log("arrive "+tick+" "+dest.name+" "+q+" "+Cockpit.running);return;
    }
    c.player.setYRot((float)Math.toDegrees(-Math.atan2(dx,dz)));c.player.setXRot(12);
    c.options.keyUp.setDown(true);
    if(q.y<67.25||++walked>230)failed(c,"stuck "+dest.name+" "+q+" "+dx+" "+dz);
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
    if(tick>163)go(c);
    if(tick>4670)c.stop();
 }
}
