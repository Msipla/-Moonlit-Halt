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
 String state(ServerLevel w,int side){
    int x=4*side;
    StringBuilder out=new StringBuilder();
    for(int i=0;i<4;i++){
       int z=side>0?-16+i:-13-i;
       var s=w.getBlockState(k.offset(x,4,z));
       out.append(s.getValue(Valance.STAGE));
    }
    out.append(' ');
    for(int i=1;i<=2;i++){
       int z=side>0?-16+i:-13-i;
       var s=w.getBlockState(k.offset(x,3,z));
       out.append(s.getValue(Furniture.FOLDED)?1:0);
    }
    return out+" "+w.getBlockState(k.offset(x,3,side>0?-13:-16)).getValue(Interior.LIGHT);
 }

 BlockPos origin;
 static final BlockPos pantry=new BlockPos(6,2,8);
 void site(ServerPlayer p){
    var unit=Drive.aboard(p);
    if(unit==null||!unit.getBlockPos().equals(saved)||unit.bridge.out()||!unit.docked())throw new IllegalStateException("old berth "+p.position());
    check(unit.ownedBy(p)&&p.gameMode.getGameModeForPlayer()==GameType.SURVIVAL,"survival owner");
    var w=p.serverLevel();
    check(p.getInventory().getItem(4).getCount()==7&&p.getInventory().countItem(Items.TORCH)==7,"seven torches");
    check(w.getBlockState(new BlockPos(14,73,-13)).is(TORCH),"pier torch");
    var press=(PatternPress.Bed)w.getBlockEntity(saved.offset(-5,2,16));
    check(press.taught()&&!press.callsForParts()&&press.stowed()&&press.isEmpty(),"taught");
    origin=p.getRespawnPosition();
    w.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(true,w.getServer());
    d=unit;k=saved;
 }
 volatile boolean sleeping,woke;
 void sample(ServerPlayer p){
    var w=p.serverLevel();
    var left=((ParlorDesk.Locker)w.getBlockEntity(k.offset(pantry))).contents;
    var hand=p.getInventory();
    if(p.isSleeping())sleeping=true;
    if(sleeping&&!p.isSleeping()&&w.getDayTime()>=24000)woke=true;
    log("night "+w.getGameTime()+" "+tick+" "+w.getDayTime()+" "+state(w,1)+" "+state(w,-1)+" "+p.isSleeping()+" "+CabinRest.asleep(d)
       +" "+p.isAlive()+" "+p.getX()+" "+p.getY()+" "+p.getZ()+" "+(Drive.aboard(p)==d)+" "+Objects.equals(origin,p.getRespawnPosition())
       +" "+Whitecap.BRIDGE.sealed(w,k)+" "+p.getHealth()+" "+hand.countItem(Items.TORCH)+" "+left.countItem(Items.TORCH)
       +" "+p.isInWater()+" "+p.onGround()+" "+d.form()+" "+d.docked());
 }
 record Stop(double x,double z,String name){}
 Stop[] path={
    new Stop(7.51,14.51,"freight"),new Stop(5.45,14.51,"passage"),new Stop(5.45,9.52,"ovenDoor"),
    new Stop(4.21,9.52,"dining"),new Stop(4.21,8.53,"store"),new Stop(3.45,8.53,"turn"),
    new Stop(3.47,1.55,"galley"),new Stop(.5,1.45,"aisle"),new Stop(.5,-9.45,"door"),
    new Stop(.5,-14.50,"inside"),new Stop(2.46,-14.50,"bed"),new Stop(.5,-14.50,"morning"),
    new Stop(.5,-17,"helm"),new Stop(.5,-12.43,"open"),new Stop(.5,-9.52,"close"),
    new Stop(.5,1.46,"through"),new Stop(3.46,1.47,"back"),new Stop(3.46,8.52,"meal"),
    new Stop(4.21,8.53,"collect"),new Stop(4.21,9.52,"out"),new Stop(5.46,9.51,"corner"),
    new Stop(5.46,14.51,"aft"),new Stop(7.51,14.51,"home"),new Stop(7.51,17.5,"landing")
 };
 int next,walked,rest,finish;
 void failed(Minecraft c,String s){
    log("FAIL "+s);
    c.options.keyUp.setDown(false);
    shoot(c,"stop");
    next=path.length;rest=1;
 }
 void swap(Minecraft c,int slot,int bar){
    var menu=c.player.containerMenu;
    if(bar<0||!(menu instanceof net.minecraft.world.inventory.ChestMenu||menu instanceof net.minecraft.world.inventory.HopperMenu||menu instanceof net.minecraft.world.inventory.SmokerMenu)){
      log("FAIL inventory "+menu+" "+bar);return;
    }
    log("swap "+tick+" "+slot+" "+bar+" "+menu.getSlot(slot).getItem()+" "+c.player.getInventory().getItem(bar));
    c.gameMode.handleInventoryMouseClick(menu.containerId,slot,bar,net.minecraft.world.inventory.ClickType.SWAP,c.player);
 }
 void perform(Minecraft c,String name,int t){
    c.player.getInventory().selected=8;
    if(name.equals("door")||name.equals("close")||name.equals("open")){
       var pos=k.offset(0,2,-11);
       gaze(c,pos,.5,.74,.5);
       boolean open=c.level.getBlockState(pos).getValue(DoorBlock.OPEN);
       if(t==30&&(name.equals("close")==open))click(c);
    }else if(name.equals("bed")){
       if(t>180)gaze(c,k.offset(4,2,-15),.50,.41,.55);
       if(t==231)shoot(c,"evening");
       if(t==209)click(c);
       if(t==158)shoot(c,"rest");
       if(t<85)gaze(c,k.offset(4,3,-15),.5,.41,.89);
       if(t==18&&!woke){failed(c,"did not wake");return;}
    }else if(name.equals("helm")){
       gaze(c,k.offset(0,2,-19),.50,.87,.51);
       if(t==73)click(c);
       if(t==44){check(c.screen!=null,"at helm");shoot(c,"controls");}
       if(t==22&&c.screen!=null)c.screen.onClose();
    }else if(name.equals("store")||name.equals("collect")){
       boolean deposit=name.equals("store");
       if(deposit)gaze(c,k.offset(pantry),.01,.50,.5);
       else gaze(c,k.offset(pantry.above()),.1,.52,.5);
       if(t==90)click(c);
       if(t==65)shoot(c,name+"before");
       if(t==57)swap(c,0,4);
       if(t==42)shoot(c,name+"after");
       if(t==30&&c.screen!=null)c.screen.onClose();
       if(t==10)server(c,p->check(p.getInventory().countItem(Items.TORCH)==(deposit?0:7),"transfer "+name));
    }else if(name.equals("landing")){
       gaze(c,k.offset(Whitecap.LANDING),.48,.92,.5);
       if(t==12)server(c,p->check(!d.bridge.out()&&d.docked()&&Drive.aboard(p)==d&&p.serverLevel().getBlockState(new BlockPos(14,73,-13)).is(TORCH),"returned with quay light"));
    }
    if(t==4)shoot(c,name);
 }
 void go(Minecraft c){
    if(next>=path.length){
       c.options.keyUp.setDown(false);if(++finish==56){log("done "+tick+" "+woke);c.stop();}return;
    }
    var ship=VSGameUtilsKt.getLoadedShipManagingPos(c.level,k);
    if(ship==null){failed(c,"missing client ship");return;}
    Stop dest=path[next];
    var target=ship.getRenderTransform().getShipToWorld().transformPosition(new Vector3d(k.getX()+dest.x,k.getY()+2,k.getZ()+dest.z));
    var q=c.player.position();double dx=target.x-q.x,dz=target.z-q.z;
    if(rest>0){perform(c,dest.name,rest);if(--rest==0){next++;walked=0;}return;}
    if(Math.hypot(dx,dz)<.21){
       c.options.keyUp.setDown(false);
       rest=switch(dest.name){case "bed"->266;case "store","collect"->115;case "helm"->102;case "door","close","open","landing"->51;default->7;};
       log("arrive "+tick+" "+dest.name+" "+q+" "+Cockpit.running);return;
    }
    c.player.setYRot((float)Math.toDegrees(-Math.atan2(dx,dz)));c.player.setXRot(12);
    c.options.keyUp.setDown(true);
    if(q.y<69.25||++walked>230)failed(c,"stuck "+dest.name+" "+q+" "+dx+" "+dz);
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
