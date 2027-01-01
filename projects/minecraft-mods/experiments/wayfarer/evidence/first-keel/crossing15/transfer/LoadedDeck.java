package dev.mispla.wayfarer;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.*;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.AABB;
import org.valkyrienskies.mod.common.VSGameUtilsKt;
import static net.minecraft.world.level.block.Blocks.*;

/** Isolated test fixture. Build a deck with a door reached from above, plus real contents. */
public final class LoadedDeck extends CargoTrial {
    final BlockPos base=new BlockPos(16,112,0);
    final BlockPos[] door={new BlockPos(-1,1,-2),new BlockPos(1,1,-2),new BlockPos(4,1,-2)};
    final Block[] timber={WARPED_DOOR,SPRUCE_DOOR,IRON_DOOR};
    final Block[] cabinets={BARREL,CHEST,FURNACE};
    final Item[] stock={Items.WARPED_DOOR,Items.BREAD,Items.RAW_IRON};
    final int[] amounts={3,17,5};
    int unexpected;
    ItemEntity ashore;
    Assembly.Plan plan;
    void require(boolean ok,String why){if(!ok)throw new IllegalStateException(why);}
    @Override public void onInitializeClient(){
        super.onInitializeClient();
        ServerEntityEvents.ENTITY_LOAD.register((e,w)->{
            if(e instanceof ItemEntity it){
                say("entity t="+tick+" "+it.getItem()+" at "+it.position()+" old="+(it==ashore));
                if(it!=ashore&&!cold)unexpected++;
            }
        });
    }
    void place(ServerLevel w,BlockPos at,Block b){require(w.setBlock(at,b.defaultBlockState(),18),"place "+at);}
    BlockPos bin(int i){return new BlockPos(i*2-2,1,-3);}
    void setUp(ServerPlayer p){
        ServerLevel w=p.serverLevel();
        for(int dx=-2;dx<=2;dx++)for(int z=2;z<=5;z++)place(w,base.offset(dx,-1,z),STONE);
        for(int dx=-2;dx<=2;dx++)for(int z=-4;z<=0;z++)place(w,base.offset(dx,0,z),OAK_PLANKS);
        place(w,base,IRON_BLOCK);
        place(w,base.above(),Wayfarer.HELM);
        place(w,base.west(),Wayfarer.MOTOR);
        place(w,base.offset(2,1,-2),OAK_PLANKS);
        place(w,base.offset(2,2,-2),OAK_PLANKS);
        place(w,base.offset(3,2,-2),OAK_PLANKS);
        place(w,base.offset(4,0,-2),OAK_PLANKS);
        for(int i=0;i<3;i++){
            var b=base.offset(door[i]);
            var lower=timber[i].defaultBlockState().setValue(DoorBlock.OPEN,i==1);
            require(w.setBlock(b,lower,18)&&w.setBlock(b.above(),lower.setValue(DoorBlock.HALF,DoubleBlockHalf.UPPER),18),"door");
            place(w,base.offset(bin(i)),cabinets[i]);
            var chest=(Container)w.getBlockEntity(base.offset(bin(i)));
            chest.setItem(0,new ItemStack(stock[i],amounts[i]).setHoverName(Component.literal("留船 "+i)));
        }
        ashore=new ItemEntity(w,base.getX()-1,112,5,new ItemStack(Items.WARPED_DOOR).setHoverName(Component.literal("岸上原物")));
        ashore.setDeltaMovement(0,0,0);ashore.setNeverPickUp();
        require(w.addFreshEntity(ashore),"old item");
        p.setGameMode(GameType.SURVIVAL);
        p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Shuttle.RULE));
        p.connection.teleport(16.5,112.03,3.5,180,5);
    }
    BlockPos locate(ServerLevel w){
        for(var ship:VSGameUtilsKt.getShipsIntersecting(w,new AABB(base).inflate(6))){
            var b=ship.getShipAABB();
            if(b==null)continue;
            for(var pos:BlockPos.betweenClosed(b.minX(),b.minY(),b.minZ(),b.maxX(),b.maxY(),b.maxZ()))
                if(w.getBlockState(pos).is(Wayfarer.CORE))return pos.immutable();
        }
        throw new IllegalStateException("no ship");
    }
    void verify(ServerPlayer p){
        var w=p.serverLevel();
        var keel=locate(w);
        say("keel "+keel);
        if(!cold)for(var at:plan.blocks().keySet())require(w.getBlockState(at).isAir(),"source "+at);
        for(int i=0;i<3;i++){
            var pos=keel.offset(door[i]);
            var lo=w.getBlockState(pos);var hi=w.getBlockState(pos.above());
            say("door "+i+" "+lo+" "+hi);
            require(lo.is(timber[i])&&hi.is(timber[i])&&lo.getValue(DoorBlock.HALF)==DoubleBlockHalf.LOWER
                &&hi.getValue(DoorBlock.HALF)==DoubleBlockHalf.UPPER&&lo.getValue(DoorBlock.OPEN)==(i==1)
                &&hi.getValue(DoorBlock.OPEN)==(i==1),"changed door "+i);
            var at=keel.offset(bin(i));
            var chest=(Container)w.getBlockEntity(at);
            var stack=chest.getItem(0);
            say("cargo "+i+" "+stack+" "+stack.getHoverName().getString()+" at "+at);
            require(w.getBlockState(at).is(cabinets[i])&&stack.is(stock[i])&&stack.getCount()==amounts[i]
                &&stack.getHoverName().getString().equals("留船 "+i),"stock "+i);
            for(int j=1;j<chest.getContainerSize();j++)require(chest.getItem(j).isEmpty(),"extra "+j);
        }
        require(p.getMainHandItem().is(Shuttle.RULE)&&p.getInventory().countItem(Items.WARPED_DOOR)==0,"hand");
        if(!cold)require(ashore.isAlive()&&ashore.getItem().getCount()==1,"lost old door");
        check(unexpected==0,"source empty and stock intact, unexpected="+unexpected+" cold="+cold);done=true;
    }
    @Override void test(ServerPlayer p){
        var w=p.serverLevel();
        tick++;
        if(cold){if(tick==105)verify(p);return;}
        if(tick==24)setUp(p);
        if(tick==55){
            plan=Assembly.layout(p,base,null);
            var list=new java.util.ArrayList<>(plan.blocks().keySet());
            int first=list.indexOf(base.offset(door[2]).above()),second=list.indexOf(base.offset(door[2]));
            say("plan cells="+list.size()+" upper index="+first+" lower index="+second);
            require(first>=0&&first<second,"not upper first");
            Assembly.inspect(p,base);
        }
        if(tick==81)Assembly.confirm(p);
        if(tick==175)verify(p);
    }
}
