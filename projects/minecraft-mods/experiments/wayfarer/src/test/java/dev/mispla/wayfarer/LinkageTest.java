package dev.mispla.wayfarer;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

final class LinkageTest {
    private static final class Shelf extends SimpleContainer implements WorldlyContainer {
        boolean locked;
        Shelf(){super(2);}
        public int[] getSlotsForFace(Direction d){return new int[]{1};}
        public boolean canPlaceItemThroughFace(int i,ItemStack item,Direction face){return !locked&&face==Direction.NORTH;}
        public boolean canTakeItemThroughFace(int i,ItemStack item,Direction face){return false;}
        public int getMaxStackSize(){return 1;}
    }
    private static void require(boolean value,String message){if(!value)throw new AssertionError(message);}
    static void check(){
        for(var face:Direction.Plane.HORIZONTAL){
            var tip=BlockPos.ZERO.relative(face,3);
            require(Linkage.relative(face,tip).equals("机座前方 3 格"),"heading "+face);
            require(Linkage.relative(face,tip.below()).equals("机座前方 3 格下方 1 格"),"under tip");
        }
        require(Linkage.relative(Direction.DOWN,BlockPos.ZERO.below(2)).equals("机座下方 2 格"),"shutter");
        require(Linkage.relative(Direction.UP,BlockPos.ZERO).equals("机座"),"local interlock");
        for(int length=1;length<=6;length++)for(int mask=0;mask<(1<<length);mask++){
            final int open=mask;
            int last=0;
            int[] visits=new int[length+1];
            for(int round=0;round<2*Math.max(1,Integer.bitCount(mask));round++){
                int port=Linkage.nextStop(length,last,n->(open&(1<<(n-1)))!=0);
                require((port==0)==(mask==0),"all bins unavailable");
                if(port!=0)visits[port]++;
                last=port;
            }
            for(int port=1;port<=length;port++)
                require(visits[port]==((mask&(1<<(port-1)))==0?0:2),"skipped or starved port "+port);
        }
        var shelf=new Shelf();
        var book=new ItemStack(Items.BOOK).setHoverName(Component.literal("Night watch"));
        for(var side:Direction.values())if(side!=Direction.NORTH)
            require(!Linkage.deposit(shelf,book,side),"wrong face");
        shelf.locked=true;
        require(!Linkage.deposit(shelf,book,Direction.NORTH)&&shelf.isEmpty(),"locked");
        shelf.locked=false;
        require(Linkage.receiver(shelf,book,Direction.NORTH)==1&&shelf.isEmpty(),"preview does not insert");
        shelf.locked=true;
        require(!Linkage.deposit(shelf,book,Direction.NORTH)&&shelf.isEmpty(),"lost slot while moving");
        shelf.locked=false;
        require(Linkage.deposit(shelf,book,Direction.NORTH),"first insertion");
        require(!Linkage.deposit(shelf,book,Direction.NORTH)&&shelf.getItem(0).isEmpty(),"full");
        require(shelf.countItem(Items.BOOK)==1&&shelf.getItem(1)!=book&&
            ItemStack.isSameItemSameTags(shelf.getItem(1),book),"retain name without sharing stack");
        var bin=new SimpleContainer(1);
        bin.setItem(0,book.copyWithCount(63));
        require(!Linkage.deposit(bin,new ItemStack(Items.BOOK),Direction.UP),"different tag");
        require(!Linkage.deposit(bin,book.copyWithCount(2),Direction.UP),"oversized offer");
        require(Linkage.deposit(bin,book,Direction.UP)&&bin.getItem(0).getCount()==64,"last space");
        require(!Linkage.deposit(bin,book,Direction.UP)&&book.getCount()==1,"retry must not change source");
        System.out.println("Linkage passed: six faces, single-slot lock, exact stack, NBT, duplicate offer");
    }
}
