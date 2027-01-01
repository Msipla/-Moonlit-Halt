package dev.mispla.wayfarer;

import java.util.List;
import dev.mispla.wayfarer.BerthCargo.Result;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.*;
import net.minecraft.world.phys.shapes.*;
import org.joml.Vector3d;
import org.valkyrienskies.mod.common.VSGameUtilsKt;

/** A ship reports optical contact. A quay only listens, including after its visitor unloads. */
final class BerthLamp extends HorizontalDirectionalBlock implements EntityBlock {
    static final IntegerProperty SIGNAL=IntegerProperty.create("signal",0,2);
    static final BerthLamp LAMP=new BerthLamp();
    static BlockEntityType<Lens> TYPE;
    private static final VoxelShape SHAPE=Shapes.or(box(1,0,1,15,3,15),box(2,3,2,14,15,14));
    static void register(){
        var id=Wayfarer.id("berth_lamp");
        Registry.register(BuiltInRegistries.BLOCK,id,LAMP);
        Registry.register(BuiltInRegistries.ITEM,id,new BlockItem(LAMP,new Item.Properties()));
        TYPE=Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE,id,FabricBlockEntityTypeBuilder.create(Lens::new,LAMP).build());
        ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.TOOLS_AND_UTILITIES).register(e->e.accept(LAMP));
    }
    private BerthLamp(){
        super(Properties.of().strength(2).sound(SoundType.LANTERN).noOcclusion()
            .lightLevel(s->s.getValue(SIGNAL)*7).pushReaction(PushReaction.BLOCK));
        registerDefaultState(defaultBlockState().setValue(FACING,Direction.NORTH).setValue(SIGNAL,0));
    }
    @Override public BlockState getStateForPlacement(BlockPlaceContext c){
        return defaultBlockState().setValue(FACING,c.getHorizontalDirection().getOpposite());
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){b.add(FACING,SIGNAL);}
    @Override public BlockState rotate(BlockState s,Rotation r){return s.setValue(FACING,r.rotate(s.getValue(FACING)));}
    @Override public BlockState mirror(BlockState s,Mirror m){return s.rotate(m.getRotation(s.getValue(FACING)));}
    @Override public VoxelShape getShape(BlockState s,BlockGetter w,BlockPos pos,CollisionContext c){return SHAPE;}
    @Override public void appendHoverText(ItemStack item,BlockGetter w,List<Component> text,TooltipFlag flag){
        text.add(Component.translatable("tooltip.wayfarer.berth_lamp.place").withStyle(net.minecraft.ChatFormatting.AQUA));
        text.add(Component.translatable("tooltip.wayfarer.berth_lamp.cargo").withStyle(net.minecraft.ChatFormatting.GREEN));
        text.add(Component.translatable("tooltip.wayfarer.berth_lamp.order").withStyle(net.minecraft.ChatFormatting.YELLOW));
        text.add(Component.translatable("tooltip.wayfarer.berth_lamp.use").withStyle(net.minecraft.ChatFormatting.GOLD));
    }
    @Override public InteractionResult use(BlockState s,Level w,BlockPos pos,Player p,InteractionHand hand,BlockHitResult hit){
        if(hand!=InteractionHand.MAIN_HAND||!p.getMainHandItem().is(Shuttle.RULE))return InteractionResult.PASS;
        if(p instanceof ServerPlayer sp && w.getBlockEntity(pos) instanceof Lens lamp)BerthCargo.select(sp,lamp);
        return InteractionResult.sidedSuccess(w.isClientSide);
    }
    @Override public BlockEntity newBlockEntity(BlockPos p,BlockState s){return new Lens(p,s);}
    @Override public boolean isSignalSource(BlockState s){return true;}
    @Override public int getSignal(BlockState s,BlockGetter w,BlockPos p,Direction dir){return s.getValue(SIGNAL)==2?15:0;}
    @Override public boolean hasAnalogOutputSignal(BlockState s){return true;}
    @Override public int getAnalogOutputSignal(BlockState s,Level w,BlockPos p){return switch(s.getValue(SIGNAL)){case 1->7;case 2->15;default->0;};}
    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level w,BlockState s,BlockEntityType<T> type){
        if(type!=TYPE)return null;
        if(w.isClientSide)return (level,pos,state,be)->((Lens)be).swing(state.getValue(SIGNAL)*5);
        return (level,pos,state,be)->((Lens)be).sample((ServerLevel)level,state);
    }

    static final class Lens extends BlockEntity implements DeckFixture {
        // Broad enough to steer by eye, narrow enough to select the correct pier.
        static boolean sight(double dx,double dy,double dz,double bowX,double bowZ,Direction quay){
            double r=dx*dx+dz*dz;
            if(r<2.25||r>100||Math.abs(dy)>1.5)return false;
            double forward=dx*bowX+dz*bowZ;
            double back=-dx*quay.getStepX()-dz*quay.getStepZ();
            return forward>0&&back>0&&r-forward*forward<=3.0625&&r-back*back<=3.0625
                && bowX*quay.getStepX()+bowZ*quay.getStepZ()<-.84;
        }

        BerthCargo cargo;
        boolean assigned,routed;
        int quota;
        // Only public feedback, never persisted with the route or the sample.
        Result result=Result.IDLE;
        private void report(Result next){
            if(next==result)return;
            result=next;
            level.sendBlockUpdated(worldPosition,getBlockState(),getBlockState(),Block.UPDATE_CLIENTS);
        }
        void cargoChanged(){
            result=Result.IDLE;
            setChanged();
            level.sendBlockUpdated(worldPosition,getBlockState(),getBlockState(),Block.UPDATE_CLIENTS);
        }
        @Override public CompoundTag getUpdateTag(){
            var n=new CompoundTag();
            if(result!=Result.IDLE)n.putByte("Delivery",(byte)result.ordinal());
            if(cargo==null)n.putBoolean("Assigned",false);
            else cargo.label(n);
            return n;
        }
        @Override public ClientboundBlockEntityDataPacket getUpdatePacket(){
            return ClientboundBlockEntityDataPacket.create(this);
        }
        private BlockPos partner;
        private int samples;
        @Override protected void saveAdditional(CompoundTag n){
            super.saveAdditional(n);
            if(cargo!=null)cargo.save(n);
        }
        @Override public void load(CompoundTag n){
            super.load(n);
            result=Result.read(n.getByte("Delivery"));
            if(n.contains("Assigned")){
                assigned=n.getBoolean("Assigned");routed=n.getBoolean("Routed");quota=n.getInt("Quota");
            }else cargo=BerthCargo.read(n);
        }
        boolean facing(Lens other){
            return samples>=3&&other.worldPosition.equals(partner)&&!other.isRemoved();
        }
        private int steady;
        private long amber,green;
        int prior,opening;
        Lens(BlockPos p,BlockState s){super(TYPE,p,s);}
        public boolean stowed(){return true;}
        public boolean readyForAssembly(){return getBlockState().getValue(SIGNAL)==0;}
        private void swing(int goal){
            prior=opening;
            opening+=Integer.signum(goal-opening);
        }
        private void show(ServerLevel w,int next){
            var s=getBlockState();
            if(s.getValue(SIGNAL)!=next){
                w.setBlock(worldPosition,s.setValue(SIGNAL,next),Block.UPDATE_ALL);
                w.updateNeighbourForOutputSignal(worldPosition,LAMP);
            }
        }
        private void refresh(ServerLevel w,int value,long now){
            amber=now+7;
            if(value==2)green=now+7;
            show(w,green>now?2:1);
        }
        private void sample(ServerLevel w,BlockState state){
            long now=w.getGameTime();
            if(!VSGameUtilsKt.isBlockInShipyard(w,worldPosition)){
                // Give an already latched pair one refresh window on a cold load.
                if(amber==0&&state.getValue(SIGNAL)>0){
                    amber=now+7;
                    if(state.getValue(SIGNAL)==2)green=amber;
                }
                if(state.getValue(SIGNAL)!=0)show(w,now<green?2:now<amber?1:0);
                return;
            }
            if(((now+worldPosition.getX()+worldPosition.getZ())&3)!=0)return;
            var ship=VSGameUtilsKt.getLoadedShipManagingPos(w,worldPosition);
            if(ship==null){report(Result.IDLE);return;}
            var face=state.getValue(FACING);
            var mat=ship.getShipToWorld();
            var eye=mat.transformPosition(new Vector3d(worldPosition.getX()+.5,worldPosition.getY()+.5,worldPosition.getZ()+.5));
            var bow=mat.transformDirection(new Vector3d(face.getStepX(),0,face.getStepZ()));
            bow.y=0;
            var other=bow.lengthSquared()<.5?null:find(w,eye,bow.normalize());
            if(other==null){report(Result.IDLE);partner=null;steady=samples=0;show(w,0);return;}
            boolean still=DeckMotion.moored(w,ship);
            if(!still||!other.worldPosition.equals(partner)){
                report(Result.IDLE);steady=samples=0;
            }
            if(still&&partner==null&&state.getValue(SIGNAL)==2)steady=3;
            partner=other.worldPosition;
            if(still&&steady<3)steady++;
            int signal=steady>=3?2:1;
            if(signal==2&&state.getValue(SIGNAL)!=2)
                w.playSound(null,eye.x,eye.y,eye.z,Wayfarer.CHIME,SoundSource.BLOCKS,.48f,1.2f);
            show(w,signal);
            other.refresh(w,signal,now);
            // The visible lamp can survive a reload. Cargo requires fresh contact.
            if(still&&samples<3)samples++;
            if(cargo!=null&&samples>=3&&((now+worldPosition.getX()+worldPosition.getZ())&7)==0)
                report(BerthCargo.deliver(w,ship,this,other));
        }

        private static Lens find(ServerLevel w,Vector3d eye,Vector3d bow){
            double x=eye.x+10*bow.x,z=eye.z+10*bow.z;
            var from=BlockPos.containing(Math.min(eye.x,x)-1.75,eye.y-1.5,Math.min(eye.z,z)-1.75);
            var to=BlockPos.containing(Math.max(eye.x,x)+1.75,eye.y+1.5,Math.max(eye.z,z)+1.75);
            double nearest=Double.POSITIVE_INFINITY;
            Lens best=null;
            var chunks=w.getChunkSource();
            // Query loaded block entities in at most four chunks. No coast scans.
            for(int cx=from.getX()>>4;cx<=to.getX()>>4;cx++)
                for(int cz=from.getZ()>>4;cz<=to.getZ()>>4;cz++){
                    var chunk=chunks.getChunkNow(cx,cz);
                    if(chunk==null)continue;
                    for(var entity:chunk.getBlockEntities().values()){
                        if(!(entity instanceof Lens lens)||lens.isRemoved())continue;
                        var p=lens.worldPosition;
                        var state=lens.getBlockState();
                        double dx=p.getX()+.5-eye.x,dy=p.getY()+.5-eye.y,dz=p.getZ()+.5-eye.z;
                        double dist=dx*dx+dy*dy+dz*dz;
                        if(dist>=nearest||!sight(dx,dy,dz,bow.x,bow.z,state.getValue(FACING)))continue;
                        var direction=new Vec3(dx,dy,dz).normalize();
                        var start=new Vec3(eye.x,eye.y,eye.z).add(direction.scale(.69));
                        var end=Vec3.atCenterOf(p).subtract(direction.scale(.69));
                        if(!w.hasChunkAt(BlockPos.containing(start.x,start.y,end.z))
                            ||!w.hasChunkAt(BlockPos.containing(end.x,end.y,start.z)))continue;
                        var ray=new ClipContext(start,end,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,null);
                        if(w.clip(ray).getType()==HitResult.Type.MISS){
                            nearest=dist;best=lens;
                        }
                    }
                }
            return best;
        }
    }
}
