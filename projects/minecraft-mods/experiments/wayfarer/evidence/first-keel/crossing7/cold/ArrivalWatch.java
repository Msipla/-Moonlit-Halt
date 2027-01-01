package dev.mispla.wayfarer;

import java.lang.reflect.Field;
import java.nio.file.*;
import java.util.Map;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;
import org.valkyrienskies.mod.common.VSGameUtilsKt;
import org.valkyrienskies.mod.common.util.EntityShipCollisionUtils;

/** Read-only observer, never included in Wayfarer. Cold copy of either Whitecap test world. */
public class ArrivalWatch extends CargoTrial {
    static final BlockPos ANCHOR=new BlockPos(-28669952,119,12290048);
    volatile BlockPos floor;
    static final long START=System.nanoTime();
    static final Field ARRIVAL=field(Boarding.class,"arriving");
    static final String HEADER="ns,event,tick,x,y,z,vy,ground,health,ready,ship,chunk,support,crew,retries,shouldDrop,canReturn,staticShip,owner,unloaded,shape\n";
    final StringBuilder server=new StringBuilder(),client=new StringBuilder();
    int round;
    Vec3 feet;
    volatile boolean closing;
    static Field field(Class<?> type,String name){
        try{var f=type.getDeclaredField(name);f.setAccessible(true);return f;}
        catch(ReflectiveOperationException error){throw new IllegalStateException(error);}
    }
    static int retries(ServerPlayer p){
        try{
            Object entry=((Map<?,?>)ARRIVAL.get(null)).get(p);
            return entry==null?-1:field(entry.getClass(),"retries").getInt(entry);
        }catch(ReflectiveOperationException error){throw new IllegalStateException(error);}
    }
    void common(StringBuilder b,String event,net.minecraft.world.entity.player.Player p){
        b.append(System.nanoTime()-START).append(',').append(event).append(',').append(p.tickCount).append(',')
            .append(p.getX()).append(',').append(p.getY()).append(',').append(p.getZ()).append(',')
            .append(p.getDeltaMovement().y).append(',').append(p.onGround()).append(',')
            .append(p.getHealth()).append(',').append(ready).append(',');
    }
    void sample(String phase,ServerPlayer p){
        common(server,phase,p);
        var w=p.serverLevel();
        var h=VSGameUtilsKt.getLoadedShipManagingPos(w,ANCHOR);
        var local=h==null?null:h.getWorldToShip().transformPosition(new Vector3d(feet.x,feet.y,feet.z));
        var base=local==null?null:Boarding.footing(local);
        if(base!=null&&floor==null){
            floor=base;
            say("footing "+base.toShortString());
        }
        boolean blocks=base!=null&&w.hasChunkAt(base);
        boolean supported=blocks&&VSGameUtilsKt.getLoadedShipManagingPos(w,base)==h
                &&Boarding.supported(w.getBlockState(base),w,base,local);
        boolean owner=w.hasChunkAt(ANCHOR)&&w.getBlockEntity(ANCHOR) instanceof Drive motor&&motor.ownedBy(p);
        boolean free=blocks&&w.noCollision(p,p.getBoundingBox().move(feet.subtract(p.position())).move(0,.04,0));
        server.append(h==null?-1:h.getId()).append(',').append(blocks).append(',').append(supported).append(',')
            .append(Drive.aboard(p)!=null).append(',').append(retries(p)).append(',').append(Boarding.dropped(feet,p.position()))
            .append(',').append(free).append(',').append(h!=null&&h.isStatic()).append(',').append(owner)
                .append(',').append(EntityShipCollisionUtils.isCollidingWithUnloadedShips(p))
                .append(',').append(blocks&&!w.getBlockState(base).getCollisionShape(w,base).isEmpty()).append('\n');
    }
    @Override public void onInitializeClient(){
        ServerPlayConnectionEvents.JOIN.register((handler,sender,s)->{
            var p=handler.player;feet=p.position();sample("join",p);
        });
        ServerTickEvents.START_SERVER_TICK.register(s->{
            if(feet!=null&&!closing&&!s.getPlayerList().getPlayers().isEmpty())sample("start",s.getPlayerList().getPlayers().get(0));
        });
        ServerTickEvents.END_SERVER_TICK.register(s->{
            if(feet==null||closing||s.getPlayerList().getPlayers().isEmpty())return;
            var p=s.getPlayerList().getPlayers().get(0);
            sample("end",p);
            if(++round==160){
                closing=true;
                try{Files.writeString(Path.of(world+"-server.csv"),HEADER+server);}
                catch(Exception e){e.printStackTrace();}
                say("final "+p.position()+" aboard="+(Drive.aboard(p)!=null)+" hp="+p.getHealth());
            }
        });
        ClientTickEvents.END_CLIENT_TICK.register(c->{
            if(c.player==null||c.level==null||done)return;
            var p=c.player;
            common(client,"client",p);
            var h=VSGameUtilsKt.getLoadedShipManagingPos(c.level,ANCHOR);
            var base=floor;
            boolean loaded=base!=null&&c.level.hasChunkAt(base);
            boolean support=loaded&&c.level.getBlockState(base).isCollisionShapeFullBlock(c.level,base);
            client.append(h==null?-1:h.getId()).append(',').append(loaded).append(',').append(support).append(",,,,,,,")
                .append(EntityShipCollisionUtils.isCollidingWithUnloadedShips(p)).append(',')
                .append(loaded&&!c.level.getBlockState(base).getCollisionShape(c.level,base).isEmpty()).append('\n');
            if(closing){
                try{Files.writeString(Path.of(world+"-client.csv"),HEADER+client);}
                catch(Exception e){e.printStackTrace();}
                done=true;
            }
        });
        super.onInitializeClient();
    }
    @Override void test(ServerPlayer p){}
}
