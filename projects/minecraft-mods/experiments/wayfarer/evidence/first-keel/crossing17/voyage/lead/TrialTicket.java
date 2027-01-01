package dev.mispla.wayfarer;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;

/** A single known chunk in an expendable copy, to bound the effect of a head start.
 * Never call getChunk, await a future, or retain a forced chunk. Not a gameplay rule. */
final class TrialTicket {
    static final ChunkPos spot=new ChunkPos(-1791872,768129);
    static final TicketType<Long> hint=TicketType.create("wayfarer_observe",Long::compare,6);
    static final boolean prefetch="early".equals(System.getenv("MODE"));
    static int age=-1;
    static void install(){
        ServerPlayConnectionEvents.JOIN.register((handler,sender,s)->{
            if(age>=0||!s.isSingleplayer()||!handler.player.getGameProfile().getName().equals("Mariner")
              ||handler.player.serverLevel()!=s.overworld()||handler.player.position().distanceToSqr(7.53713,69.92,-13.31874)>.01)
                return;
            var w=s.overworld();
            if(w.getGameTime()<10600||w.getGameTime()>10660)return;
            age=0;
            var provider=w.getChunkSource();
            boolean active=provider.hasChunk(spot.x,spot.z);
            long begin=System.nanoTime();
            if(prefetch)provider.addRegionTicket(hint,spot,0,spot.toLong());
            long end=System.nanoTime();
            MarinerProbe.log("lead "+prefetch+" "+w.getGameTime()+" "+active+" "+begin+" "+end);
        });
        ServerTickEvents.END_SERVER_TICK.register(s->{
            if(age<0||age>12)return;
            var w=s.overworld();
            var provider=w.getChunkSource();
            var holder=((dev.mispla.clock.ResidentChunks)(Object)provider).trial$visible(spot.toLong());
            MarinerProbe.log("visible "+age+" "+w.getGameTime()+" "+provider.hasChunk(spot.x,spot.z)+" "+
                (holder==null?"none":holder.getLastAvailableStatus())+" "+System.nanoTime());
            if(++age==10&&prefetch)provider.removeRegionTicket(hint,spot,0,spot.toLong());
        });
    }
}
