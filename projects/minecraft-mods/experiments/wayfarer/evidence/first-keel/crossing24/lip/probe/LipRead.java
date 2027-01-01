package dev.mispla.wayfarer;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import org.joml.Vector3d;
import org.valkyrienskies.mod.common.VSGameUtilsKt;

public final class LipRead {
    public static String surface(LocalPlayer p){
        var w=p.level();
        var at=new BlockPos(-28669952,119,12290048);
        if(!w.hasChunkAt(at))return "no_chunk";
        var ship=VSGameUtilsKt.getLoadedShipManagingPos(w,at);
        if(ship==null)return "no_keel";
        var local=ship.getWorldToShip().transformPosition(new Vector3d(p.getX(),p.getY(),p.getZ()));
        var floor=Boarding.footing(local);
        if(!w.hasChunkAt(floor))return "no_floor";
        var state=w.getBlockState(floor);
        boolean aboard=w.getBlockEntity(at) instanceof Drive d && d.contains(ship,p);
        return ship.getId()+" "+state.is(Wayfarer.STEP)+" "+Boarding.supported(state,w,floor,local)+" "+aboard+
               " "+local.x+" "+local.y+" "+local.z+" "+ship.getVelocity().lengthSquared()+" "+ship.getAngularVelocity().lengthSquared();
    }
}
