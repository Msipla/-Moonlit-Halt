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
 void prepare(ServerPlayer p){
    var w=p.serverLevel(); d=Drive.aboard(p);
    if(d==null)throw new IllegalStateException("no ship");
    k=d.getBlockPos();
    check(d.ownedBy(p)&&p.gameMode.getGameModeForPlayer()==GameType.SURVIVAL,"survival aboard");
    var old=w.getBlockState(k.offset(fruit));
    check(old.is(Furnishing.GARDEN.block())&&!BerryBox.planted(old),"legacy herb box");
    var ids=new HashSet<Integer>();
    for(var s:Furnishing.GARDEN.block().getStateDefinition().getPossibleStates()){
        int code=SlidePlan.code(s);
        if(!ids.add(code)||SlidePlan.material(code)!=s||BerryBox.planted(s)!=(Loft.code(s)<0))throw new IllegalStateException("roundtrip "+s);
        if(code>Loft.LAST&&SlidePlan.code(Loft.material(code))!=-1)throw new IllegalStateException("palette aliased");
    }
    check(ids.size()==20,"twenty unique box poses");
    for(int i=0;i<6;i++)if(!p.getInventory().getItem(i).isEmpty())throw new IllegalStateException("filled slot "+i);
    var named=new ItemStack(Items.SWEET_BERRIES).setHoverName(net.minecraft.network.chat.Component.literal("航海纪念"));
    p.getInventory().setItem(1,named);
    p.getInventory().setItem(2,new ItemStack(Items.SWEET_BERRIES));
    p.getInventory().setItem(3,new ItemStack(Items.GLOW_BERRIES));
    p.getInventory().setItem(4,new ItemStack(Items.BONE_MEAL,3));
    p.inventoryMenu.broadcastChanges();
    w.setDayTime(17500);
    tp(p,.38,7.04,7.8f,-90,24);
    log("prepared "+w.getGameTime()+" "+k+" old="+old);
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
 void run(Minecraft c){
  if(c.getOverlay()!=null)return;
  if(!boot&&c.screen instanceof TitleScreen){boot=true;c.createWorldOpenFlows().loadLevel(c.screen,world);return;}
  if(c.player==null||c.level==null||c.screen instanceof ReceivingLevelScreen)return;
  tick++;
  if(tick==105)server(c,this::prepare);
  if(tick<=125)return;
  if(k==null){if(tick>165)c.stop();return;}
  tend(c,141,1,fruit,"named");
  tend(c,183,2,fruit,"sweet");
  tend(c,225,3,gold,"vine");
  tend(c,267,4,fruit,"red");
  tend(c,309,4,gold,"gold");
  tend(c,351,4,gold,"full");
  if(tick==396){c.player.getInventory().selected=0;server(c,p->tp(p,4.5,7.04,12.5f,145,-12));}
  if(tick>=405&&tick<728){
     gaze(c,k.offset(1,9,7),.52,.5,.5);
     if(tick==434||tick==582)server(c,this::toggle);
     if(tick>=434&&tick<716&&(tick-434)%6==0)shoot(c,"lift"+tick);
     if(tick==561||tick==712){int time=tick;server(c,p->audit(p,time,time==561?3:0));}
  }
  if(tick==729)server(c,p->tp(p,.38,7.04,7.8f,-90,24));
  tend(c,776,0,gold,"picked");
  tend(c,818,5,fruit,"both");
  if(tick==873)c.stop();
 }
}
