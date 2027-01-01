package dev.mispla.wayfarer;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.client.*;
import net.minecraft.core.BlockPos;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.*;
import org.joml.Vector3d;
import org.valkyrienskies.mod.common.VSGameUtilsKt;

public class GearProbe implements ClientModInitializer {
    static final BlockPos desk=new BlockPos(-28669952,119,12290048).offset(-5,2,16);
    volatile int tick;
    void log(String s){System.out.println("BOARD "+tick+" "+s);}
    String slots(Container c){
        var b=new StringBuilder();
        for(int i=0;i<c.getContainerSize();i++){
            ItemStack s=c.getItem(i);
            if(!s.isEmpty())b.append(i+"."+s.getItem()+"="+s.getCount()+"|");
        }
        return b.length()>0?b.toString():"-";
    }
    public void onInitializeClient(){
        ClientTickEvents.END_CLIENT_TICK.register(this::run);
        ServerTickEvents.END_SERVER_TICK.register(s->{
            if(tick<170||s.getPlayerList().getPlayers().isEmpty())return;
            var p=s.getPlayerList().getPlayers().get(0);
            var w=p.serverLevel();
            if(!(w.getBlockEntity(desk) instanceof PatternPress.Bed bed))return;
            log("state "+w.getGameTime()+" "+p.position()+" "+p.onGround()+" "+p.getHealth()+" "+
                p.gameMode.getGameModeForPlayer().getName()+" "+bed.taught()+" "+slots(bed)+" "+
                slots(p.getInventory())+" "+slots((Container)w.getBlockEntity(desk.west())));
        });
    }
    void gaze(Minecraft c,double dx,double dy,double dz){
        var ship=VSGameUtilsKt.getLoadedShipManagingPos(c.level,desk);
        if(ship==null)return;
        var point=ship.getRenderTransform().getShipToWorld().transformPosition(new Vector3d(desk.getX()+dx,desk.getY()+dy,desk.getZ()+dz));
        var origin=c.player.getEyePosition();
        double x=point.x-origin.x,y=point.y-origin.y,z=point.z-origin.z;
        c.player.setYRot((float)Math.toDegrees(-Math.atan2(x,z)));
        c.player.setXRot((float)Math.toDegrees(-Math.atan2(y,Math.hypot(x,z))));
    }
    void tap(Minecraft c){
        if(c.hitResult instanceof BlockHitResult hit&&desk.equals(hit.getBlockPos())&&c.options.keyUse.matchesMouse(1)){
            log("tap "+hit.getDirection()+" "+c.player.getMainHandItem()+" "+hit.getLocation());
            KeyMapping.click(com.mojang.blaze3d.platform.InputConstants.Type.MOUSE.getOrCreate(1));
        }else log("miss "+c.hitResult);
    }
    void shot(Minecraft c,String shot){
        log("photo "+shot+" "+c.getWindow().getGuiScaledWidth()+"x"+c.getWindow().getGuiScaledHeight());
        Screenshot.grab(c.gameDirectory,shot+".png",c.getMainRenderTarget(),m->log(m.getString()));
    }
    void run(Minecraft c){
        if(c.player==null||c.level==null||c.getOverlay()!=null||c.screen!=null)return;
        tick++;
        if(tick==115){
            var s=c.getSingleplayerServer();
            s.execute(()->{
                for(String cmd:new String[]{"gamerule sendCommandFeedback false","tp @a -4.478402 69.930866 -15.940709",
                    "item replace entity @a hotbar.6 with minecraft:iron_nugget 16","item replace entity @a hotbar.7 with minecraft:torch 2"}){
                    s.getCommands().performPrefixedCommand(s.createCommandSourceStack(),cmd);
                }
            });
        }
        if(tick<170)return;
        var inv=c.player.getInventory();
        if(tick<206){
            inv.selected=8;gaze(c,.92,.65,.5);
            c.options.keyShift.setDown(tick<196);
            if(tick==189)tap(c);
        }else if(tick<368){
            int n=tick-206;
            int i=n/18;
            inv.selected=i==4?7:6;
            gaze(c,.77-(i/3)*.27,.251,.23+(i%3)*.27);
            if(n%18==12)tap(c);
            if(n==159)shot(c,"press159");
        }else if(tick<417){
            if(tick==370)org.lwjgl.glfw.GLFW.glfwSetWindowSize(c.getWindow().getWindow(),640,480);
            gaze(c,.23,.251,.77);
            if(tick==405)shot(c,"narrow");
        }else{
            if(tick==417)org.lwjgl.glfw.GLFW.glfwSetWindowSize(c.getWindow().getWindow(),1056,660);
            inv.selected=8;gaze(c,.92,.65,.5);
            if(tick==448)shot(c,"lid");
            if(tick==452)tap(c);
            if(tick==487)shot(c,"ready");
            if(tick==535)c.stop();
        }
    }
}
