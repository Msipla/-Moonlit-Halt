package dev.mispla.wayfarer;

import java.util.Map;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;
import org.valkyrienskies.mod.common.VSGameUtilsKt;

/** Fresh flat test only. Uses the real registered template, stock room order and server motion. */
public final class StockLift extends CargoTrial {
    final SlidePlan room=Whitecap.GARDEN_LIFT;
    Map<BlockPos,Integer> cells;
    volatile Vec3 focus;
    volatile String request;
    String painted;
    void require(boolean valid,String why){if(!valid)throw new IllegalStateException(why);}
    @Override public void onInitializeClient(){
        super.onInitializeClient();
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents.ENTITY_LOAD.register((entity,level)->{
            if(entity instanceof net.minecraft.world.entity.item.ItemEntity item){
                say("drop t="+tick+" at="+item.position()+" "+item.getItem());
                if(item.getItem().is(net.minecraft.world.item.Items.WARPED_DOOR)){
                    for(var frame:Thread.currentThread().getStackTrace()){
                        say("caller "+frame.getClassName()+"."+frame.getMethodName());
                        if(frame.getClassName().endsWith("CargoTrial"))break;
                    }
                }
            }
        });
        ClientTickEvents.END_CLIENT_TICK.register(c->{
            var aim=focus;
            if(aim==null||c.player==null||c.screen!=null||done)return;
            var v=aim.subtract(c.player.getEyePosition());
            c.player.setYRot((float)Math.toDegrees(Math.atan2(-v.x,v.z)));
            c.player.setXRot((float)Math.toDegrees(-Math.atan2(v.y,v.horizontalDistance())));
            String shot=request;
            if(shot!=null&&!shot.equals(painted)){
                painted=shot;
                Screenshot.grab(c.gameDirectory,world+"-"+shot+".png",c.getMainRenderTarget(),m->say(m.getString()));
            }
        });
    }
    void inspect(ServerPlayer p,boolean high){
        var w=p.serverLevel();
        var k=d.getBlockPos();
        require(d.slide.rooms.open(room)==high&&!d.slide.moving(),"state mismatch");
        for(var e:cells.entrySet()){
            var pos=k.offset(room.at(e.getKey(),high));
            require(w.getBlockState(pos)==SlidePlan.material(e.getValue()),"changed cell "+pos);
        }
        for(int z:new int[]{3,9}){
            require(w.getBlockState(k.offset(-6,9,z)).is(Blocks.DARK_PRISMARINE),"fixed");
            var moving=room.at(new BlockPos(-3,9,z),high);
            require(w.getBlockState(k.offset(moving)).is(Blocks.WARPED_PLANKS),"moving");
        }
        say("verified "+tick+" raised="+high+" cells="+cells.size()+" owner="+d.ownedBy(p)+" y="+p.getY());
    }
    void target(ServerPlayer p,double x,double y,double z,boolean player){
        var k=d.getBlockPos();var ship=VSGameUtilsKt.getLoadedShipManagingPos(p.serverLevel(),k);
        var q=ship.getShipToWorld().transformPosition(new Vector3d(k.getX()+x,k.getY()+y,k.getZ()+z));
        if(player)move(p,q.x,q.y,q.z);else focus=new Vec3(q.x,q.y,q.z);
    }
    @Override void test(ServerPlayer p){
        if(stage<5){super.test(p);return;}
        tick++;age++;
        require(tick<960&&age<215&&p.getHealth()==20,"timeout or health");
        if(stage==5){
            if(age!=35)return;
            RoomProbe.observe();
            var model=Whitecap.build().blocks();
            var survey=room.survey(model,false);
            require(survey.error()==null&&survey.cargo().size()==136,"stock survey "+survey.error());
            cells=survey.cargo();
            target(p,4.5,7.04,12.5,true);target(p,0,8.7,6,false);next();return;
        }
        require(Drive.aboard(p)==d&&d.ownedBy(p)&&d.docked(),"not the original owner, ship or berth");
        if(stage==6){
            if(age==16){inspect(p,false);request="low";}
            if(age==40){
                d.slide.rooms.order(d,p,room,Cabins.TOGGLE);
                require(d.slide.moving(),"did not start");next();
            }
        }else if(stage==7||stage==9){
            if(age%6==0)say("slide "+tick+" "+stage+" "+d.slide.moving()+" cargo="+d.slide.cargo().size());
            if(age<25||d.slide.moving())return;
            boolean high=stage==7;
            inspect(p,high);
            target(p,0,high?11.3:8.7,6,false);next();
        }else if(stage==8||stage==10){
            if(age==16)request=stage==8?"raised":"return";
            if(age==41&&stage==8){
                d.slide.rooms.order(d,p,room,Cabins.TOGGLE);
                require(d.slide.moving(),"did not return");next();
            }else if(age==41&&stage==10){
                inspect(p,false);
                check(!d.slide.rooms.open(room)&&p.getHealth()==20,"fresh garden cycle "+tick);done=true;
            }
        }
    }
}
