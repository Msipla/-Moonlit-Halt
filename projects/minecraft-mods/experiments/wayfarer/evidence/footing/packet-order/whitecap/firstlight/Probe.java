package dev.mispla.wayfarer;
import java.util.*;import org.valkyrienskies.mod.common.VSGameUtilsKt;import org.joml.Vector3d;
import net.fabricmc.api.ClientModInitializer;import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.*;import net.minecraft.client.gui.screens.*;import net.minecraft.world.level.*;import net.minecraft.core.*;
import net.minecraft.server.level.*;import net.minecraft.world.*;import net.minecraft.world.level.block.*;import net.minecraft.world.level.block.state.*;import net.minecraft.world.item.*;
import net.minecraft.world.phys.*;import static net.minecraft.world.level.block.Blocks.*;import static dev.mispla.wayfarer.Wayfarer.*;
import org.valkyrienskies.core.api.ships.LoadedServerShip;
public class Probe implements ClientModInitializer{
 static final BlockPos k=new BlockPos(-28669952,119,12290048);
 boolean boot;
 int tick;
 volatile boolean abort,finish;
 volatile int sleep;
 int sampled;
 boolean night;
 long begin;
 void log(String v){System.out.println("CHECK/ "+v);}
 void shot(Minecraft c,String name){Screenshot.grab(c.gameDirectory,name+".png",c.getMainRenderTarget(),m->log(m.getString()));}
 public void onInitializeClient(){
   ClientTickEvents.END_CLIENT_TICK.register(this::run);
   net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.START_SERVER_TICK.register(s->begin=System.nanoTime());
   net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(this::sample);
 }
 void sample(net.minecraft.server.MinecraftServer srv){
    if(srv.getPlayerList().getPlayers().isEmpty())return;
    var p=srv.getPlayerList().getPlayers().get(0);
    var w=p.serverLevel();
    var sh=VSGameUtilsKt.getLoadedShipManagingPos(w,k);
    if(sh==null)return;
    if(!night && ++sampled>65){
        night=true;
        w.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(true,srv);
        w.setDayTime(14000);
        log("set night "+w.getGameTime());
    }
    if(p.isSleeping())sleep++;
    var respawn=p.getRespawnPosition();
    var v=sh.getWorldToShip().transformPosition(new Vector3d(p.getX(),p.getY(),p.getZ())).sub(k.getX(),k.getY(),k.getZ());
    log("night,"+begin+","+System.nanoTime()+","+w.getGameTime()+","+w.getDayTime()+","+p.tickCount+","+
         sh.getId()+","+sh.isStatic()+","+(Drive.aboard(p)!=null)+","+p.gameMode.getGameModeForPlayer()+","+
         p.getHealth()+","+p.getX()+","+p.getY()+","+p.getZ()+","+v.x+","+v.y+","+v.z+","+
         p.isSleeping()+","+sleep+","+(respawn==null?"-":respawn.asLong())+","+p.onGround());
 }
 void run(Minecraft c){
    if(!boot&&c.getOverlay()==null&&c.screen instanceof TitleScreen){
        boot=true;c.createWorldOpenFlows().loadLevel(c.screen,"Whitecap");return;
    }
    if(c.player==null||c.level==null||c.isPaused())return;
    if(++tick>1100||finish||abort){c.options.keyUp.setDown(false);c.stop();return;}
    var hull=VSGameUtilsKt.getLoadedShipManagingPos(c.level,k);
    var p=c.player;
    log("dawn,"+System.nanoTime()+","+tick+","+p.tickCount+","+p.getX()+","+p.getY()+","+p.getZ()+","+
        p.getHealth()+","+p.isSleeping()+","+p.onGround()+","+(hull==null?-1:hull.getId())+","+Cockpit.pilot+","+Cockpit.ticks);
    if(tick<76 || !c.level.hasChunkAt(k) || VSGameUtilsKt.getLoadedShipManagingPos(c.level,k)==null)return;
    move(c);
 }
 void press(Minecraft c,int x,int y){if(c.screen==null){log("FAIL no screen at "+tick);return;}var screen=c.screen; boolean ok=screen.mouseClicked(x,y,0);log("press "+x+" "+y+" "+screen.getTitle().getString()+" "+ok);if(c.screen==screen)screen.mouseReleased(x,y,0);}
 void panel(Minecraft c){
    if(c.screen==null)KeyMapping.click(com.mojang.blaze3d.platform.InputConstants.Type.KEYSYM.getOrCreate(com.mojang.blaze3d.platform.InputConstants.KEY_G));
 }
 void choose(Minecraft c,String text,String alt){
    if(c.screen!=null)for(var el:c.screen.children())if(el instanceof net.minecraft.client.gui.components.AbstractWidget b&&b.visible&&b.active){
        String actual=b.getMessage().getString();if(actual.equals(text)||actual.equals(alt)){
           press(c,b.getX()+b.getWidth()/2,b.getY()+b.getHeight()/2);
           log("click "+tick+" "+actual);return;
        }
    }
    log("FAIL no control "+text+" "+c.screen);abort=true;
 }
 record Stop(double x,double z,String name){}
 final Stop[] route={
    new Stop(.5,-12.4,"threshold"),new Stop(.5,-5.5,"central"),new Stop(-4.1,-5.5,"bunk"),
    new Stop(.5,-5.5,"back"),new Stop(.5,-17,"helm")
 };
 int stop,walk,rest;
 void aim(Minecraft c, double x,double y,double z){
    var h=VSGameUtilsKt.getLoadedShipManagingPos(c.level,k);
    var a=h.getRenderTransform().getShipToWorld().transformPosition(new Vector3d(k.getX()+x,k.getY()+y,k.getZ()+z));
    var eye=c.player.getEyePosition();
    double dx=a.x-eye.x,dz=a.z-eye.z;
    c.player.setYRot((float)Math.toDegrees(-Math.atan2(dx,dz)));
    c.player.setXRot((float)Math.toDegrees(-Math.atan2(a.y-eye.y,Math.hypot(dx,dz))));
 }
 void right(Minecraft c){
    log("use "+tick+" "+c.hitResult);
    KeyMapping.click(com.mojang.blaze3d.platform.InputConstants.Type.MOUSE.getOrCreate(1));
 }
 void move(Minecraft c){
    if(abort){c.options.keyUp.setDown(false);c.options.keyUse.setDown(false);return;}
    if(stop>=route.length)return;
    Stop target=route[stop];var h=VSGameUtilsKt.getLoadedShipManagingPos(c.level,k);
    var q=c.player.position();
    var v=h.getWorldToShip().transformPosition(new Vector3d(q.x,q.y,q.z)).sub(k.getX(),k.getY(),k.getZ());
    if(rest==0){
        if(++walk>165){log("FAIL stuck "+target+" "+v);shot(c,"stuck");abort=true;return;}
        if(Math.hypot(target.x-v.x,target.z-v.z)>.23){
            aim(c,target.x,3.21,target.z);
            c.player.setXRot(12);c.options.keyUp.setDown(true);return;
        }
        c.options.keyUp.setDown(false);
        log("reach "+target.name+" "+tick+" "+v);
    }
    int t=++rest, duration=11;
    if(t==3)c.options.keyUp.setDown(false);
    switch(target.name){
      case "threshold"->{
        duration=26;
        if(t<=12)aim(c,.5,3.32,-10.5);
        if(t==12&&!c.level.getBlockState(k.offset(0,2,-11)).getValue(DoorBlock.OPEN))right(c);
      }
      case "bunk"->{
        duration=195;
        if(t<=16)aim(c,-5.5,2.36,-6.52);
        if(t==13)shot(c,"bed");
        if(t==16)right(c);
        if(t==76)shot(c,"sleep");
        if(t==162)shot(c,"morning");
        if(t==190&&sleep<98){log("FAIL sleep "+sleep);abort=true;}
      }
      case "helm"->{
        duration=220;
        if(t==12||t==142)panel(c);
        if(t==26){shot(c,"control");choose(c,"缓行","缓行");}
        if(t==155){shot(c,"cruise");choose(c,"制动驻停","制动驻停");}
        if((t==36||t==165)&&c.screen!=null)c.screen.onClose();
        if(t==219)finish=true;
      }
    }
    if(t>=duration){rest=walk=0;stop++;}
 }
}
