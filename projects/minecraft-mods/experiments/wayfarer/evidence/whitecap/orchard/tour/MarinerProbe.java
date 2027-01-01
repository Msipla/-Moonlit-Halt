package dev.mispla.wayfarer;
import java.util.*;import org.valkyrienskies.mod.common.VSGameUtilsKt;import org.joml.Vector3d;
import net.fabricmc.api.ClientModInitializer;import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.*;import net.minecraft.client.gui.screens.*;import net.minecraft.world.level.*;import net.minecraft.core.*;
import net.minecraft.server.level.*;import net.minecraft.world.*;import net.minecraft.world.level.block.*;import net.minecraft.world.level.block.state.*;import net.minecraft.world.item.*;
import net.minecraft.world.phys.*;import static net.minecraft.world.level.block.Blocks.*;import static dev.mispla.wayfarer.Wayfarer.*;
import org.valkyrienskies.core.api.ships.LoadedServerShip;
public class MarinerProbe implements ClientModInitializer{
 int tick;boolean boot;
 volatile BlockPos k;
 volatile Drive d;
 final BlockPos pot=new BlockPos(-3,7,14);
 void modes(){
    int same=0;
    for(var a:Furnishing.GARDEN.block().getStateDefinition().getPossibleStates())
        for(var b:Furnishing.GARDEN.block().getStateDefinition().getPossibleStates()){
           var f=Interior.FRONT;
           var start=a.getValue(BerryBox.CROP);var end=b.getValue(BerryBox.CROP);
           boolean ripens=start==BerryBox.Crop.SWEET&&end==BerryBox.Crop.RED||
              start==BerryBox.Crop.VINE&&end==BerryBox.Crop.GOLD;
           boolean ok=Slide.unchanged(a,b);
           if(ok!=(a==b||a.getValue(f)==b.getValue(f)&&ripens))throw new IllegalStateException("bad guard "+a+" "+b);
           if(ok)same++;
        }
    check(same==28,"400 pairs guard");
 }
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
  if(tick==103)server(c,p->{
     var plan=Whitecap.build();
     for(var section:ShipyardSection.values())for(var stop:section.stops){
        var state=plan.blocks().get(stop.at());
        check(stop.at().getY()<=section.cut&&state!=null&&!state.isAir(),"guide "+stop.name()+" "+stop.at().toShortString()+" "+state);
     }
     modes();
     check(plan.blocks().size()==4757,"same hull count");
     for(int x:new int[]{-3,-6})for(int z:new int[]{3,9}){
        check(plan.blocks().get(new BlockPos(x,9,z)).is(DARK_PRISMARINE)&&plan.blocks().get(new BlockPos(-x,9,z)).is(OCHRE_FROGLIGHT),"paired post "+x+" "+z);
     }
     check(plan.blocks().get(new BlockPos(0,6,6)).is(WARPED_PLANKS),"teal floor");
     var original=Drive.aboard(p).getBlockPos();
     for(var entry:plan.blocks().entrySet()){
        var offset=entry.getKey();
        var shipPosition=original.offset(offset);
        var actual=p.serverLevel().getBlockState(shipPosition);
        if(actual.is(OCHRE_FROGLIGHT)&&entry.getValue().getBlock()!=actual.getBlock())
            log("shade change "+offset.toShortString()+" "+entry.getValue());
     }
     d=Drive.aboard(p);k=d.getBlockPos();
     check(d.ownedBy(p)&&p.gameMode.getGameModeForPlayer()==GameType.SURVIVAL,"survival aboard");
     var w=p.serverLevel();
     var ship=VSGameUtilsKt.getLoadedShipManagingPos(w,k);
     var a=ship.getShipToWorld().transformPosition(new Vector3d(k.getX()+4.5,k.getY()+7.04,k.getZ()+12.5));
     w.setDayTime(5800);
     var old=w.getBlockState(k.offset(pot));
     if(!old.is(Furnishing.GARDEN.block()))throw new IllegalStateException("missing original herbs");
     w.setBlock(k.offset(pot),old.setValue(BerryBox.CROP,BerryBox.Crop.SWEET),3);
     p.connection.teleport(a.x,a.y,a.z,0,-84);
     p.getInventory().setItem(0,new ItemStack(KIT));p.getInventory().selected=0;
  });
  if(tick==159||tick==742){
     check(c.hitResult.getType()==HitResult.Type.MISS,"air "+tick);
     KeyMapping.click(com.mojang.blaze3d.platform.InputConstants.Type.MOUSE.getOrCreate(1));
  }
  String[] buttons={button(29),"生活","舷桥","收货","备餐","翻书","取餐","书房","书房","花园","上楼","花房","花箱","茶座","观海","从零自建","返回预设","生活","翻书",button(27),"俯看舱内","返回外观",button(29),"花园","观海","装入展开器"};
  if(tick>=190&&tick<190+buttons.length*19){
      int i=(tick-190)/19,frame=(tick-190)%19;
      if(frame==0)key(c,buttons[i]);
      if(frame==15&&i<buttons.length-1){
         verify(c);
         if(i<=6||i==8||i==9||i==10||i==11||i==12||i==13||i==14||i==20)shoot(c,"stage"+i);
      }
  }
  if(tick==720)server(c,p->check(Design.settings(p.getMainHandItem())==Whitecap.ID,"stored 29"));
  if(tick==773){verify(c);shoot(c,"again");}
  if(tick==797&&c.screen!=null)c.screen.onClose();
  if(tick==830)server(c,p->{
      var w=p.serverLevel();
      var at=k.offset(pot);
      log("before "+w.getBlockState(at)+" "+w.getMaxLocalRawBrightness(at.above()));
      d.slide.rooms.order(d,p,Whitecap.GARDEN_LIFT,Cabins.TOGGLE);
      check(d.slide.moving(),"started with fixed planter");
  });
  if(tick==850)server(c,p->{
      var w=p.serverLevel();var at=k.offset(pot);
      var state=w.getBlockState(at);
      check(d.slide.moving()&&state.getValue(BerryBox.CROP)==BerryBox.Crop.SWEET,"bud during travel");
      state.tick(w,at,w.random);
      check(w.getBlockState(at).getValue(BerryBox.CROP)==BerryBox.Crop.RED,"ripe in sun");
  });
  if(tick==963)server(c,p->{
      check(!d.slide.moving()&&d.slide.rooms.open(Whitecap.GARDEN_LIFT),"lift with fixed plant");
      d.slide.rooms.order(d,p,Whitecap.GARDEN_LIFT,Cabins.TOGGLE);
      check(d.slide.moving(),"return");
  });
  if(tick==1092)server(c,p->check(!d.slide.moving()&&!d.slide.rooms.open(Whitecap.GARDEN_LIFT),"home"));
  if(tick==1110)server(c,this::pier);
  int t=tick;
  if(t>=1140){
      var v=c.player.getEyePosition();
      double dx=14.5-v.x,dy=70.5-v.y,dz=-7.5-v.z;
      c.player.setYRot((float)Math.toDegrees(-Math.atan2(dx,dz)));
      c.player.setXRot((float)Math.toDegrees(-Math.atan2(dy,Math.hypot(dx,dz))));
      c.player.getInventory().selected=t<1215?1:t<1300?2:3;
      if(t==1170||t==1255||t==1340){
         log("use "+t+" "+c.player.getMainHandItem()+" "+(c.hitResult instanceof BlockHitResult h?h.getBlockPos().toShortString():"miss"));
         KeyMapping.click(com.mojang.blaze3d.platform.InputConstants.Type.MOUSE.getOrCreate(1));
      }
      if(t%2==0)server(c,p->watch(p,t));
      if(t==1158||t==1204||t==1259||t==1288||t==1398)shoot(c,"pier"+t);
  }
  if(t>=1415)c.stop();
 }
 static final BlockPos bed=new BlockPos(14,70,-8);
 void pier(ServerPlayer p){
    var w=p.serverLevel();
    for(var at:BlockPos.betweenClosed(bed.offset(-2,-1,-3),bed.offset(3,2,3)))
        if(!w.isEmptyBlock(at))throw new IllegalStateException("test pier blocked at "+at);
    w.setDayTime(13200);
    for(int x=-2;x<=3;x++)for(int z=-3;z<=3;z++)
        w.setBlock(bed.offset(x,-1,z),(Math.abs(z)==3||x==-2?STRIPPED_SPRUCE_WOOD:z==0?BIRCH_PLANKS:SPRUCE_PLANKS).defaultBlockState(),3);
    w.setBlock(bed,Furnishing.GARDEN.block().defaultBlockState().setValue(Interior.FRONT,Direction.EAST),3);
    for(var f:List.of(Direction.NORTH,Direction.SOUTH))
       w.setBlock(bed.relative(f),GAUGE.defaultBlockState().setValue(SignalGauge.FACING,f).setValue(SignalGauge.MARK,f==Direction.NORTH?1:15),3);
    w.setBlock(bed.south(2),REDSTONE_LAMP.defaultBlockState(),3);
    w.setBlock(bed.west(),DISPENSER.defaultBlockState().setValue(DispenserBlock.FACING,Direction.EAST),3);
    var barrel=(Container)w.getBlockEntity(bed.west());
    barrel.setItem(0,new ItemStack(Items.BONE_MEAL,2));
    for(var q:List.of(bed.north(2),bed.north(2).west(),bed.north().west())){
       var dust=REDSTONE_WIRE.defaultBlockState();
       for(var f:Direction.Plane.HORIZONTAL)dust=dust.setValue(RedStoneWireBlock.PROPERTY_BY_DIRECTION.get(f),net.minecraft.world.level.block.state.properties.RedstoneSide.SIDE);
       w.setBlock(q,Block.updateFromNeighbourShapes(dust,w,q),3);
    }
    p.getInventory().setItem(1,new ItemStack(Items.GLOW_BERRIES));
    p.inventoryMenu.broadcastChanges();
    p.connection.teleport(17.20,70.04,-7.5,90,20);
    log("pier placed "+p.position());
 }
 void watch(ServerPlayer p,int t){
    var w=p.serverLevel();
    var barrel=(Container)w.getBlockEntity(bed.west());
    log("line "+t+" "+w.getGameTime()+" "+barrel.countItem(Items.BONE_MEAL)+" "+p.getInventory().countItem(Items.GLOW_BERRIES)+" "+w.getBlockState(bed).getValue(BerryBox.CROP)+" "+w.getBlockState(bed.north()).getValue(RedstoneLampBlock.LIT)+" "+w.getBlockState(bed.north().west()).getValue(RedStoneWireBlock.POWER)+" "+w.getBlockState(bed.south(2)).getValue(RedstoneLampBlock.LIT));
 }
}
