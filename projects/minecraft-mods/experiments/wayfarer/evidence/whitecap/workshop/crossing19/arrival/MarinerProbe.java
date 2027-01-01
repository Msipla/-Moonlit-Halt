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
    if(Math.abs(p.getY()-69.929)>.1||unit==null||!unit.getBlockPos().equals(saved)||unit.bridge.out()||!unit.docked())throw new IllegalStateException("old berth "+p.position());
    check(unit.ownedBy(p)&&p.gameMode.getGameModeForPlayer()==GameType.SURVIVAL,"survival owner");
    var w=p.serverLevel();
    check(p.getInventory().getItem(4).getCount()==7&&p.getInventory().countItem(Items.TORCH)==7,"seven torches");
    check(w.getBlockState(new BlockPos(14,73,-13)).is(TORCH),"pier torch");
    var press=(PatternPress.Bed)w.getBlockEntity(saved.offset(-5,2,16));
    check(press.taught()&&!press.callsForParts()&&press.stowed()&&press.isEmpty(),"taught");
    origin=p.getRespawnPosition();
    check(unit.form()==Hull.Mode.SEA&&Whitecap.BRIDGE.sealed(w,saved),"initial sea and dry room");
    if(!place(w))throw new IllegalStateException("pier placement");
    d=unit;k=saved;
 }
 static final BlockPos quay=new BlockPos(12,70,-103), beacon=quay.north(3);
 volatile int green,span,stored;
 boolean place(ServerLevel w){
    try{
       var origin=quay.offset(0,-7,-9);
       var n=NbtIo.readCompressed(new java.io.File("lantern.nbt"));
       var list=n.getList("blocks",Tag.TAG_COMPOUND);
       if(list.size()!=2081||!n.getList("entities",Tag.TAG_COMPOUND).isEmpty())return false;
       var pos=new ArrayList<BlockPos>();
       for(int i=0;i<list.size();i++){
          var tag=list.getCompound(i);
          if(tag.contains("nbt"))return false;
          var loc=tag.getList("pos",Tag.TAG_INT);
          var p=origin.offset(loc.getInt(0),loc.getInt(1),loc.getInt(2));
          var old=w.getBlockState(p);
          if(!old.isAir()&&!old.is(WATER)){log("FAIL occupied "+p+" "+old);return false;}
          pos.add(p);
       }
       var t=new StructureTemplate();
       t.load(w.holderLookup(net.minecraft.core.registries.Registries.BLOCK),n);
       var settings=new StructurePlaceSettings().setIgnoreEntities(true).setKeepLiquids(false);
       if(!t.placeInWorld(w,origin,origin,settings,w.random,Block.UPDATE_CLIENTS))return false;
       var palette=n.getList("palette",Tag.TAG_COMPOUND);
       int same=0;
       for(int i=0;i<pos.size();i++){
          var expected=palette.getCompound(list.getCompound(i).getInt("state")).getString("Name");
          if(net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(w.getBlockState(pos.get(i)).getBlock()).toString().equals(expected))same++;
       }
       log("shore "+same+" "+w.getGameTime());
       return same==2081&&((Container)w.getBlockEntity(quay)).isEmpty();
    }catch(java.io.IOException e){throw new RuntimeException(e);}
 }
 void sample(ServerPlayer p){
    var w=p.serverLevel();var ship=VSGameUtilsKt.getLoadedShipManagingPos(w,k);
    if(ship==null){log("FAIL no ship");return;}
    var home=ship.getShipToWorld().transformPosition(new Vector3d(k.getX()+.5,k.getY()+.5,k.getZ()+.5));
    var local=ship.getWorldToShip().transformPosition(new Vector3d(p.getX(),p.getY(),p.getZ())).sub(k.getX(),k.getY(),k.getZ());
    var press=(PatternPress.Bed)w.getBlockEntity(k.offset(-5,2,16));
    var hand=p.getInventory();
    boolean near=Math.abs(home.z+118.5)<34&&w.hasChunkAt(quay)&&w.hasChunkAt(beacon);
    int signal=near?w.getBlockState(beacon).getValue(BerthLamp.SIGNAL):-1;
    green=signal==2?green+1:0;span=d.bridge.moving()?-1:d.bridge.length;
    stored=near?((Container)w.getBlockEntity(quay)).countItem(Items.TORCH):-1;
    log("dock "+w.getGameTime()+" "+signal+" "+span+" "+stored+" "+d.cruising()+" "+p.getX()+" "+p.getZ()+" "+d.docked());
    log("trim "+w.getGameTime()+" "+tick+" "+d.form()+" "+ship.isStatic()+" "+home.x+" "+home.y+" "+home.z
       +" "+local.x+" "+local.y+" "+local.z+" "+(Drive.aboard(p)==d)+" "+p.isInWater()+" "+p.onGround()
       +" "+p.getHealth()+" "+Whitecap.BRIDGE.sealed(w,k)+" "+p.getAirSupply()+" "+hand.countItem(Items.TORCH)
       +" "+hand.countItem(Shuttle.RULE)+" "+press.taught()+" "+press.isEmpty()+" "+p.getY()+" "+Objects.equals(origin,p.getRespawnPosition()));
 }
 record Stop(double x,double z,String name){}
 Stop[] path={
    new Stop(.51,-17.50,"chart"),new Stop(.50,-12.56,"open"),new Stop(.50,-9.51,"close"),
    new Stop(.50,1.46,"walk"),new Stop(3.46,1.47,"turn"),new Stop(3.46,9.45,"counter"),
    new Stop(5.46,9.45,"pass"),new Stop(5.46,14.5,"aft"),new Stop(7.52,14.51,"cargo"),
    new Stop(7.53,17.5,"landing"),new Stop(11.42,17.5,"lip"),new Stop(13.49,17.5,"ashore"),
    new Stop(16.5,17.5,"hall"),new Stop(13.52,17.5,"back"),new Stop(7.53,17.50,"fold")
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
 int elapsed;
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
    }else if(name.equals("chart")){
       if(t>133)gaze(c,k.offset(0,2,-19),.50,.83,.51);
       if(t==142)click(c);
       if(t==109)key(c,"航图");
       if(t==79){
          var f=Cockpit.fix;log("nav "+tick+" "+f.x()+" "+f.z()+" "+f.track());
          if(c.screen instanceof Chart)press(c,c.screen.width/2-154+5+96,c.screen.height/2-113+19+96-88);
          else {failed(c,"chart");return;}
       }
       if(t==62)shoot(c,"route");
       if(t==53)key(c,"开始直航");
       if(t==32&&!Cockpit.running&&c.screen instanceof Chart){
          log("ready "+tick+" "+Cockpit.notice);
          if(Cockpit.notice.contains("已收妥"))key(c,"开始直航");
       }
       if(t==18&&c.screen instanceof Chart)c.screen.onClose();
       if(t==13&&c.screen!=null)c.screen.onClose();
       if(t==5&&!Cockpit.running){failed(c,"not moving "+Cockpit.notice);return;}
    }else if(name.equals("landing")){
       if(t==155&&(Cockpit.running||green<10)){
          if(elapsed%110==0){gaze(c,k.offset(9,2,13),.5,.5,.5);shoot(c,"arriving"+elapsed);}
          if(++elapsed>1800)failed(c,"arrival timeout "+green);
          else rest++;
          return;
       }
       gaze(c,k.offset(Whitecap.LANDING),.48,.92,.5);
       if(t==118)click(c);
       if(t==61)shoot(c,"span");
       if(t==24&&span!=2){failed(c,"unsafe length "+span);return;}
    }else if(name.equals("ashore")){
       aim(c,12.51,70.51,-102.015);
       if(t==158)click(c);
       if(t==123||t==70)swap(c,0,4);
       if(t==93)shoot(c,"seven");
       if(t==46&&c.screen!=null)c.screen.onClose();
       if(t==17)server(c,p->check(p.getInventory().countItem(Items.TORCH)==7&&stored==0,"all collected"));
    }else if(name.equals("hall")){
       if(t>55)aim(c,27,72,-102);else aim(c,2,72.4,-115);
       if(t==76||t==21)shoot(c,"hall"+t);
    }else if(name.equals("fold")){
       gaze(c,k.offset(Whitecap.LANDING),.48,.92,.5);
       if(t==84)click(c);
       if(t==25)server(c,p->check(!d.bridge.out()&&d.docked()&&Drive.aboard(p)==d&&green>20,"tied up"));
    }
    if(t==4)shoot(c,name);
 }
 void go(Minecraft c){
    if(next>=path.length){
       c.options.keyUp.setDown(false);if(++finish==56){log("done "+tick+" "+green);c.stop();}return;
    }
    var ship=VSGameUtilsKt.getLoadedShipManagingPos(c.level,k);
    if(ship==null){failed(c,"missing client ship");return;}
    Stop dest=path[next];
    var target=ship.getRenderTransform().getShipToWorld().transformPosition(new Vector3d(k.getX()+dest.x,k.getY()+2,k.getZ()+dest.z));
    var q=c.player.position();double dx=target.x-q.x,dz=target.z-q.z;
    if(rest>0){perform(c,dest.name,rest);if(--rest==0){next++;walked=0;}return;}
    if(Math.hypot(dx,dz)<.21){
       c.options.keyUp.setDown(false);
       rest=switch(dest.name){case "chart"->160;case "landing"->165;case "ashore"->190;case "open","close"->55;case "fold","hall"->109;default->11;};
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
    if(tick<=105)log("arrival "+tick+" "+c.player.position()+" "+c.player.onGround()+" "+c.player.getDeltaMovement().y);
    if(tick==109)server(c,this::site);
    if(tick<=134)return;
    if(k==null){if(tick>500)c.stop();return;}
    if(tick>163)go(c);
    if(tick>4670)c.stop();
 }
}
