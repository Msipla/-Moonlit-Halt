package dev.mispla.wayfarer;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;
import org.valkyrienskies.mod.common.VSGameUtilsKt;

public final class Cabin {
    private static BlockPos keel;
    private static int expiry;
    private static java.lang.ref.WeakReference<Player> local=new java.lang.ref.WeakReference<>(null);
    static void update(Player p, BlockPos pos,boolean dry) {
        local=new java.lang.ref.WeakReference<>(p);
        keel=dry?pos:null;
        expiry=p.tickCount+8;
    }
    public static boolean dry(Player p,Vec3 eye) {
        if(p instanceof ServerPlayer sp) {
            var drive=Drive.aboard(sp);
            return drive!=null && drive.dry();
        }
        if(keel==null || local.get()!=p || p.tickCount>expiry)return false;
        var ship=VSGameUtilsKt.getLoadedShipManagingPos(p.level(),keel);
        if(ship==null)return false;
        var v=ship.getWorldToShip().transformPosition(new Vector3d(eye.x,eye.y,eye.z));
        return Math.abs(v.x-keel.getX()-.5)<1.55 && Math.abs(v.z-keel.getZ()-.5)<5.55
            && v.y>keel.getY()+.95 && v.y<keel.getY()+4.05;
    }
}
