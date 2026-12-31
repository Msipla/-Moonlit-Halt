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
        boot=true;c.createWorldOpenFlows().loadLevel(c.screen,"Whitecap");return false;}if(c.player==null||c.level==null||c.screen instanceof ReceivingLevelScreen)return false;tick++;return true;}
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
   long t=System.nanoTime();String result=Hull.launch(w,click,p,Whitecap.ID);
   log("launch "+result+" ms="+(System.nanoTime()-t)/1000000);
 }
 volatile boolean live,finished;
 volatile int phase;
 int atSea;
 void inspect(ServerPlayer p) {
    d=Drive.aboard(p);
    log("board "+p.position()+" "+d);
    if(d==null){log("FAIL could not board");finished=true;return;}
    k=d.getBlockPos();
    p.setGameMode(GameType.SURVIVAL);
    log("enter "+d.form()+" "+d.docked()+" "+ship(p).isStatic()+" "+d.ownedBy(p));
    phase=10;
    live=true;
    d.input(p,11);
 }
 int sea,wait;
 void sample(net.minecraft.server.MinecraftServer srv){
    if(!live||srv.getPlayerList().getPlayers().isEmpty())return;
    var p=srv.getPlayerList().getPlayers().get(0);
    var sh=ship(p);
    var a=at(p,.5,.5,.5);
    var mat=sh.getShipToWorld();
    var time=p.serverLevel().getGameTime();
    log("sea,"+time+","+phase+","+d.form()+","+(d.shift!=null)+","+sh.isStatic()+","+d.ownedBy(p)+","+(Drive.aboard(p)==d)+","+a.x+","+a.y+","+a.z+","+Math.toDegrees(Math.atan2(mat.m20(),mat.m22()))+","+sh.getVelocity().length()+","+p.gameMode.getGameModeForPlayer()+","+p.getFoodData().getFoodLevel());
    if(++wait>680){live=false;log("FAIL time");finished=true;return;}
    if(phase==10&&d.form()==Hull.Mode.SEA&&d.shift==null&&sh.isStatic())phase=11;
    if(phase<11)return;
    switch(++sea){
      case 45->{d.input(p,34);phase=12;}
      case 75->{d.input(p,23);phase=13;}
      case 215->{d.input(p,0);phase=14;}
      case 340->{live=false;log("end "+p.position()+" "+sh.isStatic());finished=true;}
    }
 }
 void run(Minecraft c){
    if(!ready(c))return;
    if(finished||tick>1200){end(c);return;}
    switch(tick){
      case 25->server(c,this::setup);
      case 55->c.setScreen(new Shipyard(Whitecap.ID));
      case 76->{c.setScreen(null);Cockpit.send(79);}
      case 98->server(c,this::launch);
      case 148->view(c,39,89,14,0,75,-29);
      case 185->shot(c,"stern");
      case 186->server(c,p->p.connection.teleport(.5,72.25,-16.5,180,0));
      case 210->view(c,-41,83,-75,0,75,-36);
      case 232->shot(c,"bow");
      case 235->pov(c,false);
      case 239->server(c,this::inspect);
    }
    if(phase==13){
        int t=++atSea;
        if(t==1)log("wall "+System.currentTimeMillis()+" "+tick);
        c.options.keyUp.setDown(t>=9&&t<14);
        c.options.keyDown.setDown(t>=25&&t<30);
        c.options.keyJump.setDown(t==39);
        if(t<=54)log("input,"+tick+","+t+","+c.options.keyUp.isDown()+","+c.options.keyDown.isDown()+","+c.options.keyJump.isDown());
        if(t==88)shot(c,"aboard");
    }
 }
}
