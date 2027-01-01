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
 net.minecraft.world.entity.item.ItemEntity cam;
 void view(Minecraft c,double x,double y,double z,double tx,double ty,double tz){
  if(cam==null)cam=new net.minecraft.world.entity.item.ItemEntity(c.level,0,0,0,new ItemStack(Items.CLOCK));double dx=tx-x,dy=ty-y,dz=tz-z;
  float a=(float)Math.toDegrees(-Math.atan2(dx,dz)),b=(float)Math.toDegrees(-Math.atan2(dy,Math.hypot(dx,dz)));
  cam.moveTo(x,y-cam.getEyeHeight(),z,a,b);cam.setYRot(a);cam.setXRot(b);cam.setOldPosAndRot();if(c.getCameraEntity()!=cam)c.setCameraEntity(cam);cam.setYRot(a);cam.setXRot(b);c.options.hideGui=true;}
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
 static final BlockPos box=new BlockPos(12,70,-103),lamp=box.north(3);
 volatile int span;
 void site(ServerPlayer p){
    var w=p.serverLevel();
    var unit=(Drive)w.getBlockEntity(saved);
    if(unit==null||!unit.bridge.out()||!unit.docked()||!unit.ownedBy(p)
       ||Math.abs(p.getY()-70)>.01||p.gameMode.getGameModeForPlayer()!=GameType.SURVIVAL)
        throw new IllegalStateException("wrong berth "+p.position());
    var rack=(Container)w.getBlockEntity(box);
    var hand=p.getInventory();
    if(!hand.getItem(2).is(Shuttle.RULE)||hand.countItem(Items.LANTERN)!=0||!p.getOffhandItem().isEmpty()
       ||rack.countItem(Items.LANTERN)!=1||!w.getBlockState(box.east(2).above(3)).is(LANTERN)
       ||!((Container)w.getBlockEntity(saved.offset(Whitecap.FREIGHT))).isEmpty())
        throw new IllegalStateException("not a fresh handoff");
    for(int dx:new int[]{1,3}){
       var bed=(PatternPress.Bed)w.getBlockEntity(box.east(dx));
       if(!bed.taught()||!bed.callsForParts()||bed.paused())throw new IllegalStateException("offline press "+dx);
    }
    log("ready "+w.getGameTime()+" "+w.getDayTime());
    d=unit;k=saved;
 }
 String stock(Container c){
    if(c==null)return "-";
    return c.countItem(Items.TORCH)+"/"+c.countItem(Items.IRON_NUGGET)+"/"+c.countItem(Items.LANTERN)+"/"
       +c.countItem(Items.COAL)+"/"+c.countItem(Items.STICK)+"/"+c.countItem(PatternPress.BLOCK.asItem())+"/"+c.countItem(Carousel.BLOCK.asItem());
 }
 void sample(ServerPlayer p){
    var w=p.serverLevel();int light=w.getBlockState(lamp).getValue(BerthLamp.SIGNAL);
    span=d.bridge.moving()?-1:d.bridge.length;
    var counts=new StringBuilder(stock(p.getInventory()));
    var freight=(Container)w.getBlockEntity(k.offset(Whitecap.FREIGHT));
    log("cargo "+w.getGameTime()+" "+freight.countItem(Items.LANTERN)+" "+p.getOffhandItem().is(Items.LANTERN)
       +" "+p.getInventory().countItem(Items.LANTERN));
    for(int i=0;i<=4;i++)counts.append(" ").append(stock((Container)w.getBlockEntity(box.east(i))));
    boolean press=w.getBlockState(box.east(3)).is(PatternPress.BLOCK);
    boolean wheel=w.getBlockState(box.east(4)).is(Carousel.BLOCK);
    var desk=(PatternPress.Bed)w.getBlockEntity(box.east());
    var supply=(PatternPress.Bed)w.getBlockEntity(box.east(3));
    boolean hung=w.getBlockState(box.east(2).above(3)).is(LANTERN);
    var ledge=box.east(2).south().above();
    log("work "+w.getGameTime()+" "+supply.taught()+" "+supply.callsForParts()+" "+hung+" "+w.getBrightness(LightLayer.BLOCK,ledge)
       +" "+p.containerMenu.getCarried().getCount()+" "+p.containerMenu.getCarried().is(Items.TORCH));
    log("shop "+w.getGameTime()+" "+counts+" "+press+" "+wheel+" "+desk.taught()+" "+desk.callsForParts());
    log("way "+w.getGameTime()+" "+tick+" "+light+" "+span+" "+(Drive.aboard(p)==d)+" "+p.isInWater()
       +" "+p.onGround()+" "+p.getHealth()+" "+d.docked()+" "+p.getX()+" "+p.getY()+" "+p.getZ());
 }
 record Stop(double x,double z,String name,int duration){}
 Stop[] path={
    new Stop(13.29,-101.52,"sample",158),
    new Stop(17.81,-101.51,"out",15),new Stop(17.81,-104.49,"lane",15),
    new Stop(12.6,-104.51,"pier",102),
    new Stop(17.81,-104.49,"back",15),new Stop(17.78,-101.50,"quay",15),
    new Stop(8.48,-101.52,"cross",16),new Stop(8.49,-104.39,"deck",102),
    new Stop(9.46,-104.39,"pair",215),new Stop(8.49,-104.48,"receipt",405),
    new Stop(8.46,-101.52,"fold",136)
 };
 void perform(Minecraft c,String name,int t){
    var inv=c.player.getInventory();
    inv.selected=2;
    if(name.equals("sample")){
       inv.selected=8;
       aim(c,12.52,70.53,-102.012);
       if(t==139)click(c);
       if(t==108)swap(c,0,40);
       if(t==80&&c.screen!=null)c.screen.onClose();
       if(t==36)server(c,p->check(p.getOffhandItem().is(Items.LANTERN),"one in offhand"));
    }else if(name.equals("pier")||name.equals("deck")){
       boolean deck=name.equals("deck"),lens=t>46;
       if(deck)gaze(c,k.offset(lens?Whitecap.BERTH:Whitecap.FREIGHT),.47,.56,.53);
       else aim(c,12.50,70.55,lens?-105.5:-102.56);
       c.options.keyShift.setDown(t<=43&&t>18);
       if(t==74||t==31)click(c);
       if(t==55)shoot(c,name+"-first");
       if(t==13&&c.screen!=null){log("FAIL regular inventory");c.screen.onClose();}
    }else if(name.equals("pair")){
       if(t>154){
          gaze(c,k.offset(Whitecap.BERTH),.55,.65,.64);
          c.options.keyShift.setDown(t>167);
          if(t==182)click(c);
          if(t==156)shoot(c,"target");
       }else if(t>93)gaze(c,k.offset(Whitecap.BERTH),.55,.58,.59);
       else aim(c,12.43,70.54,-105.46);
       if(t==120||t==80)click(c);
       if(t==100||t==58)shoot(c,"pair"+t);
    }else if(name.equals("receipt")){
       inv.selected=8;
       gaze(c,k.offset(Whitecap.FREIGHT),.43,.6,.28);
       if(t==78)click(c);
       if(t==44)shoot(c,"hold");
       if(t==22&&c.screen!=null)c.screen.onClose();
    }else if(name.equals("fold")){
       inv.selected=8;
       gaze(c,k.offset(Whitecap.LANDING),.48,.92,.5);
       if(t==112)click(c);
       if(t==49)server(c,p->{
           var w=p.serverLevel();
           check(!d.bridge.out()&&Drive.aboard(p)==d&&d.docked(),"moored");
           check(p.getOffhandItem().is(Items.LANTERN)&&p.getInventory().countItem(Items.LANTERN)==1,"sample");
           check(((Container)w.getBlockEntity(box)).countItem(Items.LANTERN)==1,"one for the next ship");
           check(((Container)w.getBlockEntity(k.offset(Whitecap.FREIGHT))).countItem(Items.LANTERN)==1,"one for the house");
       });
    }
    if(t==5)shoot(c,name);
 }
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
 void go(Minecraft c){
    if(next>=path.length){
       c.options.keyUp.setDown(false);
       if(++finish<37){view(c,17.41,72.02,-99.73,14.23,71.39,-102.49);if(finish==31)shoot(c,"awning");}
       else if(finish<66){view(c,16.72,71.86,-100.45,14.76,70.58,-102.51);if(finish==61)shoot(c,"benches");}
       else if(finish<94){view(c,17.41,71.48,-100.16,11.15,71.52,-103.4);if(finish==89)shoot(c,"counter");}
       else if(finish<135){view(c,27.94,78.6,-141.45,9.37,72.04,-113.2);if(finish==129)shoot(c,"inlet");}
       else if(finish<170){view(c,19.21,73.51,-97.24,7.67,71,-104.57);if(finish==165)shoot(c,"loft");}
       else if(finish==172){c.setCameraEntity(c.player);c.options.hideGui=false;}
       else if(finish==193){log("done "+tick+" "+span);c.stop();}
       return;
    }
    var dest=path[next];
    var q=c.player.position();double dx=dest.x-q.x,dz=dest.z-q.z;
    if(rest>0){perform(c,dest.name,rest);if(--rest==0){next++;walked=0;}return;}
    if(Math.hypot(dx,dz)<.21){
       c.options.keyUp.setDown(false);
       rest=dest.duration;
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
    if(k==null){if(tick>230)c.stop();return;}
    if(tick>163)go(c);
    if(tick>4670)c.stop();
 }
}
