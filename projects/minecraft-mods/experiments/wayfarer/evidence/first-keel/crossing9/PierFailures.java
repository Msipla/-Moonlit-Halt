package dev.mispla.wayfarer;

import java.util.EnumSet;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Blocks;
import dev.mispla.wayfarer.BerthCargo.Result;

/** Single-use expendable copy of JanSea1, 7 named torches delivered and the original seals. */
public final class PierFailures extends CargoTrial {
    final EnumSet<Result> seen=EnumSet.noneOf(Result.class);
    volatile Result expect;
    volatile boolean shown;
    Result prior;
    int frames;
    @Override public void onInitializeClient(){
        super.onInitializeClient();
        ClientTickEvents.END_CLIENT_TICK.register(c->{
            var key=expect;
            if(key==null||shown||done||c.level==null||c.player==null)return;
            var ship=org.valkyrienskies.mod.common.VSGameUtilsKt.getLoadedShipManagingPos(c.level,lamp);
            if(ship==null)return;
            var q=ship.getShipToWorld().transformPosition(new org.joml.Vector3d(lamp.getX()+.5,lamp.getY()+.5,lamp.getZ()+.5));
            var v=new net.minecraft.world.phys.Vec3(q.x,q.y,q.z).subtract(c.player.getEyePosition());
            c.player.setYRot((float)Math.toDegrees(Math.atan2(-v.x,v.z)));
            c.player.setXRot((float)Math.toDegrees(-Math.atan2(v.y,v.horizontalDistance())));
            if(!(c.level.getBlockEntity(lamp) instanceof BerthLamp.Lens client))return;
            if(client.result!=key||!client.assigned||client.cargo!=null){frames=0;return;}
            if(++frames<6)return;
            frames=0;
            boolean selected=c.hitResult instanceof net.minecraft.world.phys.BlockHitResult hit&&hit.getBlockPos().equals(lamp);
            say("display "+key+" quota="+client.quota+" lamp="+selected+" running="+Cockpit.running+
                    " warning="+(Cockpit.fix==null?"-":Cockpit.fix.warning()));
            if(c.screen==null)net.minecraft.client.Screenshot.grab(c.gameDirectory,world+"-"+key+client.quota+".png",
                c.getMainRenderTarget(),m->say(m.getString()));
            shown=true;
        });
    }
    void waitFor(Result status){
        expect=null;shown=false;next();expect=status;
    }
    @Override void test(ServerPlayer p){
        if(stage<21){super.test(p);return;}
        var w=p.serverLevel();
        var a=box(p,quay);var b=box(p,hold);
        if(++age>130||Drive.aboard(p)!=d||p.getHealth()!=20){check(false,"crew or timeout "+stage);return;}
        var lampState=lens(p,lamp);
        var state=lampState.result;
        if(state!=prior){say("result "+w.getGameTime()+" "+state);prior=state;seen.add(state);}
        int x=a.countItem(Items.BREAD),y=b.countItem(Items.BREAD);
        if(count(a)!=0||count(b)!=7||p.getInventory().countItem(Items.TORCH)!=7
                ||x+y!=(stage<23?0:stage<27?1:2)||stage<26&&y!=0||lampState.saveWithoutMetadata().contains("Delivery")){
            check(false,"ledger or persisted display "+stage);return;
        }
        say("audit "+w.getGameTime()+" "+stage+" "+x+" "+y+" "+state);
        if(stage==21){
            if(age==12)d.input(p,33);
            if(age==14)d.input(p,0);
            if(age<45||state!=Result.ENOUGH)return;
            check(d.docked()&&a.isEmpty()&&b.getItem(0).is(Items.TORCH)&&w.isEmptyBlock(bridge),"cold start");
            if(done)return;
            var old=p.getOffhandItem();
            if(old.getCount()!=7||!p.getInventory().getItem(8).isEmpty()){check(false,"sample slot");return;}
            p.setItemInHand(InteractionHand.OFF_HAND,new ItemStack(Items.BREAD));
            p.getInventory().setItem(8,old);
            p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Shuttle.RULE));
            use(p,lamp,true);waitFor(Result.STOCK);return;
        }
        if(age<24||state!=expect||!shown)return;
        switch(stage){
            case 22 -> {
                if(!w.setBlock(bridge,Blocks.STONE.defaultBlockState(),3)){check(false,"place blocker");return;}
                a.setItem(0,new ItemStack(Items.BREAD));waitFor(Result.BLOCKED);
            }
            case 23 -> {
                for(int i=1;i<b.getContainerSize();i++){
                    if(!b.getItem(i).isEmpty()){check(false,"unexpected stock");return;}
                    b.setItem(i,new ItemStack(Items.COBBLESTONE,64));
                }
                w.removeBlock(bridge,false);waitFor(Result.SPACE);
            }
            case 24 -> {
                if(p.openMenu(a).isEmpty()){check(false,"open barrel");return;}
                waitFor(Result.BARRELS);
            }
            case 25 -> {
                p.closeContainer();
                b.setItem(1,ItemStack.EMPTY);waitFor(Result.ENOUGH);
            }
            case 26 -> {
                check(x==0&&y==1&&seen.contains(Result.MOVED)&&p.getOffhandItem().is(Items.BREAD)
                    &&p.getOffhandItem().getCount()==1,"one after opening");
                if(done)return;
                b.setItem(26,b.removeItemNoUpdate(1));b.setChanged();
                p.getOffhandItem().grow(1);
                use(p,lamp,true);
                a.setItem(0,new ItemStack(Items.BREAD));
                waitFor(Result.ENOUGH);
            }
            case 27 -> {
                check(x==0&&y==2&&p.getOffhandItem().getCount()==2,"second order received");
                check(b.getItem(1).isEmpty()&&b.getItem(26).getCount()==2,"merge first / front "+
                    b.getItem(1).getCount()+" back "+b.getItem(26).getCount());
                done=true;
            }
        }
    }
}
