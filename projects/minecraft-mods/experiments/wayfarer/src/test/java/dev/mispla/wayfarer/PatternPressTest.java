package dev.mispla.wayfarer;

import com.google.gson.Gson;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Map;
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
    private static void stockHints(String lang){
        String file="/assets/wayfarer/lang/"+lang+".json";
        // Parsing to a map rejects duplicate keys that a normal JSON tree silently replaces.
        try(var in=PatternPressTest.class.getResourceAsStream(file)){
            check(in!=null,file);
            var words=new Gson().fromJson(new InputStreamReader(in,StandardCharsets.UTF_8),Map.class);
            String key="hint.wayfarer.workshop.";
            check(words.get(key+"sample") instanceof String need&&need.split("%s",-1).length==3,
                    lang+" input shortage needs a material and count");
            check(words.get(key+"dish_sample") instanceof String mark&&!mark.contains("%s"),
                    lang+" missing output sample");
            for(String name:new String[]{"dish_return","remainder"})
                check(words.get(key+name) instanceof String msg&&msg.split("%s",-1).length==2,
                        lang+" blocked remainder needs the name of the held output");
        }catch(IOException e){throw new AssertionError(file,e);}
    }
    static void check(){
        stockHints("zh_cn");
        stockHints("en_us");
        for(var face:Direction.Plane.HORIZONTAL)for(int i=0;i<9;i++){
            Vec3 point=Vec3.ZERO.relative(face,(i/3-1)*.283+.03).relative(face.getCounterClockWise(),(i%3-1)*.283);
            check(PatternPress.slot(face,point)==i,"grid orientation "+face+" "+i);
        }
        var cue=new PatternPress.Cue();
        cue.read(100,100);
        for(int i=0;i<12;i++){
            double at=100+i+.25;
            check(cue.elapsed(at+((i&1)==0?6:-6))==Math.min(11,i)+.25,"skip world resync");
            cue.tick();
            cue.read(100,100+i);
        }
        cue.read(113,116);
        check(cue.elapsed(300.5)==3.5,"late arrival starts partway through");
        cue.read(-1,117);
        check(cue.elapsed(117)==11,"no replay on reload");
        var clamp=bed();
        var state=clamp.getUpdateTag();
        state.putInt("Step",1);
        clamp.load(state);
        for(int i=0;i<30;i++){
            if(i==8)clamp.load(state);
            double stamp=(i%2==0?683.08:673.08);
            check(Math.abs(clamp.closed(stamp)-SlidePlan.ease((i+.08)/13))<1e-5,"closing under clock jump");
            clamp.animate();
        }
        check(clamp.closed(3001)==1,"cannot open ahead of recipe");
        state.putInt("Step",16);clamp.load(state);
        for(int i=0;i<18;i++){
            if(i==10)clamp.load(state);
            check(Math.abs(clamp.closed(666.75)-SlidePlan.ease((16-i-.75)/13))<1e-5,"release after strike");
            clamp.animate();
        }
        var receiver=bed();
        receiver.setItem(2,new ItemStack(Items.OAK_PLANKS));
        var drop=receiver.getUpdateTag();
        drop.putLong("Arrival",882);drop.putLong("Time",882);
        drop.putInt("From",Direction.UP.get3DDataValue());drop.putInt("Slot",2);
        receiver.load(drop);
        for(int i=0;i<=10;i++){
            if(i==4)receiver.load(drop);
            float gap=receiver.aperture(.1);
            check(gap>=0&&gap<=.212&&receiver.countItem(Items.OAK_PLANKS)==1,"single plank");
            if(i>=2&&i<=5)check(gap>.20f,"clear of the tray");
            if(i>=8)check(gap==0,"tray closed");
            check(receiver.progress(1,9.1)==1,"wrong pocket");
            receiver.animate();
        }
        var afterDrop=receiver.saveWithoutMetadata();
        check(!afterDrop.contains("Arrival")&&!afterDrop.contains("Slot"),"no ghost drop after reload");
        receiver.load(afterDrop);
        check(receiver.progress(2,4)==1&&receiver.aperture(4)==0,"settled after save");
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
        check(copy.readyForAssembly()&&copy.taught()&&copy.isEmpty()&&!copy.ordering()&&!copy.needsStow(),"old patterns stay manual");
        stored.putBoolean("Call",true);copy.load(stored);
        check(copy.ordering()&&copy.getUpdateTag().getBoolean("Call")&&copy.saveWithoutMetadata().getBoolean("Call"),"call is explicit");
        check(copy.stowed()&&copy.needsStow()&&copy.readyForAssembly(),"quiet feeder still needs a departure latch");
        check(copy.shortage(-1)==Items.WHEAT&&copy.missing(Items.WHEAT)==3,"three empty wheat cells");
        var manual=bed();
        manual.load(stored);
        var bundle=new ItemStack(Items.WHEAT,7).setHoverName(Component.literal("summer"));
        check(manual.handCount(bundle)==3&&bundle.getCount()==7&&manual.isEmpty(),"preview does not move grain");
        check(manual.topUp(new ItemStack(Items.SUGAR,4))==0&&manual.isEmpty(),"different part");
        check(manual.topUp(new ItemStack(Items.WHEAT))==1&&manual.getItem(3).getCount()==1,"partial");
        manual.load(manual.saveWithoutMetadata());
        check(manual.topUp(bundle)==2&&bundle.getCount()==5&&manual.missing(Items.WHEAT)==0,"finish one grid");
        check(!manual.getItem(3).hasCustomHoverName()&&manual.getItem(4).getHoverName().getString().equals("summer")
                &&manual.getItem(5).getCount()==1&&manual.topUp(bundle)==0,"preserve filled cell and incoming tags");
        check(manual.removeItem(5,1).getCount()==1&&manual.topUp(bundle)==1&&bundle.getCount()==4,"refill one gap");
        var traveling=new Carousel.Wheel(BlockPos.ZERO,Blocks.FURNACE.defaultBlockState());
        traveling.setItem(0,new ItemStack(Items.WHEAT,2));
        var inFlight=traveling.saveWithoutMetadata();
        inFlight.putInt("Selection",0);inFlight.putInt("Ticks",10);inFlight.putBoolean("ForPress",true);
        traveling.load(inFlight);
        check(!traveling.deliverTo(manual)&&traveling.getItem(0).getCount()==2,"hand got there first");
        manual.removeItem(5,1);
        check(traveling.deliverTo(manual)&&traveling.getItem(0).getCount()==1
                &&manual.topUp(bundle)==0&&bundle.getCount()==4,"feeder got there first");
        var limited=stored.copy();
        limited.putInt("Minimum",6);
        var shelf=bed();shelf.load(limited);
        var loaf=new ItemStack(Items.BREAD);
        var grain=new ItemStack(Items.WHEAT);
        check(shelf.minimum()==6&&shelf.waiting()&&!shelf.ordering()&&!shelf.canPlaceItem(3,grain),
                "do not feed before a fresh reading");
        check(shelf.needsStow()&&shelf.readyForAssembly(),"limited calls retain departure latch");
        for(int reading:new int[]{-5,-4,-3,-2,-1,0,5,6,7}){
            limited.putInt("Reading",reading);shelf.load(limited);
            boolean demand=reading>=0&&reading<6;
            check(shelf.ordering()==demand&&shelf.canPlaceItem(3,grain)==demand,"limit "+reading);
            check(shelf.handCount(bundle)==(demand?3:0),"manual limit "+reading);
            check(shelf.getUpdateTag().getInt("Reading")==reading&&!shelf.saveWithoutMetadata().contains("Reading"),
                    "visible reading never persisted");
        }
        limited.putInt("Minimum",999);shelf.load(limited);
        check(shelf.minimum()==64&&shelf.saveWithoutMetadata().getInt("Minimum")==64,"limit clamp");
        shelf.load(stored);
        check(shelf.minimum()==0&&!shelf.waiting()&&shelf.ordering(),"legacy load resets limit");
        for(var flag:new String[]{"Step","Parked"}){
            var stop=stored.copy();
            stop.putInt(flag,1);manual.load(stop);
            check(manual.topUp(bundle)==0&&manual.isEmpty(),"no feed during "+flag);
        }
        manual.load(stored);
        manual.setItem(10,new ItemStack(Items.GLASS_BOTTLE));
        check(manual.topUp(bundle)==0&&bundle.getCount()==4,"take remainder first");
        var box=new net.minecraft.world.SimpleContainer(3);
        var batch=new ItemStack(Items.TORCH,4);
        check(PatternPress.Bed.measure(null,batch,6)==PatternPress.Bed.NO_BARREL,"no destination");
        check(PatternPress.Bed.measure(box,ItemStack.EMPTY,6)==PatternPress.Bed.NO_RECIPE,"lost recipe");
        box.setItem(0,batch.copyWithCount(2));box.setItem(1,batch.copyWithCount(3));
        box.setItem(2,batch.copyWithCount(58).setHoverName(Component.literal("spare")));
        check(PatternPress.Bed.measure(box,batch,6)==5,"split stacks, named item excluded");
        box.setItem(1,batch.copyWithCount(4));
        check(PatternPress.Bed.measure(box,batch,6)==6,"full at equality");
        box.setItem(1,loaf);
        for(int n=0;n<=64;n++){
            box.setItem(0,batch.copyWithCount(n));
            check(PatternPress.Bed.measure(box,batch,64)==(n>60&&n<64?PatternPress.Bed.NO_ROOM:n),
                    "full batch capacity "+n);
        }
        check(batch.getCount()==4&&box.getItem(2).getCount()==58,"measurement is read only");
        check(!shelf.dish()&&!shelf.saveWithoutMetadata().contains("Dish"),"legacy barrel by default");
        limited.remove("Reading");limited.putBoolean("Dish",true);
        shelf.load(limited);
        check(shelf.dish()&&shelf.reading()==PatternPress.Bed.NO_DISH&&shelf.waiting()&&
                shelf.saveWithoutMetadata().getBoolean("Dish")&&shelf.getUpdateTag().getBoolean("Dish"),
                "pin mode survives without previous stock");
        limited.remove("Dish");shelf.load(limited);
        check(!shelf.dish()&&shelf.reading()==PatternPress.Bed.NO_BARREL,"old target remains a barrel");
        stored.putBoolean("Dish",true);shelf.load(stored);stored.remove("Dish");
        check(!shelf.dish()&&!shelf.saveWithoutMetadata().contains("Dish"),"no orphaned target kind");
        for(var face:Direction.Plane.HORIZONTAL){
            var stand=Blocks.FURNACE.defaultBlockState().setValue(Interior.FRONT,face);
            var press=new PatternPress.Bed(BlockPos.ZERO,stand);
            for(var out:Direction.Plane.HORIZONTAL){
                var plate=new Carousel.Wheel(BlockPos.ZERO.relative(face),stand.setValue(Interior.FRONT,out));
                check(press.target(plate,false)==null&&(press.target(plate,true)==plate)==(face==out),
                        "only a selected rear port "+face+" "+out);
            }
        }
        var wheel=new Carousel.Wheel(BlockPos.ZERO,Blocks.FURNACE.defaultBlockState());
        wheel.setItem(0,batch.copyWithCount(25));
        wheel.setItem(1,box.getItem(2).copy());wheel.clip(1);
        check(!PatternPress.Bed.marked(wheel,batch)&&
                PatternPress.Bed.measure(wheel,batch,5)==PatternPress.Bed.NO_SAMPLE,"no implicit or named pin");
        wheel.setItem(2,batch.copyWithCount(1));wheel.clip(2);
        check(PatternPress.Bed.marked(wheel,batch)&&PatternPress.Bed.measure(wheel,batch,5)==0,
                "reserve last item, ignore loose and renamed stacks");
        wheel.setItem(3,batch.copyWithCount(3));wheel.clip(3);
        check(PatternPress.Bed.measure(wheel,batch,5)==2,"one reserve per pin");
        wheel.toggleFilter();
        for(int n=1;n<=64;n++){
            wheel.setItem(2,batch.copyWithCount(n));wheel.setItem(3,batch.copyWithCount(62));
            check(PatternPress.Bed.measure(wheel,batch,128)==(n<=62?n+60:PatternPress.Bed.NO_ROOM),
                    "aggregate only pinned room "+n);
            check(PatternPress.Bed.measure(wheel,batch,6)==6,"full pins still satisfy target");
        }
        wheel.clip(2);wheel.clip(3);
        check(PatternPress.Bed.measure(wheel,batch,5)==PatternPress.Bed.NO_SAMPLE
                &&!PatternPress.Bed.marked(wheel,batch),"unclip rejects the next handoff");
        var mix=stored.copy();var parts=pattern.copy();
        parts.set(4,StringTag.valueOf("minecraft:sugar"));mix.put("Pattern",parts);
        var supplies=bed();supplies.load(mix);
        check(supplies.shortage(-1)==Items.WHEAT&&supplies.shortage(4)==Items.SUGAR&&
                supplies.missing(Items.WHEAT)==2&&supplies.missing(Items.SUGAR)==1,"pointed ingredient priority");
        supplies.setItem(4,new ItemStack(Items.SUGAR));
        check(supplies.shortage(4)==Items.WHEAT&&supplies.missing(Items.SUGAR)==0,"filled cell no longer requested");
        var shown=copy.getUpdateTag();
        shown.putLong("Handoff",850);shown.putLong("Time",850);copy.load(shown);
        check(copy.remaining(860)==1&&copy.fork(860)==0,"correction does not jump");
        for(int i=1;i<=11;i++){
            copy.animate();copy.load(shown);
            check(Math.abs(copy.remaining(840+i)-1+SlidePlan.ease(i/7.0))<1e-5,"consistent fork phase");
        }
        check(copy.fork(900)==0&&!copy.saveWithoutMetadata().contains("Handoff"),"visual event not saved");
        for(var dir:Direction.values()){
            for(int i=0;i<9;i++)check(copy.canPlaceItemThroughFace(i,new ItemStack(Items.WHEAT),dir)
                    ==(dir!=Direction.DOWN&&i>=3&&i<=5),"port "+dir+" "+i);
        }
        check(!Linkage.deposit(copy,new ItemStack(Items.WHEAT),Direction.DOWN),"output only");
        check(!Linkage.deposit(copy,new ItemStack(Items.POTATO),Direction.UP),"refuse substitute");
        var wheat=new ItemStack(Items.WHEAT);
        for(int i=0;i<3;i++)check(Linkage.deposit(copy,wheat,Direction.EAST),"fill next space");
        check(!Linkage.deposit(copy,wheat,Direction.UP)&&copy.countItem(Items.WHEAT)==3,"never stack inputs");
        check(copy.shortage(3)==Items.AIR&&copy.missing(Items.WHEAT)==0,"complete grid");
        stored.putInt("Step",15);copy.load(stored);
        check(!copy.stowed()&&copy.needsStow()&&!copy.canPlaceItem(3,wheat),"fingers clear");
        stored.putInt("Step",0);stored.putBoolean("Parked",true);copy.load(stored);
        check(copy.stowed()&&!copy.ordering()&&!copy.needsStow()&&!copy.canPlaceItem(3,wheat),"paused feeder");
        stored.putBoolean("Parked",false);copy.load(stored);
        copy.setItem(9,new ItemStack(Items.STICK,4));copy.setItem(12,new ItemStack(Items.BUCKET));
        check(copy.output()==9&&!copy.canPlaceItem(3,wheat),"result before feed");
        copy.removeItem(9,4);
        check(copy.output()==12&&!copy.canPlaceItem(3,wheat)&&copy.canTakeItemThroughFace(12,copy.getItem(12),Direction.DOWN),
            "remainder before feed");
        check(copy.removeItem(12,1).is(Items.BUCKET)&&copy.readyForAssembly(),"fully drained");
        // A full destination can block the sugar without ever seeing the bottle.
        var stop=bed();
        stop.setItem(9,new ItemStack(Items.SUGAR,3));
        stop.setItem(14,new ItemStack(Items.GLASS_BOTTLE));
        var blocked=stop.getUpdateTag();
        blocked.putBoolean("Jam",true);
        for(boolean hand:new boolean[]{true,false}){
            stop.load(blocked);
            check(stop.jammed()&&stop.output()==9&&!stop.saveWithoutMetadata().contains("Jam"),"blocked sugar");
            if(hand)stop.removeItemNoUpdate(9);
            else{
                stop.removeItem(9,1);
                check(stop.jammed()&&stop.output()==9,"same stack is still blocked");
                stop.removeItem(9,2);
            }
            check(stop.output()==14&&!stop.jammed()&&!stop.getUpdateTag().contains("Jam"),
                    "a new output must not inherit the last jam");
        }
        stop.load(blocked);
        stop.clearContent();
        stop.setItem(9,new ItemStack(Items.SUGAR,3));
        check(!stop.jammed(),"a later press stroke is independent");
        var client=bed();
        client.load(blocked);
        check(!client.remainder()&&client.offered(1)==0,"product first, tray down");
        for(int i=0;i<6;i++){
            float last=client.offered(1);
            client.animate();
            client.load(blocked);
            check(last==client.offered(0)&&last<client.offered(.5f)&&client.offered(.5f)<client.offered(1),
                    "lift stays continuous through repeated delivery notifications");
        }
        check(client.offered(1)==1,"blocked tray reaches the top");
        client.removeItemNoUpdate(9);
        check(client.remainder()&&!client.jammed(),"next item is an untried remainder");
        for(int i=0;i<3;i++)client.animate();
        check(client.offered(1)==.5f,"lower halfway");
        var bottle=client.getUpdateTag();
        bottle.putBoolean("Jam",true);
        client.load(bottle);
        client.animate();
        check(client.offered(0)==.5f&&client.offered(1)>.5f,"reverse without a jump");
        client.removeItem(14,1);
        for(int i=0;i<7;i++)client.animate();
        check(client.offered(1)==0&&client.isEmpty(),"empty tray retracts");
        System.out.println("Press passed: 36 cells, per-face feed, output and remainder, save and display");
    }
}
