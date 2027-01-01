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
   for(var b:keys)if(b.getMessage().getString().equals("从零自建")){
      int end=(w-Math.min(558,w-12))/2+30+c.font.width("远行屋  /  工坊");
      check(end+4<=b.getX(),"heading "+w+" "+end+" "+b.getX());
   }
   int count=0;
   for(var a:keys){
     if(ShipyardSection.LIVING.stops.stream().anyMatch(s->s.name().equals(a.getMessage().getString()))){
       int need=c.font.width(a.getMessage());
       if(a.getMessage().getString().equals("修造"))log("cell "+w+" "+need+" "+a.getWidth());
       if(need>a.getWidth()-4)log("FAIL clipped "+a.getMessage()+" "+need+"/"+a.getWidth());
       count++;
     }
     if(a.getX()<0||a.getY()<0||a.getX()+a.getWidth()>w||a.getY()+a.getHeight()>h)log("FAIL bounds "+a.getMessage());
     for(var b:keys)if(a!=b && a.getX()+a.getWidth()>b.getX() && a.getY()+a.getHeight()>b.getY()
        && b.getX()+b.getWidth()>a.getX()&&b.getY()+b.getHeight()>a.getY())log("FAIL overlap "+a.getMessage()+" "+b.getMessage());
   }
   if(count>0)check(count==8,"eight "+w+" "+h);
   log("menu "+tick+" "+w+" "+h+" "+keys.stream().map(b->b.getMessage().getString()).toList());
 }
 void run(Minecraft c){
  if(c.getOverlay()!=null)return;
  if(!boot&&c.screen instanceof TitleScreen){boot=true;c.createWorldOpenFlows().loadLevel(c.screen,world);return;}
  if(c.player==null||c.level==null||c.screen instanceof ReceivingLevelScreen)return;
  tick++;
  if(tick==57)server(c,p->{
    var w=p.serverLevel();
    w.setBlock(new BlockPos(0,68,0),SPRUCE_PLANKS.defaultBlockState(),3);
    p.connection.teleport(.5,69.05,.5,0,-86);
    p.getInventory().setItem(0,new ItemStack(KIT));p.getInventory().selected=0;
    var plan=Whitecap.build();
    for(var section:ShipyardSection.values())for(var stop:section.stops){
       var state=plan.blocks().get(stop.at());
       check(stop.at().getY()<=section.cut&&state!=null&&!state.isAir(),"guide "+stop.name()+" "+state);
       if(stop.name().equals("值夜"))check(state.is(Furnishing.BUNK.block()),"bed");
       if(stop.name().equals("修造"))check(state.is(PatternPress.BLOCK),"press");
    }
  });
  if(tick==103||tick==529){
     check(c.hitResult.getType()==HitResult.Type.MISS,"air "+tick);
     KeyMapping.click(com.mojang.blaze3d.platform.InputConstants.Type.MOUSE.getOrCreate(1));
  }
  String[] buttons={button(29),"生活","舷桥","收货","修造","备餐","翻书","取餐","书房","值夜","值夜","花园","花箱","生活","值夜","装入展开器"};
  if(tick>=135&&tick<135+buttons.length*23){
      int i=(tick-135)/23,frame=(tick-135)%23;
      if(frame==0)key(c,buttons[i]);
      if(frame==20&&i<buttons.length-1){
         verify(c);if(i==1||i==4||i==9||i==12||i==14)shoot(c,"guide"+i);
      }
      if(i==4&&frame==21&&c.screen instanceof Shipyard page){
         int oldW=page.width,oldH=page.height;
         for(int[] size:new int[][]{{320,240},{352,240},{384,270},{512,288},{768,432},{oldW,oldH}}){
            page.resize(c,size[0],size[1]);verify(c);
         }
      }
  }
  if(tick==511)server(c,p->check(Design.settings(p.getMainHandItem())==Whitecap.ID,"stored"));
  if(tick==559){verify(c);shoot(c,"stored");}
  if(tick==571)c.stop();
 }
}
