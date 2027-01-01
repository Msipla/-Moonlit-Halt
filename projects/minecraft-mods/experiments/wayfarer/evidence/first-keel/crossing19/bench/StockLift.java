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
    boolean widths;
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
            if(!widths){
                widths=true;
                String hint="舷桥锁定1格 · 确认接岸再走 · 空手点桥座收回";
                for(String stop:new String[]{"","岸边净空不足","桥面有人或物品，请先让开","舷桥超出本船已加载范围"}){
                    String message=hint+(stop.isEmpty()?"":" · "+stop);
                    say("width "+c.font.width(message)+" panel="+Instruments.fit(c.font,message,274));
                }
            }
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
    void bench(ServerPlayer p){
        var w=p.serverLevel();
        var k=d.getBlockPos();
        var machines=new net.minecraft.world.level.block.Block[]{Carousel.BLOCK,PatternPress.BLOCK,Blocks.BARREL};
        var top=new Furnishing[]{Furnishing.HATCH,Furnishing.SCONCE,Furnishing.CLOCK};
        for(int j=0;j<3;j++){
            var pos=k.offset(-4-j,2,16);
            require(w.getBlockState(pos).is(machines[j]),"bad workstation "+pos);
            var tile=w.getBlockEntity(pos);
            require(tile instanceof net.minecraft.world.Container c&&c.isEmpty(),"not empty "+pos);
            var n=tile.saveWithoutMetadata();
            require(!n.contains("Pattern")&&!n.contains("Recipe")&&!n.contains("LootTable")&&!n.contains("Lock"),"seeded station");
            require(w.getBlockState(pos.above()).isAir(),"working space");
            require(w.getBlockState(pos.above(2)).is(top[j].block()),"upper row");
            if(j==1)say("workstation "+tick+" "+w.getBlockState(pos)+" over="+w.getBlockState(pos.above(2)));
        }
    }
    void inspect(ServerPlayer p,boolean high){
        bench(p);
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
    int samplesEvening,samplesMorning;
    // Fixed items on both walls are outside the moving glasshouse. Test actual scheduled ticks.
    void watch(ServerPlayer p){
        var w=p.serverLevel();var k=d.getBlockPos();
        if((stage==7||stage==9)&&age==10){
            require(d.slide.moving(),"no active slide");
            w.setDayTime(stage==7?14500:6000);
            say("sky "+w.getDayTime()+" during "+stage+" t="+tick);
        }
        int slats=0,lights=0;
        for(int x:new int[]{-4,4}){
            for(int z:new int[]{-15,-14})
                if(w.getBlockState(k.offset(x,3,z)).getValue(Furniture.FOLDED))slats++;
            for(int z:new int[]{-16,-13}){
                var s=w.getBlockState(k.offset(x,3,z));
                if(s.is(Furnishing.SCONCE.block())&&s.getValue(Interior.LIGHT)==2)lights++;
            }
        }
        if(age%10==0)say("watch "+tick+" folded="+slats+" lit="+lights+" moving="+d.slide.moving());
        if(stage==6&&age==39)require(slats==4&&lights==0,"daylight");
        if(stage==7&&d.slide.moving()&&slats==0&&lights==2)samplesEvening++;
        if(stage==9&&d.slide.moving()&&slats==4&&lights==0)samplesMorning++;
        if(stage==8&&age==40)require(slats==0&&lights==2&&samplesEvening>0,"night");
        if(stage==10&&age==40){
            say("concurrent night="+samplesEvening+" day="+samplesMorning);
            require(slats==4&&lights==0&&samplesMorning>0,"dawn");
        }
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
        watch(p);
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
                require(!d.slide.rooms.open(room)&&p.getHealth()==20,"garden cycle");
                target(p,-4.48,2.08,14.34,true);target(p,-4.5,3.22,16.48,false);next();
            }
        }else if(stage==11){
            if(age==33){bench(p);request="bench";}
            if(age==71){
                check("bench".equals(painted)&&p.onGround()&&p.getHealth()==20,"fresh garden and empty workshop "+tick);
                done=true;
            }
        }
    }
}
