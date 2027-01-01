package dev.mispla.wayfarer;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ReceivingLevelScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import org.valkyrienskies.mod.common.VSGameUtilsKt;

/** Passive observation. The character receives no input or server command. */
public final class MarinerProbe implements ClientModInitializer {
    private static final BlockPos KEEL = new BlockPos(-28669952,119,12290048);
    private int ticks, serverTick;
    private boolean boot;
    private static void sample(String tag, int n, Player p, boolean hidden) {
        var ship = VSGameUtilsKt.getLoadedShipManagingPos(p.level(), KEEL);
        String bounds="none";
        if (ship!=null) {
            var box=ship.getWorldAABB();
            bounds=ship.getId()+" "+box.minX()+" "+box.minY()+" "+box.minZ()+" "+box.maxX()+" "+box.maxY()+" "+box.maxZ();
        }
        System.out.println("CHECK/ "+tag+" "+n+" "+p.tickCount+" "+p.getX()+" "+p.getY()+" "+p.getZ()
              +" "+p.getDeltaMovement().y+" "+p.onGround()+" "+p.getAirSupply()+" "+hidden+" "+bounds);
    }
    public void onInitializeClient() {
        ServerTickEvents.END_SERVER_TICK.register(s->{
            if(!s.getPlayerList().getPlayers().isEmpty())sample("server",++serverTick,s.getPlayerList().getPlayers().get(0),false);
        });
        ClientTickEvents.END_CLIENT_TICK.register(this::read);
        net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents.GAME.register(
            (msg,overlay)->System.out.println("CHECK/ notice "+ticks+" "+msg.getString()));
    }
    private void read(Minecraft c) {
        if(!boot&&c.screen instanceof TitleScreen&&c.getOverlay()==null){
            boot=true;
            c.createWorldOpenFlows().loadLevel(c.screen,System.getenv("SCENE"));
            return;
        }
        if(c.player==null||c.level==null)return;
        sample("client",++ticks,c.player,c.getOverlay()!=null||c.screen instanceof ReceivingLevelScreen);
        if(ticks>=225&&c.player.tickCount>=151)c.stop();
    }
}
