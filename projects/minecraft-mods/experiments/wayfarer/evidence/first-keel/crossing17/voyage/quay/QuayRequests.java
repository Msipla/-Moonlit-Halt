package dev.mispla.wayfarer;

import dev.mispla.clock.ResidentChunks;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkStatus;

/** Only the overworld server thread and the shipyard area around Whitecap, early on entry. */
public final class QuayRequests {
    static final Deque<Visit> busy=new ArrayDeque<>();
    static final List<String> events=new ArrayList<>();
    static ServerChunkCache observed;
    static Thread owner;
    static long tick;
    static int calls;
    static boolean recorded;
    static final class Visit {
        int x,z;
        long t0,ready;
        boolean available,visible,load;
        int completed=-1;
        ChunkStatus before,asked;
    }
    static void install(){
        ServerTickEvents.START_SERVER_TICK.register(s->{
            tick=s.overworld().getGameTime();
            if(tick>=10602&&tick<=10660){
                observed=s.overworld().getChunkSource();
                owner=Thread.currentThread();
            }else{
                observed=null;owner=null;
            }
            if(tick>=10800&&!recorded){
                recorded=true;
                if(!busy.isEmpty())throw new IllegalStateException("missing return");
                events.add("calls "+calls);
                try{Files.write(Path.of(System.getenv("SCENE")+"-chunks.txt"),events);}
                catch(IOException e){throw new UncheckedIOException(e);}
            }
        });
    }
    public static boolean watching(Object cache,int x,int z){
        return observed==cache&&Thread.currentThread()==owner&&Math.abs(x+1791872)<8&&Math.abs(z-768128)<8;
    }
    public static void enter(int x,int z,ChunkStatus status,boolean load){
        var v=new Visit();v.x=x;v.z=z;v.asked=status;v.load=load;
        var holder=((ResidentChunks)(Object)observed).trial$visible(ChunkPos.asLong(x,z));
        v.visible=holder!=null;
        if(holder!=null)v.before=holder.getLastAvailableStatus();
        v.available=observed.hasChunk(x,z);
        v.t0=System.nanoTime();
        busy.push(v);calls++;
    }
    public static void future(int x,int z,boolean done){
        var v=busy.peek();
        if(v!=null&&v.x==x&&v.z==z&&v.completed<0){v.ready=System.nanoTime();v.completed=done?1:0;}
    }
    public static void leave(int x,int z,boolean returned){
        long t1=System.nanoTime();
        var v=busy.pop();
        if(v.x!=x||v.z!=z)throw new IllegalStateException("unbalanced request");
        if(v.completed==0||t1-v.t0>=1000000){
            var line=new StringBuilder("get "+tick+" "+x+" "+z+" "+v.asked+" "+v.load+" "+v.visible+" "+v.before+
                " "+v.available+" "+v.t0+" "+v.ready+" "+t1+" "+v.completed+" "+returned+" "+busy.size());
            for(var f:Thread.currentThread().getStackTrace()){
                if(f.getClassName().startsWith("net.minecraft.")||f.getClassName().startsWith("dev.mispla.")
                        ||f.getClassName().contains("valkyrienskies"))line.append(' ').append(f.getClassName()).append('.').append(f.getMethodName());
            }
            events.add(line.toString());
        }
    }
}
