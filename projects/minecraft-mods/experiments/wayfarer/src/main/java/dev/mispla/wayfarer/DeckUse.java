package dev.mispla.wayfarer;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import org.joml.Vector3d;
import org.valkyrienskies.mod.common.VSGameUtilsKt;
import org.valkyrienskies.mod.common.ValkyrienSkiesMod;
import org.valkyrienskies.mod.common.networking.PacketPlayerShipMotion;
import org.valkyrienskies.mod.common.util.EntityLerper;
import org.valkyrienskies.mod.common.util.IEntityDraggingInformationProvider;

/** Companion to the extra position/rotation sent by vanilla useItem, outside LocalPlayer.sendPosition. */
public final class DeckUse {
    private DeckUse() {}

    public static void report(Player player) {
        if (player != Minecraft.getInstance().player || !(player instanceof IEntityDraggingInformationProvider rider)
                || !player.isAlive() || player.isRemoved() || player.isPassenger() || player.isSleeping()
                || player.isSpectator() || player.getAbilities().flying || player.isSwimming() || player.isFallFlying()) return;
        var ride = rider.getDraggingInformation();
        var id = ride.getLastShipStoodOn();
        if (id == null || !ride.isEntityBeingDraggedByAShip()) return;
        var drive = ShiftDisplay.currentDrive();
        if (drive == null || drive.getLevel() != player.level()) return;
        var ship = VSGameUtilsKt.getLoadedShipManagingPos(player.level(), drive.getBlockPos());
        if (ship == null || ship.getId() != id || !drive.contains(ship, player)) return;

        // Same transform and yaw convention as VS 2.4.11's normal movement report.
        var feet = player.getPosition(1);
        var local = ship.getWorldToShip().transformPosition(new Vector3d(feet.x, feet.y, feet.z));
        double yaw = EntityLerper.INSTANCE.yawToShip(ship, player.getViewYRot(1));
        ValkyrienSkiesMod.getVsCore().getSimplePacketNetworking().sendToServer(
                new PacketPlayerShipMotion(id, local.x, local.y, local.z, yaw));
    }
}
