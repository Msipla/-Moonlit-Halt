package dev.mispla.wayfarer;

import java.util.List;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.ChatFormatting;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.TransientCraftingContainer;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.*;
import net.minecraft.world.phys.shapes.*;

/** Teach one ordinary crafting recipe on a physical nine-place bed. */
final class PatternPress extends BaseEntityBlock {
    static final DirectionProperty FRONT=BlockStateProperties.HORIZONTAL_FACING;
    static PatternPress BLOCK;
    static BlockEntityType<Bed> TYPE;
    private PatternPress(){
        super(Properties.of().strength(2.5f).sound(SoundType.COPPER).noOcclusion().pushReaction(PushReaction.BLOCK));
    }
    static void register(){
        BLOCK=new PatternPress();
        var id=Wayfarer.id("pattern_press");
        Registry.register(BuiltInRegistries.BLOCK,id,BLOCK);
        Registry.register(BuiltInRegistries.ITEM,id,new BlockItem(BLOCK,new Item.Properties()));
        TYPE=Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE,id,
            FabricBlockEntityTypeBuilder.create(Bed::new,BLOCK).build());
        ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.TOOLS_AND_UTILITIES).register(e->e.accept(BLOCK));
    }
    @Override public void appendHoverText(ItemStack stack,BlockGetter w,List<Component> lines,TooltipFlag flags){
        lines.add(Component.translatable("tooltip.wayfarer.pattern_press").withStyle(ChatFormatting.AQUA));
        lines.add(Component.translatable("tooltip.wayfarer.pattern_feed").withStyle(ChatFormatting.GOLD));
        lines.add(Component.translatable("tooltip.wayfarer.pattern_call").withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("tooltip.wayfarer.pattern_stock").withStyle(ChatFormatting.AQUA));
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){b.add(FRONT);}
    @Override public BlockState getStateForPlacement(BlockPlaceContext c){
        return defaultBlockState().setValue(FRONT,c.getHorizontalDirection().getOpposite());
    }
    @Override public BlockState rotate(BlockState s,Rotation r){return s.setValue(FRONT,r.rotate(s.getValue(FRONT)));}
    @Override public BlockState mirror(BlockState s,Mirror m){return s.rotate(m.getRotation(s.getValue(FRONT)));}
    @Override public RenderShape getRenderShape(BlockState s){return RenderShape.MODEL;}
    private static final VoxelShape BASE=box(0,0,0,16,4,16);
    private static final VoxelShape[] SHAPES={
        Shapes.or(BASE,box(0,4,0,16,16,1.3)),Shapes.or(BASE,box(14.7,4,0,16,16,16)),
        Shapes.or(BASE,box(0,4,14.7,16,16,16)),Shapes.or(BASE,box(0,4,0,1.3,16,16))};
    @Override public VoxelShape getShape(BlockState s,BlockGetter w,BlockPos pos,CollisionContext c){
        return SHAPES[s.getValue(FRONT).get2DDataValue()];
    }
    @Override public BlockEntity newBlockEntity(BlockPos pos,BlockState s){return new Bed(pos,s);}
    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level w,BlockState s,BlockEntityType<T> t){
        return w.isClientSide?createTickerHelper(t,TYPE,(world,pos,state,u)->u.animate())
                :createTickerHelper(t,TYPE,(world,pos,state,u)->u.tick());
    }
    @Override public void onRemove(BlockState s,Level w,BlockPos pos,BlockState next,boolean moving){
        if(!next.is(this)&&!w.isClientSide&&w.getBlockEntity(pos) instanceof Bed bed)Containers.dropContents(w,pos,bed);
        super.onRemove(s,w,pos,next,moving);
    }
    @Override public boolean hasAnalogOutputSignal(BlockState s){return true;}
    @Override public int getAnalogOutputSignal(BlockState s,Level w,BlockPos pos){
        return w.getBlockEntity(pos) instanceof Bed bed&&bed.output()>=0?15:0;
    }
    static final int LID=-2;
    static int slot(Direction front,BlockHitResult hit){
        var local=hit.getLocation().subtract(Vec3.atCenterOf(hit.getBlockPos()));
        if(local.y>-.25)return LID;
        return hit.getDirection()==Direction.UP?slot(front,local):-1;
    }
    static int slot(Direction front,Vec3 delta){
        Direction right=front.getCounterClockWise();
        return 3*cell(delta.x*front.getStepX()+delta.z*front.getStepZ())
            +cell(delta.x*right.getStepX()+delta.z*right.getStepZ());
    }
    private static int cell(double offset){return offset<-.14?0:offset>.14?2:1;}
    @Override public InteractionResult use(BlockState s,Level w,BlockPos pos,Player p,InteractionHand hand,BlockHitResult hit){
        if(hand!=InteractionHand.MAIN_HAND)return InteractionResult.PASS;
        if(p instanceof ServerPlayer sp&&p.mayBuild()&&Interior.inReach(sp,pos)&&w.mayInteract(p,pos)
                &&w.getBlockEntity(pos) instanceof Bed bed){
            bed.touch(sp,slot(s.getValue(FRONT),hit));
        }
        return InteractionResult.sidedSuccess(w.isClientSide);
    }

    // Short client animations count local ticks. A time-of-day sync can move world time
    // by several ticks between two frames. Packets for the same handoff never restart it.
    static final class Cue {
        private long stamp=-1;
        private int age=11;
        void read(long event,long serverTick){
            if(stamp==event)return;
            stamp=event;
            age=event<0?11:(int)Math.min(11,Math.max(0,serverTick-event));
        }
        void tick(){if(age<11)age++;}
        double elapsed(double now){return age+now-Math.floor(now);}
    }

    static final class Bed extends BlockEntity implements WorldlyContainer {
        // Inputs 0..8, result 9, recipe remainders 10..18. Only these stacks can ever drop.
        static final int PRESS=16,END=32;
        private static final int[] INPUT={0,1,2,3,4,5,6,7,8},OUTPUT={9,10,11,12,13,14,15,16,17,18};
        private final NonNullList<ItemStack> stock=NonNullList.withSize(19,ItemStack.EMPTY);
        private final NonNullList<Item> pattern=NonNullList.withSize(9,Items.AIR);
        private ResourceLocation recipe;
        private int step,visual;
        private boolean parked,call,dish;
        // Save the target kind and minimum. Never cache items or count across a move.
        static final int NO_BARREL=-1, NO_ROOM=-2, NO_RECIPE=-3, NO_DISH=-4, NO_SAMPLE=-5;
        private int minimum,reading;
        // Blocking belongs to the attempted output, never to the next stack.
        private int blockedSlot=-1;
        // Visual event only, never written into the saved inventory.
        private long handoff=-1,arrival=-1;
        private int incoming=-1;
        private Direction source=Direction.UP;
        private final Cue lift=new Cue(),supply=new Cue();
        private int tray,previousTray;
        float offered(float partial){
            return SlidePlan.ease((previousTray+(tray-previousTray)*partial)/6);
        }
        void animate(){
            lift.tick();supply.tick();
            // Raise the actual refused output, and reverse from wherever it was
            // when room opens. Repeated display updates must not restart it.
            previousTray=tray;
            tray+=Integer.compare(jammed()?6:0,tray);
            if(step>0&&visual<(step<PRESS?PRESS:END))visual++;
        }
        Bed(BlockPos pos,BlockState s){super(TYPE,pos,s);}
        boolean taught(){return recipe!=null;}
        boolean paused(){return parked;}
        boolean callsForParts(){return call&&taught();}
        boolean dish(){return dish;}
        int minimum(){return minimum;}
        int reading(){return reading;}
        boolean jammed(){return blockedSlot>=0&&output()==blockedSlot;}
        boolean waiting(){return minimum>0&&(reading<0||reading>=minimum);}
        boolean ordering(){return callsForParts()&&!parked&&stowed()&&output()<0&&!waiting();}

        private ItemStack product(){
            if(!taught()||level==null)return ItemStack.EMPTY;
            var r=level.getRecipeManager().byKey(recipe).orElse(null);
            if(!(r instanceof ShapedRecipe||r instanceof ShapelessRecipe)||r.isSpecial())return ItemStack.EMPTY;
            return r.getResultItem(level.registryAccess());
        }
        boolean sample(ItemStack stack){
            return !stack.isEmpty()&&ItemStack.isSameItemSameTags(stack,product());
        }
        private BlockPos outlet(){return worldPosition.relative(getBlockState().getValue(FRONT));}
        private BlockEntity destination(){
            var pos=outlet();
            return ShuttleSpace.local(level,worldPosition,pos)?level.getBlockEntity(pos):null;
        }
        // Replacing a destination must not silently change the player's instruction.
        Container target(BlockEntity dest,boolean useDish){
            if(useDish)return dest instanceof Carousel.Wheel wheel
                    &&wheel.outlet()==getBlockState().getValue(FRONT)?wheel:null;
            return dest instanceof BarrelBlockEntity box&&!Linkage.sealed(box)?box:null;
        }
        static boolean marked(Carousel.Wheel wheel,ItemStack item){
            for(int i=0;i<wheel.getContainerSize();i++)
                if(wheel.clipped(i)&&ItemStack.isSameItemSameTags(wheel.getItem(i),item))return true;
            return false;
        }
        // A batch is indivisible. Count matching stacks and room for the entire recipe result.
        static int measure(Container box,ItemStack result,int target){
            if(result.isEmpty())return NO_RECIPE;
            if(box==null)return NO_BARREL;
            var wheel=box instanceof Carousel.Wheel w?w:null;
            boolean found=false;
            int have=0,room=0,limit=Math.min(box.getMaxStackSize(),result.getMaxStackSize());
            for(int i=0;i<box.getContainerSize();i++){
                var stack=box.getItem(i);
                if(wheel!=null&&(!wheel.clipped(i)||stack.isEmpty()))continue;
                if(stack.isEmpty())room+=limit;
                else if(ItemStack.isSameItemSameTags(stack,result)){
                    found=true;
                    have+=wheel==null?stack.getCount():wheel.available(i);
                    if(have>=target)return target;
                    room+=Math.max(0,limit-stack.getCount());
                }
            }
            if(wheel!=null&&!found)return NO_SAMPLE;
            return room<result.getCount()?NO_ROOM:have;
        }
        private int measure(){
            var box=target(destination(),dish);
            return dish&&box==null?NO_DISH:measure(box,product(),minimum);
        }
        private boolean needsBatch(){
            if(minimum==0)return true;
            int now=level==null||level.isClientSide?reading:measure();
            return now>=0&&now<minimum;
        }
        private void refresh(){
            int now=minimum==0?0:measure();
            if(now!=reading){reading=now;sync();}
        }
        private void setMinimum(ServerPlayer p,int count){
            count=Math.min(count,64);
            if(count==minimum)count=0;
            boolean useDish=false;
            if(count>0){
                var dest=level.mayInteract(p,outlet())?destination():null;
                useDish=dest instanceof Carousel.Wheel;
                var box=target(dest,useDish);
                if(box==null||box instanceof Carousel.Wheel wheel&&!marked(wheel,product())){
                    String key=box!=null?"dish_sample":useDish?"dish":"outlet";
                    p.displayClientMessage(Component.translatable("hint.wayfarer.workshop."+key),true);return;
                }
            }
            dish=useDish;minimum=count;
            reading=count==0?0:measure();
            sync();sound(Wayfarer.PAWL,count==0?.88f:1.36f);
            p.displayClientMessage(Component.translatable("hint.wayfarer.workshop."+
                    (count==0?"unlimited":dish?"reserve":"minimum"),count),true);
        }
        Item wants(int i){return pattern.get(i);}
        // Incomplete cells only. Looking at one explicitly takes priority.
        Item shortage(int aim){
            if(aim>=0&&aim<9&&stock.get(aim).isEmpty()&&wants(aim)!=Items.AIR)return wants(aim);
            for(int i:INPUT)if(stock.get(i).isEmpty()&&wants(i)!=Items.AIR)return wants(i);
            return Items.AIR;
        }
        int missing(Item item){
            int n=0;
            for(int i:INPUT)if(wants(i)==item&&stock.get(i).isEmpty())n++;
            return n;
        }
        // Fill one remembered grid, never the next batch. A feeder in transit
        // still validates its target against these cells on arrival.
        int handCount(ItemStack hand){
            if(hand.isEmpty()||!taught()||parked||!stowed()||output()>=0||!needsBatch())return 0;
            return Math.min(hand.getCount(),missing(hand.getItem()));
        }
        int topUp(ItemStack hand){
            int left=handCount(hand);
            if(left==0)return 0;
            int count=left;
            for(int i:INPUT)if(stock.get(i).isEmpty()&&wants(i)==hand.getItem()){
                stock.set(i,hand.split(1));
                if(--left==0)break;
            }
            sync();
            return count;
        }
        boolean remainder(){return output()>OUTPUT[0];}
        int output(){
            for(int i:OUTPUT)if(!stock.get(i).isEmpty())return i;
            return -1;
        }
        public boolean requestStow(ServerPlayer player){
            if(level==null||level!=player.serverLevel()||!player.mayBuild()||!level.mayInteract(player,worldPosition))return false;
            if(!parked){parked=true;sync();}
            return true;
        }
        public boolean readyForAssembly(){return stowed()&&isEmpty();}
        public boolean stowed(){return step==0;}
        // An idle bed can wake a wheel again before the pilot's second input.
        public boolean needsStow(){return !stowed()||callsForParts()&&!parked;}
        private void sync(){
            setChanged();if(level==null||level.isClientSide)return;
            level.sendBlockUpdated(worldPosition,getBlockState(),getBlockState(),Block.UPDATE_CLIENTS);
        }
        private void sound(SoundEvent event,float pitch){
            level.playSound(null,worldPosition,event,SoundSource.BLOCKS,.32f,pitch);
        }
        private void give(ServerPlayer p,int i){
            var item=removeItemNoUpdate(i);
            if(!p.getInventory().add(item))p.drop(item,false);
            sound(Wayfarer.PAWL,1.37f);sync();
        }
        private void tip(Player p,String s){p.displayClientMessage(Component.literal(s),true);}
        void touch(ServerPlayer p,int i){
            ItemStack hand=p.getMainHandItem();
            if(hand.is(Shuttle.RULE))Linkage.take(p);
            if(!stowed()){tip(p,"压板正在动作");return;}
            if(hand.is(Shuttle.RULE)){
                if(!taught()){tip(p,"先照配方摆好，空手点竖板记样");return;}
                call=!call;sync();sound(Wayfarer.PAWL,call?1.36f:.88f);
                if(parked)tip(p,(call?"已开叫料":"已停叫料")+" · 空手点台恢复加工");
                else tip(p,call?"按样叫料 · 转盘出口对着工台侧面或背面，再点关闭":"已停叫料 · 仍可手放或接漏斗");
                return;
            }
            if(parked){parked=false;sync();tip(p,"已恢复加工");return;}
            if(p.isShiftKeyDown()&&hand.isEmpty()){
                call=false;recipe=null;dish=false;minimum=reading=0;pattern.clear();sync();tip(p,"已擦去样式 · 物料留在台上");return;
            }
            if(i==LID&&sample(hand)){setMinimum(p,hand.getCount());return;}
            if(output()>=0){
                if(hand.isEmpty())give(p,output());else tip(p,"空手取走成品或余料");
                return;
            }
            if(i==LID&&!hand.isEmpty()&&taught()){
                int n=topUp(hand);
                if(n>0){
                    sound(SoundEvents.WOOD_PLACE,1.15f);
                    p.displayClientMessage(Component.translatable("hint.wayfarer.workshop.added",n,hand.getCount()),true);
                    return;
                }
            }
            if(i>=0){
                if(hand.isEmpty()&&!stock.get(i).isEmpty()){give(p,i);return;}
                if(!hand.isEmpty()){
                    if(!stock.get(i).isEmpty()){tip(p,"这一格已有物品 · 空手取回");return;}
                    if(waiting()&&!needsBatch()){p.displayClientMessage(Component.translatable("hint.wayfarer.workshop.standby"),true);return;}
                    if(taught()&&!canPlaceItem(i,hand)){tip(p,"和样式不符 · 潜行空手擦除样式");return;}
                    stock.set(i,hand.split(1));sync();sound(SoundEvents.WOOD_PLACE,1.15f);
                }
            }
            if(!needsBatch()){p.displayClientMessage(Component.translatable("hint.wayfarer.workshop.standby"),true);return;}
            var pick=match();
            if(pick==null){tip(p,taught()?"按小样补齐材料 · 潜行空手可改样":"照工作台摆好材料 · 空手点竖板开工");return;}
            if(i<0&&hand.isEmpty()){
                if(arrival>=0&&level.getGameTime()-arrival<10){tip(p,"等托片落稳再开工");return;}
                recipe=pick.getId();
                for(int n:INPUT)pattern.set(n,stock.get(n).getItem());
                start();tip(p,"已记住 · 从上方或侧面补料即可复做");
            }else tip(p,"可制作 "+pick.getResultItem(level.registryAccess()).getHoverName().getString()+" · 空手点竖板");
        }

        private TransientCraftingContainer grid(){
            var items=NonNullList.withSize(9,ItemStack.EMPTY);
            for(int i:INPUT)items.set(i,stock.get(i).copy());
            // Pure recipe snapshot. No menu callbacks are invoked on this copy.
            return new TransientCraftingContainer(null,3,3,items);
        }
        private CraftingRecipe match(){
            if(output()>=0)return null;
            if(taught())for(int i:INPUT)if(stock.get(i).getItem()!=pattern.get(i))return null;
            var grid=grid();
            var r=level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING,grid,level).orElse(null);
            if(r==null||r.isSpecial()||!(r instanceof ShapedRecipe||r instanceof ShapelessRecipe)
                    ||taught()&&!r.getId().equals(recipe))return null;
            for(int i:INPUT)if(stock.get(i).getCount()>1)return null;
            var result=r.assemble(grid,level.registryAccess());
            return result.isEmpty()||!result.isItemEnabled(level.enabledFeatures())?null:r;
        }
        private void start(){step=1;sync();sound(Wayfarer.CLUTCH,1.35f);}
        private void strike(){
            // A second producer may have supplied the last batch during the stroke.
            if(minimum>0){refresh();if(waiting())return;}
            var r=match();
            if(r==null){sound(SoundEvents.CHAIN_HIT,.8f);return;}
            var grid=grid();
            var product=r.assemble(grid,level.registryAccess());
            var remainders=r.getRemainingItems(grid);
            if(remainders.size()!=9||product.isEmpty()||minimum>0&&!ItemStack.matches(product,product()))return;
            for(int i:INPUT){
                stock.set(i,ItemStack.EMPTY);
                stock.set(10+i,remainders.get(i).copy());
            }
            blockedSlot=-1;
            stock.set(9,product);sound(Wayfarer.JOIN,.93f);sync();
        }
        void tick(){
            if(step>0){
                step++;setChanged();
                if(step==PRESS)strike();
                if(step==END){step=0;sync();sound(Wayfarer.PAWL,1.25f);}
                return;
            }
            if(parked||(level.getGameTime()+worldPosition.asLong())%8!=0)return;
            if(arrival>=0&&level.getGameTime()-arrival<10)return;
            int i=output();
            if(i>=0){
                var face=getBlockState().getValue(FRONT);
                var dest=destination();
                var box=minimum>0?target(dest,dish):dest instanceof Container c?c:null;
                // The player can remove a clip between the strike and any handoff.
                // Even recipe remainders must have their own marked destination.
                boolean accepts=!dish||box instanceof Carousel.Wheel wheel&&marked(wheel,stock.get(i));
                if(box!=null&&accepts&&Linkage.deposit(box,stock.get(i).copyWithCount(1),face.getOpposite())){
                    if(box instanceof Shuttle.Unit)handoff=level.getGameTime();
                    blockedSlot=-1;
                    // The empty output reveals the supply hint. Send the new stock
                    // reading with that update, before the next eight-tick poll.
                    if(minimum>0&&stock.get(i).getCount()==1)reading=measure(box,product(),minimum);
                    removeItem(i,1);
                }else{
                    boolean blocked=minimum>0||box!=null;
                    if(dish&&accepts&&box instanceof Carousel.Wheel wheel&&!wheel.stowed()&&!wheel.waiting())blocked=false;
                    int failed=blocked?i:-1;
                    if(blockedSlot!=failed){blockedSlot=failed;sync();}
                }
            }else if(taught()){
                refresh();
                if(waiting())return;
                if(match()!=null)start();
                else if(ordering())callOne();
            }
        }
        private Carousel.Wheel wheel(Direction side){
            var p=worldPosition.relative(side);
            return ShuttleSpace.local(level,worldPosition,p)&&level.getBlockEntity(p) instanceof Carousel.Wheel wheel
                    &&wheel.outlet()==side.getOpposite()?wheel:null;
        }
        // No pending list. The physical wheel owns the sole part until it actually arrives.
        private void callOne(){
            var face=getBlockState().getValue(FRONT);
            var left=wheel(face.getClockWise());
            var right=wheel(face.getCounterClockWise());
            var rear=wheel(face.getOpposite());
            if(left!=null&&!left.stowed()||right!=null&&!right.stowed()||rear!=null&&!rear.stowed())return;
            if(left!=null&&left.offerTo(this))return;
            if(right!=null&&right.offerTo(this))return;
            if(rear!=null)rear.offerTo(this);
        }
        float remaining(double now){return 1-SlidePlan.ease(lift.elapsed(now)/7);}
        float fork(double now){return (1-remaining(now))*SlidePlan.ease((11-lift.elapsed(now))/4);}
        Direction source(){return source;}
        float progress(int slot,double now){return slot==incoming?Math.min(1,(float)supply.elapsed(now)/10):1;}
        // Only a slide can use the top port through Linkage. A hopper fills the
        // container directly and never opens a tray or invents a second payload.
        float aperture(double partial){
            if(source!=Direction.UP||incoming<0||incoming>=9||stock.get(incoming).isEmpty())return 0;
            float q=progress(incoming,partial);
            return .211f*SlidePlan.ease(q/.18f)*SlidePlan.ease((.78f-q)/.26f);
        }
        void delivered(int slot,Direction side,ItemStack stack){
            if(level!=null&&(side==Direction.UP||side.getAxis().isHorizontal()&&wheel(side)!=null)){
                incoming=slot;source=side;arrival=level.getGameTime();
            }
            setItem(slot,stack);
        }
        float closed(double now){
            if(step==0)return 0;
            // Wait at the bottom for the actual recipe result, even on a slow server.
            double at=Math.min(step<PRESS?PRESS:END,visual+(now-Math.floor(now)));
            return SlidePlan.ease((at-1)/13)*SlidePlan.ease((END-at)/13);
        }
        @Override public int[] getSlotsForFace(Direction dir){return dir==Direction.DOWN?OUTPUT:INPUT;}
        @Override public boolean canPlaceItemThroughFace(int i,ItemStack item,Direction side){
            return side!=Direction.DOWN&&(arrival<0||level.getGameTime()-arrival>=10)&&canPlaceItem(i,item);
        }
        @Override public boolean canPlaceItem(int i,ItemStack item){
            return taught()&&!parked&&stowed()&&output()<0&&i>=0&&i<9&&stock.get(i).isEmpty()
                &&pattern.get(i)!=Items.AIR&&item.is(pattern.get(i))&&needsBatch();
        }
        @Override public boolean canTakeItemThroughFace(int i,ItemStack item,Direction face){
            return !parked&&stowed()&&face==Direction.DOWN&&i>=9;
        }
        @Override public int getContainerSize(){return stock.size();}
        @Override public boolean isEmpty(){for(var item:stock)if(!item.isEmpty())return false;return true;}
        @Override public ItemStack getItem(int i){return stock.get(i);}
        @Override public ItemStack removeItem(int i,int amount){
            var result=ContainerHelper.removeItem(stock,i,amount);
            if(!result.isEmpty())sync();return result;
        }
        @Override public ItemStack removeItemNoUpdate(int i){return ContainerHelper.takeItem(stock,i);}
        @Override public void setItem(int i,ItemStack item){
            if(i==blockedSlot)blockedSlot=-1;
            stock.set(i,item);sync();
        }
        @Override public boolean stillValid(Player p){return false;}
        @Override public void clearContent(){blockedSlot=-1;stock.clear();sync();}
        @Override protected void saveAdditional(CompoundTag n){
            super.saveAdditional(n);
            writeState(n,false);
        }
        private void writeState(CompoundTag n,boolean display){
            ContainerHelper.saveAllItems(n,display?DisplayStack.of(stock):stock);
            if(display&&handoff>=0&&level!=null&&level.getGameTime()-handoff<11)n.putLong("Handoff",handoff);
            if(display&&arrival>=0&&incoming>=0&&level!=null&&level.getGameTime()-arrival<10&&!stock.get(incoming).isEmpty()){
                n.putLong("Arrival",arrival);n.putInt("Slot",incoming);n.putInt("From",source.get3DDataValue());
            }
            n.putBoolean("Parked",parked);n.putInt("Step",step);n.putLong("Time",level==null?0:level.getGameTime());
            if(display&&jammed())n.putBoolean("Jam",true);
            if(!taught())return;
            if(minimum>0){
                n.putInt("Minimum",minimum);
                if(dish)n.putBoolean("Dish",true);
                if(display)n.putInt("Reading",reading);
            }
            if(call)n.putBoolean("Call",true);
            n.putString("Recipe",recipe.toString());
            var card=new ListTag();
            for(var item:pattern)card.add(StringTag.valueOf(BuiltInRegistries.ITEM.getKey(item).toString()));
            n.put("Pattern",card);
        }
        @Override public void load(CompoundTag n){
            super.load(n);
            stock.clear();ContainerHelper.loadAllItems(n,stock);
            int previous=step;
            parked=n.getBoolean("Parked");step=Math.max(0,Math.min(END-1,n.getInt("Step")));
            long time=n.getLong("Time");
            visual=step>0&&previous>0&&previous<=step?Math.max(step,visual):step;
            call=n.getBoolean("Call");
            handoff=arrival=-1;
            lift.read(n.contains("Handoff")?n.getLong("Handoff"):-1,time);
            supply.read(n.contains("Arrival")?n.getLong("Arrival"):-1,time);
            incoming=n.contains("Arrival")?n.getInt("Slot"):-1;
            source=Direction.from3DDataValue(n.getInt("From"));
            blockedSlot=n.getBoolean("Jam")?output():-1;dish=false;minimum=reading=0;
            recipe=null;pattern.clear();
            var card=n.getList("Pattern",Tag.TAG_STRING);
            if(card.size()!=9)return;
            for(int i:INPUT){
                var key=ResourceLocation.tryParse(card.getString(i));
                if(key==null||!BuiltInRegistries.ITEM.containsKey(key)){pattern.clear();return;}
                pattern.set(i,BuiltInRegistries.ITEM.get(key));
            }
            recipe=ResourceLocation.tryParse(n.getString("Recipe"));
            if(taught()&&n.getInt("Minimum")>0){
                minimum=Math.min(64,n.getInt("Minimum"));
                dish=n.getBoolean("Dish");
                reading=n.contains("Reading")?n.getInt("Reading"):dish?NO_DISH:NO_BARREL;
            }
        }
        @Override public CompoundTag getUpdateTag(){
            var n=new CompoundTag();
            writeState(n,true);
            return n;
        }
        @Override public ClientboundBlockEntityDataPacket getUpdatePacket(){return ClientboundBlockEntityDataPacket.create(this);}
    }
}
