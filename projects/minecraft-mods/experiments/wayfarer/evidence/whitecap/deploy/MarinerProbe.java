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
 public void onInitializeClient(){ClientTickEvents.END_CLIENT_TICK.register(this::run);}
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
   d.slide.rooms.order(d,p,Whitecap.LIBRARY,Cabins.OPEN);
   log("slide "+d.slide.moving());
 }
 void run(Minecraft c){
  if(c.getOverlay()!=null)return;
  if(!boot&&c.screen instanceof TitleScreen){boot=true;c.createWorldOpenFlows().loadLevel(c.screen,world);return;}
  if(c.player==null||c.level==null||c.screen instanceof ReceivingLevelScreen)return;
  tick++;
  switch(tick){
  case 25 -> server(c,this::setup);
  case 55 -> c.setScreen(new Shipyard(Whitecap.ID));
  case 71 -> shoot(c,"plan");
  case 76 -> {c.setScreen(null);Cockpit.send(79);}
  case 98 -> server(c,this::launch);
  case 148 -> view(c,39,89,14,0,75,-29);
  case 185 -> shoot(c,"stern");
  case 186 -> server(c,p->p.connection.teleport(.5,72.25,-16.5,180,0));
  case 210 -> view(c,-41,83,-75,0,75,-36);
  case 232 -> shoot(c,"bow");
  case 239 -> server(c,this::inspect);
  case 235 -> {c.options.hideGui=false;c.setCameraEntity(c.player);}
  case 253 -> shoot(c,"notice");
  case 255 -> view(c,27,86,-38,0,77,-28);
  case 260,286,315,350,390,420,460 -> {
   shoot(c,"stroke"+tick);
   server(c,p->{if(d!=null)log("rooms "+d.slide.rooms.open(Whitecap.LIBRARY)+" "+d.slide.rooms.open(Whitecap.GARDEN_LIFT)+" moving="+d.slide.moving());});
  }
  case 470 -> view(c,-2.6,73.65,-20.3,.6,73,-25.5);
  case 495 -> shoot(c,"table");
  case 496 -> {server(c,p->p.serverLevel().setDayTime(13000));view(c,41,83,-4,0,75,-31);}
  case 524 -> shoot(c,"night");
  case 535 -> c.stop();
  }
 }
}
