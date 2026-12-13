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
    private static Design plan=Design.ROVER;
    private static java.lang.ref.WeakReference<Player> local=new java.lang.ref.WeakReference<>(null);
    static void update(Player p, BlockPos pos,boolean dry,Design design) {
        plan=design;
        local=new java.lang.ref.WeakReference<>(p);
        keel=dry?pos:null;
        expiry=p.tickCount+8;
    }
    public static boolean dry(Player p,Vec3 eye) {
        if(p instanceof ServerPlayer sp) {
            return Drive.dry(sp);
        }
        if(keel==null || local.get()!=p || p.tickCount>expiry)return false;
        var ship=VSGameUtilsKt.getLoadedShipManagingPos(p.level(),keel);
        if(ship==null)return false;
        var v=ship.getWorldToShip().transformPosition(new Vector3d(eye.x,eye.y,eye.z));
        return plan.inside(v.x-keel.getX()-.5,v.y-keel.getY(),v.z-keel.getZ()-.5);
    }
}
