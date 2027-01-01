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
 void changes(){
    var parts=List.of(Furnishing.BLIND,Furnishing.SCONCE,Furnishing.PENDANT,Furnishing.TABLE);
    int pairs=0,errors=0;
    for(var a:parts)for(int i=0;i<a.count;i++)for(var b:parts)for(int j=0;j<b.count;j++){
       var x=a.state(a.start+i);var y=b.state(b.start+j);
       boolean ok=a==b&&(i==j||a==Furnishing.PENDANT||a!=Furnishing.TABLE&&i%4==j%4);
       if(Slide.unchanged(x,y)!=ok)errors++;
       pairs++;
    }
    check(pairs==961&&errors==0,"fixed "+pairs+" errors="+errors);
 }
 void setup(ServerPlayer p){
    changes();
   var w=p.serverLevel();
   p.setGameMode(GameType.CREATIVE);
   for(int x=-4;x<=4;x++)for(int z=0;z<9;z++)w.setBlock(new BlockPos(x,68,z),SPRUCE_PLANKS.defaultBlockState(),3);
   p.connection.teleport(.5,69.04,3.5,180,0);
   var kit=Hull.build(Whitecap.ID);
   var m=kit.blocks();log("blueprint "+kit.size()+" blocks="+m.size());
   for(var room:List.of(Whitecap.LIBRARY,Whitecap.GARDEN_LIFT)){
     var survey=room.survey(m,false);
     check(survey.error()==null&&!survey.cargo().isEmpty(),"valid "+room.title());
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
   deployed=result==null;log("launch "+result+" ms="+(System.nanoTime()-t)/1000000);
 }
 volatile boolean deployed;
 private BlockPos spawn;
 void cabin(ServerPlayer p){
    var unit=Drive.aboard(p);
    if(unit==null)return;
    d=unit;
    var w=p.serverLevel();
    spawn=p.getRespawnPosition();
    check(d.ownedBy(p)&&d.docked()&&Whitecap.BRIDGE.sealed(w,d.getBlockPos()),"sealed owner");
    var ship=VSGameUtilsKt.getLoadedShipManagingPos(w,d.getBlockPos());
    check(ship.isStatic(),"still");
    var here=d.getBlockPos();
    var dest=ship.getShipToWorld().transformPosition(new Vector3d(here.getX()+.52,here.getY()+2.06,here.getZ()-14.42));
    p.connection.teleport(dest.x,dest.y,dest.z,-90,7);
    p.getInventory().clearContent();
    p.setGameMode(GameType.SURVIVAL);
    w.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(true,w.getServer());
    k=here;
 }
 String state(ServerLevel w,int side){
    int x=4*side;
    StringBuilder out=new StringBuilder();
    for(int i=0;i<4;i++){
       int z=side>0?-16+i:-13-i;
       var s=w.getBlockState(k.offset(x,4,z));
       out.append(s.getValue(Valance.STAGE));
    }
    out.append(' ');
    for(int i=1;i<=2;i++){
       int z=side>0?-16+i:-13-i;
       var s=w.getBlockState(k.offset(x,3,z));
       out.append(s.getValue(Furniture.FOLDED)?1:0);
    }
    return out+" "+w.getBlockState(k.offset(x,3,side>0?-13:-16)).getValue(Interior.LIGHT);
 }
 void inspect(ServerPlayer p,int t){
    var w=p.serverLevel();
    log("watch "+t+" "+w.getGameTime()+" "+w.getDayTime()+" "+state(w,1)+" "+state(w,-1)+" "+p.isSleeping()+" "+CabinRest.asleep(d)
       +" "+p.isAlive()+" "+p.getX()+" "+p.getY()+" "+p.getZ()+" "+(Drive.aboard(p)==d)+" "+Objects.equals(spawn,p.getRespawnPosition())
       +" "+Whitecap.BRIDGE.sealed(w,k)+" "+p.getHealth());
 }
 void run(Minecraft c){
    if(c.getOverlay()!=null)return;
    if(!boot&&c.screen instanceof TitleScreen){boot=true;c.createWorldOpenFlows().loadLevel(c.screen,world);return;}
    if(c.player==null||c.level==null||c.screen instanceof ReceivingLevelScreen)return;
    if(tick==75&&!deployed||tick==149&&k==null){
       if(tick==149&&grace%10==0)server(c,this::cabin);
       if(++grace>500){log("FAIL prep");c.stop();}
       return;
    }
    tick++;int t=tick;
    if(t==25)server(c,this::setup);
    if(t==50)Cockpit.send(79);
    if(t==74)server(c,this::launch);
    if(t==120)server(c,p->p.connection.teleport(.5,72.1,-16.5,180,0));
    if(t==148)server(c,this::cabin);
    if(t<169)return;
    if(t==204||t==609)server(c,p->{
       d.slide.rooms.order(d,p,Whitecap.GARDEN_LIFT,Cabins.TOGGLE);
       check(d.slide.moving(),"started "+t);
    });
    if(t==370||t==788)server(c,p->{
       boolean open=t==370;
       var w=p.serverLevel();
       check(!d.slide.moving()&&d.slide.rooms.open(Whitecap.GARDEN_LIFT)==open,"travel "+t);
       for(int z:new int[]{3,9}){
          check(w.getBlockState(k.offset(-3,open?12:9,z)).is(WARPED_PLANKS)
             &&w.getBlockState(k.offset(-6,9,z)).is(DARK_PRISMARINE)
             &&w.getBlockState(k.offset(3,open?12:9,z)).is(OCHRE_FROGLIGHT),"posts "+z+" "+t);
       }
       if(!open)for(int z:new int[]{4,5,7,8}){
          var a=k.offset(-2,7,z);var b=k.offset(2,7,z);
          int l=w.getMaxLocalRawBrightness(a.above()),r=w.getMaxLocalRawBrightness(b.above());
          check(l<9&&r>=9,"light "+z+" "+l+" "+r);
       }
    });
    if(t==235)server(c,p->p.serverLevel().setDayTime(11955));
    if(t==395)server(c,p->p.serverLevel().setDayTime(14020));
    if(t==698)server(c,p->p.serverLevel().setDayTime(38020));
    if(t>=414&&t<=448||t>=798&&t<=832){
       int side=t<=448?4:-4;
       gaze(c,k.offset(side,2,-15),.50,.41,.55);
       if(t==436||t==820)click(c);
    }else if(t==194||t==366||t==610||t==662||t==770||t==980){
       gaze(c,k.offset(t<=610?4:-4,3,-15),.5,.38,.96);
    }
    if(List.of(222,287,299,316,373,427,458,501,605,636,688,782,841,986,1030).contains(t))shoot(c,"room"+t);
    if(t<=1050)server(c,p->inspect(p,t));
    if(t==1070||t==1090||t==1185||t==1300)server(c,p->{
       var w=p.serverLevel();
       var at=k.offset(4,3,-15);
       var old=w.getBlockState(at);
       if(t==1070){
          d.slide.rooms.order(d,p,Whitecap.GARDEN_LIFT,Cabins.TOGGLE);
          check(d.slide.moving(),"control start");
       }else if(t==1090){
          check(old.is(Furnishing.BLIND.block())&&old.getValue(Interior.FRONT)==Direction.WEST&&d.slide.moving()&&
              w.setBlock(at,old.setValue(Interior.FRONT,Direction.EAST),3),"control rotate");
       }else if(t==1185)check(d.slide.returning(),"control reverse");
       else {
          check(!d.slide.moving()&&!d.slide.rooms.open(Whitecap.GARDEN_LIFT)&&old.getValue(Interior.FRONT)==Direction.EAST
               &&w.getBlockState(k.offset(-3,9,3)).is(WARPED_PLANKS),"control protected");
          if(old.is(Furnishing.BLIND.block()))w.setBlock(at,old.setValue(Interior.FRONT,Direction.WEST),3);
       }
    });
    if(t==1318)c.stop();
 }
}
