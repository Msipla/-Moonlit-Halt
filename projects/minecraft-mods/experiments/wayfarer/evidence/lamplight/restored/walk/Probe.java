package dev.mispla.wayfarer;
import java.util.*;
import net.fabricmc.api.ClientModInitializer;import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.*;import net.minecraft.client.gui.screens.*;import net.minecraft.world.level.*;import net.minecraft.core.*;
import net.minecraft.server.level.*;import net.minecraft.world.*;import net.minecraft.world.level.block.*;import net.minecraft.world.level.block.state.*;import net.minecraft.world.item.*;
import net.minecraft.world.phys.*;import static net.minecraft.world.level.block.Blocks.*;
public class Probe implements ClientModInitializer{
 int tick,warm,grace;boolean boot;
 static void log(String v){System.out.println("CHECK/ "+v);}
 void server(Minecraft c,java.util.function.Consumer<ServerPlayer> action){var id=c.player.getUUID();var srv=c.getSingleplayerServer();srv.execute(()->{try{action.accept(srv.getPlayerList().getPlayer(id));}catch(Throwable t){log("FAIL "+t);t.printStackTrace();}});}
 void check(boolean v,String label){log((v?"OK ":"FAIL ")+label);}
 void shot(Minecraft c,String name){Screenshot.grab(c.gameDirectory,name+".png",c.getMainRenderTarget(),m->log(m.getString()));}
 net.minecraft.world.entity.item.ItemEntity cam;
 void view(Minecraft c,double x,double y,double z,double tx,double ty,double tz){
  if(cam==null)cam=new net.minecraft.world.entity.item.ItemEntity(c.level,0,0,0,new ItemStack(Items.CLOCK));double dx=tx-x,dy=ty-y,dz=tz-z;
  float a=(float)Math.toDegrees(-Math.atan2(dx,dz)),b=(float)Math.toDegrees(-Math.atan2(dy,Math.hypot(dx,dz)));
  cam.moveTo(x,y-cam.getEyeHeight(),z,a,b);cam.setYRot(a);cam.setXRot(b);cam.setOldPosAndRot();if(c.getCameraEntity()!=cam)c.setCameraEntity(cam);cam.setYRot(a);cam.setXRot(b);c.options.hideGui=true;}
 void pov(Minecraft c,boolean hide){c.setCameraEntity(c.player);c.options.hideGui=hide;}
 public void onInitializeClient(){ClientTickEvents.END_CLIENT_TICK.register(this::run);net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_WORLD_TICK.register(this::monitor);
 net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback.EVENT.register((g,dt)->{var mc=Minecraft.getInstance();if(mc.screen==null&&!mc.options.hideGui){g.flush();film();}});
 net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents.END.register(ctx->{var mc=Minecraft.getInstance();if(mc.screen==null&&mc.options.hideGui)film();});
 net.fabricmc.fabric.api.client.screen.v1.ScreenEvents.AFTER_INIT.register((mc,screen,w,h)->net.fabricmc.fabric.api.client.screen.v1.ScreenEvents.afterRender(screen).register((s,g,x,y,d)->{g.flush();film();}));}
 java.nio.ByteBuffer buf=org.lwjgl.BufferUtils.createByteBuffer(800*500*4);
 java.io.PrintWriter times;java.io.OutputStream frames;Process movie;boolean record;byte[] pict=new byte[800*500*4];
 java.io.PrintWriter bench;
 java.io.PrintWriter stamp;long origin;
 final java.util.concurrent.ArrayBlockingQueue<byte[]> free=new java.util.concurrent.ArrayBlockingQueue<>(4),write=new java.util.concurrent.ArrayBlockingQueue<>(4);
 Thread encoder;volatile Throwable fault;
 void launchWriter(){
   for(int i=0;i<4;i++)free.add(new byte[800*500*4]);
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
 void film(){if(tick==179||tick==180) warm++;if(bench!=null)bench.println(tick+" "+System.nanoTime());if(!record)return;try{
 if(times==null){times=new java.io.PrintWriter("times");movie=new ProcessBuilder("/usr/bin/ffmpeg","-loglevel","error","-y","-f","rawvideo","-pix_fmt","rgba","-s","800x500","-framerate","20","-i","-","-filter_threads","1","-threads","2","-c:v","libx264rgb","-preset","ultrafast","-crf","14","-g","40","video.mkv").redirectError(new java.io.File("film.log")).start();frames=movie.getOutputStream();launchWriter();}
 long ns=System.nanoTime();if(stamp==null){stamp=new java.io.PrintWriter("capture");origin=java.lang.management.ManagementFactory.getRuntimeMXBean().getUptime();}var mc=Minecraft.getInstance();var w=mc.level;
 times.println(tick+" "+ns+" "+new java.io.File("mix.wav").length()+" "+scope(w)+" "+mc.player.getMainHandItem().getItem()+" "+(mc.screen==null?"-":mc.screen.getClass().getSimpleName())+" "+w.getGameTime());times.flush();
 if(fault!=null)throw new RuntimeException(fault);
 var frame=free.poll(10,java.util.concurrent.TimeUnit.SECONDS);
 if(frame==null)throw new RuntimeException("encoder stalled");
 long pixel=System.nanoTime();buf.clear();org.lwjgl.opengl.GL11.glReadPixels(0,0,800,500,6408,5121,buf);buf.get(frame);write.add(frame);stamp.println(tick+" "+ns+" "+origin+" "+(pixel-ns)+" "+(System.nanoTime()-pixel)+" "+write.size());
 }catch(Exception e){throw new RuntimeException(e);}}
 void end(Minecraft c){record=false;try{if(bench!=null)bench.close();if(stamp!=null)stamp.close();if(frames!=null){write.put(new byte[0]);encoder.join();frames.close();int result=movie.waitFor();times.close();if(result!=0||fault!=null)log("FAIL writer "+result);}}catch(Exception e){e.printStackTrace();}c.stop();}
 boolean ready(Minecraft c){if(c.getOverlay()!=null)return false;if(!boot&&c.screen instanceof TitleScreen){boot=true;c.createWorldOpenFlows().loadLevel(c.screen,"Wayfarer-Lamplight");return false;}if(c.player==null||c.level==null||c.screen instanceof ReceivingLevelScreen)return false;tick++;return true;}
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
 static BlockPos pos(int x,int y,int z){return new BlockPos(x,y,z);}
 static final BlockPos west=pos(-30,72,4), east=pos(-10,72,4),box=pos(-33,71,3),lectern=pos(-33,72,1),
           pie=pos(-29,71,1),chair=pos(-12,71,3),letter=pos(-9,71,1),amber=pos(-35,72,1),blue=pos(-12,71,5);
 int num(Level w,BlockPos p,String key){
   var state=w.getBlockState(p);
   for(var property:state.getProperties())if(property.getName().equals(key)){
     var v=state.getValue(property);return v instanceof Boolean b?(b?1:0):((Integer)v);
   }
   return -1;
 }
 int read(Level w,BlockPos p){
   var state=w.getBlockState(p);
   return state.hasAnalogOutputSignal()?state.getAnalogOutputSignal(w,p):-1;
 }
 static String brief(Level w,BlockPos p){
   var be=w.getBlockEntity(p);
   if(be==null)return "-";
   return be.saveWithoutMetadata().toString();
 }
 String scope(Level w){
   var p=Minecraft.getInstance().player;
   return String.format(Locale.ROOT,"%.4f %.4f %.4f %d %d %d %d %d %d %d %d %d %d",
     p.getX(),p.getY(),p.getZ(),num(w,amber,"lit"),num(w,blue,"lit"),p.isPassenger()?1:0,
     num(w,pos(-31,72,1),"stage"),num(w,pos(-30,72,1),"stage"),num(w,pos(-29,72,0),"lit"),
     num(w,pos(-11,72,1),"stage"),num(w,pos(-10,72,1),"stage"),num(w,pos(-9,72,0),"lit"),read(w,lectern));
 }
 volatile ServerPlayer guest;volatile int page,meal,note;
 volatile boolean seated,finished,done;
 String prev="";
 void monitor(ServerLevel w){
   var p=guest;
   if(p==null||p.serverLevel()!=w)return;
   page=read(w,lectern);meal=p.getInventory().countItem(Items.PUMPKIN_PIE);
   note=0;for(int i=0;i<36;i++){var book=p.getInventory().getItem(i);if(book.is(Items.WRITTEN_BOOK)&&book.getHoverName().getString().equals("灯里有一封信"))note++;}seated=p.isPassenger();
   int a=num(w,amber,"lit"),b=num(w,blue,"lit");
   String h=page+" "+meal+" "+note+" "+a+" "+b+" "+seated+" "+read(w,chair)+" "+read(w,pos(-12,71,2));
   String path="";
   for(int x:new int[]{-29,-9}){
      path+=" "+num(w,pos(x-2,72,1),"stage")+" "+num(w,pos(x-1,72,1),"stage")+" "+num(w,pos(x,72,0),"lit");
      for(int i:new int[]{4,3,0}){
         var text=brief(w,pos(x+i,71,1));
         path+=" "+(text.contains(x==-29?"小南瓜船":"灯里有一封信")?1:0);
      }
   }
   log("A "+w.getGameTime()+" "+tick+" "+String.format(Locale.ROOT,"%.4f %.4f %.4f %.1f ",p.getX(),p.getY(),p.getZ(),p.getHealth())+h+path);
   if(!prev.equals(h)){log("change "+w.getGameTime()+" "+h);prev=h;}
   if(!seated&&note==1&&meal==1&&a==1&&b==0)finished=true;
 }
 int held=0,wait=0;
 void face(Minecraft c,BlockPos p,double y){aim(c,p.getX()+.5,p.getY()+y,p.getZ()+.5);}
 void empty(Minecraft c){
   for(int i=0;i<9;i++)if(c.player.getInventory().getItem(i).isEmpty()){c.player.getInventory().selected=i;return;}
   throw new IllegalStateException("no empty slot");
 }
 int index(Minecraft c,String title){
   for(int i=0;i<9;i++)if(c.player.getInventory().getItem(i).getHoverName().getString().equals(title))return i;
   return -1;
 }
 boolean walk(Minecraft c,double x,double z){
   var p=c.player;
   double dist=Math.hypot(p.getX()-x,p.getZ()-z);
   if(dist<.355){
      c.options.keyUp.setDown(false);log("walk "+tick+" "+held+" "+p.position());held=0;return false;
   }
   if(++held>260){log("FAIL path "+tick+" "+p.position());end(c);return true;}
   aim(c,x,p.getEyeY()-.046*dist,z);c.options.keyUp.setDown(true);tick--;return true;
 }
 boolean route(Minecraft c){
   return switch(tick){
     case 224,653->walk(c,tick==224?-19.5:-29.5,7.5);
     case 238->walk(c,-29.5,7.5);
     case 273->walk(c,-29.5,2.5);
     case 288->walk(c,-32.65,2.5);
     case 566->walk(c,-28.5,2.5);
     case 640->walk(c,-29.5,2.5);
     case 672->walk(c,-9.5,7.5);
     case 712->walk(c,-9.5,2.5);
     case 725->walk(c,-10.65,2.5);
     case 1124->walk(c,-11.0,2.25);
     case 1135->walk(c,-9.5,2.5);
     case 1146->walk(c,-9.5,7.45);
     default->false;
   };
 }
 boolean target(Minecraft c,BlockPos pos){return c.hitResult instanceof BlockHitResult h&&h.getBlockPos().equals(pos);}
 boolean gate(Minecraft c){
   return switch(tick){
     case 86->c.level.hasChunkAt(west)&&c.level.hasChunkAt(east)&&num(c.level,amber,"lit")==0&&num(c.level,blue,"lit")==0;
     case 258->target(c,west);
     case 309->target(c,box);
     case 327->c.screen instanceof net.minecraft.client.gui.screens.inventory.ContainerScreen;
     case 345->index(c,"候潮三事")>=0;
     case 369,420,503->target(c,lectern);
     case 437,526->c.screen instanceof net.minecraft.client.gui.screens.inventory.LecternScreen;
     case 480->page==8;
     case 560->page==15;
     case 591->target(c,pie);
     case 607->meal==1&&c.player.getMainHandItem().is(Items.PUMPKIN_PIE);
     case 695->target(c,east);
     case 751->target(c,chair);
     case 777->seated;
     case 913->target(c,letter);
     case 932->seated&&note==1&&index(c,"灯里有一封信")>=0;
     case 982,1027->c.screen instanceof net.minecraft.client.gui.screens.inventory.BookViewScreen;
     case 1105->finished;
     default->true;
   };
 }
 double fade(int a,int b){double u=Math.max(0,Math.min(1,(tick-a)/(double)(b-a)));return u*u*(3-2*u);}
 void run(Minecraft c){
   if(!ready(c))return;
   if(tick==36)server(c,p->{
     var w=p.serverLevel();guest=p;
     check(p.gameMode.isSurvival()&&p.getX()==-19.5&&p.getZ()==-16.5,"survival spawn");
     log("wheel "+brief(w,pos(-25,71,1)));log("counter "+brief(w,pie));
   });
   if(route(c))return;
   if(!gate(c)){
      if(++wait==35){log("waiting "+tick+" "+(c.hitResult instanceof BlockHitResult b?b.getBlockPos():c.hitResult)+" "+c.player.position()+" "+c.screen);shot(c,"wait-"+tick);}
      if(wait>144){log("FAIL gate "+tick);guest=null;end(c);return;}
      tick--;return;
   }
   wait=0;
   if(tick>=107&&tick<182){double u=fade(107,182);view(c,-28+16*u,77-3.6*u,-14.9+2.1*u,-19.5,73.8,-2.8);}
   if(tick>=448&&tick<=497){double u=fade(448,497);view(c,-28.3+1.2*u,72.56,3.9,-30.3+2.8*u,71.85,1.5);}
   if(tick>776&&tick<=837){double u=fade(776,837);view(c,-17.3+2.5*u,72.58,9.4,-11.5,72.07,4.95);}
   if(tick>=1167&&tick<=1242){double u=fade(1167,1242);view(c,-18.8-3.7*u,75.93+5.4*u,16.1+8.2*u,-19.5,73.8,3);}
   switch(tick){
    case 70->{empty(c);aim(c,-19.5,74,3);}
    case 104->record=true;
    case 182->{pov(c,false);aim(c,-19.5,73.9,2.7);}
    case 246->face(c,west,.42);
    case 258,309,369,420,503,591,695,751,913->click(c);
    case 298->face(c,box,.82);
    case 327->c.gameMode.handleInventoryMouseClick(c.player.containerMenu.containerId,13,0,net.minecraft.world.inventory.ClickType.QUICK_MOVE,c.player);
    case 345->{c.screen.onClose();c.player.getInventory().selected=index(c,"候潮三事");}
    case 353,411->face(c,lectern,.69);
    case 437,526->c.gameMode.handleInventoryButtonClick(c.player.containerMenu.containerId,2);
    case 447,542->c.screen.onClose();
    case 498->{pov(c,false);face(c,lectern,.69);}
    case 560->server(c,p->check(meal==0&&brief(p.serverLevel(),pie).contains("小南瓜船"),"pie waits under third page"));
    case 577->face(c,pie,.66);
    case 619->empty(c);
    case 683->face(c,east,.42);
    case 734->face(c,chair,.23);
    case 838->{pov(c,false);face(c,letter,.72);}
    case 865->server(c,p->check(seated&&note==0&&num(p.serverLevel(),blue,"lit")==1,"waiting by the window"));
    case 890->face(c,letter,.72);
    case 947->{c.player.setXRot(-76);log("read "+c.gameMode.useItem(c.player,InteractionHand.MAIN_HAND));}
    case 982->c.screen.keyPressed(267,0,0);
    case 1027->{c.screen.onClose();empty(c);face(c,letter,.68);}
    case 1040->c.options.keyShift.setDown(true);
    case 1045->c.options.keyShift.setDown(false);
    case 1105->check(!seated&&finished,"empty chair opposite lamp still on");
    case 1243->{record=false;pov(c,false);}
    case 1250->server(c,p->{done=true;check(finished&&note==1&&meal==1&&p.getHealth()==20,"walk completed");guest=null;});
    case 1260->{if(!done)log("FAIL stop");end(c);}
   }
 }
}
