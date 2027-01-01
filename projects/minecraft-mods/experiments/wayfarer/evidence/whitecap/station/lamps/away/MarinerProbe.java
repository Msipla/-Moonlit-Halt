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
 final String world=System.getenv("SCENE");
 void chunk(String event,ServerLevel w,net.minecraft.world.level.chunk.LevelChunk chunk){
    var pos=chunk.getPos();
    if(w.dimension()==Level.OVERWORLD&&pos.x>=0&&pos.x<=2&&pos.z>=-7&&pos.z<=-6)
       log("port "+w.getGameTime()+" "+event+" "+pos.x+" "+pos.z);
 }
 public void onInitializeClient(){
    net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents.CHUNK_UNLOAD.register((w,chunk)->chunk("out",w,chunk));
    net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents.CHUNK_LOAD.register((w,chunk)->chunk("in",w,chunk));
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
    log("spawn "+w.getSharedSpawnPos().toShortString());
    var unit=(Drive)w.getBlockEntity(saved);
    var hand=p.getInventory();
    if(unit==null||!unit.bridge.out()||!unit.docked()||!unit.ownedBy(p)||Drive.aboard(p)!=null||
       Math.abs(p.getY()-70)>.01||p.gameMode.getGameModeForPlayer()!=GameType.SURVIVAL
       ||!hand.getItem(2).is(Shuttle.RULE)||!hand.getItem(0).is(Items.LANTERN)||!p.getOffhandItem().is(Items.LANTERN)
       ||hand.countItem(Items.LANTERN)!=2||((Container)w.getBlockEntity(box)).countItem(Items.LANTERN)!=1
       ||((Container)w.getBlockEntity(saved.offset(Whitecap.FREIGHT))).countItem(Items.LANTERN)!=1)
       throw new IllegalStateException("not the full berth");
    log("ready "+w.getGameTime()+" "+w.getDayTime());
    d=unit;k=saved;
 }
 volatile int green;
 void sample(ServerPlayer p){
    var w=p.serverLevel();
    var ship=VSGameUtilsKt.getLoadedShipManagingPos(w,k);
    if(ship==null){log("FAIL missing ship");return;}
    var home=ship.getShipToWorld().transformPosition(new Vector3d(k.getX()+.5,k.getY()+.5,k.getZ()+.5));
    var local=ship.getWorldToShip().transformPosition(new Vector3d(p.getX(),p.getY(),p.getZ())).sub(k.getX(),k.getY(),k.getZ());
    var to=(Container)w.getBlockEntity(k.offset(Whitecap.FREIGHT));
    var hand=p.getInventory();
    var cursor=p.containerMenu.getCarried();
    int light=-1,stock=-1,press=-1,mid=-1,coal=-1;
    // Only peek at the two work chunks if both are in memory.
    if(w.getChunkSource().getChunkNow(0,-7)!=null&&w.getChunkSource().getChunkNow(1,-7)!=null){
       light=w.getBlockState(lamp).getValue(BerthLamp.SIGNAL);
       stock=((Container)w.getBlockEntity(box)).countItem(Items.LANTERN);
       press=((Container)w.getBlockEntity(box.east())).countItem(Items.TORCH);
       mid=((Container)w.getBlockEntity(box.east(2))).countItem(Items.TORCH);
       coal=((Container)w.getBlockEntity(box.east(4))).countItem(Items.COAL);
    }
    green=light==2?green+1:0;span=d.bridge.moving()?-1:d.bridge.length;
    log("cargo "+w.getGameTime()+" "+light+" "+span+" "+stock+" "+to.countItem(Items.LANTERN)
       +" "+hand.countItem(Items.LANTERN)+" "+(p.getOffhandItem().is(Items.LANTERN)?p.getOffhandItem().getCount():0)
       +" "+(cursor.is(Items.LANTERN)?cursor.getCount():0)+" "+press+" "+mid+" "+coal);
    log("trim "+w.getGameTime()+" "+tick+" "+d.form()+" "+ship.isStatic()+" "+home.x+" "+home.y+" "+home.z
       +" "+local.x+" "+local.y+" "+local.z+" "+(Drive.aboard(p)==d)+" "+p.isInWater()+" "+p.onGround()
       +" "+p.getHealth()+" "+Whitecap.BRIDGE.sealed(w,k)+" "+p.getAirSupply()+" "+hand.countItem(Items.TORCH)
       +" "+hand.countItem(Shuttle.RULE)+" "+d.cruising()+" "+d.docked()+" "+p.getY());
 }
 void press(Minecraft c,int x,int y){if(c.screen==null){log("FAIL no screen at "+tick);return;}var screen=c.screen; boolean ok=screen.mouseClicked(x,y,0);log("press "+x+" "+y+" "+screen.getTitle().getString()+" "+ok);if(c.screen==screen)screen.mouseReleased(x,y,0);}
 void key(Minecraft c,String name){if(c.screen!=null)for(var widget:c.screen.children())if(widget instanceof net.minecraft.client.gui.components.AbstractWidget a&&a.getMessage().getString().equals(name)){press(c,a.getX()+a.getWidth()/2,a.getY()+a.getHeight()/2);return;}log("FAIL Missing "+name+" screen "+c.screen);}
 record Stop(double x,double z,String name){}
 Stop[] path={
    new Stop(13.25,17.57,"pack"),new Stop(7.54,17.52,"fold"),new Stop(7.52,14.50,"aft"),new Stop(5.48,14.48,"passage"),
    new Stop(5.45,9.47,"right"),new Stop(3.47,9.47,"left"),new Stop(3.46,1.47,"galley"),
    new Stop(.5,1.45,"aisle"),new Stop(.50,-9.51,"open"),new Stop(.50,-12.56,"close"),
    new Stop(.50,-17.38,"save"),new Stop(.50,-17.38,"depart"),
    new Stop(.50,-17.38,"second"),new Stop(.50,-17.38,"third"),new Stop(.50,-12.56,"open"),new Stop(.50,-9.51,"close"),
    new Stop(.50,1.46,"walk"),new Stop(3.46,1.47,"turn"),new Stop(3.46,9.45,"counter"),
    new Stop(5.46,9.45,"pass"),new Stop(5.46,14.5,"aft"),new Stop(7.52,14.51,"cargo"),
    new Stop(8.46,14.53,"bucket"),new Stop(9.47,14.55,"order"),
    new Stop(8.46,14.51,"check"),new Stop(7.52,14.50,"aft"),new Stop(5.48,14.48,"passage"),
    new Stop(5.45,9.47,"right"),new Stop(3.47,9.47,"left"),new Stop(3.46,1.47,"galley"),
    new Stop(.5,1.45,"aisle"),new Stop(.50,-9.51,"open"),new Stop(.50,-12.56,"close"),
    new Stop(.50,-17.38,"return"),new Stop(.50,-12.56,"open"),new Stop(.50,-9.51,"close"),
    new Stop(.50,1.46,"walk"),new Stop(3.46,1.47,"turn"),new Stop(3.46,9.45,"counter"),
    new Stop(5.46,9.45,"pass"),new Stop(5.46,14.5,"aft"),new Stop(7.52,14.51,"cargo"),
    new Stop(7.54,17.52,"landing"),new Stop(8.49,14.53,"receipt"),
    new Stop(8.47,17.52,"cross"),new Stop(13.44,17.53,"work"),new Stop(16.55,17.55,"hall")
 };
 int next,walked,rest,finish,elapsed,settled;

 static final BlockPos helm=new BlockPos(0,2,-19);
 void stack(Minecraft c,int spot){
    var menu=c.player.containerMenu;
    if(!(c.screen instanceof net.minecraft.client.gui.screens.inventory.InventoryScreen)
            ||menu!=c.player.inventoryMenu){failed(c,"expected inventory");return;}
    c.gameMode.handleInventoryMouseClick(menu.containerId,spot,0,net.minecraft.world.inventory.ClickType.PICKUP,c.player);
 }
 void perform(Minecraft c,String name,int t){
    c.player.getInventory().selected=8;
    if(name.equals("pack")){
       aim(c,12.52,70.53,-102.012);
       if(t==139)KeyMapping.click(com.mojang.blaze3d.platform.InputConstants.Type.KEYSYM.getOrCreate(69));
       if(t==105)stack(c,36);
       if(t==81)stack(c,45);
       if(t==63)shoot(c,"pair");
       if(t==47&&c.screen!=null)c.screen.onClose();
       if(t==17&&c.player.getOffhandItem().getCount()!=2){failed(c,"not two in offhand");return;}
    }else if(name.equals("fold")){
       gaze(c,k.offset(Whitecap.LANDING),.48,.92,.5);
       if(t==84)click(c);
       if(t==25)server(c,p->check(!d.bridge.out()&&d.docked()&&Drive.aboard(p)==d&&green>20,"ready to cast off"));
    }else if(name.equals("save")){
       gaze(c,k.offset(helm),.5,.65,.52);
       if(t==151)click(c);
       if(t==127)key(c,"航图");
       if(t==102){
          if(!(c.screen instanceof Chart)||Cockpit.fix.marks()[1]!=null){failed(c,"slot two occupied");return;}
          slotTwo(c);
       }
       if(t==80)key(c,"写入泊位 2");
       if(t==41){
          log("berths "+Arrays.toString(Cockpit.fix.marks()));
          shoot(c,"saved");
          if(Cockpit.fix.marks()[1]==null){failed(c,"no berth");return;}
       }
       if(t==30&&c.screen instanceof Chart)c.screen.onClose();
       if(t==19&&c.screen!=null)c.screen.onClose();
    }else if(name.equals("second")||name.equals("third")||name.equals("depart")||name.equals("return")){
       if(t==158&&Cockpit.running){
          if(walked%230==116){gaze(c,k.offset(0,3,-24),.5,.48,.5);shoot(c,name+walked);}
          if(++walked>1600)failed(c,"outbound timeout");
          else rest++;
          return;
       }
       chart(c,name.equals("return"),t);
    }else if(name.equals("order")){
       if(t==106&&Cockpit.running){
          if(++walked>1200)failed(c,"outbound timeout at rail");
          else rest++;
          return;
       }
       c.player.getInventory().selected=2;
       gaze(c,k.offset(Whitecap.BERTH),.55,.65,.64);
       c.options.keyShift.setDown(t>67);
       if(t==82)click(c);
       if(t==53)shoot(c,"two");
    }else if(name.equals("check")||name.equals("receipt")){
       gaze(c,k.offset(Whitecap.FREIGHT),.43,.6,.28);
       if(t==78)click(c);
       if(t==44)shoot(c,name+"open");
       if(t==22&&c.screen!=null)c.screen.onClose();
       if(t==12)server(c,p->{
          var bin=(Container)p.serverLevel().getBlockEntity(k.offset(Whitecap.FREIGHT));
          check(bin.countItem(Items.LANTERN)==(name.equals("check")?1:2),"delivery "+name);
       });
    }else if(name.equals("work")){
       aim(c,13.92,70.64,-102.5);
       if(t==57)shoot(c,"desk");
    }else if(name.equals("hall")){
       aim(c,5,72,-113);
       if(t==28)shoot(c,"pierside");
       if(t==13)server(c,p->check(Drive.aboard(p)==null&&span==2&&green>25,"ashore"));
    }else if(name.equals("open")||name.equals("close")){
       var pos=k.offset(0,2,-11);
       var state=c.level.getBlockState(pos);
       if(!state.is(WARPED_DOOR)){failed(c,"no door");return;}
       var centre=state.getShape(c.level,pos).bounds().getCenter();
       gaze(c,pos,centre.x,.65,centre.z);
       if(t==34&&(name.equals("close")==state.getValue(DoorBlock.OPEN)))click(c);
       if(t==7)server(c,p->check(Whitecap.BRIDGE.sealed(p.serverLevel(),k)==name.equals("close"),name));

    }else if(name.equals("landing")){
       if(t==155&&(Cockpit.running||green<10)){
          if(elapsed%110==0){gaze(c,k.offset(9,2,13),.5,.5,.5);shoot(c,"arriving"+elapsed);}
          if(++elapsed>2800||(!Cockpit.running&&++settled>128))failed(c,"arrival timeout "+green);
          else rest++;
          return;
       }
       gaze(c,k.offset(Whitecap.LANDING),.48,.92,.5);
       if(t==118)click(c);
       if(t==61)shoot(c,"span");
       if(t==24&&span!=2){failed(c,"unsafe length "+span);return;}

    }
    if(t==4)shoot(c,name+tick);
 }
 void slotTwo(Minecraft c){
    if(c.screen instanceof Chart)press(c,c.screen.width/2-154+251,c.screen.height/2-113+19+18+8);
    else failed(c,"expected chart");
 }
 void chart(Minecraft c,boolean home,int t){
    c.player.getInventory().selected=8;
    if(t>130)gaze(c,k.offset(helm),.5,.65,.52);
    if(t==142)click(c);
    if(t==118)shoot(c,home?"helm2":"helm");
    if(t==109)key(c,"航图");
    if(t==79){
        var f=Cockpit.fix;log("nav "+tick+" "+f.x()+" "+f.z()+" "+f.track());
        if(home)slotTwo(c);
        else if(c.screen instanceof Chart)press(c,c.screen.width/2-154+5+96,c.screen.height/2-113+19+96-88);
        else log("FAIL chart");
    }
    if(t==62)shoot(c,home?"homeMap":"outMap");
    if(t==53)key(c,"开始直航");
    if(!home&&t==39){
       log("ready "+tick+" "+Cockpit.running+" "+Cockpit.notice);
       shoot(c,"latch");
    }
    if(!home&&t==32&&!Cockpit.running&&c.screen instanceof Chart&&Cockpit.notice.contains("已收妥"))key(c,"开始直航");
    if(t==18&&c.screen instanceof Chart)c.screen.onClose();
    if(t==13&&c.screen!=null)c.screen.onClose();
    if(t==4){
       boolean started=Cockpit.running;
       check(started,"started "+(home?"return":"out")+" "+tick+" "+Cockpit.fix.target());
       if(!started)failed(c,"no motion");
    }
 }
 void failed(Minecraft c,String s){
    log("FAIL "+s);
    c.options.keyUp.setDown(false);
    shoot(c,"stop");
    next=path.length;rest=1;
 }
 void go(Minecraft c){
    if(next>=path.length){
       c.options.keyUp.setDown(false);if(++finish==56){log("done "+tick+" "+green);c.stop();}return;
    }
    var ship=VSGameUtilsKt.getLoadedShipManagingPos(c.level,k);
    if(ship==null){failed(c,"missing client ship");return;}
    Stop dest=path[next];
    var target=ship.getRenderTransform().getShipToWorld().transformPosition(new Vector3d(k.getX()+dest.x,k.getY()+2,k.getZ()+dest.z));
    var q=c.player.position();double dx=target.x-q.x,dz=target.z-q.z;
    if(rest>0){perform(c,dest.name,rest);if(--rest==0){next++;walked=0;}return;}
    if(Math.hypot(dx,dz)<.21){
       c.options.keyUp.setDown(false);
       rest=switch(dest.name){case "pack","save","depart","second","third","return"->160;case "order","check","receipt","work"->110;case "landing"->165;case "open","close"->55;case "fold","hall"->109;default->11;};
       log("arrive "+tick+" "+dest.name+" "+q+" "+Cockpit.running);return;
    }
    c.player.setYRot((float)Math.toDegrees(-Math.atan2(dx,dz)));c.player.setXRot(12);
    c.options.keyUp.setDown(true);
    if(q.y<69.3||++walked>230)failed(c,"stuck "+dest.name+" "+q+" "+dx+" "+dz);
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
    if(k==null){if(tick>500)c.stop();return;}
    if(tick>163)go(c);
    if(tick>8260)c.stop();
 }
}
