package dev.mispla.wayfarer;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.network.protocol.game.ClientboundBundlePacket;
import net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.*;

import static net.minecraft.world.level.block.state.properties.BlockStateProperties.LIT;

/** A one-place pass. All motion is inside the fixed counter, including both stops. */
final class ServingCounter extends HorizontalDirectionalBlock implements EntityBlock {
    private static final VoxelShape BODY=box(0,0,0,16,11,16);

    ServingCounter(){
        super(Properties.of().strength(2).sound(SoundType.WOOD).noOcclusion()
            .pushReaction(PushReaction.BLOCK).lightLevel(s->s.getValue(LIT)?11:0));
        registerDefaultState(defaultBlockState().setValue(FACING,Direction.SOUTH).setValue(LIT,false));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){b.add(FACING,LIT);}
    @Override public BlockState getStateForPlacement(BlockPlaceContext c){
        return defaultBlockState().setValue(FACING,c.getHorizontalDirection().getOpposite());
    }
    @Override public BlockState rotate(BlockState s,Rotation r){return s.setValue(FACING,r.rotate(s.getValue(FACING)));}
    @Override public BlockState mirror(BlockState s,Mirror m){return s.rotate(m.getRotation(s.getValue(FACING)));}
    @Override public VoxelShape getShape(BlockState s,BlockGetter w,BlockPos p,CollisionContext c){return BODY;}
    @Override public BlockEntity newBlockEntity(BlockPos p,BlockState s){return new Tray(p,s);}

    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level w,BlockState state,BlockEntityType<T> type){
        if(type!=Wayfarer.TRAY_TYPE)return null;
        return (level,pos,s,entity)->((Tray)entity).advance(level,s);
    }

    @Override public boolean hasAnalogOutputSignal(BlockState s){return true;}
    @Override public int getAnalogOutputSignal(BlockState s,Level w,BlockPos p){
        return s.getValue(LIT)&&w.getBlockEntity(p) instanceof Tray t&&t.presented()?15:0;
    }

    @Override public void onRemove(BlockState s,Level w,BlockPos p,BlockState next,boolean piston){
        if(!w.isClientSide&&!next.is(this)&&w.getBlockEntity(p) instanceof Tray tray){
            Containers.dropContents(w,p,tray);
            w.updateNeighbourForOutputSignal(p,this);
        }
        super.onRemove(s,w,p,next,piston);
    }

    @Override public void appendHoverText(ItemStack stack,BlockGetter w,List<Component> lines,TooltipFlag flags){
        lines.add(Component.translatable("tooltip.wayfarer.serving_counter").withStyle(ChatFormatting.AQUA));
        lines.add(Component.translatable("tooltip.wayfarer.serving_counter.feed").withStyle(ChatFormatting.GOLD));
    }

    @Override public InteractionResult use(BlockState s,Level w,BlockPos p,Player player,InteractionHand hand,BlockHitResult hit){
        if(hand!=InteractionHand.MAIN_HAND||player.isShiftKeyDown())return InteractionResult.PASS;
        if(player instanceof ServerPlayer sp){
            if(!sp.mayBuild()||!w.mayInteract(sp,p)||!Interior.inReach(sp,p)||
                !(w.getBlockEntity(p) instanceof Tray t))return InteractionResult.FAIL;
            var held=sp.getMainHandItem();
            if(held.isEmpty()&&t.presented()){
                collect(sp,t);
                w.playSound(null,p,SoundEvents.ITEM_FRAME_REMOVE_ITEM,SoundSource.BLOCKS,.22f,1.12f);
            }else if(t.canPlaceItem(0,held)){
                t.setItem(0,held.split(1));
            }else{
                String tip=t.readyForAssembly()?"empty":t.presented()?"take":"wait";
                sp.displayClientMessage(Component.translatable("message.wayfarer.counter."+tip,t.cargo.getHoverName()),true);
            }
        }
        return InteractionResult.sidedSuccess(w.isClientSide);
    }

    // The taker must see the tray empty and the selected slot fill in the
    // same client task. Other viewers only get the tray's normal update.
    private static void collect(ServerPlayer player,Tray tray){
        var menu=player.containerMenu;
        var bag=player.getInventory();
        var slot=menu.findSlot(bag,bag.selected);
        var item=tray.removeItem(0,1);
        player.setItemInHand(InteractionHand.MAIN_HAND,item);
        var empty=tray.getUpdatePacket();
        if(slot.isPresent()){
            int index=slot.getAsInt();
            var filled=new ClientboundContainerSetSlotPacket(menu.containerId,menu.incrementStateId(),index,item);
            player.connection.send(new ClientboundBundlePacket(List.of(empty,filled)));
            menu.setRemoteSlot(index,item);
        }else player.connection.send(empty);
        // Retain vanilla listeners and any unrelated inventory changes.
        menu.broadcastChanges();
    }

    static final class Tray extends BlockEntity implements WorldlyContainer {
        private static final int[] SLOT={0};
        static final int TRAVEL=20;
        private ItemStack cargo=ItemStack.EMPTY;
        private int step;
        // A display hint set by the sender only after an accepted insertion.
        // It never owns a second stack or participates in save recovery.
        boolean fromRail;
        public void fromShuttle(Direction travel){
            var state=getBlockState();
            fromRail=step==0&&!isEmpty()&&travel==state.getValue(FACING);
            // The tray may have ticked already. Announce acceptance in the same
            // server tick as the sender clears its own display.
            if(level!=null&&!level.isClientSide)level.sendBlockUpdated(worldPosition,state,state,Block.UPDATE_CLIENTS);
        }

        Tray(BlockPos p,BlockState s){super(Wayfarer.TRAY_TYPE,p,s);}
        public boolean readyForAssembly(){return step==0&&isEmpty();}
        boolean presented(){return step==TRAVEL&&!isEmpty();}
        public boolean stowed(){return readyForAssembly()||presented();}

        // Observe committed contents once per tick. A hopper can remove an item and
        // roll back in the same tick if its own destination is full.
        private void advance(Level w,BlockState s){
            if(stowed())return;
            boolean out=!isEmpty();
            boolean start=step==(out?0:TRAVEL);
            step+=out?1:-1;
            if(w.isClientSide)return;
            if(start||stowed()){
                var next=s.setValue(LIT,presented());
                if(next!=s)w.setBlock(worldPosition,next,Block.UPDATE_ALL);
                else w.sendBlockUpdated(worldPosition,s,s,Block.UPDATE_CLIENTS);
                setChanged();
                if(start)w.playSound(null,worldPosition,Wayfarer.JOIN,SoundSource.BLOCKS,.24f,out?.91f:1.09f);
                else if(out)w.playSound(null,worldPosition,SoundEvents.AMETHYST_BLOCK_HIT,SoundSource.BLOCKS,.43f,1.16f);
                else w.playSound(null,worldPosition,Wayfarer.PAWL,SoundSource.BLOCKS,.13f,1.2f);
            }
        }

        float travel(float partial){
            return stowed()?(float)step/TRAVEL:(step+(isEmpty()?-partial:partial))/TRAVEL;
        }

        @Override protected void saveAdditional(CompoundTag tag){
            super.saveAdditional(tag);
            tag.putInt("Step",step);
            if(!isEmpty())tag.put("Serving",cargo.save(new CompoundTag()));
        }
        @Override public void load(CompoundTag tag){
            super.load(tag);
            step=Math.min(TRAVEL,Math.max(0,tag.getInt("Step")));
            cargo=tag.contains("Serving")?ItemStack.of(tag.getCompound("Serving")):ItemStack.EMPTY;
            fromRail=tag.getBoolean("FromRail");
        }
        @Override public CompoundTag getUpdateTag(){
            // Only sync the display, not the pages of a book or a box's nested inventory.
            var tag=new CompoundTag();
            tag.putInt("Step",step);
            if(!isEmpty()){
                if(fromRail&&step<10)tag.putBoolean("FromRail",true);
                tag.put("Serving",display(cargo).save(new CompoundTag()));
            }
            return tag;
        }

        static ItemStack display(ItemStack cargo){
            var show=new ItemStack(cargo.getItem());
            var data=cargo.getTag();
            if(data!=null){
                for(String key:List.of("Damage","Potion","CustomPotionColor","CustomModelData","Trim"))
                    if(data.contains(key))show.getOrCreateTag().put(key,data.get(key).copy());
                var display=data.getCompound("display");
                if(display.contains("color"))show.getOrCreateTagElement("display").putInt("color",display.getInt("color"));
                if(cargo.isEnchanted())show.getOrCreateTag().put("Enchantments",cargo.getEnchantmentTags().copy());
            }
            return show;
        }
        @Override public ClientboundBlockEntityDataPacket getUpdatePacket(){return ClientboundBlockEntityDataPacket.create(this);}

        @Override public int getContainerSize(){return 1;}
        @Override public int getMaxStackSize(){return 1;}
        @Override public boolean isEmpty(){return cargo.isEmpty();}
        @Override public ItemStack getItem(int slot){return slot==0?cargo:ItemStack.EMPTY;}
        @Override public void setItem(int slot,ItemStack item){
            if(slot!=0)return;
            fromRail=false;
            cargo=item;
            setChanged();
        }
        @Override public ItemStack removeItemNoUpdate(int slot){
            if(slot!=0)return ItemStack.EMPTY;
            var taken=cargo;
            cargo=ItemStack.EMPTY;
            return taken;
        }
        @Override public ItemStack removeItem(int slot,int count){
            if(slot!=0||count<=0||isEmpty())return ItemStack.EMPTY;
            var taken=cargo.split(count);
            setChanged();
            return taken;
        }
        @Override public void clearContent(){setItem(0,ItemStack.EMPTY);}
        @Override public boolean stillValid(Player p){
            return p instanceof ServerPlayer sp&&level==sp.level()&&Interior.inReach(sp,worldPosition)
                &&level.getBlockEntity(worldPosition)==this;
        }
        @Override public int[] getSlotsForFace(Direction side){return SLOT;}
        @Override public boolean canPlaceItem(int slot,ItemStack stack){return slot==0&&!stack.isEmpty()&&readyForAssembly();}
        @Override public boolean canPlaceItemThroughFace(int slot,ItemStack stack,Direction side){
            return side!=Direction.DOWN&&canPlaceItem(slot,stack);
        }
        @Override public boolean canTakeItemThroughFace(int slot,ItemStack stack,Direction side){
            return side==Direction.DOWN&&slot==0&&presented();
        }
    }
}
