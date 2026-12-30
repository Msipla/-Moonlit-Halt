package dev.mispla.wayfarer;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

final class PatternPressTest {
    private static void check(boolean ok,String why){if(!ok)throw new AssertionError(why);}
    private static PatternPress.Bed bed(){
        return new PatternPress.Bed(BlockPos.ZERO,Blocks.FURNACE.defaultBlockState());
    }
    static void check(){
        for(var face:Direction.Plane.HORIZONTAL)for(int i=0;i<9;i++){
            Vec3 point=Vec3.ZERO.relative(face,(i/3-1)*.283+.03).relative(face.getCounterClockWise(),(i%3-1)*.283);
            check(PatternPress.slot(face,point)==i,"grid orientation "+face+" "+i);
        }
        var original=bed();
        var journal=new ItemStack(Items.WRITTEN_BOOK).setHoverName(Component.literal("Instructions"));
        var pages=new ListTag();pages.add(StringTag.valueOf("unshared"));
        journal.getOrCreateTag().put("pages",pages);
        original.setItem(1,journal);
        check(!original.readyForAssembly(),"occupied input");
        var visible=bed();visible.load(original.getUpdateTag());
        check(visible.getItem(1).getHoverName().getString().equals("Instructions")
                &&!visible.getItem(1).getTag().contains("pages"),"display hides pages");
        var copy=bed();copy.load(original.saveWithoutMetadata());
        check(ItemStack.isSameItemSameTags(copy.getItem(1),journal)&&copy.getItem(1)!=journal,"full disk copy");
        copy.clearContent();
        var stored=copy.saveWithoutMetadata();
        stored.putString("Recipe","minecraft:bread");
        var pattern=new ListTag();
        for(int i=0;i<9;i++)pattern.add(StringTag.valueOf(i>=3&&i<=5?"minecraft:wheat":"minecraft:air"));
        stored.put("Pattern",pattern);
        copy.load(stored);
        check(copy.readyForAssembly()&&copy.taught()&&copy.isEmpty(),"empty remembered bed");
        for(var dir:Direction.values()){
            for(int i=0;i<9;i++)check(copy.canPlaceItemThroughFace(i,new ItemStack(Items.WHEAT),dir)
                    ==(dir!=Direction.DOWN&&i>=3&&i<=5),"port "+dir+" "+i);
        }
        check(!Linkage.deposit(copy,new ItemStack(Items.WHEAT),Direction.DOWN),"output only");
        check(!Linkage.deposit(copy,new ItemStack(Items.POTATO),Direction.UP),"refuse substitute");
        var wheat=new ItemStack(Items.WHEAT);
        for(int i=0;i<3;i++)check(Linkage.deposit(copy,wheat,Direction.EAST),"fill next space");
        check(!Linkage.deposit(copy,wheat,Direction.UP)&&copy.countItem(Items.WHEAT)==3,"never stack inputs");
        stored.putInt("Step",15);copy.load(stored);
        check(!copy.stowed()&&!copy.canPlaceItem(3,wheat),"fingers clear");
        stored.putInt("Step",0);stored.putBoolean("Parked",true);copy.load(stored);
        check(copy.stowed()&&!copy.canPlaceItem(3,wheat),"paused feeder");
        stored.putBoolean("Parked",false);copy.load(stored);
        copy.setItem(9,new ItemStack(Items.STICK,4));copy.setItem(12,new ItemStack(Items.BUCKET));
        check(copy.output()==9&&!copy.canPlaceItem(3,wheat),"result before feed");
        copy.removeItem(9,4);
        check(copy.output()==12&&!copy.canPlaceItem(3,wheat)&&copy.canTakeItemThroughFace(12,copy.getItem(12),Direction.DOWN),
            "remainder before feed");
        check(copy.removeItem(12,1).is(Items.BUCKET)&&copy.readyForAssembly(),"fully drained");
        System.out.println("Press passed: 36 cells, per-face feed, output and remainder, save and display");
    }
}
