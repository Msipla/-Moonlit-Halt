package dev.mispla.wayfarer;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** Exercise real item/NBT paths with the vanilla horizontal facing property. No game world. */
final class CarouselTest {
    private static void require(boolean v,String label){if(!v)throw new AssertionError("carousel: "+label);}
    private static Carousel.Wheel wheel(Direction side) {
        var state=Blocks.FURNACE.defaultBlockState().setValue(Interior.FRONT,side);
        return new Carousel.Wheel(new BlockPos(-6,70,15),state);
    }
    private static void checkPanel(Direction face) {
        var origin=new BlockPos(11,73,-7);
        var state=Blocks.FURNACE.defaultBlockState().setValue(Interior.FRONT,face);
        var panel=new OrderPanel.Face(origin,state);
        var center=Vec3.atCenterOf(origin).relative(face,-.25);
        var right=switch(face){
            case NORTH -> Direction.WEST;
            case EAST -> Direction.NORTH;
            case SOUTH -> Direction.EAST;
            case WEST -> Direction.SOUTH;
            default -> throw new AssertionError("horizontal only");
        };
        for(int i=0;i<4;i++){
            var point=center.relative(right,(i%2==0?-.21875:.21875)).add(0,i<2?.21875:-.21875,0);
            var local=new BlockHitResult(point,face,origin,false);
            var display=new BlockHitResult(point.add(28669954,-54,-12290046),face,origin,false);
            require(panel.key(local)==i,"panel aim "+face+" "+i);
            require(panel.key(display)==-1&&panel.key(Instruments.blockContact(display,local))==i,"ship-local key");
            require(Instruments.blockContact(local,null)==local,"shore key");
            require(Instruments.blockContact(display,local.withPosition(origin.above()))==display,"other block");
            require(Instruments.blockContact(display,BlockHitResult.miss(point,face,origin))==display,"stale target");
            require(panel.key(new BlockHitResult(point,face.getOpposite(),origin,false))==-1,"back of panel");
            require(panel.key(new BlockHitResult(point,face,origin.above(),false))==-1,"other block");
        }
        require(panel.key(new BlockHitResult(center,face,origin,false))==-1,"panel divider");
        require(panel.key(new BlockHitResult(center.relative(right,.49).add(0,.27,0),face,origin,false))==-1,"panel edge");
        require(!panel.paired()&&panel.readyForAssembly()&&panel.links().isEmpty(),"unwired");
        var n=panel.saveWithoutMetadata();
        require(panel.bearing()==null,"unwired heading");
        for(int sign:new int[]{-1,1}){
            var offset=BlockPos.ZERO.relative(right,sign*3).above(sign*2).relative(face,-sign*4);
            n.putLong("Source",offset.asLong());
            panel.load(n);
            require(panel.bearing().equals(new BlockPos(sign*3,sign*2,sign*4)),"relative bearing "+face+" "+sign);
        }
        n.putLong("Source",BlockPos.ZERO.relative(face,16).asLong());
        panel.load(n);
        require(panel.paired()&&!panel.readyForAssembly()&&panel.links().equals(java.util.List.of(origin.relative(face,16))),"unloaded source");
        require(panel.bellKey()==-1&&panel.signal(true)<0,"old signs ignore power");
        checkBell(panel,state);
        sets(panel,state);
        dispatch(panel,state);
        var relocated=new OrderPanel.Face(origin.above(4),state);
        relocated.load(panel.getUpdateTag());
        require(relocated.links().equals(java.util.List.of(origin.above(4).relative(face,16))),"relative link");
        n.putLong("Source",BlockPos.ZERO.relative(face,16).above().asLong());
        relocated.load(n);
        require(!relocated.paired()&&relocated.links().isEmpty()&&relocated.getUpdateTag().isEmpty(),"out of range");
    }
    private static void dispatch(OrderPanel.Face linked,net.minecraft.world.level.block.state.BlockState state){
        var panel=new OrderPanel.Face(linked.getBlockPos(),state);
        var goods=new net.minecraft.world.item.Item[]{Items.COAL,Items.STICK,Items.TORCH,Items.BREAD};
        var face=linked.facing();
        for(int mask=1;mask<=15;mask++)for(int lead=0;lead<4;lead++){
            panel.load(linked.saveWithoutMetadata());
            for(int i=0;i<4;i++)if((mask&(1<<i))!=0)panel.toggleWatch(i);
            panel.tie(lead);
            panel.load(panel.saveWithoutMetadata());
            boolean tied=panel.watches(lead)&&Integer.bitCount(mask)>1;
            require(panel.batch(lead)==(tied?mask:0)&&panel.batch((lead+1)%4)==0,"only marked start");
            if(!tied)continue;
            var wheel=wheel(face);
            for(int i=0;i<4;i++){
                wheel.setItem(i,new ItemStack(goods[i],2));
                wheel.clip(i);
            }
            int batch=panel.batch(lead);
            require(panel.missingKeys(null)==0&&panel.missingKeys(wheel)==0,"no false restock guide");
            for(int shortMask=1;shortMask<16;shortMask++){
                for(int i=0;i<4;i++)wheel.getItem(i).setCount((shortMask&(1<<i))==0?2:1);
                require(panel.missingKeys(wheel)==(shortMask&mask),"only shortage keys light up");
            }
            for(int i=0;i<4;i++)wheel.getItem(i).setCount(2);
            for(int i=0;i<4;i++)if(panel.watches(i)){
                wheel.getItem(i).shrink(1);
                require(!wheel.pulse(lead,batch)&&wheel.stowed(),"no partial kit even if other dishes full");
                wheel.getItem(i).grow(1);
            }
            panel.teach(lead,false);
            require(panel.signal(true)==lead&&wheel.pulse(lead,batch)&&!wheel.pulse(lead,batch),"one pulse");
            require(panel.signal(true)<0,"power held");
            require(panel.missingKeys(wheel)==0,"no restock guide during a stroke");
            panel.toggleWatch(lead);
            require(panel.batch(lead)==0&&!panel.getUpdateTag().contains("Knot"),"detach knot without rewriting job");
            var box=new net.minecraft.world.SimpleContainer(4);
            int sent=0;
            for(int k=0;k<4;k++){
                int slot=(lead+k)&3;
                if((mask&(1<<slot))==0)continue;
                require(wheel.target()==slot&&!wheel.deliverTo(box),"sequence waits for stroke");
                var saved=wheel.saveWithoutMetadata();
                saved.putInt("Ticks",99);
                var cold=wheel(face);
                cold.load(saved);
                var full=new net.minecraft.world.SimpleContainer(1);
                full.setItem(0,new ItemStack(Items.DIRT,64));
                require(!cold.deliverTo(full)&&cold.available(slot)==1&&cold.target()==slot,"blocked plate remains loaded");
                var cancel=wheel(face);cancel.load(cold.getUpdateTag());
                require(cancel.withdraw(slot)&&!cancel.deliverTo(box)&&!cancel.saveWithoutMetadata().contains("Remaining"),
                        "recall drops only the unfilled request");
                require(cold.deliverTo(box)&&box.getItem(sent++).is(goods[slot])&&cold.available(slot)==0,"one per key");
                wheel=cold;
            }
            require(wheel.stowed()&&sent==Integer.bitCount(mask)&&!wheel.saveWithoutMetadata().contains("Remaining"),
                    "one full kit, no pending keys");
        }
    }
    private static void sets(OrderPanel.Face linked,net.minecraft.world.level.block.state.BlockState state){
        var panel=new OrderPanel.Face(linked.getBlockPos(),state);
        var tray=wheel(linked.facing());
        for(int i=0;i<4;i++)tray.setItem(i,new ItemStack(Items.BREAD,32-i*9));
        require(tray.clip(2),"reserve one ingredient");
        // Independent reference counts, including a clipped slot and stock over 15.
        int[] free={32,23,13,5};
        for(int mask=1;mask<=15;mask++){
            panel.load(linked.getUpdateTag());
            int expected=64;
            for(int i=0;i<4;i++)if((mask&(1<<i))!=0){
                panel.toggleWatch(i);
                expected=Math.min(expected,free[i]);
            }
            panel.load(panel.saveWithoutMetadata());
            require(panel.readable()&&panel.sets(tray)==expected&&panel.stock(tray)==Math.min(15,expected),"complete sets");
            require(panel.signal(true)<0&&panel.stock(null)==0&&tray.stowed(),"read without ordering");
            panel.teach(1,true);
            panel.load(panel.getUpdateTag());
            require(panel.stock(tray)==Math.min(15,expected)&&panel.signal(true)<0,"keep red stud latched");
            for(int i=0;i<4;i++){
                var keep=tray.removeItemNoUpdate(i);
                require((panel.stock(tray)==0)==panel.watches(i),"only watched shortages matter");
                tray.setItem(i,keep);
                if(i==2)require(tray.clip(i),"restore sample");
            }
            for(int i=0;i<4;i++)if(panel.watches(i))panel.toggleWatch(i);
            require(!panel.getUpdateTag().contains("Watched")&&panel.stock(tray)==15,"legacy stock resumes");
            require(panel.signal(false)<0&&panel.signal(true)==1,"red stud still selects one");
        }
        var broken=linked.getUpdateTag();
        broken.putByte("Watched",(byte)17);
        panel.load(broken);
        require(!panel.readable(),"invalid mask");
        broken.putByte("Watched",(byte)5);
        broken.remove("Source");
        panel.load(broken);
        require(!panel.readable()&&panel.getUpdateTag().isEmpty(),"unlinked mask");
    }
    private static void checkBell(OrderPanel.Face original,net.minecraft.world.level.block.state.BlockState state){
        var face=new OrderPanel.Face(original.getBlockPos(),state);
        for(int key=0;key<4;key++)for(int bits=0;bits<128;bits++){
            face.load(original.getUpdateTag());
            boolean last=(bits&1)!=0;
            face.teach(key,last);
            require(face.signal(last)<0,"teaching is silent");
            for(int i=1;i<=6;i++){
                boolean high=(bits&(1<<i))!=0;
                var n=face.saveWithoutMetadata();
                face.load(n);
                require(face.bellKey()==key&&face.signal(high)==(high&&!last?key:-1),"one order per edge");
                require(face.signal(high)<0,"neighbor chatter");
                last=high;
            }
            int other=(key+1)&3;
            face.teach(other,true);
            require(face.bellKey()==other&&face.signal(true)<0,"move mark while powered");
            face.teach(other,true);
            require(face.bellKey()<0&&!face.getUpdateTag().contains("BellKey")&&face.signal(true)<0,"remove mark");
        }
        var tray=wheel(original.facing());
        face.load(original.getUpdateTag());
        for(int i=0;i<4;i++)tray.setItem(i,new ItemStack(Items.BREAD,5));
        require(face.stock(tray)==0&&!face.lit(),"off by default");
        for(int key=0;key<4;key++){
            face.teach(key,false);
            require(face.stock(null)==0,"no signal for a missing wheel");
            for(int count=1;count<=64;count++){
                tray.setItem(key,new ItemStack(Items.BREAD,count));
                require(face.stock(tray)==Math.min(15,count),"raw stock");
                require(tray.clip(key)&&face.stock(tray)==Math.min(15,count-1),"skip the sample");
                require(tray.clip(key),"clear sample");
            }
            tray.removeItemNoUpdate(key);
            require(face.stock(tray)==0&&face.signal(true)==key&&face.lit(),"power independent of inventory");
            require(face.signal(false)<0&&!face.lit(),"power released");
            tray.setItem(key,new ItemStack(Items.BREAD,5));
        }
        var broken=original.getUpdateTag();
        broken.putByte("BellKey",(byte)4);
        face.load(broken);
        require(face.bellKey()<0,"unknown key");
        broken.putByte("BellKey",(byte)2);
        broken.remove("Source");
        face.load(broken);
        require(face.bellKey()<0&&face.getUpdateTag().isEmpty(),"no orphan command");
    }
    private static void blockedOutlet(Direction face){
        var port=BlockPos.ZERO.relative(face);
        require(PocketHint.outletHint(face,null).equals("no_bin"),"no receiver");
        require(PocketHint.outletHint(face,wheel(face)).equals("check_bin"),"do not guess free slots");
        for(var heading:Direction.values())
            require(PocketHint.trayHint(face,heading,false,true).equals(heading==face?"check_bin":"reverse"),"tray alignment "+heading);
        require(PocketHint.trayHint(face,face,true,true).equals("resume_tray"),"parked tray");
        require(PocketHint.trayHint(face,face,false,false).equals("previous"),"tray returning");
        require(PocketHint.cargoLocked(face,face,true,port,port.immutable()),"cargo interlock");
        require(!PocketHint.cargoLocked(face,face,false,port,port),"empty tray");
        require(!PocketHint.cargoLocked(face,face.getOpposite(),true,port,port),"wrong intake");
        require(!PocketHint.cargoLocked(face,face,true,port,port.relative(face)),"obstacle ahead");
        require(!PocketHint.cargoLocked(face,face,true,port,null),"released without emptying");
        var bed=new PatternPress.Bed(port,Blocks.FURNACE.defaultBlockState().setValue(PatternPress.FRONT,face));
        require(PocketHint.outletHint(face,bed).equals("teach"),"untaught bed");
    }
    private static void handLoad(Direction face){
        var w=wheel(face);
        var iron=new ItemStack(Items.IRON_NUGGET);
        var torch=new ItemStack(Items.TORCH,5);
        w.setItem(1,torch);
        require(w.clip(1),"keep the torch");
        var turn=w.getUpdateTag();
        turn.putInt("Front",3);
        w.load(turn);
        require(w.spare(iron,1)==3&&w.spare(iron,-1)==3,"old position and hub suggest the cleared outlet");
        require(w.spare(iron,0)==0&&w.spare(iron,2)==2,"respect hand placement before outlet");
        require(w.spare(ItemStack.EMPTY,-1)<0&&w.spare(new ItemStack(Items.SHEARS),2)<0,"no tool guide replacement");
        var other=torch.copy();
        other.setHoverName(net.minecraft.network.chat.Component.literal("other"));
        require(w.spare(other,0)<0,"do not bypass a sample with unknown tags");
        w.setItem(3,new ItemStack(Items.IRON_PICKAXE));
        require(w.toggleRest(3),"reserved outlet");
        w.removeItem(3,1);
        require(w.spare(iron,3)==0,"absent tool still owns its dish");
        w.setItem(0,new ItemStack(Items.GOLD_NUGGET));
        w.setItem(2,new ItemStack(Items.STICK));
        require(w.spare(iron,-1)<0,"no free dish");
        w.removeItem(0,1);
        require(w.spare(iron,-1)==0&&w.returnToMark(iron)<0&&w.getItem(0).isEmpty()
                &&iron.getCount()==1&&w.available(1)==4,"guidance never makes the hub accept unmarked cargo");
        turn.putInt("Selection",1);w.load(turn);
        require(w.spare(iron,2)<0,"no moving target");
    }
    private static void pressOrders(Direction face) {
        handLoad(face);
        var wheel=wheel(face);
        var pos=wheel.getBlockPos().relative(face);
        var state=Blocks.FURNACE.defaultBlockState().setValue(PatternPress.FRONT,face);
        var bed=new PatternPress.Bed(pos,state);
        wheel.setItem(0,new ItemStack(Items.SUGAR,3));
        wheel.setItem(2,new ItemStack(Items.WHEAT));
        wheel.setItem(3,new ItemStack(Items.EGG,2));
        require(wheel.clip(2)&&wheel.selectFor(bed)==-1,"never feed an untaught bed");
        var pattern=new net.minecraft.nbt.ListTag();
        for(var item:java.util.List.of("wheat","egg","sugar","air","air","air","air","air","air"))
            pattern.add(net.minecraft.nbt.StringTag.valueOf("minecraft:"+item));
        var data=bed.saveWithoutMetadata();
        data.putString("Recipe","test:pastry");
        data.put("Pattern",pattern);
        bed.load(data);
        var part=new ItemStack(Items.WHEAT);
        require(wheel.selectFor(bed)==-1&&wheel.missingAt(bed,part)==0,"a remembered recipe is not permission to order");
        data.putBoolean("Call",true);
        bed.load(data);
        require(wheel.selectFor(bed)==3,"first usable ingredient skips the sample");
        require(Linkage.deposit(wheel,new ItemStack(Items.WHEAT),Direction.UP)&&wheel.selectFor(bed)==2,
                "judge in pattern order, not carousel order");
        for(var front:Direction.Plane.HORIZONTAL){
            var side=new PatternPress.Bed(pos,state.setValue(PatternPress.FRONT,front));
            side.load(data);
            require(wheel.missingAt(side,part)==(front==face.getOpposite()?0:1)
                    &&wheel.missingAt(side,new ItemStack(Items.GOLD_NUGGET))==0,"intake and ingredient");
            require(wheel.selectFor(side)==(front==face.getOpposite()?-1:2),"no intake at output "+front);
        }
        require(Linkage.deposit(bed,new ItemStack(Items.WHEAT),Direction.UP)&&wheel.selectFor(bed)==3,"someone else supplied wheat");
        require(wheel.missingAt(bed,part)==0,"another wheel supplied it");
        require(Linkage.deposit(bed,new ItemStack(Items.EGG),Direction.UP)&&wheel.selectFor(bed)==0,"sugar last");
        require(Linkage.deposit(bed,new ItemStack(Items.SUGAR),Direction.UP)&&wheel.selectFor(bed)==-1,"no empty target");
        data.putBoolean("Parked",true);bed.load(data);
        require(wheel.missingAt(bed,part)==0&&wheel.selectFor(bed)==-1&&PocketHint.outletHint(face,bed).equals("resume_press"),"parked press");
        data.putBoolean("Parked",false);bed.load(data);
        bed.setItem(9,new ItemStack(Items.BREAD));
        require(wheel.missingAt(bed,part)==0&&PocketHint.outletHint(face,bed).equals("take"),"await collection");
        var enough=data.copy();enough.putInt("Minimum",2);enough.putInt("Reading",2);
        bed.load(enough);
        require(wheel.missingAt(bed,part)==0,"quota met");
        bed.load(data);
        require(PocketHint.outletHint(face,bed).equals("check_bin"),"avoid guesses about missing stock");
        var order=wheel.saveWithoutMetadata();
        order.putInt("Selection",2);order.putBoolean("ForPress",true);order.putInt("Ticks",6);
        wheel.load(order);
        require(wheel.selectFor(bed)==-1&&wheel.saveWithoutMetadata().getBoolean("ForPress")
                &&wheel.available(2)==1,"only one pending feed across restart");
        require(wheel.recallKey()<0&&!wheel.withdraw(2),"panel cannot cancel automatic supply");
        order.putInt("Selection",-1);wheel.load(order);
        require(!wheel.saveWithoutMetadata().getBoolean("ForPress"),"idle clears obsolete order");
        require(wheel.recallKey()<0&&!wheel.withdraw(2)&&!wheel.withdraw(-1)&&wheel.stowed(),"never reorder on a late cancellation");
        order.putInt("Selection",2);order.putBoolean("ForPress",false);
        order.putInt("Ticks",28);order.putBoolean("Waiting",true);wheel.load(order);
        require(wheel.recallKey()==2&&wheel.waiting()&&!wheel.withdraw(0)&&wheel.waiting(),"wrong button leaves blocked order alone");
        var shown=wheel(face);
        shown.load(wheel.getUpdateTag());
        require(shown.recallKey()==2,"view points to the only cancellable key");
        require(wheel.withdraw(2)&&!wheel.waiting()&&!wheel.withdraw(2)&&wheel.available(2)==1,"recall only once");
        shown.load(wheel.getUpdateTag());
        require(shown.recallKey()<0,"no stale frame while retracting");
        var cold=wheel(face);cold.load(wheel.saveWithoutMetadata());
        for(int tick=0;tick<40;tick++)cold.animate();
        require(cold.push(0)==0&&!cold.waiting()&&cold.clipped(2)&&cold.countItem(Items.WHEAT)==2,
                "retract without dispensing after restart");
    }
    private static void adjustedClock(Direction face) {
        var w=wheel(face);
        w.setItem(1,new ItemStack(Items.BREAD,4));
        var job=w.saveWithoutMetadata();
        job.putInt("Selection",1);
        job.putLong("Clock",673);
        w.load(job);
        for(int t=0;t<10;t++)w.animate();
        float before=w.index(.08);
        // Consecutive frames in the cafe had world times 683.08 and 673.36.
        job.putLong("Clock",671);
        job.putBoolean("Powered",true);
        job.putInt("Ticks",8);
        w.load(job);
        w.animate();
        float after=w.index(.36);
        require(before>.95&&after>=before&&after<=1&&w.push(.36)==0,"server clock cannot rewind turn");
        for(int t=0;t<4;t++)w.animate();
        float pushed=w.push(.5);
        require(pushed>.49&&pushed<.51,"halfway to outlet");
        job.putBoolean("Stopping",true);
        job.putInt("Ticks",14);
        w.load(job);
        for(int t=0;t<6;t++)w.animate();
        require(w.push(.5)==0&&w.index(.5)==1&&w.getItem(1).getCount()==4,"reverse from displayed pose");
        require(w.saveWithoutMetadata().getInt("Ticks")==14,"display never advances authoritative time");
    }
    private static void toolRest(Direction face){
        var w=wheel(face);
        var a=new ItemStack(Items.IRON_PICKAXE).setHoverName(Component.literal("Wind"));
        var b=new ItemStack(Items.IRON_PICKAXE).setHoverName(Component.literal("Wave"));
        b.enchant(Enchantments.UNBREAKING,2);
        b.getOrCreateTag().putString("Note","do not copy");
        w.setItem(0,a);w.setItem(2,b);
        require(!w.toggleRest(1)&&w.toggleRest(2)&&w.toggleRest(0),"mark actual tools");
        require(w.available(2)==1&&w.next()==2&&!w.clipped(2),"rest never holds the last tool");
        var b1=w.removeItem(2,1);var a1=w.removeItemNoUpdate(0);
        require(w.isEmpty()&&w.readyForAssembly()&&w.next()==-1&&!w.pulse(0),"rest is not an item");
        var saved=w.saveWithoutMetadata();
        require(saved.getCompound("ToolRest2").getAllKeys().equals(java.util.Set.of("Type","Name"))
                &&!saved.toString().contains("do not copy"),"only the label survives checkout");
        var cold=wheel(face);
        cold.load(saved);
        require(!cold.canPlaceItem(0,b1)&&!cold.canPlaceItem(2,a1)&&cold.canPlaceItem(1,new ItemStack(Items.BREAD)),
                "honour different names, keep free places");
        require(!cold.canPlaceItem(0,new ItemStack(Items.STONE_PICKAXE).setHoverName(Component.literal("Wind")))
                &&!cold.canPlaceItem(0,new ItemStack(Items.IRON_PICKAXE)),"type and inscription must match");
        b1.setDamageValue(7);a1.setDamageValue(19);
        require(!Linkage.deposit(cold,b1,face)&&Linkage.deposit(cold,b1,face.getOpposite())
                &&cold.getItem(1).isEmpty()&&ItemStack.isSameItemSameTags(cold.getItem(2),b1),"worn tool goes home");
        require(!Linkage.deposit(cold,b1,Direction.UP)&&Linkage.deposit(cold,a1,Direction.UP)
                &&ItemStack.isSameItemSameTags(cold.getItem(0),a1),"no automatic spill into a spare slot");
        var view=wheel(face);
        view.load(cold.getUpdateTag());
        require(view.rest(2).equals(cold.rest(2))&&!view.getItem(2).getTag().contains("Note"),"public view");
        var moving=cold.saveWithoutMetadata();
        moving.putInt("Selection",0);
        cold.load(moving);
        require(!cold.stowed()&&!cold.toggleRest(2),"no edits in motion");
        view.removeItem(0,1);
        require(view.toggleRest(0)&&view.canPlaceItem(0,new ItemStack(Items.BREAD)),"free while empty");
        view.setItem(2,new ItemStack(Items.POTION));
        require(view.rest(2)==null&&!view.toggleRest(2),"no rest for non-tools");
        view.setItem(1,new ItemStack(Items.IRON_AXE));
        require(view.toggleRest(1)&&view.rest(1).name()==null,"unnamed tool");
        view.setItem(3,new ItemStack(Items.IRON_AXE).setHoverName(Component.literal("x".repeat(97))));
        require(!view.toggleRest(3),"never truncate different names into one key");
        view.clearContent();
        require(view.rest(1)==null&&!view.getUpdateTag().contains("ToolRest1"),"cleared");
        saved.getCompound("ToolRest0").putString("Type","minecraft:air");
        saved.getCompound("ToolRest2").putInt("Name",6);
        view.load(saved);
        require(view.rest(0)==null&&view.rest(2)==null,"ignore broken labels");
        view.load(wheel(face).saveWithoutMetadata());
        require(view.rest(2)==null&&view.isEmpty(),"old save");
    }
    private static void hub(Direction face){
        var w=wheel(face);
        var pick=new ItemStack(Items.IRON_PICKAXE).setHoverName(Component.literal("Salt"));
        var stock=new ItemStack(Items.TORCH,5);
        require(w.returnToMark(stock)<0&&stock.getCount()==5,"no automatic choice on a blank wheel");
        w.setItem(1,stock.copyWithCount(62));
        w.setItem(3,pick.copy());
        require(w.toggleRest(3)&&w.clip(1),"two different marks");
        var tool=w.removeItem(3,1);
        tool.setDamageValue(14);
        tool.enchant(Enchantments.UNBREAKING,2);
        tool.getOrCreateTag().putInt("Private",77);
        var expected=tool.copy();
        var saved=w.saveWithoutMetadata();
        saved.putInt("Front",2);
        w.load(saved);
        var wrong=pick.copy().setHoverName(Component.literal("Sugar"));
        var special=stock.copy();
        special.getOrCreateTag().putInt("Private",55);
        require(w.toolGuide(wrong)==3&&w.returnMiss(wrong).equals("tool_name")&&w.toolGuide(tool)==3,
                "single named rest can be found even with a different inscription");
        require(w.returnMiss(special).equals("sample_variant")&&
                w.returnMiss(new ItemStack(Items.SHEARS)).equals("no_room"),"private tag vs unmarked item");
        require(w.returnToMark(wrong)<0&&w.returnToMark(special)<0&&w.returnToMark(ItemStack.EMPTY)<0
                &&wrong.getCount()==1&&special.getCount()==5&&w.saveWithoutMetadata().equals(saved),
                "wrong name and hidden tag both stay in hand with open intake");
        require(w.returnToMark(stock)==1&&stock.getCount()==3&&w.clipped(1)&&w.available(1)==63,
                "one dish takes only what fits");
        require(w.returnToMark(stock)<0&&stock.getCount()==3&&w.getItem(0).isEmpty(),"no overflow into spare");
        require(w.returnMiss(stock).equals("sample_full"),"full sample, no spill");
        require(w.toggleFilter()&&w.pulse(1)&&w.returnToMark(tool)<0&&tool.getCount()==1,"busy return stays in hand");
        saved=w.saveWithoutMetadata();
        saved.putInt("Ticks",99);
        w.load(saved);
        require(w.deliverTo(new net.minecraft.world.SimpleContainer(1))&&w.returnToMark(tool)==3
                &&tool.isEmpty()&&ItemStack.isSameItemSameTags(w.getItem(3),expected),"post-turn return keeps real tool");
        require(w.returnToMark(pick)<0&&!pick.isEmpty()&&w.getItem(2).isEmpty()&&
                w.returnMiss(pick).equals("tool_taken"),"occupied rest refuses another tool");
        var cold=wheel(face);
        cold.load(w.saveWithoutMetadata());
        require(cold.filtered()&&cold.front()==1&&cold.receipt()==-1&&cold.rest(3).fits(expected)
                &&ItemStack.isSameItemSameTags(cold.getItem(3),expected),"reload saves item, never a receipt light");
    }
    private static void toolGuide(Direction face){
        var w=wheel(face);
        var shears=new ItemStack(Items.SHEARS).setHoverName(Component.literal("Cloth"));
        var other=shears.copy().setHoverName(Component.literal("Vines"));
        for(int i:new int[]{0,1,3}){
            w.setItem(i,(i==1?other:shears).copy());
            require(w.toggleRest(i),"set up named rests");
        }
        w.removeItem(3,1);
        var miss=shears.copy().setHoverName(Component.literal("Wool"));
        var before=w.saveWithoutMetadata();
        require(w.toolGuide(miss)==Carousel.Wheel.AMBIGUOUS&&w.returnToMark(miss)<0&&
                w.returnMiss(miss).equals("tool_name")&&w.toolGuide(ItemStack.EMPTY)<0,
                "no arbitrary rest when names differ");
        require(w.toolGuide(other)==1&&w.toolGuide(shears)==3&&w.saveWithoutMetadata().equals(before),
                "free exact rest wins over occupied, preview has no effects");
        shears.setDamageValue(58);
        require(w.returnToMark(shears)==3&&w.getItem(3).getDamageValue()==58,"guide matches actual handoff");
        w.removeItem(3,1);
        require(w.toggleRest(3)&&w.toolGuide(miss)==Carousel.Wheel.AMBIGUOUS,"remove only one rest");
        require(w.toggleRest(1)&&w.toolGuide(miss)==0,"no stale guide");
    }

    private static void sorting(Direction face) {
        var wheel=wheel(face);
        var coal=new ItemStack(Items.COAL);
        var stick=new ItemStack(Items.STICK);
        require(!wheel.filtered()&&!wheel.toggleFilter(),"first mark teaches the filter");
        wheel.setItem(2,coal.copy());
        wheel.setItem(1,stick.copy());
        require(wheel.clip(2)&&wheel.toggleFilter(),"marked intake");
        var named=coal.copy().setHoverName(Component.literal("Other depot"));
        for(var side:Direction.values()){
            require((Linkage.receiver(wheel,coal,side)==2)==(side==Direction.UP||side==face.getOpposite()),
                    "only rear or top routes into the sample");
            require(!Linkage.deposit(wheel,named,side)&&!Linkage.deposit(wheel,stick,side),
                    "distinct name and unmarked partial stack stay out");
        }
        var other=wheel(face);
        other.load(wheel.getUpdateTag());
        require(other.filtered()&&other.hasMarks(),"blue ring");
        other.load(wheel.saveWithoutMetadata());
        require(other.filtered()&&Linkage.deposit(other,coal,Direction.UP)&&other.available(2)==1,"cold sort");
        var moving=other.saveWithoutMetadata();moving.putInt("Selection",2);other.load(moving);
        require(!other.toggleFilter()&&other.filtered(),"no mode change under load");
        wheel.removeItem(2,1);
        other.load(wheel.saveWithoutMetadata());
        require(other.filtered()&&!other.hasMarks()&&!Linkage.deposit(other,coal,Direction.UP),
                "last sample removed shuts the port");
        var pick=new ItemStack(Items.IRON_PICKAXE);
        other.setItem(3,pick.copy());
        require(other.toggleRest(3)&&other.hasMarks(),"teach a tool in closed mode");
        other.removeItem(3,1);
        pick.setDamageValue(2);
        require(Linkage.deposit(other,pick,Direction.UP)&&other.getItem(3).getDamageValue()==2,
                "used tool returns to its empty rest");
        require(other.toggleFilter()&&!other.filtered()&&other.rest(3)!=null
                &&Linkage.deposit(other,stick,Direction.UP),"reopen without erasing marks");
        wheel.load(other.saveWithoutMetadata());
        require(!wheel.filtered()&&!wheel.getUpdateTag().contains("Filtered"),"legacy open port");
    }

    private static void clips(Direction face) {
        var wheel=wheel(face);
        var food=new ItemStack(Items.COOKED_SALMON);
        wheel.setItem(2,food.copy());
        wheel.setItem(3,new ItemStack(Items.IRON_PICKAXE));
        require(!wheel.clip(0)&&!wheel.clip(3)&&wheel.clip(2),"only stackable stock");
        require(wheel.available(2)==0&&wheel.next()==3&&!wheel.readyForAssembly(),"reserve last real fish");
        require(!wheel.pulse(0)&&!wheel.pulse(2)&&!wheel.pulse(-1)&&!wheel.pulse(4)
                &&wheel.stowed()&&wheel.next()==3,"bell never substitutes another dish");
        wheel.removeItemNoUpdate(3);
        require(wheel.next()==-1&&wheel.countItem(Items.COOKED_SALMON)==1,"redstone skips last sample");
        require(Linkage.deposit(wheel,food,Direction.UP)&&wheel.getItem(0).isEmpty()&&wheel.available(2)==1,"fill pinned even with earlier openings");
        var display=wheel(face);display.load(wheel.getUpdateTag());
        require(display.clipped(2)&&display.available(2)==1&&display.next()==2,"menu discounts held item");
        var cold=wheel(face);cold.load(wheel.saveWithoutMetadata());
        require(cold.available(2)==1&&cold.getItem(2).getCount()==2&&cold.clipped(2),"reload sample");
        cold.removeItem(2,1);
        require(cold.next()==-1&&cold.available(2)==0,"sample survives partial withdrawal");
        cold.setItem(2,new ItemStack(Items.COOKED_SALMON,64));
        require(!Linkage.deposit(cold,food,Direction.UP)&&cold.countItem(Items.COOKED_SALMON)==64,
            "full reserved stock must not take a new key");
        var named=food.copy().setHoverName(Component.literal("Salt-smoked"));
        require(Linkage.deposit(cold,named,Direction.UP)&&cold.getItem(0).hasCustomHoverName(),"named variant separate");
        require(cold.clip(2)&&!cold.clipped(2)&&cold.available(2)==64,"let last one go");
        require(Linkage.deposit(cold,food,Direction.UP)&&cold.getItem(1).is(Items.COOKED_SALMON),"unclipped overflow restored");
        require(cold.clip(2)&&cold.removeItem(2,64).getCount()==64&&!cold.clipped(2),"withdraw all and release clip");
        require(cold.clip(1),"reserve again");
        cold.setItem(1,new ItemStack(Items.BREAD));
        require(!cold.clipped(1),"other stack clears reservation");
        var n=cold.saveWithoutMetadata();
        n.putByte("Clips",(byte)255);
        cold.load(n);
        require(!cold.clipped(2)&&!cold.clipped(3)&&cold.available(2)==0,"empty pocket ignores invalid bits");
        cold.clearContent();
        require(!cold.getUpdateTag().contains("Clips")&&cold.readyForAssembly(),"no hidden sample");
    }
    private static void enchantedTools(){
        var tool=new ItemStack(Items.IRON_PICKAXE);
        tool.enchant(Enchantments.BLOCK_EFFICIENCY,3);
        tool.enchant(Enchantments.UNBREAKING,2);
        var extra=new net.minecraft.nbt.CompoundTag();
        extra.putString("note","not a model property");
        tool.getEnchantmentTags().getCompound(0).put("extra",extra);
        var original=tool.copy();
        var stock=wheel(Direction.SOUTH);
        stock.setItem(0,tool);
        var card=wheel(Direction.SOUTH);
        card.load(stock.getUpdateTag());
        var icon=card.getItem(0);
        require(icon.hasFoil()&&EnchantmentHelper.getItemEnchantmentLevel(Enchantments.BLOCK_EFFICIENCY,icon)==3
                &&EnchantmentHelper.getItemEnchantmentLevel(Enchantments.UNBREAKING,icon)==2,"tool glint and both levels");
        require(!icon.getEnchantmentTags().getCompound(0).contains("extra"),"display omits extra enchantment fields");
        var saved=wheel(Direction.SOUTH);
        saved.load(stock.saveWithoutMetadata());
        require(ItemStack.isSameItemSameTags(original,tool)&&ItemStack.isSameItemSameTags(original,saved.getItem(0)),
                "filter only the display copy");
    }
    private static void redirect(Direction from){
        var wheel=wheel(from);
        var center=Vec3.atCenterOf(wheel.getBlockPos());
        wheel.setItem(0,new ItemStack(Items.COAL,3));
        wheel.setItem(2,new ItemStack(Items.IRON_PICKAXE));
        require(wheel.clip(0)&&wheel.toggleRest(2)&&wheel.toggleFilter(),"mark before refit");
        var state=wheel.saveWithoutMetadata();
        for(int front=0;front<4;front++){
            state.putInt("Front",front);
            wheel.load(state);
            for(var to:Direction.Plane.HORIZONTAL){
                var after=wheel(to);
                var saved=wheel.saveWithoutMetadata();
                saved.putInt("Front",wheel.at(center.relative(to,.31)));
                after.load(saved);
                for(var edge:Direction.Plane.HORIZONTAL){
                    var hit=center.relative(edge,.31);
                    require(after.at(hit)==wheel.at(hit),"keep physical dish when turning "+from+" to "+to);
                    require(after.getSlotsForFace(edge).length==(edge==to.getOpposite()?4:0),"intake follows");
                }
                require(after.available(0)==2&&after.filtered()&&after.rest(2)!=null&&after.getItem(2).is(Items.IRON_PICKAXE),
                        "preserve filter, sample and tool rest");
            }
        }
    }

    static void check(){
        require(OrderPanel.clipTool(new ItemStack(Items.IRON_NUGGET))&&OrderPanel.clipTool(new ItemStack(Items.COMPARATOR))
                &&!OrderPanel.clipTool(new ItemStack(Items.IRON_INGOT))&&!OrderPanel.clipTool(new ItemStack(Items.STRING))
                &&!OrderPanel.clipTool(new ItemStack(Items.REDSTONE))&&!OrderPanel.clipTool(ItemStack.EMPTY),"clip tools only");
        enchantedTools();
        var sample=new ItemStack(Items.IRON_PICKAXE).setHoverName(Component.literal("West-Pit"));
        sample.setDamageValue(17);
        // Sending a menu to nearby clients must not also send the contents of a book or box.
        var vault=wheel(Direction.NORTH);
        var book=new ItemStack(Items.WRITTEN_BOOK).setHoverName(Component.literal("Log 14"));
        var pages=new net.minecraft.nbt.ListTag();
        pages.add(net.minecraft.nbt.StringTag.valueOf("private-page"));
        book.getOrCreateTag().put("pages",pages);
        book.getOrCreateTag().putString("title","Before renaming");
        book.getOrCreateTag().putString("author","private-author");
        var signed=book.copy();
        signed.resetHoverName();
        signed.getOrCreateTag().putString("title","船坞小记");
        var signedOriginal=signed.copy();
        require(!signed.hasCustomHoverName()&&signed.getHoverName().getString().equals("船坞小记"),"vanilla signed title");
        var box=new ItemStack(Items.BLUE_SHULKER_BOX);
        box.getOrCreateTagElement("BlockEntityTag").putString("CustomName","private-box");
        vault.setItem(0,book);
        vault.setItem(1,box);
        vault.setItem(2,sample.copy());
        vault.setItem(3,signed);
        var shown=wheel(Direction.NORTH);
        shown.load(vault.getUpdateTag());
        require(!shown.getItem(0).getTag().contains("pages")&&shown.getItem(0).getHoverName().getString().equals("Log 14")
                &&shown.getItem(1).getTagElement("BlockEntityTag")==null&&shown.getItem(2).getDamageValue()==17,"icon fields");
        var title=shown.getItem(3);
        require(title.getHoverName().getString().equals("船坞小记"),"show signed title without anvil");
        require(title.hasCustomHoverName()&&title.getTag().getAllKeys().equals(java.util.Set.of("display"))
                &&!shown.getItem(0).getTag().contains("author"),"title only, no author or pages");
        title.resetHoverName();
        require(!title.getHoverName().getString().equals("船坞小记"),"counter can still suppress titles");
        var unsigned=new ItemStack(Items.WRITABLE_BOOK);
        unsigned.getOrCreateTag().putString("title","private-draft");
        require(!DisplayStack.of(unsigned).hasCustomHoverName(),"do not label drafts");
        var disk=wheel(Direction.NORTH);
        disk.load(vault.saveWithoutMetadata());
        require(ItemStack.isSameItemSameTags(signedOriginal,disk.getItem(3)),"original signed book intact");
        require(ItemStack.isSameItemSameTags(book,disk.getItem(0))&&ItemStack.isSameItemSameTags(box,disk.getItem(1))
                &&disk.getItem(0).getTag().contains("pages")&&disk.getItem(1).getTagElement("BlockEntityTag")!=null,"full disk payload");
        int cases=0;
        for(var face:Direction.Plane.HORIZONTAL){
            checkPanel(face);
            blockedOutlet(face);
            clips(face);
            sorting(face);
            hub(face);
            toolGuide(face);
            redirect(face);
            toolRest(face);
            pressOrders(face);
            adjustedClock(face);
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
            var original=a.saveWithoutMetadata();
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
                        var c=wheel(face);c.load(b.saveWithoutMetadata());
                        require(ItemStack.isSameItemSameTags(c.getItem(0),sample)&&c.getItem(2).getCount()==63,"reload keeps stock");
                        require(c.index(0)==b.index(0)&&c.push(0)==b.push(0)&&c.waiting()==b.waiting(),"reload keeps motion");
                        var stop=c.saveWithoutMetadata();
                        stop.putBoolean("Stopping",true);
                        c.load(stop);
                        float pushed=c.push(0);
                        for(int tick=0;tick<=duration;tick++){
                            c.animate();
                            require(c.push(0)<=pushed,"no outward stroke during withdrawal");
                            pushed=c.push(0);
                        }
                        require(!c.waiting()&&c.push(0)==0&&c.index(0)==front+diff,"stop at detent without pushing");
                        cases++;
                    }
                }
            }
        }
        System.out.println("Carousel passed: "+cases+" facing, selection, load and cancellation poses");
    }
}
