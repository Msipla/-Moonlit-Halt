package dev.mispla.wayfarer;
import java.util.*;import org.valkyrienskies.mod.common.VSGameUtilsKt;import org.joml.Vector3d;
import net.fabricmc.api.ClientModInitializer;import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.*;import net.minecraft.client.gui.screens.*;import net.minecraft.world.level.*;import net.minecraft.core.*;
import net.minecraft.server.level.*;import net.minecraft.world.*;import net.minecraft.world.level.block.*;import net.minecraft.world.level.block.state.*;import net.minecraft.world.item.*;
import net.minecraft.world.phys.*;import static net.minecraft.world.level.block.Blocks.*;import static dev.mispla.wayfarer.Wayfarer.*;
import org.valkyrienskies.core.api.ships.LoadedServerShip;
public class Probe implements ClientModInitializer{
 volatile int tick;int warm,grace;boolean boot;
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
 void follow(Minecraft c,double x,double y,double z,double tx,double ty,double tz){
    var sh=VSGameUtilsKt.getLoadedShipManagingPos(c.level,k);
    if(sh==null)return;
    var m=sh.getRenderTransform().getShipToWorld();
    var p=m.transformPosition(new Vector3d(k.getX()+x,k.getY()+y,k.getZ()+z));
    var a=m.transformPosition(new Vector3d(k.getX()+tx,k.getY()+ty,k.getZ()+tz));
    view(c,p.x,p.y,p.z,a.x,a.y,a.z);
 }
 void pov(Minecraft c,boolean hide){c.setCameraEntity(c.player);c.options.hideGui=hide;}
 void press(Minecraft c,int x,int y){if(c.screen==null){log("FAIL no screen at "+tick);return;}var screen=c.screen; boolean ok=screen.mouseClicked(x,y,0);log("press "+x+" "+y+" "+screen.getTitle().getString()+" "+ok);if(c.screen==screen)screen.mouseReleased(x,y,0);}
 void key(Minecraft c,String name){if(c.screen!=null)for(var widget:c.screen.children())if(widget instanceof net.minecraft.client.gui.components.AbstractWidget a&&a.getMessage().getString().equals(name)){press(c,a.getX()+a.getWidth()/2,a.getY()+a.getHeight()/2);return;}log("FAIL Missing "+name+" screen "+c.screen);}
 public void onInitializeClient(){ContactTrace.listen(this);ClientTickEvents.END_CLIENT_TICK.register(this::run);net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(this::sample);
 net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback.EVENT.register((g,dt)->{var mc=Minecraft.getInstance();if(mc.screen==null&&!mc.options.hideGui){g.flush();film();}});
 net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents.END.register(ctx->{var mc=Minecraft.getInstance();if(mc.screen==null&&mc.options.hideGui)film();});
 net.fabricmc.fabric.api.client.screen.v1.ScreenEvents.AFTER_INIT.register((mc,screen,w,h)->net.fabricmc.fabric.api.client.screen.v1.ScreenEvents.afterRender(screen).register((s,g,x,y,d)->{g.flush();film();}));}
 java.nio.ByteBuffer buf=org.lwjgl.BufferUtils.createByteBuffer(1024*640*4);
 java.io.PrintWriter times;java.io.OutputStream frames;Process movie;boolean record;byte[] pict=new byte[1024*640*4];
 java.io.PrintWriter bench;
 void film(){if(bench!=null)bench.println(tick+" "+System.nanoTime());if(!record)return;try{
 if(times==null){times=new java.io.PrintWriter("times");movie=new ProcessBuilder("/usr/bin/ffmpeg","-loglevel","error","-y","-f","rawvideo","-pix_fmt","rgba","-s","1024x640","-framerate","20","-i","-","-filter_threads","1","-threads","1","-c:v","libx264rgb","-preset","ultrafast","-crf","14","-g","40","video.mkv").redirectError(new java.io.File("film.log")).start();frames=movie.getOutputStream();}
 var drive=ShiftDisplay.currentDrive();var clock=Minecraft.getInstance();
 var s=drive==null?null:drive.slide;
 var pos=s==null?-1:s.moving()?s.position(clock.level.getGameTime()+(double)clock.getFrameTime()):s.open?s.plan.travel():0;
 long ns=System.nanoTime();
 times.println(tick+" "+ns+" "+new java.io.File("mix.wav").length()+" "+pos+" "+(s!=null&&s.moving()?1:0));times.flush();
 buf.clear();org.lwjgl.opengl.GL11.glReadPixels(0,0,1024,640,6408,5121,buf);buf.get(pict);frames.write(pict);
 }catch(Exception e){throw new RuntimeException(e);}}
 void end(Minecraft c){record=false;try{if(bench!=null)bench.close();if(frames!=null){frames.close();movie.waitFor();times.close();}}catch(Exception e){e.printStackTrace();}c.stop();}
 boolean lang;
 boolean ready(Minecraft c){if(c.getOverlay()!=null)return false;if(!boot&&c.screen instanceof TitleScreen){if(!lang){lang=true;
        log("language "+c.getLanguageManager().getSelected()+" "+Items.BREAD.getDescription().getString());
        c.getLanguageManager().setSelected("zh_cn");
        c.options.languageCode="zh_cn";c.reloadResourcePacks();return false;}
        log("language "+c.getLanguageManager().getSelected()+" "+Items.BREAD.getDescription().getString());
        boot=true;c.createWorldOpenFlows().loadLevel(c.screen,"Wayfarer-Workshop");return false;}if(c.player==null||c.level==null||c.screen instanceof ReceivingLevelScreen)return false;tick++;return true;}
 void aim(Minecraft c,Vec3 at,int slot){
    var p=c.player;p.getInventory().selected=slot;
    var delta=at.subtract(p.getEyePosition());
    p.setYRot((float)Math.toDegrees(-Math.atan2(delta.x,delta.z)));
    p.setXRot((float)Math.toDegrees(-Math.atan2(delta.y,Math.hypot(delta.x,delta.z))));
 }
 void tap(Minecraft c,BlockPos pos){
    var target=c.player.pick(4.5,1,false);
    if(!(target instanceof BlockHitResult hit)||!hit.getBlockPos().equals(pos)||target.getType()!=HitResult.Type.BLOCK){
      log("FAIL client ray "+target.getLocation()+" "+target.getType()+" wanted "+pos+" eye "+c.player.getEyePosition());return;
    }
    var result=c.gameMode.useItemOn(c.player,InteractionHand.MAIN_HAND,hit);c.player.swing(InteractionHand.MAIN_HAND);
    log("tap "+tick+" "+pos+" "+hit.getDirection()+" "+c.player.isShiftKeyDown()+" "+c.player.getMainHandItem()+" "+result);
 }
 static final BlockPos span=new BlockPos(-28,70,-17),door=new BlockPos(-24,73,-17),button=door.east(),kit=new BlockPos(-28,71,-13),table=kit.west(2),port=new BlockPos(-8,70,-16);
 volatile int phase,world;
 volatile boolean live,done,abort;
 int frame,late;
 int air;
 volatile boolean moving,returned;
 volatile double altitude;
 double initial,firstX,firstZ; volatile double travel;
 void traceFlight(ServerPlayer p){
    var w=p.serverLevel();int n=++air;
    var floor=ship(p);
    var drive=Drive.aboard(p);
    var display=(ServingCounter.Tray)w.getBlockEntity(k.offset(1,1,0));
    var bridge=(Shuttle.Unit)w.getBlockEntity(port);
    var lamp=w.getBlockState(k.offset(-3,1,0));
    var cargo=display.getItem(0);
    boolean dinner=cargo.is(Items.GOLDEN_APPLE)&&cargo.getHoverName().getString().equals("海岬的晚餐")&&cargo.getCount()==1;
    boolean owner=drive==d&&drive.ownedBy(p);
    var a=at(p,.5,.5,.5);
    if(n==1){initial=a.y();firstX=a.x();firstZ=a.z();} travel=Math.hypot(a.x()-firstX,a.z()-firstZ);
    altitude=a.y()-initial;moving=!floor.isStatic();
    if(n>50&&!moving&&altitude>2.2&&bridge.stowed())returned=true;
    int lens=lamp.getValue(BerthLamp.SIGNAL);
    log("Q,"+n+","+w.getGameTime()+","+phase+","+a.y()+","+p.getY()+","+bridge.distance(0)+","+lens+","+moving+","+owner+","+dinner+","+p.getInventory().countItem(Items.BREAD)+","+p.onGround()+","+floor.getVelocity().length()+","+travel);
    if(!owner||!dinner||!p.isAlive()||p.getInventory().countItem(Items.BREAD)!=1||p.getY()<70.92){
        log("FAIL flight "+n);abort=true;
    }
 }
 void panel(Minecraft c){
    if(c.screen==null)KeyMapping.click(com.mojang.blaze3d.platform.InputConstants.Type.KEYSYM.getOrCreate(com.mojang.blaze3d.platform.InputConstants.KEY_G));
 }
 void choose(Minecraft c,String text,String alt){
    if(c.screen!=null)for(var el:c.screen.children())if(el instanceof net.minecraft.client.gui.components.AbstractWidget b&&b.visible&&b.active){
        String actual=b.getMessage().getString();if(actual.equals(text)||actual.equals(alt)){
           press(c,b.getX()+b.getWidth()/2,b.getY()+b.getHeight()/2);
           log("click "+tick+" "+actual);return;
        }
    }
    log("FAIL no control "+text+" "+c.screen);abort=true;
 }
 void sample(net.minecraft.server.MinecraftServer server){
    if(!live||server.getPlayerList().getPlayers().isEmpty())return;
    var p=server.getPlayerList().getPlayers().get(0);
    if(phase>=10){traceFlight(p);return;}
    var w=p.serverLevel();world++;
    if(!(w.getBlockEntity(span) instanceof Shuttle.Unit a)||!(w.getBlockEntity(door) instanceof Shuttle.Unit b)
       ||!(w.getBlockEntity(kit) instanceof Container box)||!(w.getBlockEntity(table) instanceof PatternPress.Bed press)
       ||!(w.getBlockEntity(port) instanceof Shuttle.Unit bridge)){
        log("FAIL no kit");abort=true;return;
    }
    int raw=box.countItem(Items.WHEAT),hand=p.getInventory().countItem(Items.WHEAT),bench=press.countItem(Items.WHEAT),
       baked=press.countItem(Items.BREAD),eaten=p.getInventory().countItem(Items.BREAD);
    boolean paired=a.links().contains(door)&&b.links().contains(span);
    Drive ship=Drive.aboard(p);
    boolean pilot=ship!=null&&ship.ownedBy(p);
    if(world==1)check(p.gameMode.getGameModeForPlayer()==GameType.SURVIVAL&&p.getMainHandItem().isEmpty()&&p.getInventory().countItem(Items.WRITTEN_BOOK)==1&&box.countItem(Items.WRITTEN_BOOK)==1&&raw==15&&a.stowed()&&b.extended()&&paired&&!press.taught()&&bridge.extended()&&ship==null,"new arrival");
    log("P,"+world+","+w.getGameTime()+","+phase+","+p.getX()+","+p.getY()+","+p.getZ()+","+p.onGround()+","+a.distance(0)+","+b.distance(0)+","+paired+","+raw+","+hand+","+bench+","+baked+","+eaten+","+press.taught()+","+bridge.distance(0)+","+(ship!=null)+","+pilot);
    if(!paired||raw+hand+bench+3*(baked+eaten)!=15||p.getY()<70.88||p.getY()>71.6||!bridge.extended()||!p.isAlive()){
       log("FAIL unsafe shift "+world);abort=true;
    }
    if(!done&&pilot&&p.getX()>-3.2){
       check(press.taught()&&press.isEmpty()&&hand==12&&eaten==1&&a.extended()&&b.stowed()&&ship.docked(),"trained, crossed and claimed");
       d=ship;k=ship.getBlockPos();log("owner of "+ship.getBlockPos()+" "+ship.form()+" "+p.position()); done=true;
    }
 }
 void forward(Minecraft c,boolean on,float yaw,float pitch){
    c.options.keyUp.setDown(on);c.player.setYRot(yaw);c.player.setXRot(pitch);
 }
 int hotbar(Minecraft c, Item what){
    for(int i=0;i<9;i++)if(c.player.getInventory().getItem(i).is(what))return i;
    return -1;
 }
 void next(Minecraft c){
    c.options.keyUp.setDown(false);frame=0;phase++;log("phase "+phase+" "+c.player.position()+" t"+tick+" w"+world);
 }
 boolean step(Minecraft c,double x,double z,int pitch){
    double dx=x-c.player.getX(),dz=z-c.player.getZ(),dist=Math.hypot(dx,dz);
    if(dist<.29){c.options.keyUp.setDown(false);return true;}
    forward(c,true,(float)Math.toDegrees(-Math.atan2(dx,dz)),pitch);
    return false;
 }
 void run(Minecraft c){
   if(!ready(c))return;
   if(tick<280){
       if(tick>=132&&tick<201)view(c,-11,81,9,-26,71,-22);
       if(tick==190)shot(c,"approach");
       if(tick>=201&&tick<256)view(c,-23,81,11,-20,72,-19);
       if(tick==248)shot(c,"bay");
       if(tick==256)pov(c,false);
       return;
   }
   if(!live){
      if(!c.level.getBlockState(button).is(STONE_BUTTON)||c.player.distanceToSqr(-19.5,71,-16.5)>.02){
         if(++late>390){log("FAIL starting point "+c.player.position()+" "+c.level.getBlockState(button));end(c);}return;
      }
      live=record=true;pov(c,false);log("READY "+c.player.position());
   }
   if(abort||tick>2200||frame>320){
      c.options.keyUp.setDown(false);log("FAIL phase "+phase+" frame "+frame+" position "+c.player.position()+" time "+tick);end(c);return;
   }
   var here=c.player.position();
   int now=++frame;
   switch(phase){
     case 0 -> {
        if(now==18)shot(c,"new");
        if(now>=22)aim(c,Vec3.atCenterOf(button).add(-.445,0,0),0);
        if(now==42)tap(c,button);
        if(now>=55)aim(c,Vec3.atCenterOf(span).add(2,1,0),0);
        if(now>=90&&c.level.getBlockEntity(door) instanceof Shuttle.Unit u&&u.stowed()){shot(c,"open");next(c);}
     }
     case 1 -> {if(step(c,-29.5,-16.5,10))next(c);}
     case 2 -> {if(now>8&&step(c,-29.5,-14.1,26))next(c);}
     case 3 -> {
       if(now<9)return;
       if(c.screen==null&&now<=34)aim(c,Vec3.atCenterOf(kit).add(0,0,-.46),0);
       if(now==25)shot(c,"supplies");
       if(now==30)tap(c,kit);
       if(now==48)shot(c,"wheat");
       if(now>=52&&c.player.containerMenu instanceof net.minecraft.world.inventory.ChestMenu menu){
          if(menu.slots.get(1).getItem().is(Items.WHEAT))c.gameMode.handleInventoryMouseClick(menu.containerId,1,0,net.minecraft.world.inventory.ClickType.QUICK_MOVE,c.player);
          if(now>=65){c.player.closeContainer();next(c);}
       }
     }
     case 4 -> {
       int slot=hotbar(c,Items.WHEAT);
       if(slot<0)return;
       Vec3 center=Vec3.atCenterOf(table);
       if(now<=20)aim(c,center.add(0,-.25,0),0);
       else if(now<=92){
          int n=now-21;aim(c,center.add((n/24-1)*.283,-.25,.03),slot);
          if(n%24==15)tap(c,table);
       }else if(now<166){
          aim(c,center.add(0,.15,.46),0);
          if(now==110)tap(c,table);
          if(now==119)shot(c,"press");
       }else{
          aim(c,center.add(0,-.25,.03),0);
          if(now==177)shot(c,"loaf");
          if(now==186)tap(c,table);
          int result=hotbar(c,Items.BREAD);
          if(now>=206&&result!=-1){c.player.getInventory().selected=result;next(c);}
       }
     }
     case 5 -> {if(now>18&&step(c,-29.5,-16.5,20))next(c);}
     case 6 -> {if(now>8&&step(c,-20.5,-16.5,11))next(c);}
     case 7 -> {if(now>8&&step(c,-19.5,-15.5,13))next(c);}
     case 8 -> {
        if(now<=18)forward(c,false,-90,10);if(now==15)shot(c,"to-ship");
        if(now>20&&step(c,-2.5,-15.5,12))next(c);
        else if(done)next(c);
     }
     case 9 -> {
        if(done&&now==24)shot(c,"aboard");
        if(done&&now>55){log("end trip "+world+" "+tick);next(c);}
     }
     case 10 -> {
        if(now<=16)forward(c,false,90,14);
        if(now==17)panel(c);
        if(now==34)shot(c,"panel");
        if(now==44)choose(c,"上升","升 3");
        if(now==48&&c.screen!=null)c.screen.onClose();
        if(now>=49&&moving)next(c);
        if(now==89&&!moving){panel(c);log("helm "+Cockpit.notice);}
        if(now==115&&!moving)choose(c,"上升","升 3");
        if(now==122&&!moving&&c.screen!=null)c.screen.onClose();
     }
     case 11 -> {
        if(c.screen!=null)c.screen.onClose();
        forward(c,false,90,29);
        if(now==18)shot(c,"rising");
        if(now==68)shot(c,"aloft");
        if(now>93&&returned&&altitude>2.55)next(c);
     }
     case 12 -> {
        if(now<=18)forward(c,false,0,7);
        if(now==19)panel(c);
        if(now==34)shot(c,"prepare");
        if(now==43)choose(c,"缓行","缓行");
        if(now==51&&c.screen!=null)c.screen.onClose();
        if(now>52&&moving)next(c);
     }
     case 13 -> {
        if(now==36)shot(c,"move");
        if(now==55)panel(c);
        if(now==72)shot(c,"brake");
        if(now==83)choose(c,"制动驻停","制动驻停");
        if(now==95&&c.screen!=null)c.screen.onClose();
        if(now>105&&!moving&&travel>1.0){shot(c,"safe");next(c);}
     }
     case 14 -> {
        if(now<=36)forward(c,false,110,17);
        if(now==31)shot(c,"lookback");
        if(now>56){
           log("OK held above dock with bread and dinner "+air+" rise "+altitude+" travel "+travel);live=false;end(c);
        }
     }
   }
 }
}
