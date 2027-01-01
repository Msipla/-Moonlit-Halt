package dev.mispla.wayfarer;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import org.valkyrienskies.mod.common.networking.PacketPlayerShipMotion;
import org.valkyrienskies.mod.mixinducks.world.entity.PlayerDuck;

public final class ContactTrace {
    public static volatile int stage;
    private static double none=Double.NaN;
    public static void message(ServerPlayer p,String e,PacketPlayerShipMotion m){
        set(p,e,m.getShipID(),m.getY(),m.getZ());
    }
    public static void vanilla(ServerPlayer p,String e,ServerboundMovePlayerPacket m){
        set(p,e,m.getX(none),m.getY(none),m.getZ(none));
    }
    public static void set(ServerPlayer p,String e,double x,double y,double z){
        if(stage==0||!p.server.isSameThread())return;
        var state=(PlayerDuck)p;
        var queue=state.vs_getQueuedPositionUpdate();
        System.out.println("CHECK/ trace,"+System.nanoTime()+","+p.server.getTickCount()+","+e+","+
            p.level().dimension().location()+","+p.getX()+","+p.getY()+","+p.getZ()+","+
            x+","+y+","+z+","+(queue==null?none:queue.x)+","+p.getHealth()+","+p.onGround());
    }
}
