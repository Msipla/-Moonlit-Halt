package dev.mispla.wayfarer;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.*;
import org.valkyrienskies.mod.common.VSGameUtilsKt;
import java.util.Locale;
import java.io.PrintWriter;
public class Probe implements ModInitializer {
  @Override public void onInitialize() {
    try {
      var f=new PrintWriter("voyage-"+System.currentTimeMillis()+".csv","UTF-8");
      f.println("tick,shipX,shipY,shipZ,speed,parked,playerX,playerY,playerZ,menu,galleyX,galleyY,galleyZ,input,output,CookTime,BurnTime,draft,lit");
      ServerTickEvents.END_SERVER_TICK.register(server -> {
        for (var p:server.method_3760().method_14571()) {
          var d=Drive.aboard(p); if(d==null)continue;
          var w=p.method_51469(); var b=d.method_11016();
          var ship=VSGameUtilsKt.getLoadedShipManagingPos(w,b); if(ship==null) continue;
          var center=ship.getTransform().getPositionInWorld(); var pos=b.method_10069(1,1,-5);
          if(!(w.method_8321(pos) instanceof class_2609 oven))continue;
          var tag=oven.method_38244();var bs=oven.method_11010().toString();
          f.printf(Locale.ROOT,"%d,%.3f,%.3f,%.3f,%.3f,%b,%.3f,%.3f,%.3f,%s,%d,%d,%d,%d,%d,%d,%d,%b,%b%n",
            w.method_8510(),center.x(),center.y(),center.z(),ship.getVelocity().length(),ship.isStatic(),p.method_23317(),p.method_23318(),p.method_23321(),p.field_7512.getClass().getSimpleName(),pos.method_10263(),pos.method_10264(),pos.method_10260(),oven.method_5438(0).method_7947(),oven.method_5438(2).method_7947(),tag.method_10550("CookTime"),tag.method_10550("BurnTime"),bs.contains("draft=true"),bs.contains("lit=true"));f.flush();
        }
      });
    } catch(Exception ex) {throw new RuntimeException(ex);}
  }
}
