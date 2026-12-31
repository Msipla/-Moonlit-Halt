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
 void film(){if(bench!=null)bench.println(tick+" "+System.nanoTime());if(!record)return;try{
 if(times==null){times=new java.io.PrintWriter("frames9/times");movie=new ProcessBuilder("/usr/bin/ffmpeg","-loglevel","error","-y","-f","rawvideo","-pix_fmt","rgba","-s","1056x660","-framerate","20","-i","-","-filter_threads","1","-threads","2","-c:v","mjpeg","-vf","vflip","-q:v","2","frames9/f%05d.jpg").redirectError(new java.io.File("film.log")).start();frames=movie.getOutputStream();launchWriter();}
 long ns=System.nanoTime();if(stamp==null){stamp=new java.io.PrintWriter("frames9/capture");origin=java.lang.management.ManagementFactory.getRuntimeMXBean().getUptime();}var mc=Minecraft.getInstance();var w=mc.level;
 times.println(tick+" "+ns+" "+next+" "+pause+" "+mc.player.getMainHandItem().getItem()+" "+(mc.screen==null?"-":mc.screen.getClass().getSimpleName())+" "+w.getGameTime());times.flush();
 if(fault!=null)throw new RuntimeException(fault);
 var frame=free.poll(10,java.util.concurrent.TimeUnit.SECONDS);
 if(frame==null)throw new RuntimeException("encoder stalled");
 long pixel=System.nanoTime();buf.clear();org.lwjgl.opengl.GL11.glReadPixels(0,0,1056,660,6408,5121,buf);buf.get(frame);write.add(frame);stamp.println(tick+" "+ns+" "+origin+" "+(pixel-ns)+" "+(System.nanoTime()-pixel)+" "+write.size());
 }catch(Exception e){throw new RuntimeException(e);}}
 void end(Minecraft c){record=false;try{if(bench!=null)bench.close();if(stamp!=null)stamp.close();if(frames!=null){write.put(new byte[0]);encoder.join();frames.close();int result=movie.waitFor();times.close();if(result!=0||fault!=null)log("FAIL writer "+result);}}catch(Exception e){e.printStackTrace();}c.stop();}

 void shoot(Minecraft c,String name){shot(c,world+"-"+name);}
 void audit(ServerPlayer p){
    var w=p.serverLevel();
    if(d==null)return;
    var shore=Pier.QUAY.north(3);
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
    if(m instanceof net.minecraft.world.inventory.SmokerMenu){
      for(var slot:m.slots)if((slot.container==c.player.getInventory())==deposit&&slot.getItem().is(item)){
          log("transfer "+tick+" "+slot.index+" "+slot.getItem());
          c.gameMode.handleInventoryMouseClick(m.containerId,slot.index,0,net.minecraft.world.inventory.ClickType.QUICK_MOVE,c.player);
          return;
      }
    }
    log("FAIL container "+c.screen+" "+item);
 }

 boolean again="1".equals(System.getenv("AGAIN"));
 Stop[] path=again?new Stop[]{
    new Stop(3.22,8.55,"back"),new Stop(-2.1,8.55,"page"),
    new Stop(1.56,8.55,"serve"),new Stop(1.55,9.54,"end")
 }:new Stop[]{
    new Stop(8.5,17.35,"ship"),new Stop(8.5,13.52,"berth"),new Stop(5.47,13.52,"cross"),
    new Stop(5.47,9.6,"entry"),new Stop(4.95,7.69,"stove"),new Stop(3.22,7.7,"beside"),
    new Stop(3.22,4.63,"panel")
 };
 void cold(ServerPlayer p){
   var w=p.serverLevel();
   k=new BlockPos(-28669952,119,12290048);
   d=(Drive)w.getBlockEntity(k);
   if(d==null){log("FAIL core cold");return;}
   audit(p);cargo(p);status(p);
   var panel=(OrderPanel.Face)w.getBlockEntity(k.offset(Whitecap.MENU));
   var wheel=(Carousel.Wheel)w.getBlockEntity(k.offset(Whitecap.WHEEL));
   var inv=p.getInventory();
   log("cold "+panel.bellKey()+" "+panel.lit()+" "+(panel.source()==wheel)+" "+wheel.getItem(3).getHoverName().getString()+" "+inv.countItem(Items.COOKED_COD)+" "+d.ownedBy(p));
   check(panel.bellKey()==(again?3:0)&&panel.source()==wheel&&ship(p).isStatic()&&d.ownedBy(p),"retained");
   if(!again){
     if(!inv.getItem(1).isEmpty()||!inv.getItem(2).isEmpty()||!inv.getItem(3).isEmpty()||!wheel.isEmpty())throw new IllegalStateException("not an empty test kit");
     inv.setItem(1,new ItemStack(Items.COD));inv.setItem(2,new ItemStack(Items.COAL));inv.setItem(3,new ItemStack(Items.REDSTONE));
     var cargo=new ItemStack(Items.SPYGLASS);
     cargo.setHoverName(net.minecraft.network.chat.Component.literal("栖灯 · 瞭望镜"));wheel.setItem(3,cargo);
   }
 }
 void tally(ServerPlayer p){
    var w=p.serverLevel();var inv=p.getInventory();
    var wheel=(Carousel.Wheel)w.getBlockEntity(k.offset(Whitecap.WHEEL));
    var rail=(Shuttle.Unit)w.getBlockEntity(k.offset(4,2,6));
    var plate=(ServingCounter.Tray)w.getBlockEntity(tray());
    var panel=(OrderPanel.Face)w.getBlockEntity(k.offset(Whitecap.MENU));
    var oven=(Galley.Oven)w.getBlockEntity(k.offset(6,2,7));
    int a=wheel.countItem(Items.SPYGLASS),b=rail.countItem(Items.SPYGLASS),c=plate.countItem(Items.SPYGLASS),e=inv.countItem(Items.SPYGLASS);
    var l=(net.minecraft.world.level.block.entity.LecternBlockEntity)w.getBlockEntity(k.offset(Whitecap.BOOK));
    log("tally "+tick+" "+l.getPage()+" "+panel.bellKey()+" "+panel.lit()+" "+a+" "+b+" "+c+" "+e+" "+plate.presented()+" "+inv.countItem(Items.COD)+" "+inv.countItem(Items.COAL)+" "+oven.countItem(Items.COD)+" "+oven.countItem(Items.COOKED_COD)+" "+inv.countItem(Items.COOKED_COD)+" "+p.getMainHandItem().getHoverName().getString());
    if(a+b+c+e!=1)log("FAIL scope");
 }
 int next,walked,pause;
 void go(Minecraft c){
    if(next>=path.length){if(++pause==14)server(c,p->{cargo(p);tally(p);status(p);});if(pause>=32)end(c);return;}
    Stop dest=path[next];var q=c.player.position();double dx=dest.x-q.x,dz=dest.z-31-q.z;
    if(++walked%5==0)log("foot "+tick+" "+next+" "+q+" "+c.player.onGround());
    if(pause>0){
      if(dest.name.equals("stove")){
         gaze(c,k.offset(6,2,7),.27,.48,.43);
         if(pause==173)click(c);
         if(pause==160)transfer(c,Items.COD,true);
         if(pause==153)transfer(c,Items.COAL,true);
         if(pause==98)shoot(c,"smoke");
         if(pause==27)shoot(c,"fish");
         if(pause==23)transfer(c,Items.COOKED_COD,false);
         if(pause==13&&c.screen!=null)c.screen.onClose();
      }
      if(dest.name.equals("panel")){
         c.player.getInventory().selected=3;
         gaze(c,k.offset(Whitecap.MENU),.25,.28,.26);
         if(pause==31)click(c);
      }
      if(dest.name.equals("page")){
         c.player.getInventory().selected=4;
         if(pause>129)gaze(c,k.offset(Whitecap.BOOK),.39,.84,.69);
         if(pause==221)click(c);
         if((pause==205||pause==143)&&c.screen!=null)c.gameMode.handleInventoryButtonClick(c.player.containerMenu.containerId,pause==205?2:1);
         if(pause==130&&c.screen!=null)c.screen.onClose();
         if(pause<129)gaze(c,tray(),.62,.642,.83);
      }
      if(dest.name.equals("serve")){
         gaze(c,tray(),.62,.642,.83);
         if(pause==16){
           var plate=(ServingCounter.Tray)c.level.getBlockEntity(tray());
           if(plate!=null&&plate.presented()){shoot(c,"scope");click(c);}
           else if(walked<150)pause++;
           else log("FAIL plate");
         }
      }
      if(pause==5)shoot(c,dest.name);
      if(--pause==0){next++;walked=0;}
      return;
    }
    if(Math.hypot(dx,dz)<.23){
      c.options.keyUp.setDown(false);
      pause=switch(dest.name){
          case "stove"->185;case "panel"->45;case "serve"->30;case "page"->235;default->10;};
      log("arrive "+dest.name+" "+q);return;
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

  if(tick==110)server(c,this::cold);
  if(tick==145)shoot(c,"cold");if(tick==154)record=true;
  if(tick>=150&&tick%10==0)server(c,this::tally);
  if(tick>=160)go(c);
 }
}
