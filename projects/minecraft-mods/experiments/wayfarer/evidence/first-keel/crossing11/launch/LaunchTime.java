package dev.mispla.wayfarer;
import java.nio.file.*;
import java.lang.management.ManagementFactory;
import java.util.*;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.*;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.*;
import org.valkyrienskies.mod.common.VSGameUtilsKt;

/** Isolated flat water, never an existing play world. Set PORT and optionally BLUEPRINT. */
public final class LaunchTime extends CargoTrial {
    static final java.lang.management.ThreadMXBean bean=ManagementFactory.getThreadMXBean();
    static final long start=FrameClock.base;
    static final StringBuilder stamps=new StringBuilder("run,phase,wall_ns,cpu_ns\n");
    static final int plan=Integer.parseInt(System.getenv().getOrDefault("BLUEPRINT","29"));
    static volatile int run;
    static String last="";
    static volatile long clicked;
    volatile BlockPos spot;
    int used;
    final int[] offsets={0,48,-48};
    final Set<Long> ships=new HashSet<>();
    public static void stamp(String k){
        long now=System.nanoTime()-start, cpu=bean.getCurrentThreadCpuTime();
        last=k;
        stamps.append(run).append(',').append(k).append(',').append(now).append(',').append(cpu).append('\n');
    }
    public static void once(String k){if(!last.equals(k))stamp(k);}
    @Override public void onInitializeClient(){
        super.onInitializeClient();
        FrameClock.watch(this);
        ClientTickEvents.END_CLIENT_TICK.register(mc->{
            var at=spot;
            if(at==null||done||mc.player==null||mc.level==null||mc.screen!=null||used>=run)return;
            var p=mc.player;
            if(!p.getMainHandItem().is(Wayfarer.KIT)||Design.settings(p.getMainHandItem())!=plan)return;
            var v=Vec3.atCenterOf(at).add(0,.5,0).subtract(p.getEyePosition());
            p.setYRot((float)Math.toDegrees(Math.atan2(-v.x,v.z)));
            p.setXRot((float)Math.toDegrees(-Math.atan2(v.y,v.horizontalDistance())));
            if(!(p.pick(4.4,1,false) instanceof BlockHitResult hit)||hit.getType()!=HitResult.Type.BLOCK
                    ||!hit.getBlockPos().equals(at)||hit.getDirection()!=Direction.UP)return;
            used=run;
            clicked=System.nanoTime()-start;
            var r=mc.gameMode.useItemOn(p,InteractionHand.MAIN_HAND,hit);
            say("click "+used+" "+clicked+" "+r);
        });
        ServerTickEvents.END_SERVER_TICK.register(s->{
            if(!done||stamps.length()<40)return;
            try{Files.writeString(Path.of(world+"-stamps.csv"),stamps);}
            catch(Exception e){e.printStackTrace();}
            stamps.setLength(0);
        });
    }
    @Override void test(ServerPlayer p){
        age++;tick++;
        var w=p.serverLevel();
        if(tick>920){check(false,"timeout "+stage+" "+run+" "+last);return;}
        if(stage==0&&age==30){
            for(int x:offsets)for(int i=-3;i<=3;i++)for(int z=0;z<7;z++)
                w.setBlock(new BlockPos(x+i,68,z),Blocks.OAK_PLANKS.defaultBlockState(),3);
            p.setGameMode(GameType.SURVIVAL);
            move(p,.5,69.01,3.2);
            next();return;
        }
        if(stage==1&&age==66){
            run++;last="";clicked=0;
            var kit=new ItemStack(Wayfarer.KIT);
            kit.getOrCreateTag().putInt("Blueprint",plan);
            p.setItemInHand(InteractionHand.MAIN_HAND,kit);
            spot=new BlockPos(offsets[run-1],68,0);
            say("arm "+run+" "+plan+" "+tick+" "+p.position());
            next();return;
        }
        if(stage==2&&last.equals("failed")){check(false,"survey or launch");return;}
        if(stage==2&&last.equals("done")){
            check(p.getMainHandItem().isEmpty()&&clicked!=0,"consumed "+run+" "+tick);
            spot=null;next();return;
        }
        if(stage==3&&age==105){
            int x=offsets[run-1];
            var home=new AABB(x-14,55,-65,x+15,97,0);
            var it=VSGameUtilsKt.getShipsIntersecting(w,home).iterator();
            if(!it.hasNext()){check(false,"missing hull "+run);return;}
            var h=it.next();
            check(!it.hasNext()&&ships.add(h.getId())&&h instanceof org.valkyrienskies.core.api.ships.ServerShip loaded&&loaded.isStatic()&&p.getHealth()==20,
                    "unique hull "+run+" id="+h.getId()+" hp="+p.getHealth());
            if(done)return;
            if(run==offsets.length){say("complete "+ships.size()+" "+tick);done=true;return;}
            move(p,offsets[run]+.5,69.01,3.2);stage=1;age=0;
        }
    }
}
