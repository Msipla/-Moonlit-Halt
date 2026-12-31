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
 LoadedServerShip ship(ServerPlayer p){return VSGameUtilsKt.getLoadedShipManagingPos(p.serverLevel(),k);}
 Vector3d at(ServerPlayer p,double x,double y,double z){return ship(p).getShipToWorld().transformPosition(new Vector3d(k.getX()+x,k.getY()+y,k.getZ()+z));}
 void tp(ServerPlayer p,double x,double y,double z,float yaw,float pitch){var a=at(p,x,y,z);p.connection.teleport(a.x,a.y,a.z,yaw,pitch);}
 void use(ServerPlayer p,BlockPos pos){var w=p.serverLevel();var state=w.getBlockState(pos);log("use "+state+" "+state.use(w,p,InteractionHand.MAIN_HAND,new BlockHitResult(Vec3.atCenterOf(pos),Direction.SOUTH,pos,false)));}
 net.minecraft.world.entity.item.ItemEntity cam;
 void view(Minecraft c,double x,double y,double z,double tx,double ty,double tz){
  if(cam==null)cam=new net.minecraft.world.entity.item.ItemEntity(c.level,0,0,0,new ItemStack(Items.CLOCK));double dx=tx-x,dy=ty-y,dz=tz-z;
  float a=(float)Math.toDegrees(-Math.atan2(dx,dz)),b=(float)Math.toDegrees(-Math.atan2(dy,Math.hypot(dx,dz)));
  cam.moveTo(x,y-cam.getEyeHeight(),z,a,b);cam.setYRot(a);cam.setXRot(b);cam.setOldPosAndRot();if(c.getCameraEntity()!=cam)c.setCameraEntity(cam);cam.setYRot(a);cam.setXRot(b);c.options.hideGui=true;}
 final String world=System.getenv("SCENE");
 public void onInitializeClient(){ClientTickEvents.END_CLIENT_TICK.register(this::run);net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents.GAME.register((msg,overlay)->log("notice "+tick+" "+msg.getString()));}
 void shoot(Minecraft c,String name){shot(c,world+"-"+name);}
 void setup(ServerPlayer p){
   var w=p.serverLevel();
   p.setGameMode(GameType.CREATIVE);
   for(int x=-4;x<=4;x++)for(int z=0;z<9;z++)w.setBlock(new BlockPos(x,68,z),SPRUCE_PLANKS.defaultBlockState(),3);
   p.connection.teleport(.5,69.04,3.5,180,0);
   var kit=Hull.build(Whitecap.ID);
   var m=kit.blocks();log("blueprint "+kit.size()+" blocks="+m.size());
   for(var room:List.of(Whitecap.LIBRARY,Whitecap.GARDEN_LIFT)){
     var survey=room.survey(m,false);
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
 void inspect(ServerPlayer p){
   d=Drive.aboard(p);log("on deck "+p.position()+" "+d);
   if(d==null)return;
   k=d.getBlockPos();var w=p.serverLevel();
   log("core "+k+" sealed="+d.isSealed()+" "+Whitecap.BRIDGE.inspect(w,k));
   var panel=(OrderPanel.Face)w.getBlockEntity(k.offset(Whitecap.MENU));
   log("paired="+(panel.source()==w.getBlockEntity(k.offset(Whitecap.WHEEL)))+" key="+panel.bellKey());
   log("state "+d.docked()+" "+ship(p).isStatic()+" "+d.ownedBy(p)+" "+List.of(Whitecap.GARDEN_LIFT,Whitecap.LIBRARY));
   try { var m=Assembly.relative(Assembly.layout(p,k,ship(p))); log("survey size "+m.size()); for(var plan:List.of(Whitecap.GARDEN_LIFT,Whitecap.LIBRARY)){var test=plan.survey(m,false);log("actual "+plan.title()+" "+test.error()+" "+test.fault());} } catch(Exception e){log("SURVEY "+e);}

   var model=Whitecap.build().blocks();for(var plan:List.of(Whitecap.LIBRARY,Whitecap.GARDEN_LIFT)){for(var o:plan.sweep()){var cell=o.immutable();if(model.containsKey(cell))for(var dir:Direction.values()){var a=cell.relative(dir);var pos=k.offset(a);var s=w.getBlockState(pos);if(!s.isAir() && !s.is(HELM) && SlidePlan.code(s)<1 && !Loft.fixedStep(s) && !s.isCollisionShapeFullBlock(w,pos))log("NEIGHBOR "+a+" "+s);}}}
   log("precheck "+d.rig.check(w,ship(p),k,d.form(),Hull.Mode.SEA)+" "+new Approach(Hull.Mode.SEA,68.42,w.getGameTime()).blocked(d,w,ship(p),70.5,true));
   d.input(p,11);
   log("slide "+d.slide.moving());
 }
 void audit(ServerPlayer p){
    var w=p.serverLevel();
    if(d==null)return;
    var shore=Pier.QUAY.north(3);
    log("watch "+tick+" "+d.form()+" keel="+at(p,.5,.5,.5)+" foot="+p.position()+" lamp="+w.getBlockState(shore)+" table="+w.getBlockState(shore.east())+" end="+w.getBlockState(shore.east(3))+" aboard="+(Drive.aboard(p)==d)+" static="+ship(p).isStatic());
 }
 void cross(ServerPlayer p){
    var w=p.serverLevel();audit(p);
    for(int x=10;x<12;x++)for(int z=-14;z<=-13;z++){
      var foot=new BlockPos(x,69,z);if(w.isEmptyBlock(foot))w.setBlock(foot,SPRUCE_PLANKS.defaultBlockState(),3);
    }
    p.connection.teleport(16.5,70.05,-13.65f,90,20);
    p.setGameMode(GameType.SURVIVAL);p.getInventory().clearContent();

    var parcel=new ItemStack(Items.SPYGLASS);
    parcel.setHoverName(net.minecraft.network.chat.Component.literal("一号泊位 · 瞭望镜"));
    ((Container)w.getBlockEntity(Pier.QUAY)).setItem(0,parcel);
    var bed=(PatternPress.Bed)w.getBlockEntity(Pier.QUAY.east());
    bed.setItem(1,new ItemStack(Items.COAL));bed.setItem(4,new ItemStack(Items.STICK));bed.touch(p,-1);
    p.getInventory().setItem(0,new ItemStack(Shuttle.RULE));p.getInventory().selected=0;
 }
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


 void count(ServerPlayer p){
   var w=p.serverLevel();var src=(Container)w.getBlockEntity(Pier.QUAY);
   var dst=(Container)w.getBlockEntity(k.offset(Whitecap.FREIGHT));
   var bed=(PatternPress.Bed)w.getBlockEntity(Pier.QUAY.east());
   int a=src.countItem(Items.SPYGLASS),b=dst.countItem(Items.SPYGLASS),x=src.countItem(Items.TORCH),y=dst.countItem(Items.TORCH),z=bed.countItem(Items.TORCH);
   log("freight "+tick+" "+w.getGameTime()+" "+a+" "+b+" "+x+" "+y+" "+z+" "+dst.getItem(0).getHoverName().getString()+" "+p.getInventory().countItem(Items.TORCH)+" "+p.getInventory().countItem(Items.SPYGLASS));
   if(a+b!=1||x+y+z!=4)log("FAIL freight conservation");
 }
 record Stop(double x,double z,String name){}
 Stop[] path={
    new Stop(16.5,14.57,"lane"),new Stop(12.55,14.57,"pier"),
    new Stop(15.74,14.57,"bypass"),new Stop(15.74,17.45,"dock"),
    new Stop(8.5,17.45,"ship"),new Stop(8.5,14.72,"deck"),new Stop(9.49,14.72,"pair"),
    new Stop(8.5,14.72,"check")
 };
 int next,walked,pause;
 void go(Minecraft c){
    if(next>=path.length){if(++pause>=28)c.stop();return;}
    Stop dest=path[next];var q=c.player.position();double dx=dest.x-q.x,dz=dest.z-31-q.z;
    if(++walked%5==0)log("foot "+tick+" "+next+" "+q+" "+c.player.onGround());
    if(pause>0){
      if(dest.name.equals("pier")||dest.name.equals("deck")){
        boolean deck=dest.name.equals("deck"),lens=pause>46;
        if(deck)gaze(c,k.offset(lens?Whitecap.BERTH:Whitecap.FREIGHT),.47,.56,.53);
        else aim(c,12.50,70.55,lens?-17.5:-14.56);
        c.options.keyShift.setDown(pause<=43&&pause>18);
        if(pause==74||pause==31)click(c);
        if(pause==55)shoot(c,dest.name+"-first");
        if(pause==13&&c.screen!=null){log("FAIL regular inventory");c.screen.onClose();}
      }
      if(dest.name.equals("pair")){
        if(pause>93)gaze(c,k.offset(Whitecap.BERTH),.55,.58,.59);
        else aim(c,12.43,70.54,-17.46);
        if(pause==120||pause==80)click(c);
        if(pause==100||pause==58)shoot(c,"pair"+pause);
      }
      if(dest.name.equals("check")){
        c.player.getInventory().selected=1;
        gaze(c,k.offset(Whitecap.FREIGHT),.43,.6,.28);
        if(pause==38)click(c);
        if(pause==21){log("screen "+(c.screen==null?"-":c.screen.getTitle().getString()));shoot(c,"receipt");}
        if(pause==10&&c.screen!=null)c.screen.onClose();
      }
      if(pause==5)shoot(c,dest.name);
      if(--pause==0){next++;walked=0;}
      return;
    }
    if(Math.hypot(dx,dz)<.23){
      c.options.keyUp.setDown(false);
      pause=switch(dest.name){case "pier","deck"->86;case "pair"->136;case "check"->50;default->12;};
      log("arrive "+dest.name+" "+q);return;
    }
    c.player.setYRot((float)Math.toDegrees(-Math.atan2(dx,dz)));c.player.setXRot(14);
    c.options.keyUp.setDown(true);
    if(walked>122){c.options.keyUp.setDown(false);log("FAIL route "+dest.name+" "+q);shoot(c,"stuck");next=path.length;pause=0;}
 }
 volatile boolean deployed;
 void run(Minecraft c){
  if(c.getOverlay()!=null)return;
  if(!boot&&c.screen instanceof TitleScreen){boot=true;c.createWorldOpenFlows().loadLevel(c.screen,world);return;}
  if(c.player==null||c.level==null||c.screen instanceof ReceivingLevelScreen)return;
  if(tick==75&&!deployed||tick==149&&k==null){
    if(tick==149&&warm%8==0)server(c,p->{if(k==null)inspect(p);});
    if(++warm>400){log("FAIL waited "+tick);c.stop();}
    return;
  }
  tick++;
  if(tick>=200&&tick%40==0)server(c,this::audit);
  if(tick>=481&&tick%2==0)server(c,this::count);
  if(tick>=490){go(c);return;}
  switch(tick){
  case 25 -> server(c,p->{setup(p);Pier.place(p.serverLevel());});
  case 50 -> Cockpit.send(79);
  case 74 -> server(c,this::launch);
  case 120 -> server(c,p->p.connection.teleport(.5,72.1,-16.5,180,0));
  case 148 -> server(c,this::inspect);
  case 159 -> shoot(c,"boarding");
  case 170 -> view(c,-41,83,-75,0,75,-36);
  case 265 -> shoot(c,"lower");
  case 268 -> view(c,53,93,22,10,73,-23);
  case 306 -> shoot(c,"over");
  case 310 -> view(c,12.7,72.5,-12,12.2,70.4,-18);
  case 336 -> shoot(c,"moored");
  case 340 -> view(c,-30,75,7,0,72,-26);
  case 373 -> shoot(c,"sea");
  case 380 -> view(c,37,79,-3,27,76,-16);
  case 401 -> shoot(c,"shed");
  case 408 -> {c.setCameraEntity(c.player);c.options.hideGui=false;server(c,this::cross);}
  case 447 -> shoot(c,"start");
  }
 }
}
