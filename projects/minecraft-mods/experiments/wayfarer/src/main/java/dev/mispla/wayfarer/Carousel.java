package dev.mispla.wayfarer;

import java.util.List;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.ChatFormatting;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.*;
import net.minecraft.util.Mth;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.*;
import net.minecraft.world.phys.shapes.*;

import static dev.mispla.wayfarer.Interior.FRONT;

/** Four real pockets share one outlet. Only the index moves, never the inventory. */
final class Carousel extends BaseEntityBlock {
    static Carousel BLOCK;
    static BlockEntityType<Wheel> TYPE;
    private static final VoxelShape BODY = box(0,0,0,16,9,16);

    private Carousel() {
        super(Properties.of().noOcclusion().strength(2).sound(SoundType.WOOD).pushReaction(PushReaction.BLOCK));
    }

    static void register() {
        BLOCK=new Carousel();
        Registry.register(BuiltInRegistries.BLOCK,Wayfarer.id("carousel"),BLOCK);
        Registry.register(BuiltInRegistries.ITEM,Wayfarer.id("carousel"),new BlockItem(BLOCK,new Item.Properties()));
        TYPE=Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE,Wayfarer.id("carousel"),
            FabricBlockEntityTypeBuilder.create(Wheel::new,BLOCK).build());
        ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.TOOLS_AND_UTILITIES).register(e->e.accept(BLOCK));
    }

    @Override public void appendHoverText(ItemStack stack,BlockGetter w,List<Component> lines,TooltipFlag flags) {
        lines.add(Component.translatable("tooltip.wayfarer.carousel").withStyle(ChatFormatting.AQUA));
        lines.add(Component.translatable("tooltip.wayfarer.carousel.pulse").withStyle(ChatFormatting.GOLD));
        lines.add(Component.translatable("tooltip.wayfarer.carousel.clip").withStyle(ChatFormatting.YELLOW));
        lines.add(Component.translatable("tooltip.wayfarer.carousel.filter").withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("tooltip.wayfarer.carousel.turn").withStyle(ChatFormatting.GOLD));
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){b.add(FRONT);}
    @Override public BlockState getStateForPlacement(BlockPlaceContext c) {
        Direction into=c.getClickedFace().getOpposite();
        return defaultBlockState().setValue(FRONT,into.getAxis().isHorizontal()?into:c.getHorizontalDirection());
    }
    @Override public BlockState rotate(BlockState s,Rotation r){return s.setValue(FRONT,r.rotate(s.getValue(FRONT)));}
    @Override public BlockState mirror(BlockState s,Mirror m){return s.rotate(m.getRotation(s.getValue(FRONT)));}
    @Override public RenderShape getRenderShape(BlockState s){return RenderShape.MODEL;}
    @Override public VoxelShape getShape(BlockState s,BlockGetter w,BlockPos p,CollisionContext c){return BODY;}
    @Override public BlockEntity newBlockEntity(BlockPos p,BlockState s){return new Wheel(p,s);}
    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level w,BlockState s,BlockEntityType<T> t) {
        return w.isClientSide?createTickerHelper(t,TYPE,(level,pos,state,wheel)->wheel.animate())
                :createTickerHelper(t,TYPE,(level,pos,state,wheel)->wheel.tick());
    }
    @Override public void onRemove(BlockState s,Level w,BlockPos pos,BlockState next,boolean moving) {
        if(!next.is(this)&&!w.isClientSide&&w.getBlockEntity(pos) instanceof Wheel wheel)
            Containers.dropContents(w,pos,wheel.items);
        super.onRemove(s,w,pos,next,moving);
    }
    @Override public boolean hasAnalogOutputSignal(BlockState s){return true;}
    @Override public int getAnalogOutputSignal(BlockState s,Level w,BlockPos pos) {
        return w.getBlockEntity(pos) instanceof Wheel wheel&&wheel.waiting?15:0;
    }
    @Override public void neighborChanged(BlockState s,Level w,BlockPos pos,Block block,BlockPos from,boolean moved) {
        if(!w.isClientSide&&w.getBlockEntity(pos) instanceof Wheel wheel)wheel.power(w.hasNeighborSignal(pos));
    }
    @Override public InteractionResult use(BlockState s,Level w,BlockPos pos,Player player,InteractionHand hand,BlockHitResult hit) {
        if(hand!=InteractionHand.MAIN_HAND)return InteractionResult.PASS;
        if(player instanceof ServerPlayer p&&w.getBlockEntity(pos) instanceof Wheel wheel
                &&p.mayBuild()&&Interior.inReach(p,pos)&&w.mayInteract(p,pos))wheel.tap(p,hit.getLocation());
        return InteractionResult.sidedSuccess(w.isClientSide);
    }

    static final class Wheel extends BlockEntity implements WorldlyContainer {
        private static final int[] NONE={}, ALL={0,1,2,3};
        private final NonNullList<ItemStack> items=NonNullList.withSize(4,ItemStack.EMPTY);
        private int front, target=-1, ticks;
        // Remaining dish numbers for one accepted set. The stacks never leave
        // their dishes until the receiver accepts each individual handoff.
        private int remaining;
        // Each clip holds the last real item. No filter inventory or duplicated stack.
        private int clips;
        private boolean filtered;
        private final ToolRest[] rests=new ToolRest[4];
        private boolean powered, waiting, stopping, forPress;
        // Clients count their own short strokes. Server clock corrections may jump
        // across an entire turn. Neither display field is a second inventory or job.
        private int pose, sinceDispatch=8;
        private static final int RECEIPT=1;
        private int received, glow;

        Wheel(BlockPos pos,BlockState s){super(TYPE,pos,s);}
        Direction outlet(){return getBlockState().getValue(FRONT);}
        boolean waiting(){return waiting;}
        int target(){return target;}
        int front(){return front;}
        int receipt(){return glow>0?received:-1;}
        void showReceipt(int slot){
            if(level!=null&&!level.isClientSide)level.blockEvent(worldPosition,BLOCK,RECEIPT,slot);
        }
        @Override public boolean triggerEvent(int event,int slot){
            if(event!=RECEIPT||slot<0||slot>=items.size())return super.triggerEvent(event,slot);
            if(level!=null&&level.isClientSide){received=slot;glow=16;}
            return true;
        }
        void animate(){
            if(glow>0)glow--;
            if(sinceDispatch<8)sinceDispatch++;
            if(!stowed()&&!waiting)pose+=Integer.compare(stopping?turnTime():duration(),pose);
        }
        float handoff(double partial) {
            return sinceDispatch>=8?0:1-SlidePlan.ease((sinceDispatch+partial)/8);
        }
        public BlockPos blockedAt(){return waiting?worldPosition.relative(outlet()):null;}
        public boolean stowed(){return target<0;}
        public boolean readyForAssembly(){return stowed()&&isEmpty();}

        // This call may be repeated by a helm. A cancelled push must never reach deposit().
        public boolean requestStow(ServerPlayer p) {
            if(level==null||level!=p.serverLevel()||!p.mayBuild()||p.isSpectator()||!level.mayInteract(p,worldPosition))return false;
            if(!stowed()&&!stopping)cancel();
            return true;
        }
        private void cancel() {
            remaining=0;
            waiting=false;
            stopping=true;
            setChanged();
        }

        // Slot zero starts on the spout. Slots increase clockwise from above.
        private int turns(){return stowed()?0:Math.floorMod(target-front+1,4)-1;}
        private int turnTime(){return 3+9*Math.abs(turns());}
        private int duration(){return turnTime()+7;}
        private double phase(double partial) {
            if(waiting)return ticks;
            return pose+partial*Integer.compare(stopping?turnTime():duration(),pose);
        }
        float index(double partial){return front+turns()*SlidePlan.ease(phase(partial)/turnTime());}
        float push(double partial){return stowed()?0:SlidePlan.ease((phase(partial)-turnTime())/7);}

        private Direction rim(Vec3 hit) {
            var d=hit.subtract(Vec3.atCenterOf(worldPosition));
            double r=Math.max(Math.abs(d.x),Math.abs(d.z));
            return r<.115||r>.501?null:Direction.getNearest(d.x,0,d.z);
        }
        int at(Vec3 hit) {
            Direction side=rim(hit);
            return side==null?-1:(front+side.get2DDataValue()-outlet().get2DDataValue())&3;
        }
        void redirect(ServerPlayer p,Vec3 hit){
            if(level!=p.serverLevel()||!p.mayBuild()||p.isSpectator()||!Interior.inReach(p,worldPosition)
                    ||!level.mayInteract(p,worldPosition))return;
            if(!stowed()){say(p,waiting?"wait":"busy");return;}
            var side=rim(hit);
            if(side==null){say(p,"aim_rim");return;}
            if(side==outlet()){say(p,"same");return;}
            var dest=worldPosition.relative(side);
            if(!ShuttleSpace.local(level,worldPosition,dest)||!level.mayInteract(p,dest)){
                say(p,"unavailable");return;
            }
            // Move only the spout. The dish under the pointer becomes the front,
            // keeping every world position, panel binding and filter in place.
            int newFront=at(hit);
            if(!level.setBlock(worldPosition,getBlockState().setValue(FRONT,side),Block.UPDATE_CLIENTS))return;
            front=newFront;
            setChanged();
            sound(Wayfarer.PAWL,1.17f);
            say(p,"turned");
        }
        boolean clipped(int slot){return (clips&(1<<slot))!=0;}
        int available(int slot){return getItem(slot).getCount()-(clipped(slot)?1:0);}
        boolean clip(int slot) {
            var stack=getItem(slot);
            if(!stowed()||stack.isEmpty()||stack.getMaxStackSize()<2)return false;
            clips^=1<<slot;
            setChanged();
            return true;
        }
        boolean filtered(){return filtered;}
        boolean hasMarks(){
            if(clips!=0)return true;
            for(var rest:rests)if(rest!=null)return true;
            return false;
        }
        boolean toggleFilter(){
            if(!stowed()||!filtered&&!hasMarks())return false;
            filtered=!filtered;
            setChanged();
            return true;
        }
        ToolRest rest(int slot){return rests[slot];}
        boolean toggleRest(int slot){
            if(!stowed())return false;
            var mark=rests[slot]==null?ToolRest.mark(getItem(slot)):null;
            if(mark==null&&rests[slot]==null)return false;
            rests[slot]=mark;
            setChanged();
            return true;
        }
        int next() {
            for(int n=1;n<=4;n++)if(available((front+n)&3)>0)return (front+n)&3;
            return -1;
        }
        static final int AMBIGUOUS=-2;
        // A guide only. Prefer a free exact rest, then the occupied one. Point
        // at a different name only when there is a single rest of that type.
        int toolGuide(ItemStack held){
            int taken=-1,sole=-1;
            for(int i=0;i<rests.length;i++){
                var rest=rests[i];
                if(rest==null||!held.is(rest.item()))continue;
                if(rest.fits(held)){
                    if(getItem(i).isEmpty())return i;
                    if(taken<0)taken=i;
                }
                sole=sole==-1?i:AMBIGUOUS;
            }
            return taken>=0?taken:sole;
        }
        // Only the server has the full sample tags. Diagnose after a failed
        // return, never choose a destination based on the display stacks.
        String returnMiss(ItemStack held){
            int slot=toolGuide(held);
            if(slot==AMBIGUOUS||slot>=0&&!rest(slot).fits(held))return "tool_name";
            if(slot>=0)return "tool_taken";
            boolean variant=false;
            for(int i=0;i<items.size();i++){
                if(!clipped(i)||!getItem(i).is(held.getItem()))continue;
                if(ItemStack.isSameItemSameTags(getItem(i),held))return "sample_full";
                variant=true;
            }
            return variant?"sample_variant":"no_room";
        }
        // A blind return may top up one taught dish, never a spare. Use the
        // same port rules as a hopper, even when general intake is open.
        int returnToMark(ItemStack held){
            if(held.isEmpty()||!hasMarks())return -1;
            int slot=Linkage.receiver(this,held.copyWithCount(1),Direction.UP);
            if(slot<0||!clipped(slot)&&rest(slot)==null)return -1;
            loadDish(slot,held);
            return slot;
        }
        private ItemStack loadDish(int slot,ItemStack held){
            int count=getItem(slot).getCount();
            var stack=held.split(Math.min(held.getMaxStackSize()-count,held.getCount()));
            stack.grow(count);
            setItem(slot,stack);
            return stack;
        }
        private void tap(ServerPlayer p,Vec3 hit) {
            var held=p.getMainHandItem();
            if(held.is(Shuttle.RULE)&&OrderPanel.tryBind(p,this))return;
            if(!stowed()&&!stopping&&held.isEmpty()&&p.isShiftKeyDown()){
                cancel();
                say(p,"cancel");
                return;
            }
            if(!stowed()){say(p,waiting?"wait":"busy");return;}
            int slot=at(hit);
            if(held.is(Shuttle.RULE)){
                if(slot<0){
                    if(!toggleFilter()){say(p,"clip_aim");return;}
                    sound(Wayfarer.PAWL,filtered?1.36f:.88f);
                    say(p,filtered?"filter_on":"filter_off");
                    return;
                }
                var before=rest(slot);
                if(toggleRest(slot)){
                    sound(Wayfarer.PAWL,before==null?1.42f:.89f);
                    say(p,before==null?"mark_rest":"free_rest",(before==null?rest(slot):before).label());
                    return;
                }
                if(getItem(slot).isEmpty()){say(p,"clip_aim");return;}
                if(!clip(slot)){say(p,"single");return;}
                sound(Wayfarer.PAWL,clipped(slot)?1.42f:.89f);
                say(p,clipped(slot)?"pin":"unpin",getItem(slot).getHoverName(),available(slot));
                return;
            }
            if(!held.isEmpty()){
                if(slot<0){
                    var center=Vec3.atCenterOf(worldPosition);
                    if(!hasMarks()||Math.abs(hit.x-center.x)>=.115||Math.abs(hit.z-center.z)>=.115){say(p,"edge");return;}
                    int before=held.getCount();
                    int home=returnToMark(held);
                    if(home<0){
                        if(spare(held,-1)>=0&&partNeed(held)>0)say(p,"feed_rim",held.getItem().getDescription());
                        else say(p,returnMiss(held));
                        return;
                    }
                    showReceipt(home);
                    sound(Wayfarer.PAWL,1.24f);
                    say(p,"returned",getItem(home).getHoverName(),before-held.getCount(),held.getCount());
                    return;
                }
                if(rest(slot)!=null&&!rest(slot).fits(held)){say(p,"reserved",rest(slot).label());return;}
                var old=getItem(slot);
                int space=held.getMaxStackSize()-old.getCount();
                if(space<=0||!old.isEmpty()&&!ItemStack.isSameItemSameTags(held,old)){say(p,"occupied");return;}
                var stack=loadDish(slot,held);
                sound(Wayfarer.PAWL,1.24f);
                say(p,"loaded",stack.getHoverName(),stack.getCount());
                return;
            }
            if(slot<0)slot=next();
            if(slot<0||getItem(slot).isEmpty()){say(p,"load");return;}
            if(p.isShiftKeyDown()) {
                var stack=removeItem(slot,getItem(slot).getCount());
                if(!p.getInventory().add(stack))p.drop(stack,false);
                sound(Wayfarer.PAWL,1.35f);
            }else sendOne(p,slot);
        }
        boolean canOperate(ServerPlayer p,int slot) {
            return level==p.serverLevel()&&p.mayBuild()&&!p.isSpectator()&&slot>=0&&slot<items.size()
                    &&level.mayInteract(p,worldPosition)&&level.mayInteract(p,worldPosition.relative(outlet()));
        }
        int recallKey(){return stopping||forPress?-1:target;}
        boolean withdraw(int slot) {
            if(slot<0||slot!=recallKey())return false;
            cancel();
            return true;
        }
        void recall(ServerPlayer p,int slot) {
            if(canOperate(p,slot))say(p,withdraw(slot)?"cancel":"not_pending");
        }
        boolean sendOne(ServerPlayer p,int slot) {
            if(!canOperate(p,slot))return false;
            if(!stowed()){say(p,waiting?"wait":"busy");return false;}
            if(getItem(slot).isEmpty())return false;
            if(available(slot)<=0){say(p,"restock",getItem(slot).getHoverName());return false;}
            request(slot);
            say(p,"send",getItem(slot).getHoverName());
            return true;
        }
        private void say(ServerPlayer p,String key,Object... args) {
            p.displayClientMessage(Component.translatable("message.wayfarer.carousel."+key,args),true);
        }
        private void sound(SoundEvent event,float pitch) {
            level.playSound(null,worldPosition,event,SoundSource.BLOCKS,.30f,pitch);
        }
        private void power(boolean now) {
            if(powered==now)return;
            powered=now;
            setChanged();
            if(now&&stowed())pulse(next());
        }
        boolean pulse(int slot){return pulse(slot,0);}
        boolean pulse(int slot,int set){
            if(!stowed()||slot<0||slot>=items.size()||available(slot)<=0)return false;
            if(set!=0){
                if((set&~15)!=0||(set&(1<<slot))==0)return false;
                for(int i=0;i<4;i++)if((set&(1<<i))!=0&&available(i)<=0)return false;
            }
            remaining=set&~(1<<slot);
            request(slot);
            return true;
        }
        boolean queued(int slot){return (remaining&(1<<slot))!=0;}
        boolean deliverTo(Container box){
            if(stowed()||stopping||ticks<duration()||available(target)<=0)return false;
            if(forPress&&(!(box instanceof PatternPress.Bed bed)||!feeds(bed)))return false;
            var stack=getItem(target);
            if(!Linkage.deposit(box,stack.copyWithCount(1),outlet().getOpposite()))return false;
            stack.shrink(1);
            // Physical key order starting at the knot, wrapping once.
            for(int step=1;step<4;step++){
                int next=(target+step)&3;
                if(!queued(next))continue;
                front=target;
                waiting=false;
                remaining&=~(1<<next);
                request(next);
                return true;
            }
            finish();
            return true;
        }
        // A press only asks for material at its two sides or back. Recheck the port
        // before handing over, since another feeder may fill the last space in flight.
        private boolean feeds(PatternPress.Bed bed) {
            return bed.ordering()&&bed.getBlockState().getValue(PatternPress.FRONT)!=outlet().getOpposite();
        }
        // A hint for hand loading only. A hub tap still requires a mark.
        // Display stacks omit tags, so never infer a merge from an item id.
        int spare(ItemStack held,int aim){
            if(!stowed()||held.isEmpty()||held.getMaxStackSize()<2)return -1;
            for(var item:items)if(item.is(held.getItem()))return -1;
            if(aim>=0&&vacant(aim))return aim;
            if(vacant(front))return front;
            for(int i=0;i<items.size();i++)if(vacant(i))return i;
            return -1;
        }
        private boolean vacant(int i){
            return getItem(i).isEmpty()&&rest(i)==null;
        }
        int partNeed(ItemStack held){
            var dest=worldPosition.relative(outlet());
            if(level==null||!ShuttleSpace.local(level,worldPosition,dest)
                    ||!(level.getBlockEntity(dest) instanceof PatternPress.Bed bed))return 0;
            return missingAt(bed,held);
        }
        int missingAt(PatternPress.Bed bed,ItemStack held){
            return feeds(bed)&&!held.isEmpty()?bed.missing(held.getItem()):0;
        }
        int selectFor(PatternPress.Bed bed) {
            if(!stowed()||!feeds(bed))return -1;
            for(int i=0;i<9;i++)for(int slot=0;slot<items.size();slot++)
                if(available(slot)>0&&bed.canPlaceItemThroughFace(i,getItem(slot),outlet().getOpposite()))return slot;
            return -1;
        }
        boolean offerTo(PatternPress.Bed bed) {
            if(level==null||level.isClientSide||isRemoved()||bed==null||bed.isRemoved()||bed.getLevel()!=level)return false;
            var dest=worldPosition.relative(outlet());
            if(!dest.equals(bed.getBlockPos())||!ShuttleSpace.local(level,worldPosition,dest)
                    ||level.getBlockEntity(dest)!=bed)return false;
            int slot=selectFor(bed);
            if(slot<0)return false;
            forPress=true;
            request(slot);
            return true;
        }
        private void request(int slot) {
            target=slot;
            ticks=0;
            setChanged();
            if(level!=null)sound(Wayfarer.SERVO,1.42f);
        }
        private void finish() {
            front=target;
            target=-1;
            ticks=0;
            waiting=stopping=forPress=false;
            remaining=0;
            setChanged();
            if(level!=null)sound(Wayfarer.PAWL,1.08f);
        }
        private void tick() {
            if(stowed())return;
            if(stopping) {
                ticks+=Integer.compare(turnTime(),ticks);
                if(ticks==turnTime())finish();
                else level.blockEntityChanged(worldPosition);
                return;
            }
            if(ticks<duration()){
                ticks++;
                level.blockEntityChanged(worldPosition);
                if(ticks==turnTime())sound(SoundEvents.CHAIN_HIT,1.52f);
                if(ticks<duration())return;
            }else if(level.getGameTime()%8!=0)return;
            if(available(target)<=0){finish();return;}
            var dest=worldPosition.relative(outlet());
            // Keep the selected stack in its own pocket until one real item is accepted.
            var receiver=ShuttleSpace.local(level,worldPosition,dest)?level.getBlockEntity(dest):null;
            if(receiver instanceof Container box&&deliverTo(box))return;
            if(forPress)cancel();
            else if(!waiting){
                waiting=true;
                setChanged();
                sound(SoundEvents.CHAIN_HIT,.65f);
            }
        }

        // A hopper can grow a retained stack and call setChanged without calling setItem.
        @Override public void setChanged() {
            super.setChanged();
            if(level!=null&&!level.isClientSide)level.sendBlockUpdated(worldPosition,getBlockState(),getBlockState(),Block.UPDATE_CLIENTS);
        }
        @Override public int[] getSlotsForFace(Direction side) {
            return side==Direction.UP||side==outlet().getOpposite()?ALL:NONE;
        }
        @Override public boolean canPlaceItemThroughFace(int i,ItemStack item,Direction side) {
            return getSlotsForFace(side)==ALL&&canPlaceItem(i,item);
        }
        @Override public boolean canPlaceItem(int i,ItemStack stack) {
            if(!stowed()||stack.isEmpty())return false;
            // Automated returns go to marked places even if an earlier dish is empty.
            // A player can still deliberately put a tool on an unmarked dish.
            if(rest(i)!=null)return getItem(i).isEmpty()&&rest(i).fits(stack);
            for(var mark:rests)if(mark!=null&&mark.fits(stack))return false;
            if(clips!=0)for(int n=0;n<items.size();n++)
                if(clipped(n)&&ItemStack.isSameItemSameTags(getItem(n),stack))
                    return clipped(i)&&ItemStack.isSameItemSameTags(getItem(i),stack);
            // Removing the last sample closes automatic intake until a new mark is set.
            // Hand placement remains available to teach the next selection.
            if(filtered)return false;
            var old=getItem(i);
            if(!old.isEmpty())return ItemStack.isSameItemSameTags(old,stack);
            for(var other:items)
                if(ItemStack.isSameItemSameTags(other,stack)&&other.getCount()<other.getMaxStackSize())return false;
            return true;
        }
        @Override public boolean canTakeItemThroughFace(int i,ItemStack item,Direction side){return false;}
        @Override public boolean stillValid(Player p){return false;}
        @Override public int getContainerSize(){return items.size();}
        @Override public boolean isEmpty(){return items.stream().allMatch(ItemStack::isEmpty);}
        @Override public ItemStack getItem(int i){return items.get(i);}
        @Override public ItemStack removeItem(int i,int count) {
            var result=ContainerHelper.removeItem(items,i,count);
            if(getItem(i).isEmpty())clips&=~(1<<i);
            if(!result.isEmpty())setChanged();
            return result;
        }
        @Override public ItemStack removeItemNoUpdate(int i){
            clips&=~(1<<i);
            return ContainerHelper.takeItem(items,i);
        }
        @Override public void setItem(int i,ItemStack item){
            if(!ItemStack.isSameItemSameTags(item,getItem(i)))clips&=~(1<<i);
            if(!item.isEmpty()&&rest(i)!=null&&!rest(i).fits(item))rests[i]=null;
            items.set(i,item);
            setChanged();
        }
        @Override public void clearContent(){
            clips=0;
            java.util.Arrays.fill(rests,null);
            items.clear();
            setChanged();
        }

        @Override protected void saveAdditional(CompoundTag n) {
            super.saveAdditional(n);
            writeState(n,false);
        }
        private void writeState(CompoundTag n,boolean display){
            ContainerHelper.saveAllItems(n,display?DisplayStack.of(items):items);
            if(clips!=0)n.putByte("Clips",(byte)clips);
            if(filtered)n.putBoolean("Filtered",true);
            for(int i=0;i<rests.length;i++)if(rests[i]!=null)n.put("ToolRest"+i,rests[i].save());
            n.putInt("Front",front);
            n.putInt("Selection",target);
            n.putInt("Ticks",ticks);
            if(forPress)n.putBoolean("ForPress",true);
            if(remaining!=0)n.putByte("Remaining",(byte)remaining);
            n.putBoolean("Powered",powered);
            n.putBoolean("Waiting",waiting);
            n.putBoolean("Stopping",stopping);
            // Retain the existing field for clients that predate local animation.
            n.putLong("Clock",level==null?0:level.getGameTime());
        }
        @Override public void load(CompoundTag n) {
            super.load(n);
            int previous=target, originalFront=front;
            int stock=previous<0?0:getItem(previous).getCount();
            items.clear();
            ContainerHelper.loadAllItems(n,items);
            clips=n.getByte("Clips")&15;
            filtered=n.getBoolean("Filtered");
            for(int i=0;i<items.size();i++)
                if(getItem(i).isEmpty()||getItem(i).getMaxStackSize()<2)clips&=~(1<<i);
            for(int i=0;i<rests.length;i++){
                String key="ToolRest"+i;
                var mark=n.contains(key)?ToolRest.read(n.getCompound(key)):null;
                rests[i]=mark!=null&&!getItem(i).isEmpty()&&!mark.fits(getItem(i))?null:mark;
            }
            front=n.getInt("Front")&3;
            target=n.contains("Selection")?Mth.clamp(n.getInt("Selection"),-1,3):-1;
            ticks=stowed()?0:Mth.clamp(n.getInt("Ticks"),0,duration());
            stopping=!stowed()&&n.getBoolean("Stopping");
            waiting=!stopping&&ticks==duration()&&n.getBoolean("Waiting");
            forPress=!stowed()&&n.getBoolean("ForPress");
            int rest=n.getByte("Remaining");
            remaining=stowed()||forPress||stopping||rest<1||rest>15||(rest&(1<<target))!=0?0:rest;
            powered=n.getBoolean("Powered");
            // A power edge or identical packet should not turn a running dial back.
            if(previous!=target||originalFront!=front||stowed()||waiting)pose=ticks;
            else if(!stopping)pose=Math.max(pose,ticks);
            if(previous<0&&originalFront!=front)sinceDispatch=8;
            if(level!=null&&level.isClientSide&&previous==front&&previous!=target
                    &&stock==getItem(front).getCount()+1&&!n.getBoolean("Stopping"))
                sinceDispatch=0;
        }
        @Override public CompoundTag getUpdateTag(){
            var n=new CompoundTag();
            writeState(n,true);
            return n;
        }
        @Override public ClientboundBlockEntityDataPacket getUpdatePacket(){return ClientboundBlockEntityDataPacket.create(this);}
    }
}
