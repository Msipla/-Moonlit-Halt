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
        var lamp=Wayfarer.LAMP.defaultBlockState();
        var shade=Wayfarer.VALANCE.defaultBlockState();
        for(var state:Wayfarer.VALANCE.getStateDefinition().getPossibleStates()){
            boolean displayOnly=shade.setValue(Valance.STAGE,state.getValue(Valance.STAGE))==state;
            check(Slide.unchanged(shade,state)==displayOnly,"valance setting "+state);
        }
        for(int i=0;i<=2;i++){
            var lit=lamp.setValue(Interior.LIGHT,i);
            check(Slide.unchanged(lamp,lit)&&Slide.unchanged(lit,lamp),"night lamp");
            check(!Slide.unchanged(lit,shade),"replaced fixture");
        }
        check(!Slide.unchanged(Wayfarer.RAIL.defaultBlockState(),AIR.defaultBlockState()),"removed rail");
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
 Set<String> seen=new HashSet<>();
 @SuppressWarnings("unchecked")
 void diff(ServerPlayer p){
   try{
    var field=Slide.class.getDeclaredField("fixed");field.setAccessible(true);
    var fixed=(Map<BlockPos,BlockState>)field.get(d.slide);
    for(var entry:fixed.entrySet()){
      var pos=entry.getKey();var before=entry.getValue();var after=p.serverLevel().getBlockState(pos);
      if(before==after)continue;
      String change=pos.subtract(k).toShortString()+" "+before+" -> "+after;
      if(seen.add(change))log("DIFF "+tick+" "+change);
    }
   }catch(Exception ex){throw new RuntimeException(ex);}
 }
 void run(Minecraft c){
  if(c.getOverlay()!=null)return;
  if(!boot&&c.screen instanceof TitleScreen){boot=true;c.createWorldOpenFlows().loadLevel(c.screen,world);return;}
  if(c.player==null||c.level==null||c.screen instanceof ReceivingLevelScreen)return;
  if(tick==149&&k==null){
    if(warm%8==0)server(c,p->{if(k==null)inspect(p);});
    if(++warm>300){log("FAIL no drive");c.stop();}
    return;
  }
  tick++;
  if(tick>=200&&tick%20==0)server(c,p->{audit(p);log("locks "+tick+" "+d.slide.rooms.open(Whitecap.LIBRARY)+" "+d.slide.rooms.open(Whitecap.GARDEN_LIFT)+" "+d.slide.moving()+" "+d.terrace.open()+" "+d.terrace.moving());});

  if(tick>=570&&tick%4==0)server(c,this::diff);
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
  case 260 -> view(c,.5,71.6,-48,.5,71.3,-68);
  case 324,400,490,565,800,1040 -> shoot(c,"sample"+tick);
  case 410 -> view(c,24,78,-41,6,71,-36);
  case 585 -> server(c,p->d.slide.rooms.order(d,p,Whitecap.LIBRARY,Cabins.OPEN));
  case 666 -> {view(c,17,81,-18,0,76,-25);server(c,p->p.serverLevel().setDayTime(13000));}
  case 865 -> server(c,p->check(d.slide.rooms.open(Whitecap.LIBRARY)&&d.slide.rooms.open(Whitecap.GARDEN_LIFT)&&!d.slide.moving(),"night locks"));
  case 1080 -> server(c,p->d.slide.rooms.order(d,p,Whitecap.LIBRARY,Cabins.CLOSE));
  case 1300 -> server(c,p->{
     check(!d.slide.rooms.open(Whitecap.LIBRARY)&&!d.slide.rooms.open(Whitecap.GARDEN_LIFT)&&!d.slide.moving(),"returned");
     d.slide.rooms.order(d,p,Whitecap.LIBRARY,Cabins.TOGGLE);
  });
  case 1320 -> server(c,p->{
     var w=p.serverLevel();var a=k.offset(-4,2,11);
     check(d.slide.moving()&&w.getBlockState(a).is(Wayfarer.LAMP),"change during movement");
     if(d.slide.moving()&&w.getBlockState(a).is(Wayfarer.LAMP))w.setBlock(a,SMOOTH_QUARTZ.defaultBlockState(),3);
  });
  case 1470 -> server(c,p->{
     var w=p.serverLevel();var a=k.offset(-4,2,11);
     check(!d.slide.rooms.open(Whitecap.LIBRARY)&&!d.slide.moving()&&w.getBlockState(a).is(SMOOTH_QUARTZ),"stop retained build edit");
     if(w.getBlockState(a).is(SMOOTH_QUARTZ))w.setBlock(a,Wayfarer.LAMP.defaultBlockState().setValue(Interior.LIGHT,2),3);
  });
  case 1500 -> c.stop();
  }
 }
}
