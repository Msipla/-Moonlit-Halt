package dev.mispla.wayfarer;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.phys.AABB;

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
    // Sweep the width and height of a standing player from either staircase to the feed hopper.
    // The template is read directly, so this also catches a misplaced beam or hanging lantern.
    private static void gallery(){
        try(var in=LinkageTest.class.getResourceAsStream("/data/wayfarer/structures/sawmill.nbt")){
            require(in!=null,"missing sawmill");
            var mill=NbtIo.readCompressed(in);
            var palette=mill.getList("palette",Tag.TAG_COMPOUND);
            var lane=new AABB(2.2,4,1.2,7.8,5.8,1.8);
            var opposite=lane.move(6,0,0);
            int floor=0;
            for(var entry:mill.getList("blocks",Tag.TAG_COMPOUND)){
                var block=(CompoundTag)entry;
                var pos=block.getList("pos",Tag.TAG_INT);
                int x=pos.getInt(0),y=pos.getInt(1),z=pos.getInt(2);
                if(x<2||x>14||x==8||z!=1||y<3||y>5)continue;
                var state=NbtUtils.readBlockState(BuiltInRegistries.BLOCK.asLookup(),palette.getCompound(block.getInt("state")));
                var shape=state.getCollisionShape(EmptyBlockGetter.INSTANCE,new BlockPos(x,y,z));
                if(y==3&&Block.isShapeFullBlock(shape))floor++;
                for(var box:shape.toAabbs()){
                    var world=box.move(x,y,z);
                    require(!lane.intersects(world)&&!opposite.intersects(world),"blocked gallery "+state+" "+world);
                }
            }
            require(floor==12,"missing gallery floor");
        }catch(java.io.IOException e){throw new AssertionError(e);}
    }
    static void check(){
        gallery();
        for(var face:Direction.Plane.HORIZONTAL){
            var tip=BlockPos.ZERO.relative(face,3);
            require(Linkage.relative(face,tip).equals("机座前方 3 格"),"heading "+face);
            require(Linkage.relative(face,tip.below()).equals("机座前方 3 格下方 1 格"),"under tip");
        }
        require(Linkage.relative(Direction.DOWN,BlockPos.ZERO.below(2)).equals("机座下方 2 格"),"shutter");
        require(Linkage.relative(Direction.UP,BlockPos.ZERO).equals("机座"),"local interlock");
        for(var mode:Linkage.Signal.values()){
            require(mode.next().next().next()==mode,"mode cycle");
            for(var job:Linkage.Job.values())for(int bits=0;bits<16;bits++){
                boolean power=(bits&1)!=0,rest=(bits&2)!=0,paused=(bits&4)!=0,loaded=(bits&8)!=0;
                var next=mode.target(power,rest,job,paused,loaded);
                if(paused||loaded||job==Linkage.Job.PARK||job==Linkage.Job.SERVE||mode==Linkage.Signal.PULSE)
                    require(next==job,"power interrupts custody or park");
                else{
                    boolean endPose=next==Linkage.Job.OUT?!rest:rest;
                    require(endPose==(mode==Linkage.Signal.RETRACT?!power:power),"signal polarity");
                }
            }
        }
        var routeTag=new CompoundTag();
        require(Shuttle.Route.read(routeTag)==Shuttle.Route.DIRECT,"legacy fixed delivery");
        routeTag.putBoolean("Distribute",true);
        require(Shuttle.Route.read(routeTag)==Shuttle.Route.ROUND,"legacy rotating bins");
        routeTag.putBoolean("Nearest",true);
        require(Shuttle.Route.read(routeTag)==Shuttle.Route.NEAREST,"nearest survives reload");
        routeTag.remove("Distribute");
        require(Shuttle.Route.read(routeTag)==Shuttle.Route.DIRECT,"ignore stray priority flag");
        for(var mode:Shuttle.Route.values()){
            for(var tap:new Shuttle.Route[]{Shuttle.Route.ROUND,Shuttle.Route.NEAREST})
                require(mode.toggle(tap)==(mode==tap?Shuttle.Route.DIRECT:tap),"switch tray route");
        }
        for(int length=1;length<=6;length++)for(int mask=0;mask<(1<<length);mask++){
            final int open=mask;
            for(int cursor=0;cursor<=length;cursor++){
                int first=mask==0?0:1+Integer.numberOfTrailingZeros(mask);
                require(Shuttle.Route.NEAREST.next(length,cursor,n->(open&(1<<(n-1)))!=0)==first,
                        "nearest from every previous stop");
            }
            int last=0;
            int[] visits=new int[length+1];
            for(int round=0;round<2*Math.max(1,Integer.bitCount(mask));round++){
                int port=Shuttle.Route.ROUND.next(length,last,n->(open&(1<<(n-1)))!=0);
                require((port==0)==(mask==0),"all bins unavailable");
                if(port!=0)visits[port]++;
                last=port;
            }
            for(int port=1;port<=length;port++)
                require(visits[port]==((mask&(1<<(port-1)))==0?0:2),"skipped or starved port "+port);
        }
        var cursor=new Shuttle.StrokeClock();
        for(int span=1;span<=6;span++)for(int direction:new int[]{1,-1}){
            int duration=10+9*span,initial=direction>0?0:duration;
            cursor.read(initial,0);
            for(int i=0;i<duration;i++){
                if(i==8)cursor.read(initial,direction);
                double position=initial+direction*(i+.375);
                require(cursor.at(direction,i%2==0?676.375:688.375)==position,"slide jumped at clock correction");
                cursor.tick(direction,duration);
            }
            cursor.read(7,0);
            require(cursor.at(0,300.9)==7,"visual crossed an obstruction");
        }
        for(var face:Direction.values())for(int sixteenths=0;sixteenths<=96;sixteenths++){
            float distance=sixteenths/16f;
            var axis=face.getAxis();
            double total=0;
            for(int i=1;i<=6;i++){
                var gate=Shuttle.Stroke.section(face,true,i,distance);
                require(gate.isEmpty()==(i-1>=distance),"invisible gate collision");
                if(gate.isEmpty())continue;
                var b=gate.bounds();
                total+=b.max(axis)-b.min(axis);
                require(face.getAxisDirection()==Direction.AxisDirection.POSITIVE?b.min(axis)==0:b.max(axis)==1,"gap");
                if(axis.isHorizontal()){
                    var tray=Shuttle.Stroke.section(face,false,i,distance).bounds();
                    require(tray.max(axis)==b.max(axis)&&tray.min(axis)==b.min(axis),"rail exceeds stroke");
                    require(tray.maxY==(distance-i<1?.625:.5),"tray and rail heights");
                }
            }
            require(total==distance,"wrong total support");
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
        // A player freed two early slots. A second ration should leave both free for the torch and tool.
        var barrel=new BarrelBlockEntity(BlockPos.ZERO,Blocks.BARREL.defaultBlockState());
        for(int i=2;i<26;i++)barrel.setItem(i,new ItemStack(Items.COBBLESTONE));
        var bread=new ItemStack(Items.BREAD);
        barrel.setItem(26,bread.copy());
        require(Linkage.receiver(barrel,bread,Direction.UP)==26&&barrel.countItem(Items.BREAD)==1,
                "preview stacks with previous ration");
        require(Linkage.deposit(barrel,bread,Direction.UP)&&barrel.getItem(26).getCount()==2
                &&Linkage.deposit(barrel,new ItemStack(Items.TORCH),Direction.UP)
                &&Linkage.deposit(barrel,new ItemStack(Items.IRON_PICKAXE),Direction.UP),
                "room for a whole kit");
        barrel.setItem(0,ItemStack.EMPTY);
        barrel.setItem(1,book.copyWithCount(64));
        barrel.setItem(2,new ItemStack(Items.BOOK));
        require(Linkage.receiver(barrel,book,Direction.UP)==0,"skip full and differently named stacks");
        barrel.setItem(3,book.copyWithCount(63));
        require(Linkage.receiver(barrel,book,Direction.UP)==3,"find matching name beyond full stack");
        barrel.setItem(3,ItemStack.EMPTY);
        require(Linkage.deposit(barrel,book,Direction.UP)&&barrel.getItem(0).hasCustomHoverName(),
                "recheck destination and fall back to first empty slot");
        // A blocked tray can look several times before moving. Even the preview must leave
        // the player's first opening intact. An arrival rechecks a lock added in transit.
        var sealed=new BarrelBlockEntity(BlockPos.ZERO,Blocks.BARREL.defaultBlockState());
        require(Linkage.receiver(sealed,book,Direction.UP)==0,"open on departure");
        var locked=new CompoundTag();
        locked.putString("Lock","owner");
        sealed.load(locked);
        require(!Linkage.deposit(sealed,book,Direction.UP)&&sealed.isEmpty(),"locked while moving");
        sealed.setLootTable(new ResourceLocation("minecraft","empty"),13);
        var untouched=sealed.saveWithoutMetadata();
        require(untouched.contains("LootTable"),"unopened fixture");
        require(Linkage.receiver(sealed,book,Direction.UP)<0,"locked loot table");
        untouched.remove("Lock");
        sealed.load(untouched);
        require(Linkage.receiver(sealed,book,Direction.UP)<0
                &&!Linkage.deposit(sealed,book,Direction.UP)
                &&sealed.saveWithoutMetadata().equals(untouched),"do not open an unexplored container");
        sealed.setLootTable(null,0); // Model the empty loot table after normal opening.
        require(Linkage.deposit(sealed,book,Direction.UP)&&sealed.getItem(0).getCount()==1,
                "accept after the player opens the container");
        var ordered=new SimpleContainer(2);
        ordered.setItem(1,bread.copy());
        require(Linkage.receiver(ordered,bread,Direction.UP)==0,"preserve other receivers' slot order");
        System.out.println("Linkage passed: six faces, single-slot lock, exact stack, NBT, duplicate offer");
    }
}
