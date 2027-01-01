package dev.mispla.wayfarer;
import java.util.*;import org.valkyrienskies.mod.common.VSGameUtilsKt;import org.joml.Vector3d;
import net.fabricmc.api.ClientModInitializer;import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.*;import net.minecraft.client.gui.screens.*;import net.minecraft.world.level.*;import net.minecraft.core.*;
import net.minecraft.server.level.*;import net.minecraft.world.*;import net.minecraft.world.level.block.*;import net.minecraft.world.level.block.state.*;import net.minecraft.world.item.*;
import net.minecraft.world.phys.*;import static net.minecraft.world.level.block.Blocks.*;import static dev.mispla.wayfarer.Wayfarer.*;
import org.valkyrienskies.core.api.ships.LoadedServerShip;
public class MarinerProbe implements ClientModInitializer{
 volatile int tick;int warm;boolean boot;
 volatile Drive d;volatile BlockPos k;
 static void log(String v){System.out.println("CHECK/ "+v);}
 void server(Minecraft c,java.util.function.Consumer<ServerPlayer> action){var id=c.player.getUUID();var srv=c.getSingleplayerServer();srv.execute(()->{try{action.accept(srv.getPlayerList().getPlayer(id));}catch(Throwable t){log("FAIL "+t);t.printStackTrace();}});}
 void check(boolean v,String label){log((v?"OK ":"FAIL ")+label);}
 void shot(Minecraft c,String name){Screenshot.grab(c.gameDirectory,name+".png",c.getMainRenderTarget(),m->log(m.getString()));}
 final String world=System.getenv("SCENE");
 public void onInitializeClient(){
    net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents.START.register(ctx->{if(tick>0)log("frame "+tick+" "+System.nanoTime());});
    net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.START_SERVER_TICK.register(s->log("start "+s.overworld().getGameTime()+" "+System.nanoTime()));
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
 void press(Minecraft c,int x,int y){if(c.screen==null){log("FAIL no screen at "+tick);return;}var screen=c.screen; boolean ok=screen.mouseClicked(x,y,0);log("press "+x+" "+y+" "+screen.getTitle().getString()+" "+ok);if(c.screen==screen)screen.mouseReleased(x,y,0);}
 void key(Minecraft c,String name){if(c.screen!=null)for(var widget:c.screen.children())if(widget instanceof net.minecraft.client.gui.components.AbstractWidget a&&a.getMessage().getString().equals(name)){press(c,a.getX()+a.getWidth()/2,a.getY()+a.getHeight()/2);return;}log("FAIL Missing "+name+" screen "+c.screen);}
 static final BlockPos helm = new BlockPos(0,2,-19), plate = new BlockPos(1,2,6);
 volatile int moving;
 void site(ServerPlayer p){
    var unit=Drive.aboard(p);
    if(unit==null||!unit.getBlockPos().equals(saved)||unit.bridge.out()||!unit.docked())throw new IllegalStateException("old berth "+p.position());
    check(unit.ownedBy(p)&&p.gameMode.getGameModeForPlayer()==GameType.SURVIVAL,"survival owner");
    check(p.getInventory().countItem(Items.COOKED_SALMON)==1&&p.getInventory().countItem(Items.GLOW_BERRIES)==1,"supper");
    check(((Container)p.serverLevel().getBlockEntity(saved.offset(plate))).countItem(Items.COOKED_SALMON)==1,"served");

    var w=p.serverLevel();
    var ship=VSGameUtilsKt.getLoadedShipManagingPos(w,saved);
    if(ship==null||!ship.isStatic()||Math.abs(p.getY()-69.92)>.01||!p.onGround()
        ||Math.abs(ship.getTransform().getPositionInWorld().z()+33.854538131)>.001
        ||!w.hasChunkAt(SPAR)||!w.getBlockState(SPAR).is(Blocks.STONE)){
         log("FAIL wrong berth or obstacle "+p.position());
         return;
    }
    // Only clear the one test block placed in the earlier disposable return.
    if(clear)check(w.setBlockAndUpdate(SPAR,Blocks.AIR.defaultBlockState()),"cleared");
    log("fixture "+tick+" "+clear+" "+legacy);
    d=unit;k=saved;
 }
 final boolean clear="1".equals(System.getenv("CLEAR")),legacy="1".equals(System.getenv("LEGACY"));
 static final BlockPos SPAR=new BlockPos(0,82,0);
 void sample(ServerPlayer p){
    var w=p.serverLevel();
    var ship=VSGameUtilsKt.getLoadedShipManagingPos(w,k);
    if(ship==null){log("FAIL missing ship");return;}
    var center=ship.getTransform().getPositionInWorld();
    var local=ship.getWorldToShip().transformPosition(new Vector3d(p.getX(),p.getY(),p.getZ())).sub(k.getX(),k.getY(),k.getZ());
    var tray=(Container)w.getBlockEntity(k.offset(plate));
    var hand=p.getInventory();
    if(d.cruising())moving++;
    var tip=ship.getShipToWorld().transformPosition(new Vector3d(saved.getX()+.5, saved.getY()+14.5,ship.getShipAABB().maxZ()-.5));
    log("tip "+w.getGameTime()+" "+tip.x+" "+tip.y+" "+tip.z+" "+ship.getWorldAABB().maxZ()+" "+(w.hasChunkAt(SPAR)&&w.getBlockState(SPAR).is(Blocks.STONE)));

    log("sea "+w.getGameTime()+" "+tick+" "+center.x()+" "+center.y()+" "+center.z()+" "+ship.getVelocity().length()
       +" "+local.x+" "+local.y+" "+local.z+" "+(Drive.aboard(p)==d)+" "+p.getHealth()+" "+d.cruising()+" "+ship.isStatic()
       +" "+d.bridge.length+" "+d.bridge.moving()+" "+hand.countItem(Items.GLOW_BERRIES)+" "+hand.countItem(Items.COOKED_SALMON)
       +" "+tray.countItem(Items.COOKED_SALMON)+" "+p.getX()+" "+p.getY()+" "+p.getZ());
 }

 boolean inspect(Minecraft c,String name){
    if(c.screen!=null)for(var widget:c.screen.children())if(widget instanceof net.minecraft.client.gui.components.AbstractWidget a&&a.getMessage().getString().equals(name)){
        log("action "+tick+" "+name+" "+a.visible+" "+a.active);
        return a.visible&&a.active;
    }
    log("FAIL Missing "+name+" screen "+c.screen);
    return false;
 }
 void go(Minecraft c){
    c.player.getInventory().selected=8;
    if(tick<176)gaze(c,k.offset(helm),.5,.65,.52);
    switch(tick){
       case 165 -> click(c);
       case 203 -> key(c,"航图");
       case 234 -> {
           var f=Cockpit.fix;
           log("nav "+tick+" "+f.x()+" "+f.z()+" "+f.track()+" "+f.unfinished());
           shoot(c,"before");
       }
       case 244 -> key(c,legacy?"载入余程  ·  1 点":"预览靠泊");
       case 261 -> {
           check(!Cockpit.running && moving==0,"still parked");
           check(legacy?!inspect(c,"开始直航"):inspect(c,"确认靠泊"),"confirm state");
           shoot(c,"preview");
       }
       case 278 -> {if(!legacy)key(c,"确认靠泊");}
       case 302 -> {if(c.screen!=null)c.screen.onClose();}
       case 313,375,462,540 -> {
           var f=Cockpit.fix;
           log("stop "+tick+" "+f.x()+" "+f.z()+" "+f.warning());
           if(tick==313||tick==462)shoot(c,"stop"+tick);
       }
       case 590 -> server(c,p->{
           check(d.docked()&&p.serverLevel().getBlockState(SPAR).is(Blocks.STONE)!=clear,"locked");
           log("done "+tick+" "+moving);
       });
       case 625 -> c.stop();
    }
 }
 void run(Minecraft c){
    if(c.getOverlay()!=null)return;
    if(!boot&&c.screen instanceof TitleScreen){boot=true;c.createWorldOpenFlows().loadLevel(c.screen,world);return;}
    if(c.player==null||c.level==null||c.screen instanceof ReceivingLevelScreen)return;
    tick++;
    if(tick<=105)log("arrival "+tick+" "+c.player.position()+" "+c.player.onGround()+" "+c.player.getDeltaMovement().y);
    if(tick==109)server(c,this::site);
    if(tick<=134)return;
    if(k==null){if(tick>182)c.stop();return;}
    if(tick>188 && c.player.getY()<69.5){
        log("FAIL lost deck "+tick+" "+c.player.position());
        c.options.keyUp.setDown(false);
        c.stop();
        return;
    }
    go(c);
    if(tick>720)c.stop();
 }
}
