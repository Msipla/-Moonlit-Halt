package dev.mispla.wayfarer;
import java.util.*;import org.valkyrienskies.mod.common.VSGameUtilsKt;import org.joml.Vector3d;
import net.fabricmc.api.ClientModInitializer;import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.*;import net.minecraft.client.gui.screens.*;import net.minecraft.world.level.*;import net.minecraft.core.*;
import net.minecraft.server.level.*;import net.minecraft.world.*;import net.minecraft.world.level.block.*;import net.minecraft.world.level.block.state.*;import net.minecraft.world.item.*;
import net.minecraft.world.phys.*;import static net.minecraft.world.level.block.Blocks.*;import static dev.mispla.wayfarer.Wayfarer.*;
import org.valkyrienskies.core.api.ships.LoadedServerShip;
public class Probe implements ClientModInitializer{
 int tick,warm,grace;boolean boot;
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
 public void onInitializeClient(){ClientTickEvents.END_CLIENT_TICK.register(this::run);net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_WORLD_TICK.register(this::monitor);net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(this::support);
 net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback.EVENT.register((g,dt)->{var mc=Minecraft.getInstance();if(mc.screen==null&&!mc.options.hideGui){g.flush();film();}});
 net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents.END.register(ctx->{var mc=Minecraft.getInstance();if(mc.screen==null&&mc.options.hideGui)film();});
 net.fabricmc.fabric.api.client.screen.v1.ScreenEvents.AFTER_INIT.register((mc,screen,w,h)->net.fabricmc.fabric.api.client.screen.v1.ScreenEvents.afterRender(screen).register((s,g,x,y,d)->{g.flush();film();}));}
 java.nio.ByteBuffer buf=org.lwjgl.BufferUtils.createByteBuffer(704*440*4);
 java.io.PrintWriter times;java.io.OutputStream frames;Process movie;boolean record;byte[] pict=new byte[704*440*4];
 java.io.PrintWriter bench;
 java.io.PrintWriter stamp;long origin;
 final java.util.concurrent.ArrayBlockingQueue<byte[]> free=new java.util.concurrent.ArrayBlockingQueue<>(4),write=new java.util.concurrent.ArrayBlockingQueue<>(4);
 Thread encoder;volatile Throwable fault;
 void launchWriter(){
   for(int i=0;i<4;i++)free.add(new byte[704*440*4]);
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
 if(times==null){times=new java.io.PrintWriter("times");movie=new ProcessBuilder("/usr/bin/ffmpeg","-loglevel","error","-y","-f","rawvideo","-pix_fmt","rgba","-s","704x440","-framerate","20","-i","-","-filter_threads","1","-threads","2","-c:v","libx264rgb","-preset","ultrafast","-crf","14","-g","40","video.mkv").redirectError(new java.io.File("film.log")).start();frames=movie.getOutputStream();launchWriter();}
 long ns=System.nanoTime();if(stamp==null){stamp=new java.io.PrintWriter("capture");origin=java.lang.management.ManagementFactory.getRuntimeMXBean().getUptime();}var mc=Minecraft.getInstance();var w=mc.level;
 times.println(tick+" "+ns+" "+new java.io.File("mix.wav").length()+" "+scope(w)+" "+mc.player.getMainHandItem().getItem()+" "+(mc.screen==null?"-":mc.screen.getClass().getSimpleName())+" "+w.getGameTime());times.flush();
 if(fault!=null)throw new RuntimeException(fault);
 var frame=free.poll(10,java.util.concurrent.TimeUnit.SECONDS);
 if(frame==null)throw new RuntimeException("encoder stalled");
 long pixel=System.nanoTime();buf.clear();org.lwjgl.opengl.GL11.glReadPixels(0,0,704,440,6408,5121,buf);buf.get(frame);write.add(frame);stamp.println(tick+" "+ns+" "+origin+" "+(pixel-ns)+" "+(System.nanoTime()-pixel)+" "+write.size());
 }catch(Exception e){throw new RuntimeException(e);}}
 void end(Minecraft c){record=false;try{if(bench!=null)bench.close();if(stamp!=null)stamp.close();if(frames!=null){write.put(new byte[0]);encoder.join();frames.close();int result=movie.waitFor();times.close();if(result!=0||fault!=null)log("FAIL writer "+result);}}catch(Exception e){e.printStackTrace();}c.stop();}
 boolean ready(Minecraft c){if(c.getOverlay()!=null)return false;if(!boot&&c.screen instanceof TitleScreen){boot=true;c.createWorldOpenFlows().loadLevel(c.screen,"Wayfarer-Dock");return false;}if(c.player==null||c.level==null||c.screen instanceof ReceivingLevelScreen)return false;tick++;return true;}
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
 String describe(Level w){
   StringBuilder s=new StringBuilder();
   for(var p:List.of(N,E,W)){
      var b=w.getBlockState(p);
      if(!b.is(Wayfarer.GAUGE))return "absent";
      s.append(b.getValue(SignalGauge.MARK)).append(' ').append(b.getValue(SignalGauge.MINIMUM)?1:0).append(' ')
       .append(b.getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.LIT)?1:0).append(' ');
   }
   return s.append(w.getBlockState(shade).getValue(Furniture.FOLDED)?1:0).append(' ')
     .append(w.getBlockState(deskTop).getValue(Furniture.FOLDED)?1:0).append(' ')
     .append(w.getBlockState(folding).getValue(Furniture.FOLDED)?1:0).append(' ')
     .append(w.getBlockState(light).getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.LIT)?1:0)
     .toString();
 }
 void inspect(ServerPlayer p,String tag,int signal,String expected){
   var w=p.serverLevel();
   var v=w.getBlockState(L).getAnalogOutputSignal(w,L);
   log("read "+tag+" level "+v+" state "+describe(w)+" hand "+p.getMainHandItem()+" at "+w.getGameTime());
   check(v==signal&&describe(w).equals(expected),tag);
   for(var pos:List.of(N,E,W)){
     var b=w.getBlockState(pos);var front=b.getValue(Interior.FRONT);
     for(var dir:Direction.values()){
       int sent=b.getSignal(w,pos,dir.getOpposite());
       int want=dir==front&&b.getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.LIT)?15:0;
       if(sent!=want)log("FAIL leak "+tag+" "+pos+" "+dir);
     }
   }
 }
 ItemStack volume(){
   var item=new ItemStack(Items.WRITTEN_BOOK);
   var tag=item.getOrCreateTag();
   tag.putString("title","候潮三事");tag.putString("author","栖灯");
   var pages=new net.minecraft.nbt.ListTag();
   for(String line:List.of("一    临窗写信\n\n雨把墨迹洇开了。\n\n等竹帘落下，\n就在窗边写封信。\n\n问问他的船到哪儿了。",
     "二    为两人留座\n\n等桌子支稳，\n厨房会递来南瓜派。\n\n别急着吃完。\n另一半留给他。",
     "三    留一盏灯\n\n入了夜，江上很难认出\n我家的窗户。\n\n书就翻在这一页吧。\n他认得这盏灯。")){
       pages.add(net.minecraft.nbt.StringTag.valueOf(net.minecraft.network.chat.Component.Serializer.toJson(net.minecraft.network.chat.Component.literal(line))));
   }
   tag.put("pages",pages);return item;
 }
 volatile ServerLevel observed;
 volatile long sampled;
 volatile int state;
 volatile String actual="";
 void monitor(ServerLevel w){
   if(w!=observed)return;
   var source=w.getBlockState(L);
   var v=source.getAnalogOutputSignal(w,L);
   var read=describe(w);
   if(!actual.equals(read)||v!=state)log("event "+w.getGameTime()+" "+v+" "+read);
   state=v;actual=read;sampled=w.getGameTime();trace(w);sail(w);
 }
 volatile BlockPos L,N,W,E,shade,deskTop,folding,light,outlet,rail,carousel,panel,relay,bin;
 static final BlockPos keel=new BlockPos(0,75,17);
 void locate(BlockPos origin){
    L=origin.offset(-5,2,-4);N=L.north();W=L.west();E=L.east();
    shade=L.offset(1,-1,-4);deskTop=shade.east(2);folding=L.below().east(2);light=W.west();
    outlet=folding.east(2);rail=outlet.east(3);carousel=rail.east();panel=outlet.above().north(2);relay=outlet.above().north();
    bin=L.below().south(2);
 }
 volatile boolean prepped,aboard,aloft,forward,braked,loaded,unsealed;
 Vector3d start;
 volatile double distance;
 int count;
 String scope(net.minecraft.client.multiplayer.ClientLevel w){
    var c=Minecraft.getInstance();var pl=c.player;
    var sh=k==null?null:VSGameUtilsKt.getLoadedShipManagingPos(w,k);
    if(sh==null||!w.getBlockState(L).is(Blocks.LECTERN)||!w.getBlockState(N).is(Wayfarer.GAUGE))return "outside";
    var v=sh.getRenderTransform().getWorldToShip().transformPosition(new Vector3d(pl.getX(),pl.getY(),pl.getZ())).sub(k.getX(),k.getY(),k.getZ());
    return describe(w)+" "+v.x+" "+v.y+" "+v.z+" "+(w.getBlockEntity(rail) instanceof Shuttle.Unit u?u.countItem(Items.PUMPKIN_PIE):-1)+" "+(w.getBlockEntity(outlet) instanceof ServingCounter.Tray t?t.countItem(Items.PUMPKIN_PIE):-1);
 }
 void scene(ServerPlayer p){
    var w=p.serverLevel();var bag=p.getInventory();
    locate(keel);visitor=p;w.setDayTime(11850);w.setWeatherParameters(6000,0,false,false);
    p.setGameMode(GameType.SURVIVAL);bag.clearContent();bag.selected=0;bag.setItem(0,new ItemStack(KIT));
    int n=p.getServer().getCommands().performPrefixedCommand(p.createCommandSourceStack().withPermission(2),"place template minecraft:supper -8 75 8");
    check(n>0,"same static supper template");
    for(int i=-6;i<=2;i++)w.setBlock(keel.east(i),(i==-6||i==2?MOTOR:i==0?IRON_BLOCK:SPRUCE_PLANKS).defaultBlockState(),3);
    w.setBlock(keel.above(),HELM.defaultBlockState(),3);
    w.setBlock(keel.south(3),STONE.defaultBlockState(),3);
    w.setBlock(keel.offset(-8,0,-9),Wayfarer.BEACON.defaultBlockState(),3);
    w.setBlock(keel.offset(4,5,-1),Wayfarer.BEACON.defaultBlockState(),3);
    p.connection.teleport(.5,76.03,20.5,180,20);
    try{Assembly.layout(p,keel,null);check(false,"loaded carousel must refuse first assembly");}
    catch(IllegalArgumentException e){log("expected "+e.getMessage());check(e.getMessage().contains(carousel.subtract(keel).toShortString()),"loaded carousel refused");}
    var car=source(w);
    for(int i=0;i<4;i++)bag.setItem(1+i,car.removeItem(i,64));
    car.setChanged();
    var inbox=(Container)w.getBlockEntity(bin);check(ItemStack.matches(inbox.getItem(13),volume()),"book in barrel preflight");
    p.inventoryMenu.broadcastChanges();
    Assembly.Plan plan=Assembly.layout(p,keel,null);
    var fault=plan.room().inspect(w,keel);
    log("layout "+plan.blocks().size()+" engines "+plan.motors().size()+" "+plan.room()+" seal "+fault);
    check(plan.blocks().size()==520&&plan.motors().size()==2&&fault==null,"connected and sealed");
    check(car.isEmpty()&&car.readyForAssembly()&&sign(w).source()==car&&sign(w).bellKey()==0&&pies(bag)==1,"empty paired preflight");
    prepped=true;
 }
 void board(ServerPlayer p){
   var w=p.serverLevel();if(aboard)return;
   if(!w.isEmptyBlock(keel))return;
   d=Drive.aboard(p);
   if(d==null){p.connection.teleport(-4.5,77.1,15.52,180,20);return;}
   k=d.getBlockPos();locate(k);var sh=ship(p);
   start=at(p,.5,.5,.5);log("bearing "+start+" keel "+k+" visitor "+p.position());
   check(d.ownedBy(p)&&sh.isStatic()&&d.form()==Hull.Mode.LAND,"on own ship");
   var inbox=(Container)w.getBlockEntity(bin);var car=source(w);
   check(ItemStack.matches(inbox.getItem(13),volume())&&car.isEmpty()&&sign(w).source()==car&&sign(w).bellKey()==0,"book and relative pairing survived assembly");
   var bag=p.getInventory();
   for(int i=0;i<4;i++)car.setItem(i,bag.removeItem(1+i,64));
   car.setChanged();
   bag.setItem(0,inbox.removeItem(13,1));inbox.setChanged();p.inventoryMenu.broadcastChanges();
   check(pies(car)==1&&bag.getItem(0).is(Items.WRITTEN_BOOK)&&inbox.isEmpty(),"returned original stock");
   tp(p,-4.08,1.046875,-2.48,180,20);
   supplied=1;observed=w;aboard=true;
 }
 void sail(ServerLevel w){
   var p=visitor;var sh=ship(p);
   if(sh==null){log("FAIL ship unloaded "+sampled);return;}
   var loc=at(p,.5,.5,.5);var pt=sh.getWorldToShip().transformPosition(new Vector3d(p.getX(),p.getY(),p.getZ())).sub(k.getX(),k.getY(),k.getZ());
   boolean crew=Drive.aboard(p)==d;
   aloft=d.form()==Hull.Mode.AIR&&d.shift==null&&d.approach==null;
   forward=aloft&&d.cruising()&&!sh.isStatic();
   distance=start.z-loc.z;
   braked=aloft&&sh.isStatic()&&distance>4;
   if(!d.isSealed())unsealed=true;
   int books=p.getInventory().countItem(Items.WRITTEN_BOOK)+(((net.minecraft.world.level.block.entity.LecternBlockEntity)w.getBlockEntity(L)).getBook().is(Items.WRITTEN_BOOK)?1:0);
   log(String.format(Locale.ROOT,"F %d %d %.6f %.6f %.6f %.6f %.6f %.6f %s %b %b %b %b %b %d %b",sampled,++count,loc.x,loc.y,loc.z,pt.x,pt.y,pt.z,d.form(),sh.isStatic(),d.cruising(),crew,d.isSealed(),p.onGround(),books,d.shift!=null));
   if(!crew||books!=1||!tied||!armed)log("FAIL manifest "+sampled);
 }
 void gaze(Minecraft c,BlockPos seat,double x,double y,double z){
    var ship=VSGameUtilsKt.getLoadedShipManagingPos(c.level,k);
    if(ship==null)return;
    var point=ship.getRenderTransform().getShipToWorld().transformPosition(new Vector3d(seat.getX()+x,seat.getY()+y,seat.getZ()+z));
    aim(c,point.x,point.y,point.z);
 }
 void support(net.minecraft.server.MinecraftServer s){
   var w=observed;if(w==null||visitor==null||k==null||s.overworld()!=w)return;
   var p=visitor;var hull=ship(p);
   if(hull==null){log("FAIL ship during contact "+sampled);return;}
   var v=at(p,.5,.5,.5);
   var a=hull.getWorldToShip().transformPosition(new Vector3d(p.getX(),p.getY(),p.getZ())).sub(k.getX(),k.getY(),k.getZ());
   log(String.format(Locale.ROOT,"G %d %d %b %b %b %b %.8f %.8f %.8f %.8f %.8f %.8f %.8f %.8f %.3f %.3f",w.getGameTime(),tick,p.onGround(),hull.isStatic(),d.ownedBy(p),Drive.aboard(p)==d,hull.getVelocity().length(),hull.getAngularVelocity().length(),v.x,v.y,v.z,a.x,a.y,a.z,p.getHealth(),p.fallDistance));
 }
 ServerPlayer visitor;int supplied;volatile boolean tied,armed,ready,stationary;
 volatile boolean served,blocked,high,prepared,low;
 volatile int picks;
 Carousel.Wheel source(ServerLevel w){return (Carousel.Wheel)w.getBlockEntity(carousel);}
 ServingCounter.Tray plate(ServerLevel w){return (ServingCounter.Tray)w.getBlockEntity(outlet);}
 OrderPanel.Face sign(ServerLevel w){return (OrderPanel.Face)w.getBlockEntity(panel);}
 int pies(Container c){
    int n=0;
    for(int i=0;i<c.getContainerSize();i++){
        var a=c.getItem(i);if(a.is(Items.PUMPKIN_PIE)){
          if(!"小南瓜船".equals(a.getHoverName().getString()))log("FAIL name "+sampled);
          n+=a.getCount();
        }
    }
    return n;
 }
 int phase(Level w,BlockPos loc){
    var s=w.getBlockState(loc);if(!s.is(Wayfarer.VALANCE))return -1;
    return s.getValue((net.minecraft.world.level.block.state.properties.IntegerProperty)s.getBlock().getStateDefinition().getProperty("stage"));
 }
 int lit(Level w,BlockPos pos){return w.getBlockState(pos).getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.LIT)?1:0;}
 void trace(ServerLevel w){
    var car=source(w);var tray=plate(w);var shuttle=(Shuttle.Unit)w.getBlockEntity(rail);
    int a=pies(car),b=pies(shuttle),c=pies(tray),d=pies(visitor.getInventory());
    if(a+b+c+d!=supplied||car.getItem(1).getCount()!=3||car.getItem(2).getCount()!=2||car.getItem(3).getCount()!=4)log("FAIL balance "+sampled);
    tied=sign(w).source()==car;armed=sign(w).bellKey()==0;
    int p0=phase(w,folding.above()),p1=phase(w,folding.east().above()),p2=phase(w,outlet.above());
    boolean busy=!car.stowed();picks=d;served=tray.presented();high=lit(w,relay)==1;low=!high&&p2==0;
    blocked=p0==3||p1==3;stationary=car.stowed()&&shuttle.stowed()&&tray.readyForAssembly();
    log("S "+sampled+" "+state+" "+p0+" "+p1+" "+p2+" "+(high?1:0)+" "+sign(w).bellKey()+" "+(busy?1:0)+" "+supplied+" "+a+" "+b+" "+c+" "+d+" "+(served?1:0)+" "+(shuttle.stowed()?1:0)+" "+(tied?1:0));
 }
 int wait;
 boolean target(Minecraft c,BlockPos pos){return c.hitResult instanceof BlockHitResult h&&h.getBlockPos().equals(pos);}
 void page(Minecraft c,int n){log("page "+tick+" "+n);c.gameMode.handleInventoryButtonClick(c.player.containerMenu.containerId,n);}
 void close(Minecraft c){if(c.screen!=null)c.screen.onClose();}
 void cmd(int n){log("command "+tick+" "+n+" "+Cockpit.notice+" in "+Cockpit.mode);Cockpit.send(n);}
 boolean pilot(){return Cockpit.pilot&&Cockpit.keel!=null&&Cockpit.keel.equals(k)&&Cockpit.ticks>0;}
 void run(Minecraft c){
    if(!ready(c))return;
    if(tick==105&&prepped)aim(c,.5,76.6,17.5);
    if(tick==203&&!aboard&&wait%12==0)server(c,this::board);
    if(tick>=335&&tick<=397||tick>=455&&tick<=472||tick>=684&&tick<=701||tick>=785&&tick<=792)gaze(c,L,.39,.84,.69);
    if(tick>=642&&tick<=653)gaze(c,outlet,.62,.642,.83);
    boolean go=switch(tick){
      case 105->prepped;
      case 118->target(c,keel.above());
      case 130->c.screen instanceof LoftDesk||c.screen instanceof Shipyard;
      case 144->c.screen instanceof Shipyard;
      case 188->c.screen==null;
      case 203->aboard;
      case 218->pilot()&&tied&&armed&&d.isSealed()&&c.player.getMainHandItem().is(Items.WRITTEN_BOOK);
      case 294->aloft&&pilot();
      case 331->forward;
      case 365,472,701,792->target(c,L);
      case 438->actual.equals("1 0 1 8 0 0 15 0 0 0 0 1 0");
      case 493,724,797->c.screen instanceof net.minecraft.client.gui.screens.inventory.LecternScreen;
      case 611->served&&high;
      case 653->target(c,outlet);
      case 668->picks==1&&c.player.getMainHandItem().is(Items.PUMPKIN_PIE);
      case 776->state==15&&low;
      case 814->state==0;
      case 844->pilot()&&forward;
      case 929->braked;
      default->true;
    };
    if(!go){
      if(++wait%80==0)log("waiting "+tick+" "+c.player.position()+" "+c.hitResult+" "+actual+" hand "+c.player.getMainHandItem()+" "+c.screen+" "+Cockpit.notice);
      if(wait>240){log("FAIL timeout "+tick+" distance "+distance+" "+actual);observed=null;end(c);return;}
      tick--;return;
    }
    wait=0;
    if(tick>=235&&tick<=322)follow(c,-14,8,7,-2.5,2.5,-5);
    if(tick>=381&&tick<=444)follow(c,-1.7,2.58,-6.35,-2.56,2.08,-8.7);
    if(tick>=505&&tick<=617){
      double t=Math.min(1,(tick-505)/107.);t=t*t*(3-2*t);
      follow(c,-.12+.87*t,2.45+.16*t,-1.21,-2.17+2.80*t,1.965-.29*t,-3.72);
    }
    if(tick>=742&&tick<=783)follow(c,-3.05,3.13,-1.42,-6.4,2.59,-3.63);
    switch(tick){
     case 53->server(c,this::scene);
     case 118,365,472,653,701->click(c);
     case 130->{if(c.screen instanceof LoftDesk)key(c,"检查与装配");}
     case 144->key(c,"确认装配");
     case 180->{if(warm<21){tick--;return;}}
     case 218->server(c,p->check(d.isSealed()&&ship(p).isStatic()&&d.form()==Hull.Mode.LAND,"stopped sealed book cabin"));
     case 221->record=true;
     case 230->cmd(12);
     case 294->cmd(1);
     case 323,445,619,784->pov(c,false);
     case 438->server(c,p->inspect(p,"write",1,"1 0 1 8 0 0 15 0 0 0 0 1 0"));
     case 493,724->page(c,2);
     case 504,741->close(c);
     case 611->server(c,p->{
       inspect(p,"dine",8,"1 0 0 8 0 1 15 0 0 1 1 0 0");
       check(plate(observed).fromRail&&forward&&distance>4,"supper under way");
     });
     case 668->{c.player.getInventory().selected=7;}
     case 776->server(c,p->inspect(p,"wait",15,"1 0 0 8 0 0 15 0 1 1 1 1 1"));
     case 786->{gaze(c,L,.39,.84,.69);}
     case 792->click(c);
     case 797->page(c,3);
     case 814->close(c);
     case 844->cmd(0);
     case 963->server(c,p->{
        inspect(p,"rest",0,"1 0 0 8 0 0 15 0 0 1 1 1 0");
        check(!unsealed&&p.getInventory().countItem(Items.WRITTEN_BOOK)==1&&pies(p.getInventory())==1&&picks==1&&stationary&&tied&&armed,"whole passage");
        log("sailed "+distance+" samples "+count);observed=null;
     });
     case 966->record=false;
     case 991->end(c);
    }
 }
}
