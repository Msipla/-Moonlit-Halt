package dev.mispla.wayfarer;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import org.valkyrienskies.mod.common.assembly.VSAssemblyEvents;

/** Isolated assembly experiment for LaunchTime only. No ship movement, custom threads or permanent tickets. */
final class YardBatch {
    static Set<? extends BlockPos> source;
    static void install(){
        var events=VSAssemblyEvents.INSTANCE;
        events.getBeforeCopy().on((e,unused)->{
            if(e.getShipAssembledFrom()==null&&LaunchTime.last.equals("move"))source=e.getBlockPositions();
        });
        events.getOnPasteBeforeBlocksAreLoaded().on((e,unused)->{
            var cells=source;
            source=null;
            if(e.getOldShip()!=null||e.getNewShip()==null||cells==null||!e.getLevel().getServer().isSameThread())return;
            var from=e.getCenterPosition().getFirst();
            var to=e.getCenterPosition().getSecond();
            double x=to.x()-from.x(),z=to.z()-from.z();
            if(x!=Math.rint(x)||z!=Math.rint(z))throw new AssertionError("fractional destination");
            var claim=e.getNewShip().getChunkClaim();
            var chunks=new LinkedHashSet<ChunkPos>();
            for(var pos:cells){
                var c=new ChunkPos((pos.getX()+(int)x)>>4,(pos.getZ()+(int)z)>>4);
                if(!claim.contains(c.x,c.z))throw new AssertionError("outside destination");
                chunks.add(c);
            }
            var cache=e.getLevel().getChunkSource();
            for(var c:chunks)cache.addRegionTicket(TicketType.UNKNOWN,c,0,c);
            System.out.println("YARD "+LaunchTime.run+" "+cells.size()+" "+chunks);
        });
    }
}
