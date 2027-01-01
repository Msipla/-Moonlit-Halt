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
 public void onInitializeClient(){ClientTickEvents.END_CLIENT_TICK.register(this::run); net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback.EVENT.register((g,dt)->{var mc=Minecraft.getInstance();if(mc.screen==null&&!mc.options.hideGui){g.flush();film();}});
 net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents.END.register(ctx->{var mc=Minecraft.getInstance();if(mc.screen==null&&mc.options.hideGui)film();});
 net.fabricmc.fabric.api.client.screen.v1.ScreenEvents.AFTER_INIT.register((mc,screen,w,h)->net.fabricmc.fabric.api.client.screen.v1.ScreenEvents.afterRender(screen).register((s,g,x,y,d)->{g.flush();film();}));}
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
 if(times==null){times=new java.io.PrintWriter("frames35/times");movie=new ProcessBuilder("/usr/bin/ffmpeg","-loglevel","error","-y","-f","rawvideo","-pix_fmt","rgba","-s","1056x660","-framerate","20","-i","-","-filter_threads","1","-threads","2","-c:v","mjpeg","-vf","vflip","-q:v","2","frames35/f%05d.jpg").redirectError(new java.io.File("film.log")).start();frames=movie.getOutputStream();launchWriter();}
 long ns=System.nanoTime();if(stamp==null){stamp=new java.io.PrintWriter("frames35/capture");origin=java.lang.management.ManagementFactory.getRuntimeMXBean().getUptime();}var mc=Minecraft.getInstance();var w=mc.level;
 times.println(tick+" "+ns+" "+next+" "+pause+" "+mc.player.getMainHandItem().getItem()+" "+(mc.screen==null?"-":mc.screen.getClass().getSimpleName())+" "+w.getGameTime());times.flush();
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
 static final BlockPos crate=new BlockPos(16,70,-2), oven=new BlockPos(6,2,7);
 static final BlockPos lightA=new BlockPos(20,71,-4),lightB=new BlockPos(20,71,3);
 int next,pause;
 void observe(ServerPlayer p,int t){
    var w=p.serverLevel();
    var counter=(ServingCounter.Tray)w.getBlockEntity(saved.offset(1,2,6));
    var gear=(Container)w.getBlockEntity(crate);
    ItemStack rod=gear.getItem(0);
    int bag=p.getInventory().countItem(Items.COOKED_SALMON),table=counter.countItem(Items.COOKED_SALMON);
    log("plate "+t+" "+w.getGameTime()+" "+bag+" "+table+" "+counter.presented()+" "+gear.countItem(Items.FISHING_ROD)+" "+rod.getDamageValue()+" "+rod.getHoverName().getString()+" "+(Drive.aboard(p)==d)+" "+p.getY()+" "+w.getBlockState(lightA).getValue(RedstoneLampBlock.LIT)+" "+w.getBlockState(lightB).getValue(RedstoneLampBlock.LIT)+" "+w.getDayTime());
 }
 void shootAt(Minecraft c,int t,int first,int last,double x,double y,double z,double endX,double endY,double endZ,double tx,double ty,double tz){
    double f=MthEase((double)(t-first)/(last-first));
    view(c,x+(endX-x)*f,y+(endY-y)*f,z+(endZ-z)*f,tx,ty,tz);
 }
 static double MthEase(double t){return t*t*(3-2*t);}
 void run(Minecraft c){
    if(c.getOverlay()!=null)return;
    if(!boot&&c.screen instanceof TitleScreen){boot=true;c.createWorldOpenFlows().loadLevel(c.screen,world);return;}
    if(c.player==null||c.level==null||c.screen instanceof ReceivingLevelScreen)return;
    int t=++tick;
    if(t==85)server(c,p->{
       var unit=Drive.aboard(p);
       if(unit==null||!unit.getBlockPos().equals(saved)||unit.bridge.out()||!unit.docked())throw new IllegalStateException("before "+p.position());
       check(unit.ownedBy(p)&&p.gameMode.getGameModeForPlayer()==GameType.SURVIVAL,"owner survival");
       check(p.getInventory().getItem(5).is(Items.COOKED_SALMON),"caught meal");
       d=unit;k=saved;
    });
    if(t<100)return;
    if(k==null){if(t>200)end(c);return;}
    if(t<=350||t%5==0)server(c,p->observe(p,t));
    var plate=saved.offset(1,2,6);
    if(t<330){
       c.player.getInventory().selected=5;
       gaze(c,plate,.62,.642,.83);
       if(t==120)record=true;
       if(t==151||t==218||t==275)click(c);
       if(t==145||t==190||t==245||t==315)shoot(c,"plate"+t);
       return;
    }
    if(t<430){
       next=1;shootAt(c,t,330,429,1.02,71.25,-22.7,2.94,71.44,-23.43,1.49,70.57,-24.43);
       if(t==389)shoot(c,"served");
    }else if(t<556){
       next=2;shootAt(c,t,430,555,30.6,75.8,9.84,25.5,73.68,10.4,13.5,71.74,-5.05);
       if(t==526)shoot(c,"after");
    }else if(t<696){
       next=3;shootAt(c,t,556,695,51.5,82.7,-52.6,48.2,86.35,-39.7,2.2,73,-29);
       if(t==601)shoot(c,"night");
    }else if(t<941){
       next=4;
       if(t==696)server(c,p->p.serverLevel().setDayTime(22900));
       if(t>=705&&t<930)server(c,p->p.serverLevel().setDayTime(22900+(t-705)*8));
       shootAt(c,t,696,940,-40.8,78.5,-56.1,-36.6,76.9,-47.1,3.35,73.5,-32.5);
       if(t==735||t==825||t==913)shoot(c,"dawn"+t);
    }else if(t<1080){
       next=5;
       if(t==941)server(c,p->p.serverLevel().setDayTime(25400));
       shootAt(c,t,941,1079,35.3,76.6,12.9,24.34,74.6,10.82,12.0,72.4,-6.5);
       if(t==1011||t==1068)shoot(c,"market"+t);
    }else if(t<1230){
       next=6;
       shootAt(c,t,1080,1229,21,75.3,-1.2,23.98,77.45,-3.28,7.31,72.7,-18.25);
       if(t==1136)shoot(c,"frompier");
    }else if(t<1410){
       next=7;
       if(t==1230)server(c,p->p.serverLevel().setDayTime(29400));
       shootAt(c,t,1230,1409,43.55,85.61,-73.3,55.73,90.3,-47.2,2,73.25,-31.68);
       if(t==1252||t==1315||t==1388)shoot(c,"fleet"+t);
    }else if(t==1410){record=false;c.setCameraEntity(c.player);c.options.hideGui=false;}
    else if(t==1425)server(c,p->{
        var tr=(ServingCounter.Tray)p.serverLevel().getBlockEntity(plate);
        check(tr.presented()&&tr.countItem(Items.COOKED_SALMON)==1&&p.getInventory().countItem(Items.COOKED_SALMON)==0,"supper stays");
    });
    else if(t==1440)end(c);
 }
}
