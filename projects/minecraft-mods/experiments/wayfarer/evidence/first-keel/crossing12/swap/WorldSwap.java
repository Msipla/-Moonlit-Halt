package dev.mispla.wayfarer;

import java.lang.reflect.Field;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.ReceivingLevelScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;

/** Destructive fixture on isolated JanSea1 copies only. Never open a real or ordinary survival world. */
public final class WorldSwap extends CargoTrial {
    final BlockPos keel=new BlockPos(-28669952,119,12290048);
    final Field brake;
    volatile int good,absence;
    volatile boolean sawBad,firstSeen;
    LocalPlayer old;
    int wait;
    public WorldSwap(){
        if(world==null||!world.startsWith("ShiftLab"))throw new IllegalArgumentException("separate lab copies only");
        try{brake=Cockpit.class.getDeclaredField("brakeTicks");brake.setAccessible(true);}
        catch(Exception e){throw new AssertionError(e);}
    }
    int brakeTime(){
        try{return brake.getInt(null);}catch(Exception e){throw new AssertionError(e);}
    }
    String state(){
        return " keel="+(Cockpit.keel==null?"none":Cockpit.keel.toShortString())+" pilot="+Cockpit.pilot+" ticks="+Cockpit.ticks+
            " brake="+brakeTime()+" fix="+(Cockpit.fix!=null)+" active="+Cockpit.running+" bridge="+Cockpit.bridge+" patio="+Cockpit.patio;
    }
    @Override public void onInitializeClient(){
        super.onInitializeClient();
        ClientTickEvents.END_CLIENT_TICK.register(c->{
            if(done||c.level==null||c.player==null)return;
            if(c.level.dimension()==Level.OVERWORLD){
                if(!ready)return;
                old=c.player;
                if(keel.equals(Cockpit.keel)&&Cockpit.pilot&&Cockpit.ticks>0&&brakeTime()>0&&Cockpit.fix!=null){
                    if(++good==1)say("aboard"+state());
                }else good=0;
            }else if(c.level.dimension()==Level.NETHER){
                boolean clean=Cockpit.keel==null&&!Cockpit.pilot&&Cockpit.ticks==0&&brakeTime()==0&&Cockpit.fix==null
                    &&!Cockpit.running&&Cockpit.bridge==0&&Cockpit.patio==0;
                if(!firstSeen){
                    firstSeen=true;
                    say("first destination samePlayer="+(c.player==old)+" loading="+(c.screen instanceof ReceivingLevelScreen)+state());
                }
                if(!clean)sawBad=true;
                if(!(c.screen instanceof ReceivingLevelScreen)){
                    int frames=++wait;
                    if(frames<=6||frames%10==0)say("after "+frames+" y="+c.player.getY()+state());
                    if(frames==4)Screenshot.grab(c.gameDirectory,world+"-away.png",c.getMainRenderTarget(),v->say(v.getString()));
                    if(frames>=46)absence=frames;
                }
            }
        });
    }
    @Override void test(ServerPlayer p){
        tick++;
        if(tick>390){check(false,"timeout or cold fall "+p.position()+" good="+good);return;}
        if(stage==0&&tick>=45&&good>=6&&Drive.aboard(p)!=null){
            var dest=p.server.getLevel(Level.NETHER);
            for(int x=-2;x<=2;x++)for(int z=-2;z<=2;z++)
                dest.setBlock(new BlockPos(x,189,z),Blocks.GLASS.defaultBlockState(),3);
            say("platform ready "+tick+" old="+p.position());
            stage=1;good=0;return;
        }
        if(stage==1&&good>=8&&Drive.aboard(p)!=null){
            var dest=p.server.getLevel(Level.NETHER);
            say("transfer "+tick+" "+p.position()+" successive="+good);
            p.teleportTo(dest,.5,190.02,.5,0,12);
            stage=2;
        }
        if(stage==2&&absence>=46){
            check(p.level().dimension()==Level.NETHER&&Math.abs(p.getY()-190)<.01&&p.getHealth()==20&&Drive.aboard(p)==null,
                "landed same hp, no crew "+p.position());
            check(firstSeen&&!sawBad,"no stale helm");
            done=true;
        }
    }
}
