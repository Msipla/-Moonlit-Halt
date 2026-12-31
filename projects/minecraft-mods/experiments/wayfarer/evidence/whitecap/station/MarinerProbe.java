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
   log("launch "+result+" ms="+(System.nanoTime()-t)/1000000);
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
 }
 record Stop(double x,double z,String name){}

 Stop[] path={
   new Stop(16.5,18.5,"start"),
   new Stop(33.5,18.5,"tower"),new Stop(33.5,16.52,"entry"),
   new Stop(31.5,16.52,"west"),new Stop(31.5,12.5,"north"),
   new Stop(35.5,12.5,"east"),new Stop(35.5,16.5,"south"),
   new Stop(31.5,16.5,"lamp"),new Stop(31.5,14.5,"top"),
   new Stop(31.5,16.5,"down"),new Stop(35.5,16.5,"down1"),
   new Stop(35.5,12.5,"down2"),new Stop(31.5,12.5,"down3"),
   new Stop(31.5,16.5,"down4"),new Stop(33.5,16.5,"down5"),
   new Stop(33.5,18.5,"out"),new Stop(16.5,18.5,"home")};
 int next,walked,pause;
 void go(Minecraft c){
    if(next>=path.length){if(++pause>=32)c.stop();return;}
    Stop dest=path[next];var q=c.player.position();double dx=dest.x-q.x,dz=dest.z-31-q.z;
    if(++walked%5==0)log("foot "+tick+" "+next+" "+q+" "+c.player.onGround());
    if(pause>0){
      if(dest.name.equals("door")&&pause==7)KeyMapping.click(com.mojang.blaze3d.platform.InputConstants.Type.MOUSE.getOrCreate(1));
      if(pause==5)shoot(c,dest.name);
      if(--pause==0){next++;walked=0;}
      return;
    }
    if(Math.hypot(dx,dz)<.23){
      c.options.keyUp.setDown(false);pause=13;
      log("arrive "+dest.name+" "+q);

      if(dest.name.equals("top")){c.player.setYRot(118);c.player.setXRot(13);pause=30;}
      if(dest.name.equals("lamp")){c.player.setYRot(145);c.player.setXRot(20);}
      return;
    }
    c.player.setYRot((float)Math.toDegrees(-Math.atan2(dx,dz)));c.player.setXRot(14);
    c.options.keyUp.setDown(true);
    if(walked>122){c.options.keyUp.setDown(false);log("FAIL route "+dest.name+" "+q);shoot(c,"stuck");next=path.length;pause=0;}
 }
 void run(Minecraft c){
  if(c.getOverlay()!=null)return;
  if(!boot&&c.screen instanceof TitleScreen){boot=true;c.createWorldOpenFlows().loadLevel(c.screen,world);return;}
  if(c.player==null||c.level==null||c.screen instanceof ReceivingLevelScreen)return;
  tick++;
  if(tick>=200&&tick%20==0)server(c,p->{audit(p);log("locks "+tick+" "+d.slide.rooms.open(Whitecap.LIBRARY)+" "+d.slide.rooms.open(Whitecap.GARDEN_LIFT)+" "+d.slide.moving()+" "+d.terrace.open()+" "+d.terrace.moving());});
  if(tick>=1020){go(c);return;}
  switch(tick){
  case 25 -> server(c,p->{setup(p);Pier.place(p.serverLevel());});
  case 50 -> Cockpit.send(79);
  case 74 -> server(c,this::launch);
  case 120 -> server(c,p->p.connection.teleport(.5,72.1,-16.5,180,0));
  case 148 -> server(c,this::inspect);
  case 159 -> shoot(c,"boarding");

  case 167 -> server(c,p->{
      for(int x=-4;x<=4;x++)for(int z=0;z<9;z++){
        var pos=new BlockPos(x,68,z);
        if(p.serverLevel().getBlockState(pos).is(SPRUCE_PLANKS))p.serverLevel().removeBlock(pos,false);
      }
  });
  case 170 -> view(c,-41,83,-75,0,75,-36);
  case 270 -> shoot(c,"lower");
  case 276 -> view(c,49,88,17,12,73,-22);
  case 305 -> shoot(c,"port");
  case 306 -> server(c,p->d.input(p,17));
  case 328 -> view(c,-19,76,-16,-8,71.4,-26);
  case 395 -> shoot(c,"porch");
  case 432 -> shoot(c,"lift");
  case 403 -> server(c,p->d.input(p,39));
  case 495 -> server(c,p->{
    log("room-open "+d.slide.rooms.open(Whitecap.LIBRARY)+" "+d.slide.rooms.open(Whitecap.GARDEN_LIFT));
    d.slide.rooms.order(d,p,Whitecap.LIBRARY,Cabins.OPEN);
  });
  case 483 -> view(c,26,83,-50,5,75,-33);
  case 564 -> shoot(c,"terrace");
  case 579 -> {server(c,p->{log("terrace "+d.terrace.open());p.serverLevel().setDayTime(13000);});view(c,-38,85,12,6,74,-26);}
  case 617 -> shoot(c,"dusk");
  case 625 -> {view(c,37,82,12,17,74,-21);server(c,p->p.serverLevel().setDayTime(13900));}
  case 650 -> shoot(c,"quay");
  case 652 -> shoot(c,"front");
  case 664 -> view(c,17,72,-9,20,72,-14);
  case 695 -> shoot(c,"market");
  case 735 -> server(c,p->{log("terrace-back "+d.terrace.open()+" "+d.terrace.moving());d.slide.rooms.order(d,p,Whitecap.LIBRARY,Cabins.CLOSE);});
  case 753 -> view(c,9,73,-11,19,72,-16);
  case 798 -> shoot(c,"night");
  case 803 -> view(c,12,73,7,23,72,-12);
  case 854 -> shoot(c,"skiff");
  case 980 -> {c.setCameraEntity(c.player);c.options.hideGui=false;server(c,p->{log("room-back "+d.slide.rooms.open(Whitecap.LIBRARY)+" "+d.slide.rooms.open(Whitecap.GARDEN_LIFT)+" "+d.slide.moving());cross(p);});}
  }
 }
}
