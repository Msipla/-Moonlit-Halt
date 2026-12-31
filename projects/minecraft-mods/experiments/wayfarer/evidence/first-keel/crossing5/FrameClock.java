package dev.mispla.wayfarer;

import java.lang.management.ManagementFactory;
import java.nio.file.*;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;

/** External observer. Singleplayer only. Buffer in memory and flush outside the measured window. */
final class FrameClock {
    static final java.lang.management.ThreadMXBean clock=ManagementFactory.getThreadMXBean();
    static final long base=System.nanoTime();
    static final StringBuilder frames=new StringBuilder(),ticks=new StringBuilder();
    static long cpu(){return clock.isCurrentThreadCpuTimeSupported()&&clock.isThreadCpuTimeEnabled()
        ?clock.getCurrentThreadCpuTime():-1;}
    static void point(StringBuilder out,String event){
        long wall=System.nanoTime()-base,active=cpu();
        out.append(event).append(',').append(wall).append(',').append(active).append('\n');
    }
    static void watch(CargoTrial trial){
        WorldRenderEvents.START.register(w->{if(trial.ready&&!trial.done)point(frames,"render");});
        ServerTickEvents.START_SERVER_TICK.register(s->{if(trial.ready&&!trial.done)point(ticks,"start");});
        ServerTickEvents.END_SERVER_TICK.register(s->{if(trial.ready&&!trial.done)point(ticks,"end");});
        ServerTickEvents.END_SERVER_TICK.register(s->{
            if(trial.done&&frames.length()>0){
                try {
                    Files.writeString(Path.of(trial.world+"-times.csv"),"event,wall_ns,cpu_ns\n"+frames+ticks);
                    frames.setLength(0);
                }catch(Exception e){e.printStackTrace();}
            }
        });
    }
}
