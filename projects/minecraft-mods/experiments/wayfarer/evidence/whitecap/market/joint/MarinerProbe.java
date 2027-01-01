package dev.mispla.wayfarer;
import java.util.*;import org.valkyrienskies.mod.common.VSGameUtilsKt;import org.joml.Vector3d;
import net.fabricmc.api.ClientModInitializer;import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.*;import net.minecraft.client.gui.screens.*;import net.minecraft.world.level.*;import net.minecraft.core.*;
import net.minecraft.server.level.*;import net.minecraft.world.*;import net.minecraft.world.level.block.*;import net.minecraft.world.level.block.state.*;import net.minecraft.world.item.*;
import net.minecraft.world.phys.*;import static net.minecraft.world.level.block.Blocks.*;import static dev.mispla.wayfarer.Wayfarer.*;
import org.valkyrienskies.core.api.ships.LoadedServerShip;
public class MarinerProbe implements ClientModInitializer{
 int tick,warm,grace;boolean boot;
 volatile Drive d;volatile BlockPos k;
 static void log(String v){System.out.println("CHECK/ "+v);}
 void server(Minecraft c,java.util.function.Consumer<ServerPlayer> action){var id=c.player.getUUID();var srv=c.getSingleplayerServer();srv.execute(()->{try{action.accept(srv.getPlayerList().getPlayer(id));}catch(Throwable t){log("FAIL "+t);t.printStackTrace();}});}
 void check(boolean v,String label){log((v?"OK ":"FAIL ")+label);}
 void shot(Minecraft c,String name){Screenshot.grab(c.gameDirectory,name+".png",c.getMainRenderTarget(),m->log(m.getString()));}
 net.minecraft.world.entity.item.ItemEntity cam;
 void view(Minecraft c,double x,double y,double z,double tx,double ty,double tz){
  if(cam==null)cam=new net.minecraft.world.entity.item.ItemEntity(c.level,0,0,0,new ItemStack(Items.CLOCK));double dx=tx-x,dy=ty-y,dz=tz-z;
  float a=(float)Math.toDegrees(-Math.atan2(dx,dz)),b=(float)Math.toDegrees(-Math.atan2(dy,Math.hypot(dx,dz)));
  cam.moveTo(x,y-cam.getEyeHeight(),z,a,b);cam.setYRot(a);cam.setXRot(b);cam.setOldPosAndRot();if(c.getCameraEntity()!=cam)c.setCameraEntity(cam);cam.setYRot(a);cam.setXRot(b);c.options.hideGui=true;}
 final String world=System.getenv("SCENE");
 public void onInitializeClient(){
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
 static final BlockPos crate=new BlockPos(16,70,-2), oven=new BlockPos(6,2,7);
 static final BlockPos lightA=new BlockPos(20,71,-4),lightB=new BlockPos(20,71,3);

 static final BlockPos fruit=new BlockPos(14,70,-8), panel=new BlockPos(15,70,-1), apron=new BlockPos(12,70,-15);
 void site(ServerPlayer p){
    var w=p.serverLevel();var unit=Drive.aboard(p);
    if(unit==null||!unit.getBlockPos().equals(saved)||unit.bridge.out()||!unit.docked())throw new IllegalStateException("old berth "+p.position());
    check(unit.ownedBy(p)&&p.gameMode.getGameModeForPlayer()==GameType.SURVIVAL,"survival owner");
    var barrel=(Container)w.getBlockEntity(crate);var supply=(Container)w.getBlockEntity(apron);
    var rod=barrel.getItem(0);
    check(rod.is(Items.FISHING_ROD)&&rod.getDamageValue()==1&&rod.getHoverName().getString().equals("金梭"),"used rod");
    check(supply.getItem(0).getHoverName().getString().equals("海盐面包"),"old bread");
    check(p.getInventory().getItem(5).is(Items.COOKED_SALMON),"old supper");
    check(!BerryBox.planted(w.getBlockState(fruit)),"unplanted");
    for(int i=1;i<=4;i++)if(!supply.getItem(i).isEmpty())throw new IllegalStateException("occupied");
    supply.setItem(1,new ItemStack(Shuttle.RULE));supply.setItem(2,new ItemStack(Items.COAL));
    supply.setItem(3,new ItemStack(Items.GLOW_BERRIES));supply.setItem(4,new ItemStack(Items.BONE_MEAL));
    supply.setChanged();
    w.setDayTime(24700);
    d=unit;k=saved;
 }
 static int num(Container a,Item x,Item y){return a.countItem(x)+a.countItem(y);}
 void sample(ServerPlayer p,int t){
    var w=p.serverLevel();var hand=p.getInventory();
    var store=(Container)w.getBlockEntity(apron);
    var plate=(Container)w.getBlockEntity(k.offset(1,2,6));
    var stove=(Container)w.getBlockEntity(k.offset(oven));
    var a=(Container)w.getBlockEntity(crate);var b=(Container)w.getBlockEntity(crate.south());var h=(Container)w.getBlockEntity(crate.south(2));
    ItemStack rod=ItemStack.EMPTY;
    for(var box:List.of(a,b,h,(Container)hand))for(int n=0;n<box.getContainerSize();n++)
       if(box.getItem(n).is(Items.FISHING_ROD))rod=box.getItem(n);
    var fed=(Container)w.getBlockEntity(fruit.west().south().above());
    var hopper=(Container)w.getBlockEntity(fruit.west().south());
    var dispenser=(Container)w.getBlockEntity(fruit.west());
    log("joint "+t+" "+w.getGameTime()+" "+p.getX()+" "+p.getY()+" "+p.getZ()+" "+(Drive.aboard(p)==d)+" "+d.bridge.length+" "+d.bridge.moving()
       +" "+a.countItem(Items.FISHING_ROD)+" "+b.countItem(Items.FISHING_ROD)+" "+h.countItem(Items.FISHING_ROD)+" "+hand.countItem(Items.FISHING_ROD)
       +" "+rod.getDamageValue()+" "+rod.getHoverName().getString()+" "+(p.fishing!=null)
       +" "+w.getBlockState(fruit).getValue(BerryBox.CROP)+" "+(store.countItem(Items.GLOW_BERRIES)+hand.countItem(Items.GLOW_BERRIES))
       +" "+(store.countItem(Items.BONE_MEAL)+hand.countItem(Items.BONE_MEAL)+fed.countItem(Items.BONE_MEAL)+hopper.countItem(Items.BONE_MEAL)+dispenser.countItem(Items.BONE_MEAL))
       +" "+num(hand,Items.COD,Items.SALMON)+" "+num(stove,Items.COD,Items.SALMON)+" "+num(stove,Items.COOKED_COD,Items.COOKED_SALMON)
       +" "+num(hand,Items.COOKED_COD,Items.COOKED_SALMON)+" "+num(plate,Items.COOKED_COD,Items.COOKED_SALMON)
       +" "+store.getItem(0).getHoverName().getString()+" "+(store.countItem(Shuttle.RULE)+hand.countItem(Shuttle.RULE)));
 }
 record Stop(double x,double z,String name){}
 Stop[] path={
    new Stop(2.28,-21.4,"serve"), new Stop(5.46,-21.43,"forward"),new Stop(5.48,-16.52,"passage"),
    new Stop(7.54,-16.54,"bay"),new Stop(7.54,-13.52,"open"),new Stop(12.54,-13.52,"shore"),
    new Stop(14.5,-13.5,"awning"),new Stop(14.5,-10.5,"first"),new Stop(15.51,-10.49,"porch"),
    new Stop(15.51,-7.52,"kiosk"),new Stop(16.53,-7.52,"plant"),new Stop(15.54,-7.5,"fore"),
    new Stop(15.5,-3.5,"berries"),new Stop(16.5,-3.52,"takeRod"),
    new Stop(18.5,-3.5,"turn"),new Stop(18.5,1.48,"stalls"),new Stop(15.45,1.46,"pair"),
    new Stop(17.51,1.48,"round"),new Stop(17.5,-.5,"wheel"),
    new Stop(17.54,1.46,"out"),new Stop(15.45,1.46,"order"),new Stop(18.5,1.47,"beside"),
    new Stop(18.5,-3.5,"aisle"),new Stop(16.5,-3.5,"collect"),new Stop(18.5,-3.48,"edge"),
    new Stop(18.5,-.45,"steps"),new Stop(20.48,-.45,"fish"),
    new Stop(18.5,-.45,"rise"),new Stop(18.48,1.47,"bend"),new Stop(15.42,1.48,"returnRod"),
    new Stop(18.5,1.45,"corner"),new Stop(18.5,-3.48,"strip"),new Stop(15.5,-3.5,"walk"),
    new Stop(15.49,-7.44,"harvest"),new Stop(15.5,-10.49,"market"),new Stop(14.5,-10.49,"in"),
    new Stop(14.5,-13.5,"pier"),new Stop(12.48,-13.5,"lamp"),new Stop(7.54,-13.5,"fold"),
    new Stop(7.54,-16.5,"cargo"),new Stop(5.48,-16.5,"north"),new Stop(5.46,-21.4,"lane"),
    new Stop(5.45,-22.5,"cook"),new Stop(2.45,-21.5,"dinner")
 };
 int next,walked,rest,cast,wait,tries,finish;
 int find(Minecraft c,Item a,Item b){
    for(int i=0;i<9;i++){
       var item=c.player.getInventory().getItem(i);
       if(item.is(a)||item.is(b))return i;
    }
    return -1;
 }
 void swap(Minecraft c,int slot,int bar){
    var menu=c.player.containerMenu;
    if(bar<0||!(menu instanceof net.minecraft.world.inventory.ChestMenu||menu instanceof net.minecraft.world.inventory.HopperMenu||menu instanceof net.minecraft.world.inventory.SmokerMenu)){
      log("FAIL inventory "+menu+" "+bar);return;
    }
    log("swap "+tick+" "+slot+" "+bar+" "+menu.getSlot(slot).getItem()+" "+c.player.getInventory().getItem(bar));
    c.gameMode.handleInventoryMouseClick(menu.containerId,slot,bar,net.minecraft.world.inventory.ClickType.SWAP,c.player);
 }
 void fishing(Minecraft c){
    aim(c,39,67,-.48);c.player.getInventory().selected=7;
    if(++wait>2150){log("FAIL fishing wait");rest=1;return;}
    if(wait<15)return; if(!c.player.getMainHandItem().is(Items.FISHING_ROD)){log("FAIL missing rod");rest=1;return;}
    if(find(c,Items.COD,Items.SALMON)>=0&&c.player.fishing==null){
       log("catch "+tick+" "+c.player.getInventory().getItem(find(c,Items.COD,Items.SALMON))+" damage "+c.player.getMainHandItem().getDamageValue());
       shoot(c,"catch");rest=1;return;
    }
    var h=c.player.fishing;
    if(h==null){
       if(tick-cast>48){click(c);cast=tick;log("cast "+(++tries));}
    }else{
       double dy=h.getDeltaMovement().y;
       if(tick==cast+45)shoot(c,"sea"+tries);
       if(tick%8==0)log("float "+tick+" "+h.getY()+" "+dy);
       if(tick-cast>36&&(dy<-.16||tick-cast>740)){
          log("pull "+tick+" "+dy);
          click(c);cast=tick;
       }
    }
 }
 void stopAt(Minecraft c,String name){
    int t=rest;
    if(name.equals("fish")){fishing(c);return;}

    if(name.equals("serve")){
       c.player.getInventory().selected=5;gaze(c,k.offset(1,2,6),.62,.642,.83);
       if(t==63)click(c);
    }else if(name.equals("shore")){
       c.player.getInventory().selected=8;aim(c,12.52,70.61,-14.48);
       if(t==78)click(c);
       if(t==63)swap(c,1,4);
       if(t==55)swap(c,2,6);
       if(t==47)swap(c,3,3);
       if(t==39)swap(c,4,2);
       if(t==25)shoot(c,"supplies");
       if(t==17&&c.screen!=null)c.screen.onClose();
    }else if(name.equals("plant")){
       c.player.getInventory().selected=t>59?8:3;
       if(t>59)aim(c,13.72,71.54,-6.54);else aim(c,14.53,70.5,-7.5);
       if(t==103||t==47)click(c);
       if(t==80)swap(c,0,2);
       if(t==69&&c.screen!=null)c.screen.onClose();
       if(t==9)server(c,p->check(p.serverLevel().getBlockState(fruit).getValue(BerryBox.CROP)==BerryBox.Crop.GOLD,"ripe"));
    }else if(name.equals("harvest")){
       c.player.getInventory().selected=3;aim(c,14.5,70.6,-7.46);
       if(t==62)click(c);
       if(t==12)server(c,p->check(p.getInventory().countItem(Items.GLOW_BERRIES)==1&&p.serverLevel().getBlockState(fruit).getValue(BerryBox.CROP)==BerryBox.Crop.VINE,"left cutting"));
    }else if(name.equals("pair")||name.equals("order")){
       c.player.getInventory().selected=name.equals("pair")?4:8;aim(c,15.24,70.79,-.53);
       if(t==64)click(c);
       if(t==38)shoot(c,name+"38");
    }else if(name.equals("wheel")){
       c.player.getInventory().selected=t<109&&t>=77?7:4;
       aim(c,16.5,70.5625,t<110&&t>=51?-.82:-.5);
       if(t==124||t==98||t==68||t==35)click(c);
       if(t==84||t==55||t==12)shoot(c,"wheel"+t);
    }else if(name.equals("returnRod")){
       c.player.getInventory().selected=8;
       aim(c,16.52,70.67,.52);
       if(t==74)click(c);
       if(t==54)swap(c,0,7);
       if(t==40&&c.screen!=null)c.screen.onClose();
       if(t==10)server(c,p->check(((Container)p.serverLevel().getBlockEntity(crate.south())).countItem(Items.FISHING_ROD)==1,"rod returned to wheel"));
    }else if(name.equals("open")||name.equals("fold")){
       c.player.getInventory().selected=8;
       gaze(c,k.offset(Whitecap.LANDING),.48,.92,.5);
       if(t==74)click(c);
       if(t==44)shoot(c,name+"44");
       if(t==30)server(c,p->check(d.bridge.length==(name.equals("open")?2:0)&&!d.bridge.moving(),"bridge "+name));
    }else if(name.equals("takeRod")||name.equals("collect")){
       c.player.getInventory().selected=8;
       aim(c,16.48,70.72,-1.5);
       if(t==55)click(c);
       if(t==40)swap(c,0,7);

       if(t==20)shoot(c,name+"20");
       if(t==12&&c.screen!=null)c.screen.onClose();
       if(t==5)server(c,p->check(p.getInventory().countItem(Items.FISHING_ROD)==1,"rod "+name));
    }else if(name.equals("cook")){
       c.player.getInventory().selected=8;
       gaze(c,k.offset(oven),.35,.64,.54);
       if(t==210||t==60)click(c);
       if(t==194)swap(c,0,find(c,Items.COD,Items.SALMON));
       if(t==184)swap(c,1,6);
       if(t==174||t==44)shoot(c,"oven"+t);
       if((t==162||t==14)&&c.screen!=null)c.screen.onClose();
       if(t==80)shoot(c,"smoke");
       if(t==35)swap(c,2,5);
    }else if(name.equals("dinner")){
       c.player.getInventory().selected=5;
       gaze(c,k.offset(1,2,6),.68,.7,.78);
       if(t==5)server(c,p->check(Drive.aboard(p)==d&&d.docked()&&!d.bridge.out()&&num(p.getInventory(),Items.COOKED_COD,Items.COOKED_SALMON)==1,"back with supper"));
    }
    if(t==4)shoot(c,name);
 }
 void go(Minecraft c){
    if(next==path.length){
       c.options.keyUp.setDown(false);
       if(++finish<60){view(c,33.4,79.5,9,10.5,71.4,-12.5);if(finish==52)shoot(c,"all");}
       else if(finish<114){view(c,24.82,73.48,8.36,14.3,72.5,-5.98);if(finish==106)shoot(c,"pierlit");}
       else if(finish<168){view(c,32,82,-40,4,72,-19);if(finish==160)shoot(c,"boat");}
       else if(finish==170){c.setCameraEntity(c.player);c.options.hideGui=false;}
       else if(finish==186)c.stop();
       return;
    }
    Stop dest=path[next];var q=c.player.position();double dx=dest.x-q.x,dz=dest.z-q.z;
    if(rest>0){stopAt(c,dest.name);if(--rest==0){next++;walked=0;}return;}
    if(Math.hypot(dx,dz)<.21){
      c.options.keyUp.setDown(false);
      rest=switch(dest.name){case "open","fold"->90;case "order","serve","pair","takeRod","collect","harvest"->84;case "plant"->120;case "wheel"->139;case "shore","returnRod"->95;case "cook"->230;case "fish"->2190;default->13;};
      log("arrive "+tick+" "+dest.name+" "+q);return;
    }
    c.player.setYRot((float)Math.toDegrees(-Math.atan2(dx,dz)));c.player.setXRot(14);
    c.options.keyUp.setDown(true);
    if(++walked>135){c.options.keyUp.setDown(false);log("FAIL route "+dest.name+" "+q);shoot(c,"stuck");next=path.length;rest=0;}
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
    int t=tick;
    if(finish==0)server(c,p->sample(p,t));
    if(tick>163)go(c);
 }
}
