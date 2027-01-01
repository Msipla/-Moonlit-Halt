package dev.mispla.wayfarer;

import java.util.List;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.ChatFormatting;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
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
import net.minecraft.world.phys.*;
import net.minecraft.world.phys.shapes.*;

import static dev.mispla.wayfarer.Interior.FRONT;

/** A remote face for the four physical pockets. No inventory, tickets or item snapshots. */
final class OrderPanel extends BaseEntityBlock {
    static OrderPanel BLOCK;
    static BlockEntityType<Face> TYPE;
    private static final VoxelShape[] SHAPE={
        box(0,0,0,16,16,4),box(12,0,0,16,16,16),box(0,0,12,16,16,16),box(0,0,0,4,16,16)
    };

    private OrderPanel(){
        super(Properties.of().noOcclusion().strength(1.5f).sound(SoundType.WOOD).pushReaction(PushReaction.BLOCK));
    }
    static void register(){
        BLOCK=new OrderPanel();
        var id=Wayfarer.id("order_panel");
        Registry.register(BuiltInRegistries.BLOCK,id,BLOCK);
        Registry.register(BuiltInRegistries.ITEM,id,new BlockItem(BLOCK,new Item.Properties()));
        TYPE=Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE,id,
            FabricBlockEntityTypeBuilder.create(Face::new,BLOCK).build());
        ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.TOOLS_AND_UTILITIES).register(e->e.accept(BLOCK));
    }

    @Override public void appendHoverText(ItemStack item,BlockGetter w,List<Component> lines,TooltipFlag flags){
        lines.add(Component.translatable("tooltip.wayfarer.order_panel").withStyle(ChatFormatting.AQUA));
        lines.add(Component.translatable("tooltip.wayfarer.order_panel.use").withStyle(ChatFormatting.GOLD));
        lines.add(Component.translatable("tooltip.wayfarer.order_panel.bell").withStyle(ChatFormatting.YELLOW));
        lines.add(Component.translatable("tooltip.wayfarer.order_panel.set").withStyle(ChatFormatting.AQUA));
        lines.add(Component.translatable("tooltip.wayfarer.order_panel.tie").withStyle(ChatFormatting.GOLD));
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){b.add(FRONT);}
    @Override public BlockState getStateForPlacement(BlockPlaceContext c){
        var side=c.getClickedFace();
        return defaultBlockState().setValue(FRONT,side.getAxis().isHorizontal()?side:c.getHorizontalDirection().getOpposite());
    }
    @Override public BlockState rotate(BlockState s,Rotation r){return s.setValue(FRONT,r.rotate(s.getValue(FRONT)));}
    @Override public BlockState mirror(BlockState s,Mirror m){return s.rotate(m.getRotation(s.getValue(FRONT)));}
    @Override public RenderShape getRenderShape(BlockState s){return RenderShape.MODEL;}
    @Override public BlockEntity newBlockEntity(BlockPos pos,BlockState s){return new Face(pos,s);}
    @Override public VoxelShape getShape(BlockState s,BlockGetter w,BlockPos pos,CollisionContext c){
        return SHAPE[s.getValue(FRONT).get2DDataValue()];
    }

    private static void hint(ServerPlayer p,String key){
        p.displayClientMessage(Component.translatable("message.wayfarer.order_panel."+key),true);
    }
    static boolean tryBind(ServerPlayer p,Carousel.Wheel wheel){
        var w=p.serverLevel();
        if(!(Linkage.take(p) instanceof Face panel))return false;
        var pos=panel.getBlockPos();
        var source=wheel.getBlockPos();
        if(!p.mayBuild()||wheel.getLevel()!=w||!Interior.inReach(p,source)||!w.mayInteract(p,source)
                ||!Face.reachable(source.subtract(pos))||!ShuttleSpace.local(w,source,pos)
                ||!w.mayInteract(p,pos)){
            hint(p,"missing");return true;
        }
        panel.point(source.subtract(pos));
        hint(p,"paired");
        w.playSound(null,source,Wayfarer.PAWL,SoundSource.BLOCKS,.32f,1.31f);
        return true;
    }
    @Override public boolean hasAnalogOutputSignal(BlockState s){return true;}

    // A comparator can read directly, or through one solid block. Don't load its chunk.
    private static boolean hasReader(ServerLevel w,BlockPos pos){
        for(var side:Direction.Plane.HORIZONTAL){
            var p=pos.relative(side);
            if(!w.hasChunkAt(p))continue;
            var state=w.getBlockState(p);
            if(!state.hasAnalogOutputSignal()&&state.isRedstoneConductor(w,p)){
                p=p.relative(side);
                if(!w.hasChunkAt(p))continue;
                state=w.getBlockState(p);
            }
            if(state.is(Blocks.COMPARATOR)&&state.getValue(ComparatorBlock.FACING)==side.getOpposite())return true;
        }
        return false;
    }
    @Override public int getAnalogOutputSignal(BlockState s,Level w,BlockPos pos){
        if(!(w.getBlockEntity(pos) instanceof Face panel)||!panel.readable())return 0;
        int count=panel.stock(panel.source());
        // A remote wheel cannot notify the comparator next to this panel. Start a
        // sparse watch on first read. Gauges sample independently and need no watch.
        if(w instanceof ServerLevel world&&!world.getBlockTicks().hasScheduledTick(pos,this)&&hasReader(world,pos)){
            panel.last=count;
            world.scheduleTick(pos,this,8);
        }
        return count;
    }
    @Override public void tick(BlockState s,ServerLevel w,BlockPos pos,RandomSource random){
        if(!(w.getBlockEntity(pos) instanceof Face panel)||!panel.readable()||!hasReader(w,pos))return;
        int count=panel.stock(panel.source());
        w.scheduleTick(pos,this,8);
        if(panel.last!=count){
            panel.last=count;
            w.updateNeighbourForOutputSignal(pos,this);
        }
    }
    // Structures can restore a configured panel and comparator without a player
    // placing either of them. Give the pair one chance to start its normal watch.
    @Override public void onPlace(BlockState s,Level w,BlockPos pos,BlockState old,boolean moving){
        super.onPlace(s,w,pos,old,moving);
        if(!w.isClientSide&&!old.is(this))w.scheduleTick(pos,this,1);
    }
    @Override public void neighborChanged(BlockState s,Level w,BlockPos pos,Block b,BlockPos from,boolean moving){
        if(!w.isClientSide&&w.getBlockEntity(pos) instanceof Face panel){
            if(b==Blocks.COMPARATOR&&panel.readable()&&!w.getBlockTicks().hasScheduledTick(pos,this))
                w.scheduleTick(pos,this,1);
            if(panel.bellKey()<0)return;
            int slot=panel.signal(w.hasNeighborSignal(pos));
            if(slot<0)return;
            var wheel=panel.source();
            if(wheel!=null&&wheel.pulse(slot,panel.batch(slot)))panel.click(slot);
        }
    }

    // Hand-tied sets need no redstone circuit. Keep the original comparator gesture too.
    static boolean clipTool(ItemStack held){
        return held.is(Items.IRON_NUGGET)||held.is(Items.COMPARATOR);
    }
    @Override public InteractionResult use(BlockState state,Level w,BlockPos pos,Player player,InteractionHand hand,BlockHitResult hit){
        var held=player.getMainHandItem();
        boolean setting=(held.is(Items.REDSTONE)||clipTool(held)||held.is(Items.STRING))&&hit.getDirection()==state.getValue(FRONT);
        if(hand!=InteractionHand.MAIN_HAND||(!held.isEmpty()&&!held.is(Shuttle.RULE)&&!setting))return InteractionResult.PASS;
        if(player instanceof ServerPlayer p&&p.mayBuild()&&Interior.inReach(p,pos)&&w.mayInteract(p,pos)
                &&w.getBlockEntity(pos) instanceof Face panel)panel.tap(p,hit);
        return InteractionResult.sidedSuccess(w.isClientSide);
    }

    static final class Face extends BlockEntity {
        private BlockPos offset;
        private int bell=-1;
        private int watched; // One bit per dish. Zero keeps the original red stud readout.
        private int knot=-1;
        private int last=-1; // Unsaved comparator sample. Never used for orders.
        private boolean powered;
        Face(BlockPos p,BlockState s){super(TYPE,p,s);}
        public boolean stowed(){return true;}
        boolean paired(){return offset!=null;}
        public boolean readyForAssembly(){return !paired()||source()!=null;}
        public List<BlockPos> links(){return offset==null?List.of():List.of(worldPosition.offset(offset));}
        static boolean reachable(BlockPos delta){return !delta.equals(BlockPos.ZERO)&&delta.distSqr(BlockPos.ZERO)<=16*16;}
        Carousel.Wheel source(){
            if(level==null||offset==null)return null;
            var dest=worldPosition.offset(offset);
            return ShuttleSpace.local(level,worldPosition,dest)&&level.getBlockEntity(dest) instanceof Carousel.Wheel wheel?wheel:null;
        }
        private void point(BlockPos delta){
            offset=delta;
            watched=0;
            knot=bell=-1;
            powered=false;
            sync();
        }
        private void sync(){
            setChanged();
            if(level!=null)level.sendBlockUpdated(worldPosition,getBlockState(),getBlockState(),Block.UPDATE_CLIENTS);
        }
        int bellKey(){return bell;}
        boolean lit(){return powered;}
        boolean watches(int slot){return (watched&(1<<slot))!=0;}
        boolean readable(){return watched!=0||bell>=0;}
        int batch(int slot){return slot==knot&&knot>=0?watched:0;}
        int missingKeys(Carousel.Wheel wheel){
            if(wheel==null||knot<0||!wheel.stowed())return 0;
            int missing=0;
            for(int i=0;i<4;i++)if(watches(i)&&wheel.available(i)<=0)missing|=1<<i;
            return missing;
        }
        boolean canTie(int slot){
            return slot>=0&&slot<4&&watches(slot)&&Integer.bitCount(watched)>=2;
        }
        void tie(int slot){knot=slot==knot||!canTie(slot)?-1:slot;}
        void toggleWatch(int slot){
            watched^=1<<slot;
            if(!canTie(knot))knot=-1;
        }
        // A set is one available item per marked dish. No reservations or extra orders.
        int sets(Carousel.Wheel wheel){
            if(wheel==null||watched==0)return 0;
            int count=Integer.MAX_VALUE;
            for(int i=0;i<4;i++)if(watches(i))count=Math.min(count,wheel.available(i));
            return Math.max(0,count);
        }
        int stock(Carousel.Wheel wheel){
            if(watched!=0)return Math.min(15,sets(wheel));
            return bell<0||wheel==null?0:Math.max(0,Math.min(15,wheel.available(bell)));
        }

        // A taught key is not an order. Latch an already powered line without firing.
        void teach(int slot,boolean high){
            bell=slot==bell?-1:slot;
            powered=bell>=0&&high;
        }

        // Consume the edge even if the source is busy, empty or unloaded. No delayed orders.
        int signal(boolean high){
            if(bell<0||powered==high)return -1;
            powered=high;
            sync();
            return high?bell:-1;
        }
        private void click(int slot){
            level.playSound(null,worldPosition,Wayfarer.PAWL,SoundSource.BLOCKS,.36f,1.18f+slot*.11f);
        }
        Direction facing(){return getBlockState().getValue(FRONT);}
        // Player faces the panel. Positive axes are right, up and into the wall.
        BlockPos bearing(){
            if(offset==null)return null;
            var right=facing().getCounterClockWise();
            var inward=facing().getOpposite();
            return new BlockPos(offset.getX()*right.getStepX()+offset.getZ()*right.getStepZ(),offset.getY(),
                    offset.getX()*inward.getStepX()+offset.getZ()*inward.getStepZ());
        }
        int key(BlockHitResult hit){
            if(hit.getDirection()!=facing()||!hit.getBlockPos().equals(worldPosition))return -1;
            var delta=hit.getLocation().subtract(Vec3.atCenterOf(worldPosition));
            var right=facing().getCounterClockWise();
            double x=delta.x*right.getStepX()+delta.z*right.getStepZ();
            if(Math.abs(x)<.024||Math.abs(delta.y)<.024||Math.abs(x)>.45||Math.abs(delta.y)>.45)return -1;
            return (x>0?1:0)+(delta.y<0?2:0);
        }
        private void tap(ServerPlayer p,BlockHitResult hit){
            if(p.getMainHandItem().is(Shuttle.RULE)){
                if(Linkage.take(p)==this){
                    point(null);hint(p,"reset");
                }else{
                    Linkage.start(p,this);
                    hint(p,"pick");
                }
                return;
            }
            // The divider is where a first-time visitor tends to aim. Linking needs no key.
            if(!paired()){hint(p,"setup");return;}
            int slot=key(hit);
            if(slot<0){hint(p,"aim");return;}
            var wheel=source();
            boolean compare=clipTool(p.getMainHandItem());
            if(p.getMainHandItem().is(Items.STRING)){
                if(!canTie(slot)){hint(p,"tie_need");return;}
                if(knot!=slot&&(wheel==null||!wheel.canOperate(p,slot))){hint(p,"missing");return;}
                Linkage.take(p);
                tie(slot);
                sync();click(slot);
                hint(p,knot<0?"untied":bell==slot?"tied_bell":"tied");return;
            }
            if(compare||p.getMainHandItem().is(Items.REDSTONE)){
                boolean remove=compare?watches(slot):slot==bell;
                if(!remove&&(wheel==null||!wheel.canOperate(p,slot))){
                    hint(p,"missing");
                    return;
                }
                Linkage.take(p);
                if(compare){
                    toggleWatch(slot);
                    if(watched==0)hint(p,bell<0?"off":"single");
                    else p.displayClientMessage(Component.translatable("message.wayfarer.order_panel."+(knot<0?"set":"tied_set"),
                            Integer.bitCount(watched),sets(wheel)),true);
                }else{
                    teach(slot,level.hasNeighborSignal(worldPosition));
                    hint(p,bell<0?"forget":knot==bell?"tied_bell":"bell");
                }
                sync();
                click(slot);
                return;
            }
            if(wheel==null){hint(p,"missing");return;}
            // A late withdrawal must never turn into a second order.
            if(p.isShiftKeyDown()){wheel.recall(p,slot);return;}
            if(batch(slot)!=0){
                if(!wheel.canOperate(p,slot)){hint(p,"missing");return;}
                if(!wheel.stowed()){hint(p,"busy");return;}
                if(!wheel.pulse(slot,watched)){hint(p,"short");return;}
                click(slot);hint(p,"sending");return;
            }
            if(wheel.getItem(slot).isEmpty()){hint(p,"empty");return;}
            if(wheel.sendOne(p,slot))click(slot);
        }
        @Override protected void saveAdditional(CompoundTag n){
            super.saveAdditional(n);
            if(offset!=null)n.putLong("Source",offset.asLong());
            if(watched!=0)n.putByte("Watched",(byte)watched);
            if(knot>=0)n.putByte("Knot",(byte)knot);
            if(bell>=0){
                n.putByte("BellKey",(byte)bell);
                n.putBoolean("BellPowered",powered);
            }
        }
        @Override public void load(CompoundTag n){
            super.load(n);
            BlockPos value=BlockPos.of(n.getLong("Source"));
            offset=reachable(value)?value:null;
            int mask=n.contains("Watched",Tag.TAG_BYTE)?n.getByte("Watched"):0;
            watched=offset!=null&&mask>0&&mask<=15?mask:0;
            int first=n.contains("Knot",Tag.TAG_BYTE)?n.getByte("Knot"):-1;
            knot=canTie(first)?first:-1;
            int key=n.contains("BellKey",Tag.TAG_BYTE)?n.getByte("BellKey"):-1;
            bell=offset!=null&&key>=0&&key<4?key:-1;
            powered=bell>=0&&n.getBoolean("BellPowered");
        }
        @Override public CompoundTag getUpdateTag(){return saveWithoutMetadata();}
        @Override public ClientboundBlockEntityDataPacket getUpdatePacket(){return ClientboundBlockEntityDataPacket.create(this);}
    }
}
