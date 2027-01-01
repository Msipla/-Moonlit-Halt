package dev.mispla.wayfarer;

import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.joml.Vector3d;
import org.valkyrienskies.mod.common.VSGameUtilsKt;
import org.valkyrienskies.mod.common.networking.PacketPlayerShipMotion;
import org.valkyrienskies.mod.common.util.IEntityDraggingInformationProvider;
import org.valkyrienskies.mod.mixinducks.world.entity.PlayerDuck;

public final class ContactTrace {
    private static volatile MarinerProbe probe;
    private static final long start=System.nanoTime();
    private static final StringBuilder server=new StringBuilder("elapsed_ns,world,step,phase,event,moving,ground,health,keel_x,keel_y,keel_z,x,y,z,local_x,local_y,local_z,contact_z,age,same,queued_z,handled,packet_ship_local_z,packet_walk_world_z,target_z,contact_x,contact_y,packet_ship_local_x,packet_ship_local_y,queued_x,queued_y\n");
    private static final StringBuilder client=new StringBuilder("elapsed_ns,world,step,phase,event,ground,first_person,keel_x,keel_y,keel_z,feet_x,feet_y,feet_z,local_x,local_y,local_z,render_keel_z,render_feet_z,camera_x,camera_y,camera_z,camera_local_x,camera_local_y,camera_local_z,partial\n");
    private static int frames;
    static void listen(MarinerProbe run){
        probe=run;
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STOPPED.register(s->finish());
        ServerTickEvents.START_SERVER_TICK.register(s->edge(s,"server_start"));
        ServerTickEvents.START_WORLD_TICK.register(w->{if(w==w.getServer().overworld())edge(w.getServer(),"world_start");});
        ServerTickEvents.END_WORLD_TICK.register(w->{if(w==w.getServer().overworld())edge(w.getServer(),"world_end");});
        ServerTickEvents.END_SERVER_TICK.register(s->edge(s,"server_end"));
        net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.END_CLIENT_TICK.register(c->client(c,false,1));
        WorldRenderEvents.END.register(ctx->client(Minecraft.getInstance(),true,ctx.tickDelta()));
    }
    private static BlockPos pos(){
        var r=probe;
        return r!=null?r.k:null;
    }
    private static void edge(MinecraftServer s,String e){
        if(pos()!=null&&!s.getPlayerList().getPlayers().isEmpty())set(s.getPlayerList().getPlayers().get(0),e,Double.NaN);
    }
    public static void message(ServerPlayer p,String event,PacketPlayerShipMotion motion){
        var k=pos();if(k!=null&&p.server.isSameThread())read(p,event,motion,Double.NaN,Double.NaN);
    }
    public static void vanilla(ServerPlayer p,String event,ServerboundMovePlayerPacket m){
        if(pos()!=null&&p.server.isSameThread())read(p,event,null,m.getZ(Double.NaN),Double.NaN);
    }
    public static void set(ServerPlayer p,String event,double z){
        if(pos()!=null&&p.server.isSameThread())read(p,event,null,Double.NaN,z);
    }
    private static void read(ServerPlayer p,String event,PacketPlayerShipMotion motion,double move,double dest){
        long ns=System.nanoTime()-start;
        var k=pos();if(k==null)return;
        var hull=VSGameUtilsKt.getLoadedShipManagingPos(p.serverLevel(),k);
        if(hull==null)return;
        var ship=hull.getTransform();
        var keel=ship.getShipToWorld().transformPosition(new Vector3d(k.getX()+.5,k.getY()+.5,k.getZ()+.5));
        var local=ship.getWorldToShip().transformPosition(new Vector3d(p.getX(),p.getY(),p.getZ())).sub(k.getX(),k.getY(),k.getZ());
        var drag=((IEntityDraggingInformationProvider)p).getDraggingInformation();
        var stored=drag.getServerRelativePlayerPosition();
        var duck=(PlayerDuck)p;var queue=duck.vs_getQueuedPositionUpdate();
        server.append(ns).append(',').append(p.serverLevel().getGameTime()).append(',').append(probe.tick).append(',').append(probe.stage).append(',').append(event)
              .append(',').append(!hull.isStatic()).append(',').append(p.onGround()).append(',').append(p.getHealth())
              .append(',').append(keel.x).append(',').append(keel.y).append(',').append(keel.z)
              .append(',').append(p.getX()).append(',').append(p.getY()).append(',').append(p.getZ())
              .append(',').append(local.x).append(',').append(local.y).append(',').append(local.z)
              .append(',').append(stored==null?Double.NaN:stored.z()-k.getZ()).append(',').append(drag.getTicksSinceStoodOnShip())
              .append(',').append(java.util.Objects.equals(drag.getLastShipStoodOn(),hull.getId())).append(',').append(queue==null?Double.NaN:queue.z)
              .append(',').append(duck.vs_handledMovePacket()).append(',').append(motion==null?Double.NaN:motion.getZ()-k.getZ()).append(',').append(move).append(',').append(dest)
              .append(',').append(stored==null?Double.NaN:stored.x()-k.getX())
              .append(',').append(stored==null?Double.NaN:stored.y()-k.getY())
              .append(',').append(motion==null?Double.NaN:motion.getX()-k.getX())
              .append(',').append(motion==null?Double.NaN:motion.getY()-k.getY())
              .append(',').append(queue==null?Double.NaN:queue.x)
              .append(',').append(queue==null?Double.NaN:queue.y).append('\n');
    }
    private static void client(Minecraft c,boolean render,float t){
        long ns=System.nanoTime()-start;
        var k=pos();if(k==null||c.level==null||c.player==null)return;
        var hull=VSGameUtilsKt.getLoadedShipManagingPos(c.level,k);if(hull==null)return;
        var ship=hull.getTransform();var view=hull.getRenderTransform();
        var p=c.player;
        var keel=ship.getShipToWorld().transformPosition(new Vector3d(k.getX()+.5,k.getY()+.5,k.getZ()+.5));
        var local=ship.getWorldToShip().transformPosition(new Vector3d(p.getX(),p.getY(),p.getZ())).sub(k.getX(),k.getY(),k.getZ());
        var camera=c.gameRenderer.getMainCamera().getPosition();
        var lens=view.getWorldToShip().transformPosition(new Vector3d(camera.x,camera.y,camera.z)).sub(k.getX(),k.getY(),k.getZ());
        var onScreen=view.getShipToWorld().transformPosition(new Vector3d(k.getX()+.5,k.getY()+.5,k.getZ()+.5));
        var raw=view.getWorldToShip().transformPosition(new Vector3d(p.getX(),p.getY(),p.getZ())).sub(k.getX(),k.getY(),k.getZ());
        client.append(ns).append(',').append(c.level.getGameTime()).append(',').append(probe.tick).append(',').append(probe.stage)
              .append(',').append(render?"render":"step").append(',').append(p.onGround()).append(',').append(c.getCameraEntity()==p&&c.options.getCameraType().isFirstPerson())
              .append(',').append(keel.x).append(',').append(keel.y).append(',').append(keel.z)
              .append(',').append(p.getX()).append(',').append(p.getY()).append(',').append(p.getZ())
              .append(',').append(local.x).append(',').append(local.y).append(',').append(local.z);
        if(render){
            frames++;
            client.append(',').append(onScreen.z).append(',').append(raw.z)
                  .append(',').append(camera.x).append(',').append(camera.y).append(',').append(camera.z)
                  .append(',').append(lens.x).append(',').append(lens.y).append(',').append(lens.z).append(',').append(t);
        }else client.append(",NaN,NaN,NaN,NaN,NaN,NaN,NaN,NaN,NaN");
        client.append('\n');
    }
    static void finish(){
        try{
            Files.writeString(Path.of("contact-server.csv"),server,StandardCharsets.UTF_8);
            Files.writeString(Path.of("contact-client.csv"),client,StandardCharsets.UTF_8);
            System.out.println("CHECK/ observed "+frames+" render samples");
        }catch(Exception ex){throw new RuntimeException(ex);}
    }
}
