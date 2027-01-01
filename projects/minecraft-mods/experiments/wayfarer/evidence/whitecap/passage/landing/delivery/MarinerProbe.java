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
 int stage,time;
 void site(ServerPlayer p){
    var drive=Drive.aboard(p);
    if(drive==null||!drive.ownedBy(p)||!drive.docked()||drive.bridge.length!=2)throw new IllegalStateException("old berth "+p.position());
    var w=p.serverLevel();
    check(p.gameMode.getGameModeForPlayer()==GameType.SURVIVAL,"survival owner");
    var ship=VSGameUtilsKt.getLoadedShipManagingPos(w,saved);
    for(int i=0;i<=2;i++){
        var cell=saved.offset(Whitecap.LANDING).east(i);
        var a=DeckMount.footprint(ship,cell,.75,2.95);
        log("box "+i+" "+a+" "+w.getBlockState(cell)+" "+DeckMount.terrain(p,a));
        for(var hit:BlockPos.betweenClosed(BlockPos.containing(a.minX,a.minY,a.minZ),BlockPos.containing(a.maxX,a.maxY,a.maxZ))){
            var b=w.getBlockState(hit);
            if(!b.getCollisionShape(w,hit).isEmpty())log("block "+i+" "+hit.toShortString()+" "+b);
        }
    }
    d=drive;k=saved;
 }
 void sample(ServerPlayer p){
    var w=p.serverLevel();
    var tray=(Container)w.getBlockEntity(k.offset(1,2,6));
    var rack=(Container)w.getBlockEntity(new BlockPos(12,70,-15));
    var rod=((Container)w.getBlockEntity(new BlockPos(16,70,-1))).getItem(0);
    log("stock "+w.getGameTime()+" "+rack.countItem(Items.BREAD)+" "+rack.countItem(Items.COOKED_SALMON)
        +" "+p.getInventory().countItem(Items.BREAD)+" "+p.getInventory().countItem(Shuttle.RULE)
        +" "+rod.getHoverName().getString()+" "+rod.getCount()+" "+rod.getDamageValue()+" "+rack.getItem(0).getHoverName().getString());
    log("cross "+w.getGameTime()+" "+tick+" "+p.getX()+" "+p.getY()+" "+p.getZ()+" "+p.onGround()+" "+p.isInWater()+" "+(Drive.aboard(p)==d)
        +" "+p.getHealth()+" "+d.bridge.length+" "+d.bridge.moving()+" "+p.getInventory().countItem(Items.COOKED_SALMON)
        +" "+tray.countItem(Items.COOKED_SALMON)+" "+p.getInventory().countItem(Items.GLOW_BERRIES));
 }
 record Spot(double x,double z,String action){}
 Spot[] path={
    new Spot(11.43,-13.51,"lip"),new Spot(12.67,-13.48,"ashore"),new Spot(14.55,-13.48,"awning"),
    new Spot(12.55,-13.51,"turn"),new Spot(11.50,-13.51,"tread"),new Spot(7.56,-13.52,"return")
 };
 int rest,done;
 void go(Minecraft c){
    if(stage==path.length){c.options.keyUp.setDown(false);if(++done>30)c.stop();return;}
    var dest=path[stage];
    if(rest>0){
        if(stage==1){
            c.player.getInventory().selected=8;
            aim(c,12.50,70.54,-14.49);
            if(rest==94)click(c);
            if(rest==70||rest==40){
                var menu=c.player.containerMenu;
                if(menu instanceof net.minecraft.world.inventory.ChestMenu){
                    log("trade "+tick+" "+menu.getSlot(0).getItem()+" "+c.player.getInventory().getItem(5));
                    c.gameMode.handleInventoryMouseClick(menu.containerId,0,5,net.minecraft.world.inventory.ClickType.SWAP,c.player);
                }else log("FAIL menu "+menu);
            }
            if(rest==53)shoot(c,"trade");
            if(rest==24&&c.screen!=null)c.screen.onClose();
        }
        if(stage==5){
            c.player.getInventory().selected=8;
            gaze(c,k.offset(Whitecap.LANDING),.48,.92,.5);
            if(rest==65)click(c);
            if(rest==8)server(c,p->check(Drive.aboard(p)==d&&!d.bridge.out(),"retracted"));
        }
        if(rest==4)shoot(c,dest.action);
        if(--rest==0){stage++;time=0;}
        return;
    }
    var q=c.player.position();double dx=dest.x-q.x,dz=dest.z-q.z;
    if(++time>110||q.y<69.25){
        log("FAIL crossing "+tick+" "+dest.action+" "+q);
        c.options.keyUp.setDown(false);shoot(c,"failed");stage=path.length;return;
    }
    if(Math.hypot(dx,dz)<.21){
        log("arrive "+tick+" "+dest.action+" "+q);
        c.options.keyUp.setDown(false);rest=stage==5?85:stage==1?116:26;return;
    }
    c.player.setYRot((float)Math.toDegrees(-Math.atan2(dx,dz)));c.player.setXRot(29);
    c.options.keyUp.setDown(true);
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
    log("foot "+tick+" "+c.player.position()+" "+c.player.onGround()+" "+c.player.isInWater()+" "+c.options.keyUp.isDown()+" "+c.options.keyJump.isDown());
    if(tick>163)go(c);
    if(tick>4670)c.stop();
 }
}
