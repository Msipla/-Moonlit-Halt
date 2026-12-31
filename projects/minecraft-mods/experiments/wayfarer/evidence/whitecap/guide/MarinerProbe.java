package dev.mispla.wayfarer;
import java.util.*;import org.valkyrienskies.mod.common.VSGameUtilsKt;import org.joml.Vector3d;
import net.fabricmc.api.ClientModInitializer;import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.*;import net.minecraft.client.gui.screens.*;import net.minecraft.world.level.*;import net.minecraft.core.*;
import net.minecraft.server.level.*;import net.minecraft.world.*;import net.minecraft.world.level.block.*;import net.minecraft.world.level.block.state.*;import net.minecraft.world.item.*;
import net.minecraft.world.phys.*;import static net.minecraft.world.level.block.Blocks.*;import static dev.mispla.wayfarer.Wayfarer.*;
import org.valkyrienskies.core.api.ships.LoadedServerShip;
public class MarinerProbe implements ClientModInitializer{
 int tick;boolean boot;
 static void log(String v){System.out.println("CHECK/ "+v);}
 void server(Minecraft c,java.util.function.Consumer<ServerPlayer> action){var id=c.player.getUUID();var srv=c.getSingleplayerServer();srv.execute(()->{try{action.accept(srv.getPlayerList().getPlayer(id));}catch(Throwable t){log("FAIL "+t);t.printStackTrace();}});}
 void check(boolean v,String label){log((v?"OK ":"FAIL ")+label);}
 void shot(Minecraft c,String name){Screenshot.grab(c.gameDirectory,name+".png",c.getMainRenderTarget(),m->log(m.getString()));}
 final String world=System.getenv("SCENE");
 public void onInitializeClient(){ClientTickEvents.END_CLIENT_TICK.register(this::run);net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents.GAME.register((msg,overlay)->log("notice "+tick+" "+msg.getString()));}
 void shoot(Minecraft c,String name){shot(c,world+"-"+name);}
 void press(Minecraft c,int x,int y){if(c.screen==null){log("FAIL no screen at "+tick);return;}var screen=c.screen; boolean ok=screen.mouseClicked(x,y,0);log("press "+x+" "+y+" "+screen.getTitle().getString()+" "+ok);if(c.screen==screen)screen.mouseReleased(x,y,0);}
 void key(Minecraft c,String name){if(c.screen!=null)for(var widget:c.screen.children())if(widget instanceof net.minecraft.client.gui.components.AbstractWidget a&&a.getMessage().getString().equals(name)){press(c,a.getX()+a.getWidth()/2,a.getY()+a.getHeight()/2);return;}log("FAIL Missing "+name+" screen "+c.screen);}
 String button(int id){return Design.title(id)+"  ·  "+Design.purpose(id);}
 void verify(Minecraft c){
   if(!(c.screen instanceof Shipyard)){log("FAIL workshop absent "+tick);return;}
   var keys=c.screen.children().stream().filter(x->x instanceof net.minecraft.client.gui.components.AbstractWidget)
       .map(x->(net.minecraft.client.gui.components.AbstractWidget)x).toList();
   int w=c.screen.width,h=c.screen.height;
   for(var a:keys){
     if(a.getX()<0||a.getY()<0||a.getX()+a.getWidth()>w||a.getY()+a.getHeight()>h)log("FAIL bounds "+a.getMessage());
     for(var b:keys)if(a!=b && a.getX()+a.getWidth()>b.getX() && a.getY()+a.getHeight()>b.getY()
        && b.getX()+b.getWidth()>a.getX()&&b.getY()+b.getHeight()>a.getY())log("FAIL overlap "+a.getMessage()+" "+b.getMessage());
   }
   log("menu "+tick+" "+w+" "+h+" "+keys.stream().map(b->b.getMessage().getString()).toList());
 }
 void run(Minecraft c){
  if(c.getOverlay()!=null)return;
  if(!boot&&c.screen instanceof TitleScreen){boot=true;c.createWorldOpenFlows().loadLevel(c.screen,world);return;}
  if(c.player==null||c.level==null||c.screen instanceof ReceivingLevelScreen)return;
  tick++;
  if(tick==28)server(c,p->{
     var plan=Whitecap.build();
     for(var section:ShipyardSection.values())for(var stop:section.stops){
        var state=plan.blocks().get(stop.at());
        check(stop.at().getY()<=section.cut&&state!=null&&!state.isAir(),"guide "+stop.name()+" "+stop.at().toShortString()+" "+state);
     }
     p.setGameMode(GameType.SURVIVAL);
     p.serverLevel().setBlock(new BlockPos(0,68,0),SPRUCE_PLANKS.defaultBlockState(),3);
     p.connection.teleport(.5,69.04,.5,0,-40);
     p.getInventory().setItem(0,new ItemStack(KIT));p.getInventory().selected=0;
  });
  if(tick==71||tick==640){
     check(c.hitResult.getType()==HitResult.Type.MISS,"air "+tick);
     KeyMapping.click(com.mojang.blaze3d.platform.InputConstants.Type.MOUSE.getOrCreate(1));
  }
  String[] buttons={button(29),"生活","收货","备餐","翻书","取餐","书房","书房","花园","上楼","花房","茶座","观海","从零自建","返回预设","生活","翻书",button(27),"俯看舱内","返回外观",button(29),"花园","观海","装入展开器"};
  if(tick>=103&&tick<103+buttons.length*21){
      int i=(tick-103)/21,frame=(tick-103)%21;
      if(frame==0)key(c,buttons[i]);
      if(frame==15&&i<buttons.length-1){
         verify(c);
         if(i<=6||i==8||i==9||i==10||i==12||i==18)shoot(c,"stage"+i);
      }
  }
  if(tick==626)server(c,p->check(Design.settings(p.getMainHandItem())==Whitecap.ID,"stored 29"));
  if(tick==670){verify(c);shoot(c,"again");}
  if(tick==695&&c.screen!=null)c.screen.onClose();
  if(tick>=710)c.stop();
 }
}
