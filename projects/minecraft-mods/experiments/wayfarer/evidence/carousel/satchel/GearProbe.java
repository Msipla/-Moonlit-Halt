package dev.mispla.wayfarer;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.*;
import net.minecraft.core.*;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.item.*;
import net.minecraft.world.phys.*;
import net.minecraft.world.level.block.entity.*;
import java.util.*;
import java.io.*;
import java.nio.file.*;

public class GearProbe implements ClientModInitializer {
 static final BlockPos a=new BlockPos(34,72,57),b=a.east().above(2),bin=a.east(3).below();
 static volatile int step;
 static volatile String mark="boot";
 static volatile boolean record;
 PrintWriter times,states;
 Process movie;OutputStream frames;int no;
 java.nio.ByteBuffer buf=org.lwjgl.BufferUtils.createByteBuffer(896*560*4);
 byte[] pixels=new byte[896*560*4];
 final boolean capture=System.getenv("TIMING_ONLY")==null;
 volatile long serverStart,startGap;
 public void onInitializeClient(){
  ServerTickEvents.START_SERVER_TICK.register(srv->{long now=System.nanoTime();startGap=serverStart==0?0:now-serverStart;serverStart=now;});
  ClientTickEvents.END_CLIENT_TICK.register(this::run);
  ServerTickEvents.END_SERVER_TICK.register(this::sample);
  ClientLifecycleEvents.CLIENT_STARTED.register(client->HudRenderCallback.EVENT.register((g,d)->{if(record&&Minecraft.getInstance().screen==null){g.flush();film();}}));
  ScreenEvents.AFTER_INIT.register((client,screen,w,h)->ScreenEvents.afterRender(screen).register((sc,g,x,y,d)->{
   if(record){g.flush();film();}
  }));
 }
 void log(Object value){System.out.println("GEAR "+step+" "+value);}
 void film(){
  try{
   if(times==null){
    times=new PrintWriter("frames.csv");
    times.println("frame,step,mark,ns,travel,cargo,gate,publicPages");
    if(capture)movie=new ProcessBuilder("ffmpeg","-loglevel","error","-y","-f","rawvideo","-pix_fmt","rgba","-s","896x560","-framerate","20","-i","-","-vf","vflip","-filter_threads","1","-threads","2","-c:v","libx264","-preset","ultrafast","-crf","15","-pix_fmt","yuv420p","capture.mkv").redirectError(new File("capture.log")).start();
    if(capture)frames=movie.getOutputStream();
   }
   long now=System.nanoTime();
   var w=Minecraft.getInstance().level;
   String client="-,-,-,-";
   if(w.getBlockEntity(a) instanceof Shuttle.Unit tray&&w.getBlockEntity(b) instanceof Shuttle.Unit gate)
     client=tray.distance(Minecraft.getInstance().getFrameTime())+","+inv(tray)+","+gate.distance(Minecraft.getInstance().getFrameTime())+","+pages(tray.getItem(0));
   if(capture){buf.clear();org.lwjgl.opengl.GL11.glReadPixels(0,0,896,560,6408,5121,buf);buf.get(pixels);frames.write(pixels);}
   times.println((no++)+","+step+","+mark+","+now+","+client);times.flush();
  }catch(Exception e){throw new RuntimeException(e);}
 }
 int pages(ItemStack s){return s.hasTag()?s.getTag().getList("pages",8).size():0;}
 String item(ItemStack s){
  if(s.isEmpty())return "-";
  if(s.is(Items.WRITTEN_BOOK))return s.getHoverName().getString()+"@"+pages(s)+"="+s.getCount();
  return s.getItem()+"="+s.getCount();
 }
 String inv(Container box){
  if(box==null)return "-";
  String s="";
  for(int i=0;i<box.getContainerSize();i++)if(!box.getItem(i).isEmpty())s+=i+"."+item(box.getItem(i))+"|";
  return s.isEmpty()?"-":s;
 }
 String at(ServerLevel w,BlockPos pos){return w.getBlockEntity(pos) instanceof Container box?inv(box):"-";}
 void sample(net.minecraft.server.MinecraftServer srv){
  if(!record||srv.getPlayerList().getPlayers().isEmpty())return;
  var w=srv.overworld();var p=srv.getPlayerList().getPlayers().get(0);
  try{
   if(states==null){states=new PrintWriter("states.csv");states.println("world,step,mark,mode,hp,sneak,root,gate,direction,rest,linked,job,travel,motion,feed,stop,port,nearest,round,tray,upper,bin,bag,power,startGapNs,tickNs");}
   var g=w.getBlockEntity(b).saveWithoutMetadata();
   var t=w.getBlockEntity(a).saveWithoutMetadata();
   states.println(String.join(",",String.valueOf(w.getGameTime()),""+step,mark,p.gameMode.getGameModeForPlayer().getName(),
     ""+p.getHealth(),""+p.isShiftKeyDown(),g.getString("Job"),""+g.getInt("Step"),""+g.getInt("Motion"),""+g.getBoolean("Rest"),
     ""+(g.contains("After")&&t.contains("Before")&&BlockPos.of(g.getLong("After")).equals(a.subtract(b))&&BlockPos.of(t.getLong("Before")).equals(b.subtract(a))),
     t.getString("Job"),""+t.getInt("Step"),""+t.getInt("Motion"),""+t.getBoolean("Feed"),""+(t.contains("Stop")||g.contains("Stop")),
     ""+t.getInt("Port"),""+t.getBoolean("Nearest"),""+t.getBoolean("Distribute"),at(w,a),at(w,b),at(w,bin),inv(p.getInventory()),
     ""+w.hasNeighborSignal(a),""+startGap,""+(System.nanoTime()-serverStart)));states.flush();
  }catch(Exception e){log(e);}
 }
 int wait=0;Deque<String> q=new ArrayDeque<>();
 Path cmd=Path.of("actions");
 boolean ready=false;
 void run(Minecraft c){
  if(c.level==null||c.player==null||c.getOverlay()!=null)return;
  if(c.screen!=null)return;
  if(!ready){ready=true;log("READY "+c.getLanguageManager().getSelected()+" "+Items.BREAD.getDescription().getString());}
  step++;
  if(wait-->0)return;
  try{
   if(q.isEmpty()&&Files.exists(cmd)){q.addAll(Files.readAllLines(cmd));Files.delete(cmd);}
   if(q.isEmpty())return;
   String row=q.remove();if(row.isBlank()||row.startsWith("#"))return;
   String[] v=row.split(" ");wait=Integer.parseInt(v[0])-1;
   var p=c.player;var srv=c.getSingleplayerServer();
   log(row);
   switch(v[1]){
    case "cmd" -> {String command=row.split(" ",3)[2];srv.execute(()->srv.getCommands().performPrefixedCommand(srv.createCommandSourceStack(),command));}
    case "rec" -> {record=true;mark=v[2];}
    case "mark" -> mark=v[2];
    case "aim" -> {
     int i=Integer.parseInt(v[2]);if(i>=0)p.getInventory().selected=i;
     var d=new Vec3(Double.parseDouble(v[3]),Double.parseDouble(v[4]),Double.parseDouble(v[5])).subtract(p.getEyePosition());
     p.setYRot((float)Math.toDegrees(-Math.atan2(d.x,d.z)));p.setXRot((float)Math.toDegrees(-Math.atan2(d.y,Math.hypot(d.x,d.z))));
    }
    case "tap" -> {
     var target=p.pick(4.5,1,false);
     if(target instanceof BlockHitResult hit&&hit.getType()==HitResult.Type.BLOCK){
      log("RAY "+hit.getBlockPos()+" "+hit.getLocation()+" "+hit.getDirection()+" "+p.getMainHandItem()+" "+c.gameMode.useItemOn(p,InteractionHand.MAIN_HAND,hit));p.swing(InteractionHand.MAIN_HAND);
     }else log("MISS "+target);
    }
    case "shift" -> c.options.keyShift.setDown(v[2].equals("on"));
    case "get" -> log("bag "+inv(p.getInventory())+" eye "+p.getEyePosition()+" hit "+p.pick(4.5,1,false).getLocation());
    case "shot" -> Screenshot.grab(c.gameDirectory,v[2]+".png",c.getMainRenderTarget(),m->log(m.getString()));
    case "end" -> {record=false;if(times!=null){times.close();if(capture){frames.close();movie.waitFor();}}c.stop();}
   }
  }catch(Throwable e){log(e);e.printStackTrace();}
 }
}
