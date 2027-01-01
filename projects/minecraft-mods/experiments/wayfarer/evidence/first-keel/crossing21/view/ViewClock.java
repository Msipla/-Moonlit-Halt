package dev.mispla.wayfarer;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.lang.management.*;
import java.nio.file.*;
import java.util.*;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;

/** External observer. Sample the render thread, including time between world frames, during world entry. */
final class ViewClock {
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
            Files.write(Path.of(world+"-view.txt"),trace);
            Files.write(Path.of(world+"-render.txt"),stacks);
        }catch(IOException e){throw new UncheckedIOException(e);}
    }
    static void install(){
        if(!cpu.isCurrentThreadCpuTimeSupported()||!cpu.isThreadCpuTimeEnabled())throw new IllegalStateException("CPU time unavailable");
        ClientTickEvents.START_CLIENT_TICK.register(c->{
            if(!done&&threadId!=0)mark("tick",n);
        });
        ClientTickEvents.END_CLIENT_TICK.register(c->{
            if(!done&&threadId!=0)mark("tock",n);
        });
        WorldRenderEvents.START.register(ctx->{
            if(done)return;
            if(++n==1){
                threadId=Thread.currentThread().getId();
                Thread sampler=new Thread(ViewClock::sample,"Wayfarer first frames");
                sampler.setDaemon(true);
                sampler.start();
            }
            mark("world",n);
        });
        WorldRenderEvents.END.register(ctx->{
            if(done||threadId==0)return;
            mark("end",n);
            if(n>=210)done=true;
        });
    }
}
