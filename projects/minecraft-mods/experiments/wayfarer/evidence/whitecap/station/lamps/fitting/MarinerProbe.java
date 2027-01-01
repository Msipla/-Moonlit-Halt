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
 static final BlockPos box=new BlockPos(12,70,-103),lamp=box.north(3);
 volatile int span;
 void site(ServerPlayer p){
    var unit=Drive.aboard(p);
    if(unit==null||!unit.getBlockPos().equals(saved)||unit.bridge.out()||!unit.docked()||!unit.ownedBy(p)
       ||Math.abs(p.getY()-69.92)>.1||p.gameMode.getGameModeForPlayer()!=GameType.SURVIVAL)
        throw new IllegalStateException("wrong berth "+p.position());
    var w=p.serverLevel();
    var rack=(Container)w.getBlockEntity(box);
    if(!p.getInventory().getItem(4).is(Items.TORCH)||p.getInventory().countItem(Items.TORCH)!=7
       ||!p.getInventory().getItem(2).is(Shuttle.RULE)||!rack.isEmpty()
       ||!w.isEmptyBlock(box.east(3))||!w.isEmptyBlock(box.east(4)))throw new IllegalStateException("occupied");
    var bed=(PatternPress.Bed)w.getBlockEntity(box.east());
    if(!bed.isEmpty()||bed.taught()||!((Container)w.getBlockEntity(box.east(2))).isEmpty())
        throw new IllegalStateException("old load");
    // Supplies only in the empty station barrel of a disposable T77 copy.
    var kit=List.of(new ItemStack(PatternPress.BLOCK),new ItemStack(Carousel.BLOCK),
       new ItemStack(Items.IRON_NUGGET,8),new ItemStack(Items.IRON_NUGGET,24),
       new ItemStack(Items.COAL,3),new ItemStack(Items.STICK,3));
    for(int i=0;i<kit.size();i++)rack.setItem(i,kit.get(i));
    rack.setChanged();
    log("kit "+kit+" "+w.getGameTime());
    d=unit;k=saved;
 }
 String stock(Container c){
    if(c==null)return "-";
    return c.countItem(Items.TORCH)+"/"+c.countItem(Items.IRON_NUGGET)+"/"+c.countItem(Items.LANTERN)+"/"
       +c.countItem(Items.COAL)+"/"+c.countItem(Items.STICK)+"/"+c.countItem(PatternPress.BLOCK.asItem())+"/"+c.countItem(Carousel.BLOCK.asItem());
 }
 void sample(ServerPlayer p){
    var w=p.serverLevel();int light=w.getBlockState(lamp).getValue(BerthLamp.SIGNAL);
    span=d.bridge.moving()?-1:d.bridge.length;
    var counts=new StringBuilder(stock(p.getInventory()));
    for(int i=0;i<=4;i++)counts.append(" ").append(stock((Container)w.getBlockEntity(box.east(i))));
    boolean press=w.getBlockState(box.east(3)).is(PatternPress.BLOCK);
    boolean wheel=w.getBlockState(box.east(4)).is(Carousel.BLOCK);
    var desk=(PatternPress.Bed)w.getBlockEntity(box.east());
    log("shop "+w.getGameTime()+" "+counts+" "+press+" "+wheel+" "+desk.taught()+" "+desk.callsForParts());
    log("way "+w.getGameTime()+" "+tick+" "+light+" "+span+" "+(Drive.aboard(p)==d)+" "+p.isInWater()
       +" "+p.onGround()+" "+p.getHealth()+" "+d.docked()+" "+p.getX()+" "+p.getY()+" "+p.getZ());
 }
 record Stop(double x,double z,String name,int duration){}
 Stop[] path={
    new Stop(7.41,-101.51,"bridge",111),new Stop(13.32,-101.50,"kit",150),
    new Stop(14.11,-101.61,"bench",70),new Stop(17.69,-101.58,"wheel",70),
    new Stop(13.37,-101.51,"teach",295),new Stop(15.54,-101.54,"view",77)
 };
 void perform(Minecraft c,String name,int t){
    var inv=c.player.getInventory();
    inv.selected=8;
    if(name.equals("bridge")){
       gaze(c,k.offset(Whitecap.LANDING),.48,.92,.5);
       if(t==93)click(c);
       if(t==30&&span!=2)failed(c,"bridge length "+span);
    }else if(name.equals("kit")){
       aim(c,12.52,70.53,-102.012);
       if(t==133)click(c);
       if(t==108)shoot(c,"supplies");
       int[] bars={0,1,3,5,6,7};
       if(t<=94&&t>=44&&(94-t)%10==0)swap(c,(94-t)/10,bars[(94-t)/10]);
       if(t==24&&c.screen!=null)c.screen.onClose();
       if(t==8)server(c,p->check(p.getInventory().countItem(Items.IRON_NUGGET)==32,"picked up"));
    }else if(name.equals("bench")||name.equals("wheel")){
       boolean first=name.equals("bench");
       inv.selected=first?0:1;
       aim(c,first?15.79:16.18,69.999,-102.21);
       if(t==49)click(c);
       if(t==17)server(c,p->{
          var state=p.serverLevel().getBlockState(box.east(first?3:4));
          check(first?state.is(PatternPress.BLOCK)&&state.getValue(PatternPress.FRONT)==Direction.WEST:
              state.is(Carousel.BLOCK)&&state.getValue(Interior.FRONT)==Direction.WEST,name+" "+state);
       });
    }else if(name.equals("teach")){
       int n=295-t;
       if(n<162){
          int i=n/18;
          inv.selected=i==4?4:3;
          aim(c,13.77-(i/3)*.27,70.251,-102.77+(i%3)*.27);
          if(n%18==12)click(c);
       }else if(n<208){
          aim(c,13.92,70.65,-102.50);
          if(n==182)click(c);
       }else aim(c,12.52,70.52,-102.01);
       if(n==236)click(c);
       if(n==265&&c.screen!=null)c.screen.onClose();
       if(n==158||n==177||n==191||n==255)shoot(c,"order"+n);
       if(n==280)server(c,p->{
          var bench=(PatternPress.Bed)p.serverLevel().getBlockEntity(box.east());
          var barrel=(Container)p.serverLevel().getBlockEntity(box);
          check(bench.taught()&&!bench.callsForParts()&&bench.stowed()&&bench.isEmpty(),"taught");
          check(barrel.countItem(Items.LANTERN)==1&&p.getInventory().countItem(Items.TORCH)==6,"lit");
       });
    }else aim(c,12.92,70.82,-102.94);
    if(t==5)shoot(c,name);
 }
 int next,walked,rest,finish;
 void failed(Minecraft c,String s){
    log("FAIL "+s);
    c.options.keyUp.setDown(false);
    shoot(c,"stop");
    next=path.length;rest=1;
 }
 void swap(Minecraft c,int slot,int bar){
    var menu=c.player.containerMenu;
    if(bar<0||!(menu instanceof net.minecraft.world.inventory.ChestMenu||menu instanceof net.minecraft.world.inventory.HopperMenu||menu instanceof net.minecraft.world.inventory.SmokerMenu)){
      log("FAIL inventory "+menu+" "+bar);return;
    }
    log("swap "+tick+" "+slot+" "+bar+" "+menu.getSlot(slot).getItem()+" "+c.player.getInventory().getItem(bar));
    c.gameMode.handleInventoryMouseClick(menu.containerId,slot,bar,net.minecraft.world.inventory.ClickType.SWAP,c.player);
 }
 void go(Minecraft c){
    if(next>=path.length){
       c.options.keyUp.setDown(false);if(++finish==56){log("done "+tick+" "+span);c.stop();}return;
    }
    var dest=path[next];
    var q=c.player.position();double dx=dest.x-q.x,dz=dest.z-q.z;
    if(rest>0){perform(c,dest.name,rest);if(--rest==0){next++;walked=0;}return;}
    if(Math.hypot(dx,dz)<.21){
       c.options.keyUp.setDown(false);
       rest=dest.duration;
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
    if(tick<=105)log("arrival "+tick+" "+c.player.position()+" "+c.player.onGround()+" "+c.player.getDeltaMovement().y);
    if(tick==109)server(c,this::site);
    if(tick<=134)return;
    if(k==null){if(tick>230)c.stop();return;}
    if(tick>163)go(c);
    if(tick>4670)c.stop();
 }
}
