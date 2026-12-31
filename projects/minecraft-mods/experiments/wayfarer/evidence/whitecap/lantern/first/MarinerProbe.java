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
    ((Container)w.getBlockEntity(Pier.QUAY)).setItem(0,volume());
    var bed=(PatternPress.Bed)w.getBlockEntity(Pier.QUAY.east());
    bed.setItem(1,new ItemStack(Items.COAL));bed.setItem(4,new ItemStack(Items.STICK));bed.touch(p,-1);
    var pie=new ItemStack(Items.PUMPKIN_PIE);
    pie.setHoverName(net.minecraft.network.chat.Component.literal("白桅号 · 热南瓜派"));
    ((Carousel.Wheel)w.getBlockEntity(k.offset(Whitecap.WHEEL))).setItem(0,pie);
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

 ItemStack volume(){
   var item=new ItemStack(Items.WRITTEN_BOOK);
   var tag=item.getOrCreateTag();
   tag.putString("title","候潮三事");tag.putString("author","栖灯");
   var pages=new net.minecraft.nbt.ListTag();
   for(String line:List.of("一    临窗写信\n\n雨把墨迹洇开了。\n\n等竹帘落下，\n就在窗边写封信。\n\n问问他的船到哪儿了。",
     "二    为两人留座\n\n等桌子支稳，\n厨房会递来南瓜派。\n\n别急着吃完。\n另一半留给他。",
     "三    留一盏灯\n\n入了夜，江上很难认出\n我家的窗户。\n\n书就翻在这一页吧。\n他认得这盏灯。")){
       pages.add(net.minecraft.nbt.StringTag.valueOf(net.minecraft.network.chat.Component.Serializer.toJson(net.minecraft.network.chat.Component.literal(line))));
   }
   tag.put("pages",pages);return item;
 }


 BlockPos tray(){return k.offset(1,2,6);}
 void status(ServerPlayer p){
    var w=p.serverLevel();
    var l=(net.minecraft.world.level.block.entity.LecternBlockEntity)w.getBlockEntity(k.offset(Whitecap.BOOK));
    var wheel=(Carousel.Wheel)w.getBlockEntity(k.offset(Whitecap.WHEEL));
    var rail=(Shuttle.Unit)w.getBlockEntity(k.offset(4,2,6));
    var plate=(ServingCounter.Tray)w.getBlockEntity(tray());
    int a=wheel.countItem(Items.PUMPKIN_PIE),b=rail.countItem(Items.PUMPKIN_PIE),c=plate.countItem(Items.PUMPKIN_PIE),e=p.getInventory().countItem(Items.PUMPKIN_PIE);
    log("meal "+tick+" "+l.getPage()+" "+w.getBlockState(k.offset(0,2,6))+" "+a+" "+b+" "+c+" "+e+" "+plate.presented()+" "+plate.fromRail);
    if(a+b+c+e!=1)log("FAIL count");
 }
 record Stop(double x,double z,String name){}
 void cargo(ServerPlayer p){
    var w=p.serverLevel();
    var store=(Container)w.getBlockEntity(Pier.QUAY);
    var bed=(PatternPress.Bed)w.getBlockEntity(Pier.QUAY.east());
    var hold=(Container)w.getBlockEntity(k.offset(Whitecap.FREIGHT));
    var reader=(net.minecraft.world.level.block.entity.LecternBlockEntity)w.getBlockEntity(k.offset(Whitecap.BOOK));
    int a=store.countItem(Items.TORCH),b=p.getInventory().countItem(Items.TORCH),h=hold.countItem(Items.TORCH),j=bed.countItem(Items.TORCH);
    int f=store.countItem(Items.WRITTEN_BOOK),g=p.getInventory().countItem(Items.WRITTEN_BOOK),r=reader.getBook().getCount();
    log("manifest "+tick+" "+a+" "+b+" "+h+" "+j+" "+f+" "+g+" "+r+" "+reader.getBook().getHoverName().getString()+" "+bed.countItem(Items.COAL)+" "+bed.countItem(Items.STICK));
    if(f+g+r!=1||a+b+h+j>4)log("FAIL stock");
 }
 void transfer(Minecraft c,Item item,boolean deposit){
    var m=c.player.containerMenu;
    if(m instanceof net.minecraft.world.inventory.ChestMenu chest){
      for(var slot:m.slots)if((slot.container==c.player.getInventory())==deposit&&slot.getItem().is(item)){
          log("transfer "+tick+" "+slot.index+" "+slot.getItem());
          c.gameMode.handleInventoryMouseClick(m.containerId,slot.index,0,net.minecraft.world.inventory.ClickType.QUICK_MOVE,c.player);
          return;
      }
    }
    log("FAIL container "+c.screen+" "+item);
 }
 Stop[] path={new Stop(13.3,17.35,"cargo"),new Stop(8.5,17.35,"ship"),new Stop(8.5,13.52,"berth"),new Stop(-5.6,13.52,"work"),new Stop(5.47,13.52,"cross"),new Stop(5.47,9.6,"galley"),
    new Stop(-2.1,9.6,"aisle"),new Stop(-2.1,8.35,"dinner"),new Stop(1.64,8.35,"take"),new Stop(-2.1,9.5,"back"),new Stop(-5.75,9.5,"port"),new Stop(-5.75,1.45,"salon"),new Stop(.5,1.45,"mid"),new Stop(.5,-5.5,"central"),new Stop(-4.1,-5.5,"bunk"),new Stop(.5,-5.5,"return"),new Stop(.5,-9.45,"door"),new Stop(.5,-17.0,"wheel"),new Stop(.5,1.45,"out"),new Stop(-5.75,1.45,"left"),new Stop(-5.75,9.5,"leftback"),new Stop(5.47,9.5,"rightback"),new Stop(5.47,13.52,"crossback"),new Stop(8.5,13.52,"lamp"),new Stop(8.5,17.35,"bridge"),new Stop(16.5,17.35,"home")};
 int next,walked,pause;
 void go(Minecraft c){
    if(next>=path.length){if(++pause>=32)c.stop();return;}
    Stop dest=path[next];var q=c.player.position();double dx=dest.x-q.x,dz=dest.z-31-q.z;
    if(++walked%5==0)log("foot "+tick+" "+next+" "+q+" "+c.player.onGround());
    if(pause>0){
      if(dest.name.equals("cargo")||dest.name.equals("ship")){
        boolean deposit=dest.name.equals("ship");
        if(deposit)gaze(c,k.offset(Whitecap.FREIGHT),.45,.42,.79);else aim(c,12.52,70.5,-14.25);
        if(pause==49)click(c);
        if(pause==38&&!deposit)transfer(c,Items.WRITTEN_BOOK,false);
        if(pause==28)transfer(c,Items.TORCH,deposit);
        if(pause==15){if(c.screen!=null)c.screen.onClose();server(c,this::cargo);}
        if(deposit&&pause==5){
          for(int i=0;i<9;i++)if(c.player.getInventory().getItem(i).is(Items.WRITTEN_BOOK))c.player.getInventory().selected=i;
        }
      }
      if(dest.name.equals("work")||dest.name.equals("galley")||dest.name.equals("bunk")||dest.name.equals("wheel")){
        switch(dest.name){
          case "work"->gaze(c,k.offset(-7,2,15),.71,.94,.32);
          case "galley"->gaze(c,k.offset(6,2,7),.18,.48,.65);
          case "bunk"->gaze(c,k.offset(-3,2,-8),.32,.55,.75);
          case "wheel"->gaze(c,k.offset(0,2,-19),.5,.71,.72);
        }
        if(pause==25)click(c);
        if(pause==12){log("open "+dest.name+" "+(c.screen==null?"-":c.screen.getTitle().getString()));shoot(c,dest.name+"-open");}
        if(pause==8&&c.screen!=null)c.screen.onClose();
      }
      if(dest.name.equals("dinner")){
        if(pause>=134)gaze(c,k.offset(Whitecap.BOOK),.39,.84,.69);
        if(pause==155||pause==140)click(c);
        if(pause==127){log("menu "+c.screen);if(c.screen!=null)c.gameMode.handleInventoryButtonClick(c.player.containerMenu.containerId,2);}
        if(pause==117&&c.screen!=null)c.screen.onClose();
        if(pause<116)gaze(c,tray(),.62,.642,.83);
        if(pause%10==0)server(c,this::status);
      }
      if(dest.name.equals("take")){
        gaze(c,tray(),.62,.642,.83);
        if(pause==16){
           var plate=(ServingCounter.Tray)c.level.getBlockEntity(tray());
           if(plate!=null&&plate.presented()){shoot(c,"ready");click(c);}
           else if(walked<150)pause++;
           else log("FAIL plate");
        }
        if(pause==5)server(c,p->{status(p);check(p.getInventory().countItem(Items.PUMPKIN_PIE)==1,"collected");});
      }
      if(dest.name.equals("home")&&pause==5)server(c,p->{status(p);check(Drive.aboard(p)==null&&p.getInventory().countItem(Items.PUMPKIN_PIE)==1,"returned");});
      if(dest.name.equals("door")&&pause==7)KeyMapping.click(com.mojang.blaze3d.platform.InputConstants.Type.MOUSE.getOrCreate(1));
      if(pause==5)shoot(c,dest.name);
      if(--pause==0){next++;walked=0;}
      return;
    }
    if(Math.hypot(dx,dz)<.23){
      c.options.keyUp.setDown(false);pause=13;
      log("arrive "+dest.name+" "+q);
      if(dest.name.equals("door")||dest.name.equals("wheel")){
          c.player.setYRot(180);c.player.setXRot(15);
      }
      if(dest.name.equals("work")){c.player.setYRot(26);c.player.setXRot(24);}
      if(dest.name.equals("galley")){c.player.setYRot(-158);c.player.setXRot(23);}
      if(dest.name.equals("bunk")){c.player.setYRot(74);c.player.setXRot(28);}
      if(dest.name.equals("cargo")||dest.name.equals("ship"))pause=60;
      if(dest.name.equals("work")||dest.name.equals("galley")||dest.name.equals("bunk")||dest.name.equals("wheel"))pause=37;
      if(dest.name.equals("dinner"))pause=165;
      if(dest.name.equals("take"))pause=30;
      if(dest.name.equals("home")){c.player.setYRot(104);c.player.setXRot(8);}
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
  if(tick>=200&&tick%40==0)server(c,this::audit);
  if(tick>=430&&tick%20==0)server(c,this::cargo);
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
