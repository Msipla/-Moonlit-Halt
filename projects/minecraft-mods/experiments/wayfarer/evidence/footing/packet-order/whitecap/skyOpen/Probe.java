package dev.mispla.wayfarer;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import org.valkyrienskies.mod.common.VSGameUtilsKt;
import org.valkyrienskies.mod.common.util.EntityShipCollisionUtils;
import org.valkyrienskies.mod.common.util.IEntityDraggingInformationProvider;
import org.valkyrienskies.mod.mixinducks.feature.tickets.PlayerKnownShipsDuck;

public final class Probe implements ClientModInitializer {
    public static final BlockPos CORE=new BlockPos(-28669952,119,12290048);
    private static final BlockPos FLOOR=new BlockPos(-28669950,120,12290057);

    private static Drive previous;
    private static int generation;

    public static void observe(Player p,boolean raw,boolean resolved){
        if(p.tickCount>100)return;
        var w=p.level();
        var d=w.hasChunkAt(CORE)&&w.getBlockEntity(CORE) instanceof Drive b?b:null;
        var ship=VSGameUtilsKt.getLoadedShipManagingPos(w,CORE);
        boolean changed=previous!=d;
        if(changed)generation++;
        boolean surface=false;
        if(ship!=null){
            var local=ship.getWorldToShip().transformPosition(new org.joml.Vector3d(p.getX(),p.getY(),p.getZ()));
            var foot=Boarding.footing(local);
            surface=w.hasChunkAt(foot) && VSGameUtilsKt.getLoadedShipManagingPos(w,foot)==ship
                && Boarding.supported(w.getBlockState(foot),w,foot,local);
        }
        System.out.println("CHECK/ epoch,"+System.nanoTime()+","+p.tickCount+","+raw+","+resolved+","+
            (ship==null?-1:ship.getId())+","+generation+","+changed+","+(previous!=null&&previous.isRemoved())+","+
            (d!=null)+","+(d!=null&&d.isRemoved())+","+surface+","+(d!=null&&ship!=null&&d.contains(ship,p)));
        previous=d;
    }

    private static void reload(Player p){
        var w=p.level();
        if(!w.isClientSide || !(w.getBlockEntity(CORE) instanceof Drive old))throw new AssertionError("core");
        var saved=old.saveWithFullMetadata();
        var copy=net.minecraft.world.level.block.entity.BlockEntity.loadStatic(CORE,w.getBlockState(CORE),saved);
        if(!(copy instanceof Drive))throw new AssertionError("copy");
        w.removeBlockEntity(CORE);
        w.setBlockEntity(copy);
        System.out.println("CHECK/ reload "+p.tickCount+" "+old.isRemoved()+" "+(w.getBlockEntity(CORE)==copy));
    }

    // Withhold this client column during part of the jump. No server writes.
    private net.minecraft.world.level.block.state.BlockState board, rug;
    private void floor(net.minecraft.client.Minecraft mc, boolean remove) {
        var w=mc.level;
        var tile=FLOOR.west();
        var mat=tile.above();
        var air=net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
        if(remove){
            board=w.getBlockState(tile);
            rug=w.getBlockState(mat);
            if(board.isAir()||rug.isAir())throw new AssertionError("column");
            w.setBlock(mat,air,18);
            w.setBlock(tile,air,18);
        }else{
            w.setBlock(tile,board,18);
            w.setBlock(mat,rug,18);
        }
        System.out.println("CHECK/ opening "+mc.player.tickCount+" "+remove+" "+
                (w.getBlockState(tile)==(remove?air:board))+" "+(w.getBlockState(mat)==(remove?air:rug)));
    }

    private boolean boot;
    private volatile boolean stop;
    private int ticks;
    public static int walkAt;
    public static final boolean JUMP="1".equals(System.getenv("JUMP"));
    private static String read(Player p){
        var w=p.level();
        boolean core=w.hasChunkAt(CORE),floor=w.hasChunkAt(FLOOR);
        var drive=core && w.getBlockEntity(CORE) instanceof Drive d?d:null;
        var ship=VSGameUtilsKt.getLoadedShipManagingPos(w,CORE);
        var ride=((IEntityDraggingInformationProvider)p).getDraggingInformation();
        var below=floor?w.getBlockState(FLOOR):null;
        boolean held=ship!=null&&drive!=null&&drive.contains(ship,p);
        return (System.nanoTime())+","+w.getGameTime()+","+p.tickCount+","+p.getX()+","+p.getY()+","+p.getZ()+","+
                p.onGround()+","+p.getHealth()+","+p.getDeltaMovement().y+","+ride.getLastShipStoodOn()+","+
                ride.getTicksSinceStoodOnShip()+","+(ship==null?-1:ship.getId())+","+core+","+(drive!=null)+","+
                floor+","+(below==null?"-":below.getBlock().getDescriptionId())+","+
                (below!=null&&!below.getCollisionShape(w,FLOOR).isEmpty())+","+held+","+
                EntityShipCollisionUtils.isCollidingWithUnloadedShips(p);
    }
    public void onInitializeClient(){
        ServerTickEvents.START_SERVER_TICK.register(s ->
            System.out.println("CHECK/ timer,"+System.currentTimeMillis()+","+System.nanoTime()+","+s.overworld().getGameTime()));
        ServerTickEvents.END_SERVER_TICK.register(s->{
            for(var p:s.getPlayerList().getPlayers()){
                var d=Drive.aboard(p);
                System.out.println("CHECK/ server,"+read(p)+","+((PlayerKnownShipsDuck)p).vs_isKnownShip(3)+","+(d!=null)+","+(d!=null&&d.ownedBy(p)));
                if(++ticks>=200||p.getHealth()<20)stop=true;
            }
        });
        ClientTickEvents.END_CLIENT_TICK.register(c->{
            if(!boot&&c.getOverlay()==null&&c.screen instanceof TitleScreen){
                boot=true;
                c.createWorldOpenFlows().loadLevel(c.screen,"Whitecap34");
                return;
            }
            if(c.player!=null&&c.level!=null){
                System.out.println("CHECK/ client,"+read(c.player)+","+Cockpit.ticks+","+Cockpit.pilot);
                System.out.println("CHECK/ phase,"+System.nanoTime()+","+c.player.tickCount+","+c.isPaused()+","+
                        (c.getOverlay()!=null)+","+(c.screen instanceof net.minecraft.client.gui.screens.ReceivingLevelScreen)+","+
                        c.level.hasChunkAt(c.player.blockPosition()));
                if(c.player.tickCount==16 && "1".equals(System.getenv("RELOAD")))reload(c.player);
                if(walkAt==0 && c.player.tickCount>=23 && c.screen==null){
                    walkAt=c.player.tickCount;
                    System.out.println("CHECK/ walk "+c.player.tickCount+" screen="+(c.screen!=null));
                    if(c.screen==null){
                        c.player.setYRot(90);
                        c.player.setXRot(12);
                        c.options.keyUp.setDown(true);
                    }
                }
                if(JUMP && walkAt!=0 && c.player.tickCount==walkAt+1){
                    c.options.keyJump.setDown(true);
                    System.out.println("CHECK/ jump "+c.player.tickCount);
                }
                if(JUMP && walkAt!=0 && c.player.tickCount==walkAt+2)c.options.keyJump.setDown(false);
                if(walkAt!=0 && c.player.tickCount==walkAt+11){
                    c.options.keyUp.setDown(false);
                    System.out.println("CHECK/ stop "+c.player.tickCount);
                }
                if(walkAt!=0 && c.player.tickCount==walkAt+3)floor(c,true);
                if(walkAt!=0 && c.player.tickCount==walkAt+8)floor(c,false);
                if(stop)c.stop();
            }
        });
    }
}
