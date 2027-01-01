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
    net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(s->log("end "+s.overworld().getGameTime()+" "+System.nanoTime()));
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
    if(unit==null||!unit.bridge.out()||!unit.docked()||!unit.ownedBy(p)||Drive.aboard(p)!=null
       ||Math.abs(p.getY()-70)>.01||p.gameMode.getGameModeForPlayer()!=GameType.SURVIVAL)
        throw new IllegalStateException("wrong berth "+p.position());
    if(!place(w))throw new IllegalStateException("wrong template");
    log("ready "+w.getGameTime()+" "+w.getDayTime()+" "+interior.size());
    d=unit;k=saved;
 }
 final HashMap<BlockPos,String> expected=new HashMap<>();
 int count(ServerLevel w,int dx){
    int same=0;
    for(var b:expected.keySet()){
       String name=net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(w.getBlockState(b.east(dx)).getBlock()).toString();
       if(name.equals(expected.get(b)))same++;
    }
    return same;
 }
 final ArrayList<BlockPos> interior=new ArrayList<>();
 boolean place(ServerLevel w){
    try{
       var origin=new BlockPos(14,57,-91);
       var n=NbtIo.readCompressed(new java.io.File("whale_window.nbt"));
       var list=n.getList("blocks",Tag.TAG_COMPOUND);
       if(list.size()!=1774||!n.getList("entities",Tag.TAG_COMPOUND).isEmpty())return false;
       var pos=new ArrayList<BlockPos>();
       for(int i=0;i<list.size();i++){
          var tag=list.getCompound(i);
          if(tag.contains("nbt"))return false;
          var loc=tag.getList("pos",Tag.TAG_INT);
          var p=origin.offset(loc.getInt(0),loc.getInt(1),loc.getInt(2));
          var old=w.getBlockState(p);
          if(!old.isAir()&&!old.is(WATER)){log("FAIL occupied "+p+" "+old);return false;}
          pos.add(p);
          String name=n.getList("palette",Tag.TAG_COMPOUND).getCompound(tag.getInt("state")).getString("Name");
          expected.put(p,name);
          if(name.equals("minecraft:air")||name.endsWith("_stairs"))interior.add(p);
       }
       for(var p:pos){
           var site=p.east(32);
           var old=w.getBlockState(site);
           if(!old.isAir()&&!old.is(WATER)){log("FAIL control occupied "+site+" "+old);return false;}
       }
       if(!world.equals("Whitecap97"))return false;
       // Both sites were checked. The direct copy is never walked through.
       return build(w,"whale_window",46)&&build(w,"whale_steps",14);
    }catch(java.io.IOException e){throw new RuntimeException(e);}
 }
 boolean build(ServerLevel w,String id,int x){
    var server=w.getServer();
    String cmd="place template wayfarer:"+id+" "+x+" 57 -91";
    int result=server.getCommands().performPrefixedCommand(server.createCommandSourceStack(),cmd);
    log("build "+w.getGameTime()+" "+cmd+" "+result);
    return result==1;
 }
 volatile boolean complete;
 volatile int wet=-1;
 void sample(ServerPlayer p){
    var w=p.serverLevel();
    if(!complete){
       if(tick<150)return;
       int glass=0;
       for(var b:interior)if(w.getBlockState(b).is(GLASS))glass++;
       log("steps "+glass+" "+w.getGameTime());
       if(glass!=27||!build(w,"whale_window",14))throw new IllegalStateException("steps");
       complete=true;
       log("shore "+count(w,0)+" "+w.getGameTime()+" direct "+count(w,32));
    }
    int direct=0,atSteps=0,stairs=0;
    for(var b:interior){
        var far=b.east(32);
        if(!w.getFluidState(far).isEmpty()){
            direct++;
            if(w.getBlockState(far).getBlock() instanceof StairBlock)atSteps++;
        }
        if(w.getBlockState(b).getBlock() instanceof StairBlock)stairs++;
    }
    log("control "+w.getGameTime()+" "+direct+" "+atSteps+" "+stairs);
    var a=new BlockPos(26,62,-69);
    StringBuilder stage=new StringBuilder(),row=new StringBuilder();
    for(int i=0;i<7;i++){
        var top=w.getBlockState(a.west(i));
        var below=w.getBlockState(a.west(i).below());
        stage.append(top.getValue(Valance.STAGE));
        row.append(i==0||i==6?below.getValue(Interior.LIGHT).intValue():below.getValue(Furniture.FOLDED)?1:0);
    }
    wet=0;
    for(var b:interior)if(!w.getFluidState(b).isEmpty())wet++;
    int up=0;
    for(int x:new int[]{22,25})for(int y=59;y<=67;y++)
       if(w.getBlockState(new BlockPos(x,y,-66)).is(BUBBLE_COLUMN))up++;
    var desk=new BlockPos(17,61,-74);
    log("dawn "+w.getGameTime()+" "+w.getDayTime()+" "+p.isSleeping()+" "+up+" "
        +w.getBlockState(desk.above()).getValue(Valance.STAGE)+" "+w.getBlockState(desk.north()).getValue(Furniture.FOLDED)
        +" "+w.getBlockState(desk.north(2)).getValue(Interior.LIGHT)+" "+w.isRaining()+" "+w.getBrightness(LightLayer.SKY,desk.east()));
    log("walk "+w.getGameTime()+" "+tick+" "+p.getX()+" "+p.getY()+" "+p.getZ()+" "+p.getHealth()+" "+p.isInWater()
       +" "+p.getAirSupply()+" "+wet+" "+stage+" "+row+" "+w.getBrightness(LightLayer.BLOCK,a.north().below())
       +" "+w.getBrightness(LightLayer.BLOCK,a.west(3).north().below())+" "+(p.containerMenu instanceof net.minecraft.world.inventory.ChestMenu)
       +" "+(d.docked()&&d.bridge.length==2));
 }
 record Stop(double x,double z,String name,int duration){}
 Stop[] path={
    new Stop(17.40,-101.52,"hall",12),new Stop(17.46,-92.59,"jetty",18),
    new Stop(22.60,-92.48,"portal",43),new Stop(23.45,-88.50,"stairs",38),
    new Stop(23.50,-74.58,"gallery",58),new Stop(26.48,-71.42,"head",326),
    new Stop(23.51,-71.35,"reefs",47),new Stop(23.44,-69.79,"glass",54),
    new Stop(25.58,-70.76,"locker",100),new Stop(23.52,-71.55,"back",28),
    new Stop(20.17,-71.55,"night",55),new Stop(20.14,-71.55,"pillow",205),
    new Stop(20.15,-71.55,"morning",51),new Stop(23.47,-71.55,"window",63),
    new Stop(23.54,-76.43,"vault",40),new Stop(23.45,-88.45,"rise",18),
    new Stop(22.67,-92.56,"deck",20),new Stop(17.43,-92.57,"jetty2",12),
    new Stop(17.46,-101.51,"home",290)
 };
 void perform(Minecraft c,String name,int t){
    c.player.getInventory().selected=8;
    switch(name){
       case "portal" -> aim(c,23.5,70,-87.0);
       case "stairs" -> aim(c,23.5,61.5,-76);
       case "head" -> {
           aim(c,26.5,62.82,-68.18);
           if(t==300||t==200||t==100)click(c);
           if(t==310||t==259||t==217||t==113||t==16)shoot(c,name+t);
       }
       case "locker" -> {
           aim(c,26.48,60.68,-68.33);
           if(t==78)click(c);
           if(t==42)shoot(c,"storage");
           if(t==24&&c.screen!=null)c.screen.onClose();
       }
       case "glass" -> aim(c,22.93,61.4,-64.8);
       case "reefs","gallery" -> aim(c,23.5,61.84,-68);
       case "pillow" -> {
           if(t>=172)aim(c,18.50,60.34,-71.48);
           if(t==178)click(c);
           if(t==102||t==23)shoot(c,"bed"+t);
       }
       case "window" -> {
           aim(c,23.50,61.60,-65.40);
           c.options.hideGui=t>8;
           if(t==16)shoot(c,"lookout");
       }
       case "night","morning" -> {
           aim(c,17.51,61.31,-74.74);
           c.options.hideGui=t>8;
           if(t==16)shoot(c,"desk"+name);
       }
       case "back" -> aim(c,18.5,60.95,-75);
       case "vault" -> aim(c,23.5,62.33,-68);
       case "home" -> {
           if(t>240)view(c,23.50,62.19,-77.44,23.5,61.70,-68);
           else if(t>190)view(c,30.5,62.81,-57.2,22.8,61.8,-74);
           else if(t>145)view(c,20.29,61.74,-76.83,25.6,61.29,-69);
           else if(t>100)view(c,32.72,74.03,-80.04,23,69.6,-95);
           else if(t>55)view(c,24.5,62.5,-70.93,18.6,61.38,-73.28);
           else view(c,41,79,-61,13,69.6,-96);
           if(t==247||t==197||t==152||t==107||t==62||t==12)shoot(c,"view"+t);
           if(t==6){c.setCameraEntity(c.player);c.options.hideGui=false;}
       }
    }
    if(t==6&&!name.equals("home"))shoot(c,name);
 }
 int next,walked,rest,finish;
 void failed(Minecraft c,String s){
    log("FAIL "+s);
    c.options.keyUp.setDown(false);
    shoot(c,"stop");
    next=path.length;rest=1;
 }
 void go(Minecraft c){
    if(next>=path.length){
       c.options.keyUp.setDown(false);
       if(++finish==36){log("done "+tick);c.stop();}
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
    if(q.y<59.3||++walked>230)failed(c,"stuck "+dest.name+" "+q+" "+dx+" "+dz);
 }
 void run(Minecraft c){
    if(c.getOverlay()!=null)return;
    if(!boot&&c.screen instanceof TitleScreen){boot=true;c.createWorldOpenFlows().loadLevel(c.screen,world);return;}
    if(c.player==null||c.level==null||c.screen instanceof ReceivingLevelScreen)return;
    tick++;
    if(tick==1)log("renderer "+com.mojang.blaze3d.platform.GlUtil.getRenderer());
    if(tick<=105)log("arrival "+tick+" "+c.player.position()+" "+c.player.onGround()+" "+c.player.getDeltaMovement().y);
    if(tick==109)server(c,this::site);
    if(tick<=134)return;
    if(k==null){if(tick>230)c.stop();return;}
    if(tick==226&&(!complete||wet!=0)){failed(c,"entry "+complete+" "+wet);c.stop();return;}
    if(tick>245)go(c);
    if(tick>2700)c.stop();
 }
}
