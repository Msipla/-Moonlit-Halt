package dev.mispla.wayfarer;

import java.nio.file.*;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.*;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import org.joml.Vector3d;
import org.valkyrienskies.mod.common.VSGameUtilsKt;

/** Standalone test mod. Only for fresh, expendable flat sea worlds. */
public class SeaRun extends CargoTrial {
    static final int DIST=Integer.parseInt(System.getenv().getOrDefault("TEST_DISTANCE","208"));
    final BlockPos remote=quay.north(DIST);
    final StringBuilder trace=new StringBuilder("tick,stage,age,id,x,y,z,speedZ,static,moored,bridge,px,py,pz,hp,crew,awning,lantern,deck,sample\n");
    long id;
    int command;
    @Override public void onInitializeClient(){
        super.onInitializeClient();
        FrameClock.watch(this);
        ServerChunkEvents.CHUNK_UNLOAD.register((w,c)->chunk(w,c.getPos(),"unload"));
        ServerChunkEvents.CHUNK_LOAD.register((w,c)->chunk(w,c.getPos(),"load"));
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(s->{
            if(done&&trace.length()>0)try{
                Files.writeString(Path.of(world+"-cargo.csv"),trace);
                trace.setLength(0);
            }catch(Exception e){e.printStackTrace();}
        });
    }
    void port(ServerPlayer p,String name,BlockPos base,BlockPos barrel,int n){
        var w=p.serverLevel();
        var template=w.getServer().getStructureManager().get(Wayfarer.id(name)).orElseThrow();
        var end=base.offset(template.getSize());
        for(int x=base.getX()>>4;x<=(end.getX()>>4);x++)
            for(int z=base.getZ()>>4;z<=(end.getZ()>>4);z++)w.getChunk(x,z);
        boolean ok=template.placeInWorld(w,base,base,new StructurePlaceSettings(),w.getRandom(),Block.UPDATE_CLIENTS);
        check(ok&&lens(p,barrel.north(3))!=null&&box(p,barrel).isEmpty(),name+" empty");
        box(p,barrel).setItem(0,supply(n));
    }
    void chunk(ServerLevel w,net.minecraft.world.level.ChunkPos pos,String event){
        if(done||w!=w.getServer().overworld())return;
        for(var site:new BlockPos[]{quay,remote})
            if(pos.x==site.getX()>>4&&pos.z==site.getZ()>>4)
                say("chunk "+tick+" "+(site==quay?"awning":"lantern")+" "+event);
    }
    int stock(ServerPlayer p,BlockPos pos){
        // Polling Level.getBlockEntity can itself keep the station loaded.
        var chunk=p.serverLevel().getChunkSource().getChunkNow(pos.getX()>>4,pos.getZ()>>4);
        if(chunk==null)return -1;
        var be=chunk.getBlockEntities().get(pos);
        return be instanceof BarrelBlockEntity barrel?count(barrel):-2;
    }
    void target(ServerPlayer p,int n){
        var sample=p.getOffhandItem();
        var reserve=p.getInventory().getItem(8);
        if(sample.isEmpty())p.setItemInHand(InteractionHand.OFF_HAND,reserve.split(n));
        else sample.grow(reserve.split(n-sample.getCount()).getCount());
        use(p,lamp,true);
        check(lens(p,lamp).getUpdateTag().getInt("Quota")==n,"order "+n);
    }
    void pair(ServerPlayer p,BlockPos barrel){
        var shore=barrel.north(3);
        configure(p,shore,barrel);
        use(p,lamp,false);use(p,shore,false);
        check(lens(p,shore).getUpdateTag().getBoolean("Routed"),"route "+shore);
    }
    void gear(ServerPlayer p,int value){
        if(value==command)return;
        say("gear "+value+" at="+tick);command=value;d.input(p,value);
    }
    @Override void test(ServerPlayer p){
        var w=p.serverLevel();
        if(stage==0){
            tick++;
            if(++age==25){
                w.setDefaultSpawnPos(new BlockPos(1200,71,1024),0);
                p.setGameMode(GameType.CREATIVE);
                for(int x=-4;x<=4;x++)for(int z=0;z<=8;z++)
                    w.setBlock(new BlockPos(x,68,z),Blocks.OAK_PLANKS.defaultBlockState(),3);
                port(p,"awning",new BlockPos(12,67,-18),quay,4);
                port(p,"lantern",new BlockPos(12,63,-24-DIST),remote,6);
                move(p,.5,69.04,3.5);next();
            }
            return;
        }
        if(stage<4){super.test(p);return;}
        if(++tick>3000+DIST*12){check(false,"timeout "+stage);return;}
        age++;
        var ship=VSGameUtilsKt.getLoadedShipManagingPos(w,d.getBlockPos());
        if(stage==4){
            if(age>400){check(false,"moor");return;}
            if(d.form()==Hull.Mode.SEA&&d.shift==null&&lens(p,lamp).facing(lens(p,light))){
                id=ship.getId();
                p.setGameMode(GameType.SURVIVAL);
                p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Shuttle.RULE));
                p.getInventory().setItem(8,supply(7));
                move(p,9.2,70.05,-16.3);next();
            }
            return;
        }
        if(ship==null||ship.getId()!=id||d.isRemoved()){check(false,"ship changed");return;}
        var q=ship.getShipToWorld().transformPosition(new Vector3d(hold.getX()+.5,hold.getY()+.5,hold.getZ()+.5));
        int a=stock(p,quay),b=stock(p,remote),c=count(box(p,hold)),s=p.getInventory().countItem(Items.TORCH);
        boolean stop=d.docked()&&ship.isStatic(),on=Drive.aboard(p)==d;
        double distance=-14.5-q.z;
        trace.append(tick+","+stage+","+age+","+id+","+q.x+","+q.y+","+q.z+","+ship.getVelocity().z()+","+
            ship.isStatic()+","+d.docked()+","+d.bridge.length+","+p.getX()+","+p.getY()+","+p.getZ()+","+
            p.getHealth()+","+on+","+a+","+b+","+c+","+s+"\n");
        if(tick%80==0||age==1)say("run "+tick+" stage="+stage+" dist="+distance+" x="+q.x+" stock="+a+"/"+b+"/"+c+" sample="+s+" feet="+p.position());
        if(!p.isAlive()||p.getY()<68||s!=7){check(false,"crew or sample");return;}
        if(age>300&&stage!=9&&stage!=11){check(false,"stuck "+stage);return;}
        if(stage==5&&age==40){
            check(a==4&&c==0&&on&&stop,"idle");
            configure(p,lamp,hold);target(p,2);pair(p,quay);next();return;
        }
        if(stage==6&&age==55){
            check(a==2&&c==2,"first load "+a+"/"+c);
            p.getInventory().selected=7;
            use(p,d.getBlockPos().offset(Whitecap.LANDING),false);next();return;
        }
        if(stage==7&&age==32){
            check(d.bridge.length==2&&!d.bridge.moving(),"gangway locked");
            d.input(p,36);next();return;
        }
        if(stage==8&&age==26){
            check(stop&&Math.abs(distance)<.25,"departure interlocked "+distance);
            d.input(p,38);p.getInventory().selected=0;return;
        }
        if(stage==8&&age>49&&!d.bridge.out()){next();return;}
        if(stage==9||stage==11){
            boolean out=stage==9;
            if(c!=(out?2:5)){check(false,"in transit");return;}
            double gap=(out?DIST:0)-distance;
            if(Math.abs(gap)<.41&&stop){
                check(out?b==6:a==2,"distant station loaded");
                say("landed "+gap+" x="+q.x+" crew="+p.position());
                next();return;
            }
            if(!stop&&command==0)return;
            if(Math.abs(gap)<.49&&!stop||command>0&&Math.signum(command-32)!=Math.signum(gap))
                gear(p,0);
            else gear(p,Math.abs(gap)<6?(gap>0?33:31):(gap>0?36:30));
            return;
        }
        if(stage==10&&age==45){
            check(c==2&&b==6,"unpaired pier waits");
            target(p,5);pair(p,remote);return;
        }
        if(stage==10&&age==115){
            check(b==3&&c==5,"second load "+b+"/"+c);next();return;
        }
        if(stage==12&&age==40){
            check(a==2&&c==5,"old route at quota");
            target(p,7);return;
        }
        if(stage==12&&age==105){
            check(a==0&&c==7&&on&&stop,"old route reused "+a+"/"+c);done=true;
        }
    }
}
