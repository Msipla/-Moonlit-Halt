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
    net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents.END.register(ctx->{if(record)film();});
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
 java.nio.ByteBuffer buf=org.lwjgl.BufferUtils.createByteBuffer(1056*660*4);
 java.io.PrintWriter times;java.io.OutputStream frames;Process movie;boolean record;byte[] pict=new byte[1056*660*4];
 java.io.PrintWriter bench;
 java.io.PrintWriter stamp;long origin;
 final java.util.concurrent.ArrayBlockingQueue<byte[]> free=new java.util.concurrent.ArrayBlockingQueue<>(4),write=new java.util.concurrent.ArrayBlockingQueue<>(4);
 Thread encoder;volatile Throwable fault;
 void launchWriter(){
   for(int i=0;i<4;i++)free.add(new byte[1056*660*4]);
   encoder=new Thread(()->{
     try{
       for(;;){
         var image=write.take();if(image.length==0)return;
         frames.write(image);free.add(image);
       }
     }catch(Throwable t){fault=t;}
   },"Test video writer");
   encoder.setDaemon(true);encoder.start();
 }
 void film(){if(!record)return;try{
 if(times==null){times=new java.io.PrintWriter("frames94/times");movie=new ProcessBuilder("/usr/bin/ffmpeg","-loglevel","error","-n","-f","rawvideo","-pix_fmt","rgba","-s","1056x660","-framerate","20","-i","-","-filter_threads","1","-threads","2","-c:v","mjpeg","-vf","vflip","-q:v","2","frames94/f%05d.jpg").redirectError(new java.io.File("film.log")).start();frames=movie.getOutputStream();launchWriter();}
 long ns=System.nanoTime();if(stamp==null){stamp=new java.io.PrintWriter("frames94/capture");origin=java.lang.management.ManagementFactory.getRuntimeMXBean().getUptime();}var mc=Minecraft.getInstance();var w=mc.level;
 times.println(tick+" "+ns+" "+next+" "+rest+" "+mc.player.getMainHandItem().getItem()+" "+(mc.screen==null?"-":mc.screen.getClass().getSimpleName())+" "+w.getGameTime());times.flush();
 if(fault!=null)throw new RuntimeException(fault);
 var frame=free.poll(10,java.util.concurrent.TimeUnit.SECONDS);
 if(frame==null)throw new RuntimeException("encoder stalled");
 long pixel=System.nanoTime();buf.clear();org.lwjgl.opengl.GL11.glReadPixels(0,0,1056,660,6408,5121,buf);buf.get(frame);write.add(frame);stamp.println(tick+" "+ns+" "+origin+" "+(pixel-ns)+" "+(System.nanoTime()-pixel)+" "+write.size());
 }catch(Exception e){throw new RuntimeException(e);}}
 void end(Minecraft c){record=false;try{if(bench!=null)bench.close();if(stamp!=null)stamp.close();if(frames!=null){write.put(new byte[0]);encoder.join();frames.close();int result=movie.waitFor();times.close();if(result!=0||fault!=null)log("FAIL writer "+result);}}catch(Exception e){e.printStackTrace();}c.stop();}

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
    if(!verify(w))throw new IllegalStateException("wrong template");
    log("ready "+w.getGameTime()+" "+w.getDayTime()+" "+interior.size());
    d=unit;k=saved;
 }
 final ArrayList<BlockPos> interior=new ArrayList<>();
 boolean verify(ServerLevel w){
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
          pos.add(p);
          String name=n.getList("palette",Tag.TAG_COMPOUND).getCompound(tag.getInt("state")).getString("Name");
          if(name.equals("minecraft:air")||name.endsWith("_stairs"))interior.add(p);
       }
       var palette=n.getList("palette",Tag.TAG_COMPOUND);
       int same=0;
       for(int i=0;i<pos.size();i++){
          var expected=palette.getCompound(list.getCompound(i).getInt("state")).getString("Name");
          if(net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(w.getBlockState(pos.get(i)).getBlock()).toString().equals(expected))same++;
       }
       log("shore "+same+" "+w.getGameTime());
       return same==1774;
    }catch(java.io.IOException e){throw new RuntimeException(e);}
 }
 void sample(ServerPlayer p){
    var w=p.serverLevel();
    var a=new BlockPos(26,62,-69);
    StringBuilder stage=new StringBuilder(),row=new StringBuilder();
    for(int i=0;i<7;i++){
        var top=w.getBlockState(a.west(i));
        var below=w.getBlockState(a.west(i).below());
        stage.append(top.getValue(Valance.STAGE));
        row.append(i==0||i==6?below.getValue(Interior.LIGHT).intValue():below.getValue(Furniture.FOLDED)?1:0);
    }
    int wet=0;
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
    new Stop(17.42,-101.52,"hall",12),new Stop(17.46,-92.59,"jetty",18),
    new Stop(22.60,-92.48,"portal",25),new Stop(23.45,-88.50,"stairs",20),
    new Stop(23.50,-74.58,"gallery",39),new Stop(26.48,-71.42,"take",1061),
    new Stop(23.54,-76.43,"vault",27),new Stop(23.45,-88.45,"rise",18),
    new Stop(22.67,-92.56,"deck",20),new Stop(17.43,-92.57,"jetty2",12),
    new Stop(17.46,-101.51,"home",32)
 };
 static double ease(int t,int first,int length){
    double q=Math.max(0,Math.min(1,(t-first)/(double)length));
    return q*q*(3-2*q);
 }
 void perform(Minecraft c,String name,int t){
    if(!name.equals("take"))return;
    c.player.getInventory().selected=8;
    c.options.hideGui=true;
    int i=1061-t;
    if(i==9)record=true;
    if(i==1046){record=false;c.setCameraEntity(c.player);c.options.hideGui=false;}
    if(i>=1046)return;
    if(i<150){
       double f=ease(i,1,151);
       view(c,52-19*f,83-8*f,-65-11*f,13+4*f,68.2,-99+4*f);
    }else if(i<268){
       double f=ease(i,150,118);
       view(c,24.1-.6*f,70.68-.23*f,-94.8+7.3*f,23.5,69.3-3.2*f,-84.6+2*f);
    }else if(i<382){
       double f=ease(i,268,114);
       view(c,23.50,70.46-8.37*f,-87.43+9.38*f,23.50,60.78+1.04*f,-75.7+6.5*f);
    }else if(i<493){
       double f=ease(i,382,111);
       view(c,23.5-1.40*f,62.09-.43*f,-78.05+4.09*f,23.50+1.68*f,61.82,-68.69);
    }else if(i<530||i>=653&&i<680){
       if(c.getCameraEntity()!=c.player)c.setCameraEntity(c.player);
       aim(c,26.5,62.82,-68.18);
       if(i==526||i==676)click(c);
    }else if(i<795){
       double f=ease(i,i<653?530:680,i<653?123:115);
       view(c,23.5,61.58,-73.21+.51*f,23.5,61.8,-68.1);
    }else if(i<888){
       double f=ease(i,795,93);
       view(c,22.25+2.14*f,61.40+.05*f,-70.43+1.19*f,23.7,61.22,-64.3);
    }else if(i<975){
       double f=ease(i,888,87);
       view(c,23.51+.64*f,61.64,-71.25-3.3*f,18.64,61.08,-74.6);
    }else{
       double f=ease(i,975,71);
       view(c,31.65-3.6*f,62.9+.87*f,-59.0,23.3,62.7,-73.5);
    }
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
       if(++finish==36){log("done "+tick);end(c);}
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
    if(tick>163)go(c);
    if(tick>2700)end(c);
 }
}
