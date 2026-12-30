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
        return w.isClientSide?null:createTickerHelper(t,TYPE,(level,pos,state,wheel)->wheel.tick());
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

    static final class Wheel extends BlockEntity implements WorldlyContainer,DeckFixture {
        private static final int[] NONE={}, ALL={0,1,2,3};
        private final NonNullList<ItemStack> items=NonNullList.withSize(4,ItemStack.EMPTY);
        private int front, target=-1, ticks;
        private boolean powered, waiting, stopping;
        private long stamp;
        // Visual transition on the client only. Never persisted, never an inventory.
        private long lastDispatch=-1;

        Wheel(BlockPos pos,BlockState s){super(TYPE,pos,s);}
        Direction outlet(){return getBlockState().getValue(FRONT);}
        boolean waiting(){return waiting;}
        int target(){return target;}
        int front(){return front;}
        float handoff(double now) {
            if(lastDispatch<0||now<lastDispatch||now>=lastDispatch+8)return 0;
            return 1-SlidePlan.ease((now-lastDispatch)/8);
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
            waiting=false;
            stopping=true;
            setChanged();
        }

        // Slot zero starts on the spout. Slots increase clockwise from above.
        private int turns(){return stowed()?0:Math.floorMod(target-front+1,4)-1;}
        private int turnTime(){return 3+9*Math.abs(turns());}
        private int duration(){return turnTime()+7;}
        private double phase(double now) {
            if(waiting)return ticks;
            double elapsed=Math.max(0,now-stamp);
            if(!stopping)return ticks+elapsed;
            return ticks<turnTime()?Math.min(turnTime(),ticks+elapsed):Math.max(turnTime(),ticks-elapsed);
        }
        float index(double now){return front+turns()*SlidePlan.ease(phase(now)/turnTime());}
        float push(double now){return stowed()?0:SlidePlan.ease((phase(now)-turnTime())/7);}

        int at(Vec3 hit) {
            var d=hit.subtract(Vec3.atCenterOf(worldPosition));
            if(Math.max(Math.abs(d.x),Math.abs(d.z))<.115)return -1;
            Direction side=Direction.getNearest(d.x,0,d.z);
            return (front+side.get2DDataValue()-outlet().get2DDataValue())&3;
        }
        int next() {
            for(int n=1;n<=4;n++)if(!getItem((front+n)&3).isEmpty())return (front+n)&3;
            return -1;
        }
        private void tap(ServerPlayer p,Vec3 hit) {
            var held=p.getMainHandItem();
            if(held.is(Shuttle.RULE)){OrderPanel.bind(p,this);return;}
            if(!stowed()&&!stopping&&held.isEmpty()&&p.isShiftKeyDown()){
                cancel();
                say(p,"cancel");
                return;
            }
            if(!stowed()){say(p,waiting?"wait":"busy");return;}
            int slot=at(hit);
            if(!held.isEmpty()){
                if(slot<0){say(p,"edge");return;}
                var old=getItem(slot);
                int space=held.getMaxStackSize()-old.getCount();
                if(space<=0||!old.isEmpty()&&!ItemStack.isSameItemSameTags(held,old)){say(p,"occupied");return;}
                int n=Math.min(space,held.getCount());
                var stack=held.split(n);
                stack.grow(old.getCount());
                setItem(slot,stack);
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
        boolean sendOne(ServerPlayer p,int slot) {
            if(level!=p.serverLevel()||!p.mayBuild()||p.isSpectator()||slot<0||slot>=items.size()
                    ||!level.mayInteract(p,worldPosition)||!level.mayInteract(p,worldPosition.relative(outlet())))return false;
            if(!stowed()){say(p,waiting?"wait":"busy");return false;}
            if(getItem(slot).isEmpty())return false;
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
            if(now&&stowed()&&!isEmpty())request(next());
        }
        private void request(int slot) {
            target=slot;
            ticks=0;
            setChanged();
            sound(Wayfarer.SERVO,1.42f);
        }
        private void finish() {
            front=target;
            target=-1;
            ticks=0;
            waiting=stopping=false;
            setChanged();
            sound(Wayfarer.PAWL,1.08f);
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
            var stack=getItem(target);
            if(stack.isEmpty()){finish();return;}
            var dest=worldPosition.relative(outlet());
            // Keep the selected stack in its own pocket until one real item is accepted.
            if(ShuttleSpace.local(level,worldPosition,dest)&&level.getBlockEntity(dest) instanceof Container box
                    &&Linkage.deposit(box,stack.copyWithCount(1),outlet().getOpposite())) {
                stack.shrink(1);
                finish();
            }else if(!waiting){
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
            if(!result.isEmpty())setChanged();
            return result;
        }
        @Override public ItemStack removeItemNoUpdate(int i){return ContainerHelper.takeItem(items,i);}
        @Override public void setItem(int i,ItemStack item){items.set(i,item);setChanged();}
        @Override public void clearContent(){items.clear();setChanged();}

        @Override protected void saveAdditional(CompoundTag n) {
            super.saveAdditional(n);
            writeState(n,false);
        }
        private void writeState(CompoundTag n,boolean display){
            ContainerHelper.saveAllItems(n,display?DisplayStack.of(items):items);
            n.putInt("Front",front);
            n.putInt("Selection",target);
            n.putInt("Ticks",ticks);
            n.putBoolean("Powered",powered);
            n.putBoolean("Waiting",waiting);
            n.putBoolean("Stopping",stopping);
            n.putLong("Clock",level==null?0:level.getGameTime());
        }
        @Override public void load(CompoundTag n) {
            super.load(n);
            int previous=target;
            int stock=previous<0?0:getItem(previous).getCount();
            items.clear();
            ContainerHelper.loadAllItems(n,items);
            front=n.getInt("Front")&3;
            target=n.contains("Selection")?Mth.clamp(n.getInt("Selection"),-1,3):-1;
            ticks=stowed()?0:Mth.clamp(n.getInt("Ticks"),0,duration());
            stopping=!stowed()&&n.getBoolean("Stopping");
            waiting=!stopping&&ticks==duration()&&n.getBoolean("Waiting");
            powered=n.getBoolean("Powered");
            stamp=n.getLong("Clock");
            if(level!=null&&level.isClientSide&&previous==front&&stowed()
                    &&stock==getItem(front).getCount()+1&&!n.getBoolean("Stopping"))
                lastDispatch=level.getGameTime();
        }
        @Override public CompoundTag getUpdateTag(){
            var n=new CompoundTag();
            writeState(n,true);
            return n;
        }
        @Override public ClientboundBlockEntityDataPacket getUpdatePacket(){return ClientboundBlockEntityDataPacket.create(this);}
    }
}
