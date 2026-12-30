package dev.mispla.wayfarer;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Exercise real item/NBT paths with the vanilla horizontal facing property. No game world. */
final class CarouselTest {
    private static void require(boolean v,String label){if(!v)throw new AssertionError("carousel: "+label);}
    private static Carousel.Wheel wheel(Direction side) {
        var state=Blocks.FURNACE.defaultBlockState().setValue(Interior.FRONT,side);
        return new Carousel.Wheel(new BlockPos(-6,70,15),state);
    }
    static void check(){
        var sample=new ItemStack(Items.IRON_PICKAXE).setHoverName(Component.literal("West-Pit"));
        sample.setDamageValue(17);
        int cases=0;
        for(var face:Direction.Plane.HORIZONTAL){
            var a=wheel(face);
            var pos=Vec3.atCenterOf(a.getBlockPos());
            require(a.readyForAssembly()&&a.next()==-1&&a.at(pos)==-1,"empty");
            for(var side:Direction.values()){
                boolean accepts=side==face.getOpposite()||side==Direction.UP;
                require(Linkage.deposit(a,sample,side)==accepts,"feed "+side);
                if(accepts){
                    require(!a.readyForAssembly()&&a.stowed(),"loaded interlock");
                    require(!a.canTakeItemThroughFace(0,sample,side),"locked");
                    require(ItemStack.isSameItemSameTags(a.removeItem(0,1),sample),"item identity");
                }
            }
            a.setItem(2,new ItemStack(Items.APPLE,62));
            require(Linkage.deposit(a,new ItemStack(Items.APPLE),Direction.UP)&&a.getItem(2).getCount()==63
                    &&a.getItem(0).isEmpty(),"top up before occupying another pocket");
            a.setItem(0,sample.copy());
            var original=a.getUpdateTag();
            for(int front=0;front<4;front++){
                var n=original.copy();
                n.putInt("Front",front);
                a.load(n);
                require(a.next()==(front<2?2:0),"round robin skips empty");
                for(var side:Direction.Plane.HORIZONTAL){
                    int physical=a.at(pos.relative(side,.31));
                    require(physical==((front+side.get2DDataValue()-face.get2DDataValue())&3),"hit mapping");
                }
                for(int target=0;target<4;target++){
                    int diff=target-front;
                    if(diff<-1)diff+=4;
                    if(diff>2)diff-=4;
                    int duration=10+Math.abs(diff)*9;
                    for(int t=0;t<=duration;t++){
                        n.putInt("Selection",target);
                        n.putInt("Ticks",t);
                        n.putBoolean("Waiting",t==duration);
                        var b=wheel(face);b.load(n);
                        require(!b.stowed()&&!b.readyForAssembly(),"pending interlock");
                        require(!Linkage.deposit(b,new ItemStack(Items.APPLE),Direction.UP),"don't merge in flight");
                        require(b.waiting()==(t==duration),"exit hold");
                        if(b.waiting())require(b.blockedAt().equals(b.getBlockPos().relative(face)),"blocked side");
                        var c=wheel(face);c.load(b.getUpdateTag());
                        require(ItemStack.isSameItemSameTags(c.getItem(0),sample)&&c.getItem(2).getCount()==63,"reload keeps stock");
                        require(c.index(0)==b.index(0)&&c.push(0)==b.push(0)&&c.waiting()==b.waiting(),"reload keeps motion");
                        var stop=c.getUpdateTag();
                        stop.putBoolean("Stopping",true);
                        c.load(stop);
                        require(!c.waiting()&&c.push(40)==0&&c.index(40)==front+diff,"stop at detent without pushing");
                        cases++;
                    }
                }
            }
        }
        System.out.println("Carousel passed: "+cases+" facing, selection, load and cancellation poses");
    }
}
