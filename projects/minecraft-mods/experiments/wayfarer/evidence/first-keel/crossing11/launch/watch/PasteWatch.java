package dev.mispla.wayfarer;

import java.nio.file.Files;
import java.nio.file.Path;
import java.io.IOException;
import java.util.concurrent.locks.LockSupport;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;

/** Independent observer for repeat trials only. Never touch game objects off-thread. */
final class PasteWatch {
    static volatile Thread target;
    static volatile boolean finished;
    static final StringBuilder trace=new StringBuilder("run,wall_ns,state,stack\n");
    static final StringBuilder chunks=new StringBuilder("run,wall_ns,phase,x,z\n");
    static final Thread watch=new Thread(PasteWatch::sample,"launch observer");
    static void begin(){
        ServerChunkEvents.CHUNK_LOAD.register((level,chunk)->{
            if(target!=Thread.currentThread())return;
            var at=chunk.getPos();
            chunks.append(LaunchTime.run).append(',').append(System.nanoTime()-LaunchTime.start)
                .append(',').append(LaunchTime.last).append(',').append(at.x).append(',').append(at.z).append('\n');
        });
        watch.setDaemon(true);
        watch.start();
    }
    static void mark(String phase){
        if(phase.equals("paste"))target=Thread.currentThread();
        if(phase.equals("moved"))target=null;
    }
    static void sample(){
        while(!finished){
            var t=target;
            if(t!=null){
                int run=LaunchTime.run;
                long ns=System.nanoTime()-LaunchTime.start;
                var state=t.getState();
                var stack=t.getStackTrace();
                if(target==t&&LaunchTime.run==run){
                    trace.append(run).append(',').append(ns).append(',').append(state).append(',');
                    for(var el:stack){
                        trace.append(el.getClassName()).append('.').append(el.getMethodName()).append(';');
                        if(el.getClassName().endsWith("ShipAssembler"))break;
                    }
                    trace.append('\n');
                }
            }
            LockSupport.parkNanos(2000000);
        }
    }
    static void save(String world)throws IOException{
        finished=true;
        try{watch.join(1000);}catch(InterruptedException e){Thread.currentThread().interrupt();}
        if(!watch.isAlive())Files.writeString(Path.of(world+"-trace.csv"),trace);
        Files.writeString(Path.of(world+"-chunks.csv"),chunks);
    }
}
