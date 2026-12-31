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
 int num(Level w,BlockPos p,String key){
   var state=w.getBlockState(p);
   for(var property:state.getProperties())if(property.getName().equals(key)){
     var v=state.getValue(property);return v instanceof Boolean b?(b?1:0):((Integer)v);
   }
   return -1;
 }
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
      c.options.keyDown.setDown(false);c.options.keyUp.setDown(false);log("walk "+tick+" "+held+" "+p.position());held=0;return false;
   }
   if(++held>260){log("FAIL path "+tick+" "+p.position());end(c);return true;}
   if(tick==598){
      aim(c,p.getX(),72.1,14.68);c.options.keyDown.setDown(true);
   }else{aim(c,x,p.getEyeY()-.046*dist,z);c.options.keyUp.setDown(true);}tick--;return true;
 }
 static final BlockPos box=new BlockPos(-28,71,11),lect=new BlockPos(-29,71,14),
      table=lect.west(),lamp=table.west(),first=lect.above(),hinge=table.above(),last=lamp.above();
 volatile ServerPlayer guest;
 volatile int heldFor;volatile boolean done,blocked,resumed;int held,wait;
 int item(Minecraft c,String id){
    for(int i=0;i<9;i++)if(c.player.getInventory().getItem(i).getItem().toString().equals(id)&&(!id.equals("written_book")||c.player.getInventory().getItem(i).getHoverName().getString().equals("借一格光"))) return i;
    return -1;
 }
 void pick(Minecraft c,String id){int n=item(c,id);if(n<0)throw new IllegalStateException(id);c.player.getInventory().selected=n;}
 int input(Level w){
    var s=w.getBlockState(lect);
    if(s.isAir())return 0;
    if(s.is(LECTERN))return 1+num(w,lect,"has_book");
    return 3;
 }
 String status(Level w){
   return input(w)+" "+num(w,first,"stage")+" "+num(w,hinge,"stage")+" "+num(w,last,"stage")+" "+
     num(w,table,"folded")+" "+num(w,lamp,"light")+" "+num(w,hinge,"reverse");
 }
 String scope(Level w){
   var p=Minecraft.getInstance().player;
   return String.format(Locale.ROOT,"%.4f %.4f %.4f ",p.getX(),p.getY(),p.getZ())+status(w);
 }
 String prev="";
 void monitor(ServerLevel w){
   var p=guest;if(p==null||p.serverLevel()!=w)return;
   var h=status(w);
   if(h.equals("2 1 3 0 1 0 0")){blocked=true;heldFor++;}
   if(blocked&&h.equals("2 1 1 1 0 2 0"))resumed=true;
   if(!prev.equals(h)){log("change "+w.getGameTime()+" "+h);prev=h;}
   int books=0,clock=0,stands=0,beams=0;
   for(Container inv:List.<Container>of(p.getInventory(),(Container)w.getBlockEntity(box))){
     for(int i=0;i<inv.getContainerSize();i++){
       var s=inv.getItem(i);
       if(s.getHoverName().getString().equals("借一格光"))books+=s.getCount();
       if(s.is(Items.LECTERN))stands+=s.getCount();
       if(s.getItem().toString().equals("tide_clock"))clock+=s.getCount();
       if(s.getItem().toString().equals("valance"))beams+=s.getCount();
     }
   }
   if(input(w)==2)books++;
   for(var q:List.of(first,hinge,last))if(num(w,q,"stage")>=0)beams++;
   log("W "+w.getGameTime()+" "+tick+" "+String.format(Locale.ROOT,"%.4f %.4f %.4f %.1f ",p.getX(),p.getY(),p.getZ(),p.getHealth())+
     h+" "+books+" "+beams+" "+stands+" "+clock+" "+((Container)w.getBlockEntity(box)).isEmpty()+" "+w.getDayTime());
 }
 boolean target(Minecraft c,BlockPos q){return c.hitResult instanceof BlockHitResult h&&h.getBlockPos().equals(q);}
 boolean route(Minecraft c){
   return switch(tick){
     case 112->walk(c,-19.5,7.5);
     case 131->walk(c,-29.5,7.5);
     case 146,598->walk(c,-29.5,11.45);
     case 583->walk(c,-29.5,14.44);
     case 797->walk(c,-29.5,11.45);
     case 1018->walk(c,-28.5,14.37);
     case 1028->walk(c,-28.5,11.45);
     case 1042->walk(c,-29.55,11.45);
     default->false;
   };
 }
 boolean gate(Minecraft c){
   return switch(tick){
      case 86->c.level.hasChunkAt(box)&&c.level.getBlockState(box).is(BARREL);
      case 191->target(c,box);
      case 205->c.screen instanceof net.minecraft.client.gui.screens.inventory.ContainerScreen;
      case 220->item(c,"written_book")>=0;
      case 265,301->c.screen instanceof net.minecraft.client.gui.screens.inventory.BookViewScreen;
      case 329,866->target(c,lect.south());
      case 352->target(c,table.south());
      case 375->target(c,lamp.south());
      case 398->target(c,first.south());
      case 421->target(c,hinge.south());
      case 444->target(c,last.south());
      case 492,543,591,705,820->target(c,lect);
      case 557,723->c.screen instanceof net.minecraft.client.gui.screens.inventory.LecternScreen;
      case 570,759->item(c,"written_book")>=0;
      case 598->blocked;
      case 670->resumed;
      case 821,847->c.level.getBlockState(lect).isAir();
      case 936->target(c,hinge)&&c.player.isShiftKeyDown();
      case 1050->item(c,"lectern")>=0;
      default->true;
   };
 }
 void run(Minecraft c){
   if(!ready(c))return;
   if(tick==48)server(c,p->{
     var w=p.serverLevel();guest=p;
     check(p.gameMode.isSurvival()&&p.getX()==-19.5&&p.getZ()==-16.5&&status(w).equals("0 -1 -1 -1 -1 -1 -1"),"bare wall");
   });
   if(tick==598&&heldFor<40){if(++wait>130){log("FAIL no sustained hold");guest=null;end(c);return;}tick--;return;}
   if(route(c))return;
   if(tick==936&&!target(c,hinge)&&wait%5==0){
      double[] ys={.82,.85,.78,.74,.72,.92,.69,.88,.66,.96};
      aim(c,-29.50,72+ys[(wait/5)%ys.length],14.80);
   }
   if(!gate(c)){
      if(++wait==30){log("waiting "+tick+" "+(c.hitResult instanceof BlockHitResult b?b.getBlockPos():c.hitResult)+" "+c.player.position()+" "+c.screen);shot(c,"wait-"+tick);}
      if(wait>130){log("FAIL gate "+tick);guest=null;end(c);return;}
      tick--;return;
   }
   wait=0;
   switch(tick){
     case 73->empty(c);
     case 140->record=true;
     case 163->face(c,box,.69);
     case 191,329,352,375,398,421,444,492,543,591,705,866,936->click(c);
     case 205->{for(int i:new int[]{10,11,12,13,14,15,22})c.gameMode.handleInventoryMouseClick(c.player.containerMenu.containerId,i,0,net.minecraft.world.inventory.ClickType.QUICK_MOVE,c.player);}
     case 220->{c.screen.onClose();pick(c,"written_book");c.player.setXRot(-75);}
     case 231->log("read "+c.gameMode.useItem(c.player,InteractionHand.MAIN_HAND));
     case 265->c.screen.keyPressed(267,0,0);
     case 301->c.screen.onClose();
     case 313->{pick(c,"lectern");face(c,lect.south(),.55);}
     case 337->{pick(c,"drop_table");face(c,table.south(),.55);}
     case 360->{pick(c,"reading_lamp");face(c,lamp.south(),.55);}
     case 383->{pick(c,"valance");face(c,first.south(),.55);}
     case 406->face(c,hinge.south(),.55);
     case 429->face(c,last.south(),.55);
     case 459->face(c,hinge,.15);
     case 481,584->{pick(c,"written_book");face(c,lect,.71);}
     case 505,612,950->face(c,hinge,.13);
     case 532,684->{empty(c);face(c,lect,.71);}
     case 557,723->c.gameMode.handleInventoryButtonClick(c.player.containerMenu.containerId,3);
     case 805->{pick(c,"iron_axe");face(c,lect,.71);}
     case 820->{c.options.keyAttack.setDown(true);KeyMapping.click(com.mojang.blaze3d.platform.InputConstants.Type.MOUSE.getOrCreate(0));}
     case 821->c.options.keyAttack.setDown(false);
     case 847->{pick(c,"tide_clock");face(c,lect.south(),.55);}
     case 880->face(c,hinge,.1);
     case 914->{empty(c);c.options.keyShift.setDown(true);}
     case 923->aim(c,-29.50,72.83,14.80);
     case 943->c.options.keyShift.setDown(false);
     case 1046->face(c,hinge,.11);
     case 1070->server(c,p->{done=true;check(blocked&&resumed&&status(p.serverLevel()).equals("3 1 1 1 1 2 1"),"night watch");});
     case 1098->record=false;
     case 1110->{if(!done)log("FAIL stop");guest=null;end(c);}
   }
 }
}
