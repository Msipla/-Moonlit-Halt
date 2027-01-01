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
 void tp(ServerPlayer p,double x,double y,double z,float yaw,float pitch){var a=at(p,x,y,z);p.connection.teleport(a.x,a.y,a.z,yaw,pitch);}
 final String world=System.getenv("SCENE");
 static final BlockPos saved=new BlockPos(-28669952,119,12290048);
 void shoot(Minecraft c,String name){shot(c,world+"-"+name);}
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
 final BlockPos fruit=new BlockPos(2,7,7),gold=fruit.south();
 public void onInitializeClient(){
  ClientTickEvents.END_CLIENT_TICK.register(this::run);
  net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents.GAME.register((msg,overlay)->log("notice "+tick+" "+msg.getString()));
 }
 void audit(ServerPlayer p,int time,int y){
    var w=p.serverLevel();var a=k.offset(fruit).above(y);var b=k.offset(gold).above(y);
    var s=w.getBlockState(a);var g=w.getBlockState(b);
    StringBuilder stocks=new StringBuilder();
    for(var item:List.of(Items.SWEET_BERRIES,Items.GLOW_BERRIES,Items.BONE_MEAL))stocks.append(" ").append(p.getInventory().countItem(item));
    log("box "+time+" "+w.getGameTime()+stocks+" "+p.getInventory().getItem(1).getHoverName().getString()+" "+s+" "+g+" "+s.getAnalogOutputSignal(w,a)+" "+g.getAnalogOutputSignal(w,b)+" "+w.getBrightness(LightLayer.BLOCK,b.above())+" "+w.getBlockTicks().hasScheduledTick(a,s.getBlock())+" "+d.slide.rooms.open(Whitecap.GARDEN_LIFT)+" "+p.position());
 }
 void toggle(ServerPlayer p){
    d.slide.rooms.order(d,p,Whitecap.GARDEN_LIFT,Cabins.TOGGLE);
    check(d.slide.moving(),"started lift");
    log("cargo "+d.slide.cargo().get(fruit)+" "+d.slide.cargo().get(gold));
 }
 void tend(Minecraft c,int start,int slot,BlockPos plant,String name){
    int phase=tick-start;
    if(phase<0||phase>=42)return;
    c.player.getInventory().selected=slot;
    gaze(c,k.offset(plant),.5,.6,.5);
    if(phase==13)click(c);
    if(phase==29)shoot(c,name);
    if(phase==37){int time=tick;server(c,p->audit(p,time,0));}
 }
 final BlockPos obstruction=new BlockPos(0,11,6),bed=new BlockPos(-3,7,14);
 void gauge(ServerPlayer p,int time){
    var w=p.serverLevel();var point=k.offset(bed);
    var state=w.getBlockState(point);
    var face=w.getBlockState(point.west());var lamp=w.getBlockState(point.west(2));
    log("gauge "+time+" "+w.getGameTime()+" "+state+" "+state.getAnalogOutputSignal(w,point)+" "+face+" "+lamp+" "+p.getInventory().countItem(Items.SWEET_BERRIES)+" "+p.getInventory().countItem(Items.GLOW_BERRIES)+" "+p.getInventory().countItem(Items.BONE_MEAL));
 }
 void shade(ServerPlayer p,int time){
    var w=p.serverLevel();
    var s=k.offset(fruit);var g=k.offset(gold);
    var b=k.offset(-2,7,7);
    log("shade "+time+" "+w.getGameTime()+" "+w.getMaxLocalRawBrightness(b.above())+" "+w.getBrightness(LightLayer.BLOCK,b.above())+" "+w.getBlockState(b)+" "+w.getBlockTicks().hasScheduledTick(b,Furnishing.GARDEN.block()));
    log("growth "+time+" "+w.getGameTime()+" "+w.getDayTime()+" "+w.getMaxLocalRawBrightness(s.above())+" "+w.getMaxLocalRawBrightness(g.above())+" "+w.getBlockState(s)+" "+w.getBlockState(g)+" "+w.getBlockTicks().hasScheduledTick(s,Furnishing.GARDEN.block())+" "+w.getBlockTicks().hasScheduledTick(g,Furnishing.GARDEN.block()));
 }
 void run(Minecraft c){
  if(c.getOverlay()!=null)return;
  if(!boot&&c.screen instanceof TitleScreen){boot=true;c.createWorldOpenFlows().loadLevel(c.screen,world);return;}
  if(c.player==null||c.level==null||c.screen instanceof ReceivingLevelScreen)return;
  tick++;
  int t=tick;
  if(t==100)server(c,p->{
    d=Drive.aboard(p);
    if(d==null)throw new IllegalStateException("no ship");
    k=d.getBlockPos();
    check(d.ownedBy(p)&&p.gameMode.getGameModeForPlayer()==GameType.SURVIVAL,"survival aboard");
    audit(p,t,0);
    var w=p.serverLevel();
    check(w.getBlockState(k.offset(fruit)).getValue(BerryBox.CROP)==BerryBox.Crop.SWEET&&
           w.getBlockState(k.offset(gold)).getValue(BerryBox.CROP)==BerryBox.Crop.VINE,"plants reloaded");
    w.setDayTime(17500);
  });
  if(t<=120)return;
  if(k==null){if(t>165)c.stop();return;}
  tend(c,129,2,gold,"second");
  if(t==177)server(c,p->tp(p,4.5,7.04,12.5f,145,-12));
  if(t>=195&&t<=355){
    gaze(c,k.offset(1,9,7),.52,.5,.5);
    if(t==210)server(c,this::toggle);
    if(t==231)server(c,p->{
       var w=p.serverLevel();var stop=k.offset(obstruction);
       if(!d.slide.moving()||!w.isEmptyBlock(stop))throw new IllegalStateException("fixture blocked");
       w.setBlock(stop,STONE.defaultBlockState(),3);
    });
    if(t%4==0)server(c,p->log("motion "+t+" "+d.slide.moving()+" "+d.slide.returning()+" "+d.slide.rooms.open(Whitecap.GARDEN_LIFT)));
    if(t%8==0)shoot(c,"veto"+t);
    if(t==342)server(c,p->{
        var w=p.serverLevel();var stop=k.offset(obstruction);
        check(!d.slide.moving()&&!d.slide.rooms.open(Whitecap.GARDEN_LIFT)&&w.getBlockState(stop).is(STONE),"blocked and returned");
        if(w.getBlockState(stop).is(STONE))w.setBlock(stop,AIR.defaultBlockState(),3);
        audit(p,t,0);shade(p,t);
        // Compare the original lamp bank to a shaded adaptation on the port side.
        for(int x:new int[]{-3,-6})for(int z:new int[]{3,9}){
            var post=k.offset(x,9,z);
            if(!w.getBlockState(post).is(OCHRE_FROGLIGHT))throw new IllegalStateException("lamp missing");
            w.setBlock(post,DARK_PRISMARINE.defaultBlockState(),3);
        }
        w.setBlock(k.offset(0,6,6),WARPED_PLANKS.defaultBlockState(),3);
        var shade=k.offset(-2,7,7);
        w.setBlock(shade,w.getBlockState(shade).setValue(BerryBox.CROP,BerryBox.Crop.VINE),3);
        var point=k.offset(bed);
        if(!w.isEmptyBlock(point.west())||!w.isEmptyBlock(point.west(2)))throw new IllegalStateException("occupied deck");
        w.setBlock(point.west(),GAUGE.defaultBlockState().setValue(SignalGauge.FACING,Direction.WEST).setValue(SignalGauge.MARK,15),3);
        w.setBlock(point.west(2),REDSTONE_LAMP.defaultBlockState(),3);
        tp(p,-3.4,7.05,12.54f,0,15);
    });
  }
  if(t>=389&&t<670){
      tend(c,389,5,bed,"seed");
      tend(c,445,4,bed,"light");
      tend(c,525,3,bed,"take");
      tend(c,586,2,bed,"repeat");
      if(t%12==0)server(c,p->gauge(p,t));
      if(t>=488&&t<=515){gaze(c,k.offset(bed.west()),.45,.6,.5);if(t==511)shoot(c,"beacon");}
  }
  if(t==678)server(c,p->tp(p,.38,7.04,7.8f,-90,24));
  if(t>=700){
      gaze(c,k.offset(t<930?gold:new BlockPos(-2,7,7)),.5,.6,.5);
      if(t%20==0)server(c,p->shade(p,t));
      if(t%100==0)shoot(c,"watch"+t);
  }
  if(t==1580)server(c,p->audit(p,t,0));
  if(t==1710)c.stop();
 }
}
