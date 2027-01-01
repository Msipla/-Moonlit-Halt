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
 void site(ServerPlayer p){
    var w=p.serverLevel();
    var at=new BlockPos(-28669952,119,12290048);
    var ship=VSGameUtilsKt.getLoadedShipManagingPos(w,at);
    var unit=(Drive)w.getBlockEntity(at);
    if(ship==null||!ship.isStatic()||unit==null||!unit.ownedBy(p)||!unit.docked()
       ||p.gameMode.getGameModeForPlayer()!=GameType.SURVIVAL)throw new IllegalStateException("old boat");
    var q=ship.getShipToWorld().transformPosition(new Vector3d(at.getX()-4.33,at.getY()+7.04,at.getZ()+6.5));
    log("before "+p.position()+" "+q.x+" "+q.y+" "+q.z);
    p.connection.teleport(q.x,q.y,q.z,180,0);
    if(!p.getInventory().isEmpty())throw new IllegalStateException("test kit requires empty inventory");
    p.getInventory().setItem(0,new ItemStack(Items.DIAMOND_PICKAXE));
    p.getInventory().setItem(1,new ItemStack(Items.WARPED_PLANKS,2));
    p.getInventory().selected=0;
    k=at;d=unit;
 }
 void panel(ServerPlayer p,int t){
    var w=p.serverLevel();
    var a=k.offset(-3,9,3);var b=k.offset(-3,9,9);
    var stock=Assembly.relative(Assembly.layout(p,k,VSGameUtilsKt.getLoadedShipManagingPos(w,k)));
    boolean up=d.slide.rooms.open(Whitecap.GARDEN_LIFT);
    var scan=Whitecap.GARDEN_LIFT.survey(stock,up);
    log("inspect "+t+" "+w.getBlockState(a)+" "+w.getBlockState(b)+" "+scan.error()+" "+scan.cargo().size()
       +" "+(Drive.aboard(p)==d)+" "+p.getInventory().getItem(0).getDamageValue()+" "+p.getInventory().countItem(Items.WARPED_PLANKS)
       +" "+p.getHealth()+" "+d.slide.moving()+" "+up+" "+stock.size());
    if(t==182||t==422||t==552){
        d.slide.rooms.order(d,p,Whitecap.GARDEN_LIFT,Cabins.TOGGLE);
        check(d.slide.moving()==(t!=182),"order "+t);
    }
    if(t==687)check(!d.slide.moving()&&!up&&w.getBlockState(a).is(WARPED_PLANKS)&&w.getBlockState(b).is(WARPED_PLANKS)
       &&w.getBlockState(k.offset(-6,9,3)).is(DARK_PRISMARINE)&&w.getBlockState(k.offset(-6,9,9)).is(DARK_PRISMARINE)
       &&scan.error()==null&&p.getInventory().countItem(Items.WARPED_PLANKS)==0&&stock.size()==4771,"restored");
 }
 void patch(Minecraft c,int z,int t){
    BlockPos p=k.offset(-3,9,z);
    if(t<32){
        c.player.getInventory().selected=0;
        gaze(c,p,.32,.50,z==3?.72:.28);
        boolean aim=c.hitResult instanceof BlockHitResult b&&b.getBlockPos().equals(p)&&c.level.getBlockState(p).is(DARK_PRISMARINE);
        if(t==9)log("pick "+z+" "+aim);
        c.options.keyAttack.setDown(t>=9&&aim);
    }else{
        c.options.keyAttack.setDown(false);
        c.player.getInventory().selected=1;
        gaze(c,p.above(),.32,.015,z==3?.70:.30);
        if(t==54){
           if(c.hitResult instanceof BlockHitResult b&&b.getBlockPos().equals(p.above())&&b.getDirection()==Direction.DOWN&&c.level.isEmptyBlock(p))click(c);
           else log("FAIL vacant roof "+z+" "+c.level.getBlockState(p));
        }
    }
 }
 void run(Minecraft c){
    if(c.getOverlay()!=null)return;
    if(!boot&&c.screen instanceof TitleScreen){boot=true;c.createWorldOpenFlows().loadLevel(c.screen,world);return;}
    if(c.player==null||c.level==null||c.screen instanceof ReceivingLevelScreen)return;
    tick++;int t=tick;
    if(t==140)server(c,this::site);
    if(t==179&&d==null)c.stop();
    if(k==null)return;
    if(t>=205&&t<285)patch(c,3,t-205);
    if(t>=310&&t<390)patch(c,9,t-310);
    if(List.of(182,292,422,552,687).contains(t))server(c,p->panel(p,t));
    if(t==402||t==506||t==663)gaze(c,k.offset(-3,9,5),.5,0,.5);
    if(List.of(213,249,277,318,357,385,416,540,682).contains(t))shoot(c,"fix"+t);
    if(t==711)c.stop();
 }
}
