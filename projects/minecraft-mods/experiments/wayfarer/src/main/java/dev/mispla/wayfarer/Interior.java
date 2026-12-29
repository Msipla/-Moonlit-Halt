package dev.mispla.wayfarer;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.*;
import org.joml.Vector3d;
import org.valkyrienskies.mod.common.VSGameUtilsKt;

/** All movable furniture fits in one cell. The table holds no inventory between uses. */
final class Interior {
    static final DirectionProperty FRONT=BlockStateProperties.HORIZONTAL_FACING;
    static final IntegerProperty LIGHT=IntegerProperty.create("light",0,2);
    static int emission(int step){return step==2?14:step==1?6:0;}

    static boolean inReach(ServerPlayer p,BlockPos at){
        var world=p.serverLevel();
        if(!p.isAlive()||p.isSpectator()||!world.hasChunkAt(at))return false;
        var center=new Vector3d(at.getX()+.5,at.getY()+.5,at.getZ()+.5);
        if(VSGameUtilsKt.isBlockInShipyard(world,at)){
            var ship=VSGameUtilsKt.getLoadedShipManagingPos(world,at);
            var drive=Drive.aboard(p);
            if(ship==null||drive==null||ship!=VSGameUtilsKt.getLoadedShipManagingPos(world,drive.getBlockPos()))return false;
            ship.getShipToWorld().transformPosition(center);
        }
        return p.distanceToSqr(center.x,center.y,center.z)<=64;
    }
    static InteractionResult dim(BlockState s,Level w,BlockPos pos,Player p){
        if(!p.mayBuild()||p.isSpectator()||!w.mayInteract(p,pos))return InteractionResult.FAIL;
        if(!w.isClientSide){
            int next=(s.getValue(LIGHT)+2)%3;
            if(w.setBlock(pos,s.setValue(LIGHT,next),Block.UPDATE_ALL))
                w.playSound(null,pos,SoundEvents.LEVER_CLICK,SoundSource.BLOCKS,.08f,.72f+next*.12f);
        }
        return InteractionResult.sidedSuccess(w.isClientSide);
    }
    private record Place(ServerLevel world,BlockPos at) implements ParlorDesk.Workplace {
        public boolean valid(Player user){
            return user instanceof ServerPlayer p&&p.serverLevel()==world&&inReach(p,at)
                &&world.getBlockState(at).is(Wayfarer.DESK);
        }
    }

    static final class Desk extends Block {
        private static final VoxelShape BODY=box(.5,0,.5,15.5,10,15.5);
        private static final VoxelShape[] OUTLINE={
            Shapes.or(BODY,box(.5,10,1,5,15,9.5)),
            Shapes.or(BODY,box(6.5,10,.5,15,15,5)),
            Shapes.or(BODY,box(11,10,6.5,15.5,15,15)),
            Shapes.or(BODY,box(1,10,11,9.5,15,15.5))
        };
        Desk(){
            super(Properties.of().strength(1.8f).sound(SoundType.WOOD).noOcclusion());
            registerDefaultState(defaultBlockState().setValue(FRONT,Direction.SOUTH));
        }
        protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){b.add(FRONT);}
        public BlockState getStateForPlacement(BlockPlaceContext ctx){
            return defaultBlockState().setValue(FRONT,ctx.getHorizontalDirection().getOpposite());
        }
        public BlockState rotate(BlockState state,Rotation rot){return state.setValue(FRONT,rot.rotate(state.getValue(FRONT)));}
        public BlockState mirror(BlockState state,Mirror mirror){return state.rotate(mirror.getRotation(state.getValue(FRONT)));}
        public VoxelShape getShape(BlockState s,BlockGetter w,BlockPos pos,CollisionContext ctx){
            return OUTLINE[s.getValue(FRONT).get2DDataValue()];
        }
        public VoxelShape getCollisionShape(BlockState s,BlockGetter w,BlockPos pos,CollisionContext ctx){return BODY;}
        public void appendHoverText(ItemStack stack,BlockGetter w,List<Component> lines,TooltipFlag flags){
            lines.add(Component.translatable("tooltip.wayfarer.writing_desk").withStyle(ChatFormatting.AQUA));
        }
        public InteractionResult use(BlockState s,Level w,BlockPos pos,Player p,InteractionHand hand,BlockHitResult hit){
            if(hand!=InteractionHand.MAIN_HAND)return InteractionResult.PASS;
            if(p instanceof ServerPlayer sp){
                var place=new Place(sp.serverLevel(),pos.immutable());
                var item=p.getMainHandItem();
                boolean atlas=item.is(Items.MAP)||item.is(Items.FILLED_MAP)||item.is(Items.PAPER);
                if(place.valid(p))ParlorDesk.work(sp,place,atlas);
            }
            return InteractionResult.sidedSuccess(w.isClientSide);
        }
    }

    static final class Lamp extends Block {
        private static final VoxelShape BODY=Shapes.or(box(4,0,4,12,2,12),box(6,2,6,10,8,10),box(3,8,3,13,15,13));
        Lamp(){
            super(Properties.of().strength(.65f).sound(SoundType.LANTERN).noOcclusion()
                .lightLevel(s->emission(s.getValue(LIGHT))));
            registerDefaultState(defaultBlockState().setValue(LIGHT,2));
        }
        protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){b.add(LIGHT);}
        public VoxelShape getShape(BlockState s,BlockGetter w,BlockPos pos,CollisionContext ctx){return BODY;}
        public void appendHoverText(ItemStack stack,BlockGetter w,List<Component> lines,TooltipFlag flags){
            lines.add(Component.translatable("tooltip.wayfarer.reading_lamp").withStyle(ChatFormatting.GOLD));
        }
        public InteractionResult use(BlockState s,Level w,BlockPos pos,Player p,InteractionHand hand,BlockHitResult hit){
            if(hand!=InteractionHand.MAIN_HAND||!p.getMainHandItem().isEmpty())return InteractionResult.PASS;
            return dim(s,w,pos,p);
        }
    }
}
