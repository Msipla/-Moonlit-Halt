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
 void setup(ServerPlayer p){
   var w=p.serverLevel();
   p.setGameMode(GameType.CREATIVE);
   for(int x=-4;x<=4;x++)for(int z=0;z<9;z++)w.setBlock(new BlockPos(x,68,z),SPRUCE_PLANKS.defaultBlockState(),3);
   p.connection.teleport(.5,69.04,3.5,180,0);
   var kit=Hull.build(Whitecap.ID);
   var m=kit.blocks();log("blueprint "+kit.size()+" blocks="+m.size());
   for(var room:List.of(Whitecap.LIBRARY,Whitecap.GARDEN_LIFT)){
     var survey=room.survey(m,false);
     check(survey.error()==null&&!survey.cargo().isEmpty(),"valid "+room.title());
     log("room "+room.title()+" "+survey.error()+" "+survey.fault()+" weight="+survey.cargo().size());
   }
   var rig=RigPlan.survey(m);
   for(var from:Hull.Mode.values())for(var to:Hull.Mode.values()){
     var fail=rig.inspect(m::containsKey,from,to);
     if(fail!=null)log("FAIL "+from+"/"+to+" "+fail.message());
   }
   log("rig "+rig.mounts().size());
   p.getInventory().setItem(0,new ItemStack(KIT));p.getInventory().selected=0;
 }
 void launch(ServerPlayer p){
   var w=p.serverLevel();var click=new BlockPos(0,68,0);
   log("choice "+Design.settings(p.getMainHandItem()));
   long t=System.nanoTime();String result=Hull.launch(w,click,p,Whitecap.ID);
   deployed=result==null;log("launch "+result+" ms="+(System.nanoTime()-t)/1000000);
 }
 volatile boolean deployed;
 void cabin(ServerPlayer p){
    var unit=Drive.aboard(p);
    if(unit==null)return;
    d=unit;
    var w=p.serverLevel();
    check(d.ownedBy(p)&&d.docked()&&Whitecap.BRIDGE.sealed(w,d.getBlockPos()),"sealed owner");
    var ship=VSGameUtilsKt.getLoadedShipManagingPos(w,d.getBlockPos());
    check(ship.isStatic(),"still");
    var here=d.getBlockPos();
    var dest=ship.getShipToWorld().transformPosition(new Vector3d(here.getX()+7.52,here.getY()+2.03,here.getZ()+17.5));
    log("pier "+dest.x+" "+dest.y+" "+dest.z);
    if(Math.abs(dest.x-7.52)>.05||Math.abs(dest.y-72.03)>.05||Math.abs(dest.z+13.5)>.05)throw new IllegalStateException("misaligned");
    for(int x=12;x<=17;x++)for(int z=-16;z<=-12;z++){
       var a=new BlockPos(x,71,z);
       if(!w.isEmptyBlock(a))throw new IllegalStateException("occupied");
       w.setBlock(a,(z==-14?BIRCH_PLANKS:x==12||x==17?STRIPPED_DARK_OAK_WOOD:SPRUCE_PLANKS).defaultBlockState(),3);
    }
    w.setBlock(rack,BARREL.defaultBlockState().setValue(BarrelBlock.FACING,Direction.SOUTH),3);
    w.setBlock(post,STRIPPED_DARK_OAK_WOOD.defaultBlockState(),3);
    var box=(Container)w.getBlockEntity(rack);
    box.setItem(0,new ItemStack(Items.COAL,2));box.setItem(1,new ItemStack(Items.STICK,2));
    box.setItem(2,new ItemStack(Shuttle.RULE));box.setChanged();
    p.connection.teleport(dest.x,dest.y,dest.z,-90,30);
    p.getInventory().clearContent();
    p.setGameMode(GameType.SURVIVAL);
    w.setDayTime(12100);
    k=here;
 }
 static final BlockPos rack=new BlockPos(13,72,-15),post=new BlockPos(14,72,-13),desk=new BlockPos(-5,2,16);
 String last="";
 void sample(ServerPlayer p,int t){
    var w=p.serverLevel();var a=k.offset(desk);
    var bed=(PatternPress.Bed)w.getBlockEntity(a);
    var wheel=(Carousel.Wheel)w.getBlockEntity(a.east());
    var out=(Container)w.getBlockEntity(a.west());
    var hand=p.getInventory();var dock=(Container)w.getBlockEntity(rack);
    StringBuilder r=new StringBuilder();
    for(Container box:List.of(dock,hand,wheel,bed,out)){
       r.append(' ').append(box.countItem(Items.COAL)).append('/').append(box.countItem(Items.STICK)).append('/').append(box.countItem(Items.TORCH));
    }
    boolean lit=w.getBlockState(post.above()).is(TORCH);
    String s=r+" "+wheel.front()+" "+wheel.target()+" "+bed.stowed()+" "+bed.taught()+" "+bed.callsForParts()+" "+lit;
    if(!last.equals(s)){
       log("stock "+t+" "+w.getGameTime()+s);
       last=s;
    }
    log("walk "+t+" "+w.getGameTime()+" "+p.getX()+" "+p.getY()+" "+p.getZ()+" "+p.onGround()+" "+(Drive.aboard(p)==d)+" "+d.bridge.length+" "+d.bridge.moving());
 }
 record Stop(double x,double z,String name){}
 Stop[] path={
    new Stop(7.52,-13.5,"open"),new Stop(13.48,-13.5,"stock"),new Stop(7.52,-13.5,"fold"),
    new Stop(7.52,-17.48,"in"),new Stop(-4.5,-17.48,"across"),new Stop(-4.50,-16.16,"press"),
    new Stop(-4.5,-17.48,"home"),new Stop(7.52,-17.48,"out"),new Stop(7.52,-13.5,"reopen"),
    new Stop(14.49,-13.5,"lamp"),new Stop(7.52,-13.5,"done")
 };
 int next,walked,rest,finish;
 void swap(Minecraft c,int slot,int bar){
    var menu=c.player.containerMenu;
    if(bar<0||!(menu instanceof net.minecraft.world.inventory.ChestMenu||menu instanceof net.minecraft.world.inventory.HopperMenu||menu instanceof net.minecraft.world.inventory.SmokerMenu)){
      log("FAIL inventory "+menu+" "+bar);return;
    }
    log("swap "+tick+" "+slot+" "+bar+" "+menu.getSlot(slot).getItem()+" "+c.player.getInventory().getItem(bar));
    c.gameMode.handleInventoryMouseClick(menu.containerId,slot,bar,net.minecraft.world.inventory.ClickType.SWAP,c.player);
 }
 void stopAt(Minecraft c,String name){
    int t=rest;
    var inv=c.player.getInventory();
    if(name.equals("stock")){
       inv.selected=8;aim(c,13.5,72.5,-14.48);
       if(t==82)click(c);
       if(t==57)swap(c,0,0);
       if(t==49)swap(c,1,1);
       if(t==41)swap(c,2,2);
       if(t==28&&c.screen!=null)c.screen.onClose();
       if(t==9)server(c,p->check(p.getInventory().countItem(Items.COAL)==2&&p.getInventory().countItem(Items.STICK)==2&&p.getInventory().countItem(Shuttle.RULE)==1,"supplied"));
    }else if(name.equals("press")){
       int n=470-t;
       var a=k.offset(desk);
       if(n<32){inv.selected=0;gaze(c,a,.77,.251,.5);}
       else if(n<62){inv.selected=1;gaze(c,a,.5,.251,.5);}
       else if(n<98){inv.selected=8;gaze(c,a,.92,.65,.5);}
       else if(n<128){inv.selected=0;gaze(c,a.east(),.5,.563,.23);}
       else if(n<158){inv.selected=1;gaze(c,a.east(),.75,.563,.5);}
       else if(n<200){inv.selected=2;gaze(c,a,.92,.65,.5);}
       else if(n<371){inv.selected=8;gaze(c,a,.68,.36,.47);}
       else if(n<406){inv.selected=2;gaze(c,a,.92,.65,.5);}
       else {inv.selected=8;gaze(c,a.west(),.5,.52,.02);}
       if(List.of(19,47,78,113,143,177,390,423).contains(n))click(c);
       if(n==441)swap(c,0,4);
       if(n==454&&c.screen!=null)c.screen.onClose();
       if(n==324)server(c,p->p.serverLevel().setDayTime(13600));
       if(n==462)server(c,p->{
          var w=p.serverLevel();
          var bed=(PatternPress.Bed)w.getBlockEntity(a);
          check(!bed.callsForParts()&&bed.taught()&&bed.stowed()&&bed.isEmpty(),"idle with pattern");
          check(p.getInventory().countItem(Items.TORCH)==8,"8 torches collected");
       });
       if(List.of(55,84,93,152,195,206,216,226,236,246,256,266,276,320,361,438).contains(n))shoot(c,"press"+n);
    }else if(name.equals("lamp")){
       inv.selected=4;aim(c,14.5,73.0,-12.45);
       if(t==71)click(c);
       if(t==10)server(c,p->check(p.getInventory().countItem(Items.TORCH)==7&&p.serverLevel().getBlockState(post.above()).is(TORCH),"lamp and seven"));
    }else if(List.of("open","fold","reopen","done").contains(name)){
       boolean extend=name.endsWith("open");
       inv.selected=8;gaze(c,k.offset(Whitecap.LANDING),.48,.92,.5);
       if(t==74)click(c);
       if(t==23)server(c,p->check(d.bridge.length==(extend?2:0)&&!d.bridge.moving()&&Drive.aboard(p)==d,"bridge "+name));
    }
    if(t==5)shoot(c,name);
 }
 void go(Minecraft c){
    if(next==path.length){
       c.options.keyUp.setDown(false);
       if(++finish<37){view(c,-2.45,74.68,-17.11,-5.2,72.65,-14.7);if(finish==33)shoot(c,"workshop");}
       else if(finish<75){view(c,19.4,76.4,-10,3,73,-20);if(finish==72)shoot(c,"end");}
       else if(finish==76){c.setCameraEntity(c.player);c.options.hideGui=false;}
       else if(finish==93)c.stop();
       return;
    }
    Stop dest=path[next];var q=c.player.position();double dx=dest.x-q.x,dz=dest.z-q.z;
    if(rest>0){stopAt(c,dest.name);if(--rest==0){next++;walked=0;}return;}
    if(Math.hypot(dx,dz)<.18){
      c.options.keyUp.setDown(false);
      rest=switch(dest.name){case "press"->470;case "open","reopen","done","fold","stock","lamp"->99;default->13;};
      log("arrive "+tick+" "+dest.name+" "+q);return;
    }
    c.player.setYRot((float)Math.toDegrees(-Math.atan2(dx,dz)));c.player.setXRot(14);
    c.options.keyUp.setDown(true);
    if(++walked>140){c.options.keyUp.setDown(false);log("FAIL route "+dest.name+" "+q);shoot(c,"stuck");next=path.length;rest=0;}
 }
 void run(Minecraft c){
    if(c.getOverlay()!=null)return;
    if(!boot&&c.screen instanceof TitleScreen){boot=true;c.createWorldOpenFlows().loadLevel(c.screen,world);return;}
    if(c.player==null||c.level==null||c.screen instanceof ReceivingLevelScreen)return;
    if(tick==75&&!deployed||tick==149&&k==null){
       if(tick==149&&grace%10==0)server(c,this::cabin);
       if(++grace>500){log("FAIL prep");c.stop();}
       return;
    }
    tick++;int t=tick;
    if(t==25)server(c,this::setup);
    if(t==50)Cockpit.send(79);
    if(t==74)server(c,this::launch);
    if(t==120)server(c,p->p.connection.teleport(.5,72.1,-16.5,180,0));
    if(t==148)server(c,this::cabin);
    if(t<169)return;
    if(finish==0)server(c,p->sample(p,t));
    if(t>182)go(c);
 }
}
