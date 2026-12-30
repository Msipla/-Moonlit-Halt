package dev.mispla.wayfarer;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.*;
import net.minecraft.util.RandomSource;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.*;
import static dev.mispla.wayfarer.Interior.LIGHT;
import static dev.mispla.wayfarer.Furniture.FOLDED;

/** Each section operates the fitting directly below. Facing the joinery, read
 * left to right. No index of buildings, hidden wires or stored coordinates. */
final class Valance extends HorizontalDirectionalBlock {
    private static final BooleanProperty SWITCH=BooleanProperty.create("latched");
    private static final IntegerProperty STAGE=IntegerProperty.create("stage",0,3);
    private static final int REST=0, OPEN=1, RUN=2, STOP=3;
    private static final VoxelShape[] SHAPES={box(0,10,0,16,16,6),box(10,10,0,16,16,16),
        box(0,10,10,16,16,16),box(0,10,0,6,16,16)};

    Valance(){
        super(Properties.of().strength(1.8f).sound(SoundType.WOOD).noOcclusion()
            .pushReaction(PushReaction.BLOCK).lightLevel(s->switch(s.getValue(STAGE)){
                case OPEN->10;case STOP->6;case RUN->4;default->0;}));
        registerDefaultState(defaultBlockState().setValue(FACING,Direction.SOUTH).setValue(SWITCH,false).setValue(STAGE,REST));
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){b.add(FACING,SWITCH,STAGE);}
    @Override public BlockState getStateForPlacement(BlockPlaceContext c){
        var side=c.getClickedFace();
        var support=c.getLevel().getBlockState(c.getClickedPos().relative(side.getOpposite()));
        Direction front=side.getAxis().isHorizontal()?side:c.getHorizontalDirection().getOpposite();
        if(support.is(this))front=support.getValue(FACING);
        return defaultBlockState().setValue(FACING,front);
    }
    @Override public BlockState rotate(BlockState s,Rotation r){return s.setValue(FACING,r.rotate(s.getValue(FACING)));}
    @Override public BlockState mirror(BlockState s,Mirror m){return s.rotate(m.getRotation(s.getValue(FACING)));}
    @Override public VoxelShape getShape(BlockState s,BlockGetter w,BlockPos p,CollisionContext c){
        return SHAPES[s.getValue(FACING).get2DDataValue()];
    }
    @Override public void appendHoverText(ItemStack stack,BlockGetter w,List<Component> lines,TooltipFlag flags){
        lines.add(Component.translatable("tooltip.wayfarer.valance").withStyle(ChatFormatting.AQUA));
        lines.add(Component.translatable("tooltip.wayfarer.valance.meal").withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("tooltip.wayfarer.valance.flow").withStyle(ChatFormatting.GOLD));
    }
    @Override public boolean hasAnalogOutputSignal(BlockState s){return true;}
    @Override public int getAnalogOutputSignal(BlockState s,Level w,BlockPos p){return s.getValue(STAGE)==OPEN?15:0;}

    private static BlockPos previous(BlockState s,BlockPos p){return p.relative(s.getValue(FACING).getClockWise());}
    private boolean follows(BlockState s,BlockState prev){
        return prev.is(this)&&prev.getValue(FACING)==s.getValue(FACING);
    }
    private static boolean automatic(Level w,BlockPos p,BlockState s){
        var lower=w.getBlockState(p.below());
        return (lower.is(Wayfarer.COUNTER)&&lower.getValue(FACING)==s.getValue(FACING)
            &&lower.getValue(BlockStateProperties.LIT))||w.hasNeighborSignal(p);
    }
    @Override public void onPlace(BlockState s,Level w,BlockPos p,BlockState old,boolean moved){
        if(!w.isClientSide&&!old.is(this))w.scheduleTick(p,this,2);
    }
    @Override public void neighborChanged(BlockState s,Level w,BlockPos p,Block b,BlockPos from,boolean moved){
        if(!w.isClientSide)w.scheduleTick(p,this,1);
    }
    @Override public InteractionResult use(BlockState s,Level w,BlockPos p,Player player,InteractionHand hand,BlockHitResult hit){
        if(hand!=InteractionHand.MAIN_HAND||!player.getMainHandItem().isEmpty())return InteractionResult.PASS;
        if(player instanceof ServerPlayer sp){
            if(!sp.mayBuild()||!w.mayInteract(sp,p)||!w.mayInteract(sp,p.below())||!Interior.inReach(sp,p))
                return InteractionResult.FAIL;
            var left=previous(s,p);
            if(!w.hasChunkAt(left)||follows(s,w.getBlockState(left)))
                sp.displayClientMessage(Component.translatable("message.wayfarer.valance."+
                    (s.getValue(STAGE)==STOP?"blocked":"left")),true);
            else if(automatic(w,p,s))
                sp.displayClientMessage(Component.translatable("message.wayfarer.valance.power"),true);
            else{
                w.setBlock(p,s.cycle(SWITCH),Block.UPDATE_ALL);
                w.scheduleTick(p,this,1);
                w.playSound(null,p,SoundEvents.LEVER_CLICK,SoundSource.BLOCKS,.19f,s.getValue(SWITCH)?.7f:1f);
            }
        }
        return InteractionResult.sidedSuccess(w.isClientSide);
    }

    // A section acknowledges only a settled hinge. A blocked section holds
    // subsequent sections in their previous pose and retries without chatter.
    @Override public void tick(BlockState s,ServerLevel w,BlockPos p,RandomSource rng){
        var left=previous(s,p);
        if(!w.hasChunkAt(left)){w.scheduleTick(p,this,20);return;}
        var prev=w.getBlockState(left);
        boolean follower=follows(s,prev);
        if(follower&&prev.getValue(STAGE)>=RUN)return;
        boolean open=follower?prev.getValue(STAGE)==OPEN:s.getValue(SWITCH)||automatic(w,p,s);
        int next=operate(w,p.below(),s.getValue(FACING),open);
        if(next!=s.getValue(STAGE)){
            w.setBlock(p,s.setValue(STAGE,next),Block.UPDATE_ALL);
            if(next==STOP)w.playSound(null,p,SoundEvents.CHAIN_HIT,SoundSource.BLOCKS,.26f,.66f);
        }
        if(next==RUN||next==STOP)w.scheduleTick(p,this,next==STOP?8:2);
    }

    private static int operate(ServerLevel w,BlockPos pos,Direction facing,boolean open){
        var s=w.getBlockState(pos);
        int done=open?OPEN:REST;
        if(s.hasProperty(FACING)&&s.getValue(FACING)!=facing)return done;
        if(s.is(Furnishing.BLIND.block())||s.is(Furnishing.TABLE.block())){
            if(!Furniture.ready(w,pos))return RUN;
            boolean fold=s.is(Furnishing.BLIND.block())==open;
            if(s.getValue(FOLDED)==fold)return done;
            var next=s.setValue(FOLDED,fold);
            if(!Furniture.canSwing(w,pos,next)||!w.setBlock(pos,next,Block.UPDATE_ALL))return STOP;
            w.playSound(null,pos,Wayfarer.JOIN,SoundSource.BLOCKS,.12f,fold?1.26f:.96f);
            return RUN;
        }
        if(s.is(Wayfarer.LAMP)||s.is(Furnishing.SCONCE.block())||s.is(Furnishing.PENDANT.block())){
            int light=open?2:0;
            if(s.getValue(LIGHT)!=light&&!w.setBlock(pos,s.setValue(LIGHT,light),Block.UPDATE_ALL))return STOP;
        }
        return done;
    }
}
