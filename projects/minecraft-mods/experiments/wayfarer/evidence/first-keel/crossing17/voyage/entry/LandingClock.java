package dev.mispla.wayfarer;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.lang.management.*;
import java.nio.file.*;
import java.util.*;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;

/** External observer. Sample the integrated server, including time between ticks, during world entry. */
final class LandingClock {
    static final ThreadMXBean cpu=ManagementFactory.getThreadMXBean();
    static final List<String> trace=new ArrayList<>();
    static final List<String> stacks=new ArrayList<>();
    static final String world=System.getenv("SCENE");
    static volatile boolean done;
    static long threadId;
    static int n;

    static void mark(String kind,long game){
        long t=System.nanoTime(),c=cpu.getCurrentThreadCpuTime();
        trace.add(kind+" "+game+" "+t+" "+c);
    }
    static void sample(){
        while(!done){
            long now=System.nanoTime();
            var s=cpu.getThreadInfo(threadId,48);
            long end=System.nanoTime();
            if(s!=null){
                var row=new StringBuilder(now+" "+end+" "+s.getThreadState());
                for(var frame:s.getStackTrace()){
                    row.append(' ').append(frame.getClassName()).append('.').append(frame.getMethodName());
                }
                stacks.add(row.toString());
            }
            try{Thread.sleep(15);}catch(InterruptedException e){Thread.currentThread().interrupt();break;}
        }
        try{
            Files.write(Path.of(world+"-times.txt"),trace);
            Files.write(Path.of(world+"-stacks.txt"),stacks);
        }catch(IOException e){throw new UncheckedIOException(e);}
    }
    static void install(){
        if(!cpu.isCurrentThreadCpuTimeSupported()||!cpu.isThreadCpuTimeEnabled())throw new IllegalStateException("CPU time unavailable");
        ServerTickEvents.START_SERVER_TICK.register(s->{
            if(done)return;
            if(++n==1){
                threadId=Thread.currentThread().getId();
                Thread sampler=new Thread(LandingClock::sample,"Wayfarer arrival observer");
                sampler.setDaemon(true);
                sampler.start();
            }
            mark("start",s.overworld().getGameTime());
        });
        ServerTickEvents.END_SERVER_TICK.register(s->{
            if(done)return;
            mark("end",s.overworld().getGameTime());
            if(n>=180)done=true;
        });
    }
}
