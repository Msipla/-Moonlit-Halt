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
    var shore=QUAY.north(3);
    log("watch "+tick+" "+d.form()+" keel="+at(p,.5,.5,.5)+" foot="+p.position()+" lamp="+w.getBlockState(shore)+" table="+w.getBlockState(shore.east())+" end="+w.getBlockState(shore.east(3))+" aboard="+(Drive.aboard(p)==d)+" static="+ship(p).isStatic());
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



 final boolean small=world.endsWith("21");
 final BlockPos bridge=new BlockPos(9,1,17);
 static final BlockPos QUAY=new BlockPos(12,70,-15);
 void site(ServerPlayer p){
   var w=p.serverLevel();
   var origin=small?new BlockPos(12,67,-18):new BlockPos(12,63,-24);
   var id=new net.minecraft.resources.ResourceLocation("wayfarer",small?"awning":"lantern");
   var template=w.getServer().getStructureManager().get(id).orElseThrow();
   var size=template.getSize();
   var end=origin.offset(size.getX()-1,size.getY()-1,size.getZ()-1);
   for(var q:BlockPos.betweenClosed(origin,end)){
      var state=w.getBlockState(q);
      if(!state.isAir()&&!state.is(WATER))throw new IllegalStateException("occupied "+q);
   }
   var settings=new net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings().setIgnoreEntities(true).setKeepLiquids(false);
   check(template.placeInWorld(w,origin,origin,settings,w.random,Block.UPDATE_CLIENTS),"resource "+id+" "+size);
   int count=0;
   for(var q:BlockPos.betweenClosed(origin,end)){
      var state=w.getBlockState(q);
      if(!state.isAir()&&!state.is(WATER))count++;
   }
   check(count==(small?98:2081),"structure "+count);
   check(w.getBlockState(QUAY).is(BARREL)&&w.getBlockState(QUAY.north(3)).is(BerthLamp.LAMP),"quay position");
 }
 void steps(ServerPlayer p){
    var w=p.serverLevel();
    var end=QUAY.north(3).east(small?2:3);
    StringBuilder b=new StringBuilder();
    for(int i=1;i<=3;i++){
       var q=k.offset(bridge.east(i));
       b.append(w.getBlockState(q).is(Wayfarer.STEP)?"1":w.isEmptyBlock(q)?"0":"X");
    }
    var lamp=w.getBlockState(QUAY.north(3));
    int a=((Container)w.getBlockEntity(QUAY)).countItem(Items.BREAD);
    int h=p.getInventory().countItem(Items.BREAD);
    var box=(Container)w.getBlockEntity(k.offset(Whitecap.FREIGHT));
    int z=box.countItem(Items.BREAD);
    if(a+h+z!=1)log("FAIL stock "+a+" "+h+" "+z);
    log("freight "+tick+" "+a+" "+h+" "+z+" "+box.getItem(0).getHoverName().getString());
    log("steps "+tick+" "+w.getGameTime()+" "+d.bridge.length+" "+d.bridge.moving()+" "+b+" "+lamp.getValue(BerthLamp.SIGNAL)+" "+w.getBlockState(end)+" "+p.position()+" "+(Drive.aboard(p)==d));
 }
 record Stop(double x,double z,String name){}
 Stop[] path={
   new Stop(7.54,14.39,"cross"),new Stop(7.54,17.5,"open"),
   new Stop(12.47,17.5,"quay"),new Stop(15.53,17.5,"look"),
   new Stop(12.47,17.5,"cargo"),new Stop(7.57,17.5,"return"),new Stop(8.34,17.42,"ship"),
   new Stop(7.55,14.5,"aisle"),new Stop(.52,14.5,"home")
 };
 int next,walked,pause;
 void go(Minecraft c){
    if(next>=path.length){if(++pause>=28)c.stop();return;}
    Stop dest=path[next];var q=c.player.position();double dx=dest.x-q.x,dz=dest.z-31-q.z;
    if(++walked%5==0)log("foot "+tick+" "+next+" "+q+" "+c.player.onGround());
    if(pause>0){
       if(dest.name.equals("open")||dest.name.equals("return")){
          gaze(c,k.offset(bridge),.48,.92,.5);
          if(pause==74)click(c);
          if(pause==66||pause==44||pause==19)shoot(c,dest.name+pause);
          if(pause==36)server(c,p->check(d.bridge.length==(dest.name.equals("open")?2:0)&&!d.bridge.moving(),"bridge "+dest.name));
       }
       if(dest.name.equals("quay")||dest.name.equals("ship")){
          boolean pickup=dest.name.equals("quay");
          if(pickup)aim(c,12.53,70.65,-14.48);
          else gaze(c,k.offset(Whitecap.FREIGHT),.55,.58,.42);
          if(pause==48)click(c);
          if(pause==27){
             log("screen "+dest.name+" "+(c.screen==null?"-":c.screen.getTitle().getString()));
             shoot(c,dest.name+"27");
          }
          if(pause==23){
             var menu=c.player.containerMenu;
             if(menu instanceof net.minecraft.world.inventory.ChestMenu&&menu.getSlot(0).getItem().isEmpty()!=pickup&&c.player.getInventory().getItem(6).isEmpty()==pickup){
                c.gameMode.handleInventoryMouseClick(menu.containerId,0,6,net.minecraft.world.inventory.ClickType.SWAP,c.player);
             }else log("FAIL inventory "+dest.name+" "+menu);
          }
          if(pause==13)shoot(c,dest.name+"13");
          if(pause==9&&c.screen!=null)c.screen.onClose();
       }
       if(dest.name.equals("look"))aim(c,13.54,70.66,-17.49);
       if(pause==5)shoot(c,dest.name);
       if(--pause==0){next++;walked=0;}
       return;
    }
    if(Math.hypot(dx,dz)<.23){
      c.options.keyUp.setDown(false);
      pause=switch(dest.name){case "open","return"->90;case "quay","ship"->64;default->14;};
      log("arrive "+dest.name+" "+q);return;
    }
    c.player.setYRot((float)Math.toDegrees(-Math.atan2(dx,dz)));c.player.setXRot(14);
    c.options.keyUp.setDown(true);
    if(walked>125){c.options.keyUp.setDown(false);log("FAIL route "+dest.name+" "+q);shoot(c,"stuck");next=path.length;pause=0;}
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
  if(tick>=470&&tick%2==0)server(c,this::steps);
  if(tick>=490){go(c);return;}
  switch(tick){
  case 25 -> server(c,p->{setup(p);site(p);});
  case 50 -> Cockpit.send(79);
  case 74 -> server(c,this::launch);
  case 120 -> server(c,p->p.connection.teleport(.5,72.1,-16.5,180,0));
  case 148 -> server(c,this::inspect);
  case 159 -> shoot(c,"boarding");

  case 170 -> {
       server(c,p->{
         for(int x=-4;x<=4;x++)for(int z=0;z<9;z++){
            var pad=new BlockPos(x,68,z);
            if(p.serverLevel().getBlockState(pad).is(SPRUCE_PLANKS))p.serverLevel().removeBlock(pad,false);
         }
       });
       view(c,-32,82,-73,0,74,-35);
  }

  case 265 -> {server(c,p->p.serverLevel().setDayTime(11950));view(c,25,77,-5,10,71,-16);}
  case 310 -> shoot(c,"quayWide");
  case 315 -> view(c,19.8,74,-19.75,14.26,71.08,-15);
  case 365 -> shoot(c,"awning");
  case 370 -> {server(c,p->p.serverLevel().setDayTime(13333));view(c,18,73,-8,12.45,71,-15.8);}
  case 412 -> shoot(c,"night");
  case 422 -> {c.setCameraEntity(c.player);c.options.hideGui=false;server(c,p->{
     var w=p.serverLevel();
     w.setDayTime(1200);p.setGameMode(GameType.SURVIVAL);p.getInventory().clearContent();
     var crate=(Container)w.getBlockEntity(QUAY);
     check(crate.isEmpty()&&((Container)w.getBlockEntity(k.offset(Whitecap.FREIGHT))).isEmpty(),"empty barrels");
     crate.setItem(0,new ItemStack(Items.BREAD).setHoverName(net.minecraft.network.chat.Component.literal("海盐面包")));
     check(w.getBlockState(k.offset(bridge)).is(Wayfarer.GANGWAY)&&d.form()==Hull.Mode.SEA&&d.docked(),"sea gangway");
     check(Drive.aboard(p)==d&&ship(p).isStatic()&&d.ownedBy(p),"aboard");
     check(w.isEmptyBlock(new BlockPos(10,69,-14))&&w.isEmptyBlock(new BlockPos(11,69,-14)),"water gap");
  });}
  case 472 -> shoot(c,"start");
  }
 }
}
