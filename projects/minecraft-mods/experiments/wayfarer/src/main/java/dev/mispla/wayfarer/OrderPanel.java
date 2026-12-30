package dev.mispla.wayfarer;

import java.util.*;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.ChatFormatting;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceKey;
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
    private record Mark(ResourceKey<Level> world,BlockPos panel,long time) {
        boolean valid(Level w){return world.equals(w.dimension())&&w.getGameTime()>=time&&w.getGameTime()-time<1200;}
    }
    private static final Map<ServerPlayer,Mark> marks=new WeakHashMap<>();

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
        var start=marks.remove(p);
        if(start==null)return false;
        if(!start.valid(w)){hint(p,"setup");return true;}
        var pos=start.panel();
        var source=wheel.getBlockPos();
        if(!p.mayBuild()||wheel.getLevel()!=w||!Interior.inReach(p,source)||!w.mayInteract(p,source)
                ||!Face.reachable(source.subtract(pos))||!ShuttleSpace.local(w,source,pos)
                ||!w.mayInteract(p,pos)||!(w.getBlockEntity(pos) instanceof Face panel)){
            hint(p,"missing");return true;
        }
        panel.point(source.subtract(pos));
        hint(p,"paired");
        w.playSound(null,source,Wayfarer.PAWL,SoundSource.BLOCKS,.32f,1.31f);
        return true;
    }
    @Override public InteractionResult use(BlockState state,Level w,BlockPos pos,Player player,InteractionHand hand,BlockHitResult hit){
        var held=player.getMainHandItem();
        if(hand!=InteractionHand.MAIN_HAND||(!held.isEmpty()&&!held.is(Shuttle.RULE)))return InteractionResult.PASS;
        if(player instanceof ServerPlayer p&&p.mayBuild()&&Interior.inReach(p,pos)&&w.mayInteract(p,pos)
                &&w.getBlockEntity(pos) instanceof Face panel)panel.tap(p,hit);
        return InteractionResult.sidedSuccess(w.isClientSide);
    }

    static final class Face extends BlockEntity {
        private BlockPos offset;
        Face(BlockPos p,BlockState s){super(TYPE,p,s);}
        public boolean stowed(){return true;}
        public boolean readyForAssembly(){return offset==null||source()!=null;}
        public List<BlockPos> links(){return offset==null?List.of():List.of(worldPosition.offset(offset));}
        static boolean reachable(BlockPos delta){return !delta.equals(BlockPos.ZERO)&&delta.distSqr(BlockPos.ZERO)<=16*16;}
        Carousel.Wheel source(){
            if(level==null||offset==null)return null;
            var dest=worldPosition.offset(offset);
            return ShuttleSpace.local(level,worldPosition,dest)&&level.getBlockEntity(dest) instanceof Carousel.Wheel wheel?wheel:null;
        }
        private void point(BlockPos delta){
            offset=delta;
            setChanged();
            level.sendBlockUpdated(worldPosition,getBlockState(),getBlockState(),Block.UPDATE_CLIENTS);
        }
        Direction facing(){return getBlockState().getValue(FRONT);}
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
                Mark old=marks.remove(p);
                if(old!=null&&old.valid(level)&&old.panel().equals(worldPosition)){
                    point(null);hint(p,"reset");
                }else{
                    marks.put(p,new Mark(level.dimension(),worldPosition,level.getGameTime()));
                    hint(p,"pick");
                }
                return;
            }
            var wheel=source();
            if(wheel==null){hint(p,offset==null?"setup":"missing");return;}
            int slot=key(hit);
            if(slot<0){hint(p,"aim");return;}
            // A late withdrawal must never turn into a second order.
            if(p.isShiftKeyDown()){wheel.recall(p,slot);return;}
            if(wheel.getItem(slot).isEmpty()){hint(p,"empty");return;}
            if(wheel.sendOne(p,slot))level.playSound(null,worldPosition,Wayfarer.PAWL,SoundSource.BLOCKS,.36f,1.18f+slot*.11f);
        }
        @Override protected void saveAdditional(CompoundTag n){
            super.saveAdditional(n);
            if(offset!=null)n.putLong("Source",offset.asLong());
        }
        @Override public void load(CompoundTag n){
            super.load(n);
            BlockPos value=BlockPos.of(n.getLong("Source"));
            offset=reachable(value)?value:null;
        }
        @Override public CompoundTag getUpdateTag(){return saveWithoutMetadata();}
        @Override public ClientboundBlockEntityDataPacket getUpdatePacket(){return ClientboundBlockEntityDataPacket.create(this);}
    }
}
