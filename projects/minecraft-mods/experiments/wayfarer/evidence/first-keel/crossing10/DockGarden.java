package dev.mispla.wayfarer;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Vector3d;
import org.valkyrienskies.mod.common.VSGameUtilsKt;

/** Cross-system test in a disposable copy of the completed .8 voyage. */
public final class DockGarden extends CargoTrial {
    final BlockPos fixed=new BlockPos(3,7,14), cabin=new BlockPos(2,7,8);
    final SlidePlan lift=Whitecap.GARDEN_LIFT;
    BlockState live,ripe;
    static void require(boolean ok,String what){
        if(!ok)throw new IllegalStateException(what);
    }
    @Override void test(ServerPlayer p){
        if(stage<21){super.test(p);return;}
        var w=p.serverLevel();
        var k=d.getBlockPos();
        var f=k.offset(fixed);var c=k.offset(cabin);var top=k.offset(lift.at(cabin,true));
        var a=box(p,quay);var b=box(p,hold);
        var bag=p.getInventory();
        var fruit=Items.SWEET_BERRIES;
        int x=a.countItem(fruit),y=b.countItem(fruit);
        require(++age<=190&&d.docked()&&p.getHealth()==20&&d.ownedBy(p),"stall or loss "+stage);
        require(count(a)==0&&count(b)==7&&bag.countItem(Items.TORCH)==7,"original torches");
        if(stage>21){
            int planted=BerryBox.planted(w.getBlockState(f))?1:0;
            if(BerryBox.planted(w.getBlockState(c)))planted++;
            if(BerryBox.planted(w.getBlockState(top)))planted++;
            if(d.slide.moving()){
                require(d.slide.cargo().containsKey(cabin)
                        &&SlidePlan.material(d.slide.cargo().get(cabin))==live,"plant on slide");
                planted++;
            }
            require(p.getOffhandItem().is(fruit)&&p.getOffhandItem().getCount()==2,"sample");
            int carried=bag.countItem(fruit)-2;
            say("garden "+w.getGameTime()+" "+stage+" "+x+" "+y+" "+carried+" "+planted+" "+d.slide.moving());
            require(x+y+carried+planted==(stage==26?3:2),"berry ledger");
        }
        switch(stage){
        case 21 -> {
            if(age<40)return;
            require(Drive.aboard(p)==d&&a.isEmpty()&&b.getItem(1).isEmpty()
                    &&lens(p,lamp).result==BerthCargo.Result.ENOUGH,"old berth");
            require(w.getBlockState(k.offset(0,6,6)).is(Blocks.OCHRE_FROGLIGHT),"old cabin light");
            require(w.getBlockState(c).getValue(BerryBox.CROP)==BerryBox.Crop.HERBS
                    &&w.getBlockState(f).getValue(BerryBox.CROP)==BerryBox.Crop.HERBS,"empty planters");
            require(bag.getItem(8).isEmpty()&&p.getOffhandItem().getCount()==7
                    &&p.getMainHandItem().is(Shuttle.RULE),"inventory");
            bag.setItem(8,p.getOffhandItem());
            p.setItemInHand(InteractionHand.OFF_HAND,new ItemStack(fruit,2));
            use(p,lamp,true);
            a.setItem(0,new ItemStack(fruit,2));
            next();
        }
        case 22 -> {
            if(age<30||x!=0||y!=2)return;
            require(b.getItem(1).getCount()==2&&Interior.inReach(p,hold),"berry delivery");
            require(p.openMenu(b).isPresent(),"open ship barrel");
            require(p.containerMenu.stillValid(p),"barrel reach");
            p.containerMenu.clicked(1,bag.selected,ClickType.SWAP,p);
            p.closeContainer();
            require(p.getMainHandItem().is(fruit)&&b.getItem(1).is(Shuttle.RULE),"take fruit");
            var ship=VSGameUtilsKt.getLoadedShipManagingPos(w,k);
            var point=ship.getShipToWorld().transformPosition(new Vector3d(k.getX()+4.5,k.getY()+7.04,k.getZ()+12.5));
            move(p,point.x,point.y,point.z);
            next();
        }
        case 23 -> {
            if(age<24)return;
            require(Drive.aboard(p)==d&&Interior.inReach(p,c)&&Interior.inReach(p,f),"reached planters");
            use(p,c,false);
            use(p,f,false);
            live=w.getBlockState(c);
            ripe=w.getBlockState(f).setValue(BerryBox.CROP,BerryBox.Crop.RED);
            require(live.getValue(BerryBox.CROP)==BerryBox.Crop.SWEET
                    &&w.getBlockState(f).getValue(BerryBox.CROP)==BerryBox.Crop.SWEET
                    &&p.getMainHandItem().isEmpty(),"two cuttings");
            d.slide.rooms.order(d,p,lift,Cabins.TOGGLE);
            require(d.slide.moving(),"open garden");
            next();
        }
        case 24 -> {
            if(age==20){
                require(d.slide.moving(),"not lifting");
                say("grow "+w.getMaxLocalRawBrightness(f.above()));
                w.getBlockState(f).tick(w,f,w.random);
                require(w.getBlockState(f)==ripe,"fixed plant ripening");
            }
            if(age<32||d.slide.moving())return;
            require(d.slide.rooms.open(lift)&&w.getBlockState(top)==live
                    &&!BerryBox.planted(w.getBlockState(c))&&w.getBlockState(f)==ripe,"top plant state");
            d.slide.rooms.order(d,p,lift,Cabins.TOGGLE);
            require(d.slide.moving(),"close garden");
            next();
        }
        case 25 -> {
            if(d.slide.moving())return;
            require(!d.slide.rooms.open(lift)&&w.getBlockState(c)==live
                    &&!BerryBox.planted(w.getBlockState(top))&&w.getBlockState(f)==ripe,"home plant state");
            use(p,f,false);
            next();
        }
        case 26 -> {
            // The additional fruit is already in hand. The two cuttings must stay planted.
            if(age<12)return;
            require(p.getMainHandItem().is(fruit)&&bag.countItem(fruit)==3
                    &&w.getBlockState(c)==live&&w.getBlockState(f)==ripe.setValue(BerryBox.CROP,BerryBox.Crop.SWEET),"harvest");
            check(x==0&&y==0&&b.getItem(1).is(Shuttle.RULE)&&Drive.aboard(p)==d,"pier to cabin and harvest");
            done=true;
        }
        }
    }
}
