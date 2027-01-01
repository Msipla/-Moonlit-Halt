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
    net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents.ENTITY_LOAD.register((entity,w)->{
       if(entity instanceof net.minecraft.world.entity.item.ItemEntity item){
           log("item "+stage+" "+item.getItem()+" "+item.position()+" "+w.getGameTime());
           if(item.getItem().is(Items.WARPED_DOOR)){
               doors+=item.getItem().getCount();
               if(traces++<2)for(var line:Thread.currentThread().getStackTrace()){
                   if(line.getClassName().startsWith("net.minecraft.")||line.getClassName().startsWith("org.valkyrienskies.")
                       ||line.getClassName().startsWith("dev.mispla."))log("stack "+stage+" "+line);
               }
           }
       }
    });
    ClientTickEvents.END_CLIENT_TICK.register(this::run);net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents.GAME.register((msg,overlay)->log("notice "+tick+" "+msg.getString()));}
 int doors,traces;
 String stage="initial";
 List<BlockPos> lowers=new ArrayList<>();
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
   stage="whitecap";long t=System.nanoTime();String result=Hull.launch(w,click,p,Whitecap.ID);
   deployed=result==null;log("launch "+result+" ms="+(System.nanoTime()-t)/1000000);
 }
 volatile boolean deployed;
 private BlockPos spawn;
 static final String[] order={"201","102","210","120","021","012"};
 void test(ServerPlayer p,int i){
   var w=p.serverLevel();
   var floor=new BlockPos(-15+i*6,71,12);
   if(!w.hasChunkAt(floor))throw new IllegalStateException("unloaded");
   var door=WARPED_DOOR.defaultBlockState().setValue(DoorBlock.FACING,Direction.NORTH);
   var cap=door.setValue(DoorBlock.HALF,net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER);
   stage="place"+i;
   int n=doors;
   var s=List.of(SPRUCE_PLANKS.defaultBlockState(),door,cap);
   for(int j=0;j<3;j++){
      var a=floor.above(j);
      if(!w.isEmptyBlock(a)||!w.setBlock(a,s.get(j),Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE))throw new IllegalStateException("pad "+a);
   }
   check(n==doors,"no item placing "+i);
   var cells=new LinkedHashSet<BlockPos>();
   for(char digit:order[i].toCharArray())cells.add(floor.above(digit-'0'));
   stage=order[i];
   var ship=org.valkyrienskies.mod.common.assembly.ShipAssembler.assembleToShip(w,cells,1.0);
   ship.setStatic(true);
   var local=ship.getWorldToShip().transformPosition(new Vector3d(floor.getX()+.5,72.5,12.5));
   var low=BlockPos.containing(local.x,local.y,local.z);lowers.add(low);
   log("mini "+stage+" "+(doors-n)+" "+floor.toShortString()+" "+low.toShortString()+" "+w.getBlockState(low)+" "+w.getBlockState(low.above()));
   stage="after"+i;
 }
 void audit(ServerPlayer p){
    var w=p.serverLevel();
    var lower=new BlockPos(-28669952,121,12290037);
    lowers.add(0,lower);
    for(var pos:lowers)log("kept "+pos.toShortString()+" "+w.getBlockState(pos)+" "+w.getBlockState(pos.above()));
    log("total "+doors+" "+p.getInventory().countItem(Items.WARPED_DOOR));
 }
 void run(Minecraft c){
    if(c.getOverlay()!=null)return;
    if(!boot&&c.screen instanceof TitleScreen){boot=true;c.createWorldOpenFlows().loadLevel(c.screen,world);return;}
    if(c.player==null||c.level==null||c.screen instanceof ReceivingLevelScreen)return;
    tick++;int t=tick;
    if(t==25)server(c,this::setup);
    if(t==50)Cockpit.send(79);
    if(t==74)server(c,this::launch);
    if(t>=132&&t<=232&&t%20==12)server(c,p->test(p,(t-132)/20));
    if(t==285)server(c,this::audit);
    if(t==309)c.stop();
 }
}
