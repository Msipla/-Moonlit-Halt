package dev.mispla.wayfarer;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.phys.BlockHitResult;

import static net.minecraft.world.level.block.state.properties.BlockStateProperties.LIT;

/** Read the block touching the back. Only the mark travels with this block,
 * never a neighbor's inventory, position, page text or redstone network. */
final class SignalGauge extends HorizontalDirectionalBlock {
    static final IntegerProperty MARK=IntegerProperty.create("mark",0,15);
    static final BooleanProperty MINIMUM=BooleanProperty.create("minimum");

    SignalGauge(){
        super(Properties.of().strength(1.8f).sound(SoundType.WOOD).noOcclusion()
            .isRedstoneConductor((s,w,p)->false).lightLevel(s->s.getValue(LIT)?10:0));
        registerDefaultState(defaultBlockState().setValue(FACING,Direction.SOUTH).setValue(MARK,0)
            .setValue(MINIMUM,false).setValue(LIT,false));
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){
        b.add(FACING,MARK,MINIMUM,LIT);
    }
    @Override public BlockState getStateForPlacement(BlockPlaceContext c){
        Direction face=c.getClickedFace();
        return defaultBlockState().setValue(FACING,face.getAxis().isHorizontal()?face:c.getHorizontalDirection().getOpposite());
    }
    @Override public BlockState rotate(BlockState s,Rotation r){return s.setValue(FACING,r.rotate(s.getValue(FACING)));}
    @Override public BlockState mirror(BlockState s,Mirror m){return s.rotate(m.getRotation(s.getValue(FACING)));}
    @Override public boolean isSignalSource(BlockState s){return true;}
    @Override public int getSignal(BlockState s,BlockGetter w,BlockPos p,Direction towardGauge){
        return output(s.getValue(FACING),s.getValue(LIT),towardGauge);
    }
    static int output(Direction front,boolean lit,Direction towardGauge){
        return lit&&towardGauge==front.getOpposite()?15:0;
    }
    static boolean matches(int mark,boolean minimum,int value){
        return mark!=0&&(minimum?value>=mark:value==mark);
    }
    private static int read(ServerLevel w,BlockPos p,Direction back){
        var source=p.relative(back);
        if(!w.hasChunkAt(source))return 0;
        var state=w.getBlockState(source);
        return Mth.clamp(state.hasAnalogOutputSignal()?state.getAnalogOutputSignal(w,source):
            state.getSignal(w,source,back),0,15);
    }
    @Override public void onPlace(BlockState s,Level w,BlockPos p,BlockState old,boolean moved){
        if(!w.isClientSide&&!old.is(this)&&s.getValue(MARK)!=0)w.scheduleTick(p,this,1);
    }
    @Override public void neighborChanged(BlockState s,Level w,BlockPos p,Block b,BlockPos from,boolean moved){
        if(!w.isClientSide&&s.getValue(MARK)!=0&&from.equals(p.relative(s.getValue(FACING).getOpposite())))
            w.scheduleTick(p,this,1);
    }
    @Override public void tick(BlockState s,ServerLevel w,BlockPos p,RandomSource random){
        if(s.getValue(MARK)==0)return;
        var back=s.getValue(FACING).getOpposite();
        update(w,p,s,s,read(w,p,back));
    }
    private void update(ServerLevel w,BlockPos p,BlockState old,BlockState setting,int value){
        int mark=setting.getValue(MARK);
        boolean on=matches(mark,setting.getValue(MINIMUM),value);
        var next=setting.setValue(LIT,on);
        if(next!=old&&w.setBlock(p,next,Block.UPDATE_ALL))
            w.playSound(null,p,Wayfarer.PAWL,SoundSource.BLOCKS,.17f,on?1.24f:.82f);
        if(mark==0)return;
        // Vanilla's inventory-change hook wakes comparators specifically.
        // Poll only analog sources and borders. Lecterns notify on each turn.
        var at=p.relative(setting.getValue(FACING).getOpposite());
        boolean border=(p.getX()>>4)!=(at.getX()>>4)||(p.getZ()>>4)!=(at.getZ()>>4);
        if(border)w.scheduleTick(p,this,8);
        else{
            var source=w.getBlockState(at);
            if(!source.is(Blocks.LECTERN)&&source.hasAnalogOutputSignal())w.scheduleTick(p,this,8);
        }
    }
    @Override public void appendHoverText(ItemStack item,BlockGetter w,List<Component> lines,TooltipFlag flags){
        lines.add(Component.translatable("tooltip.wayfarer.gauge").withStyle(ChatFormatting.AQUA));
        lines.add(Component.translatable("tooltip.wayfarer.gauge.teach").withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("tooltip.wayfarer.gauge.read").withStyle(ChatFormatting.GOLD));
    }
    @Override public InteractionResult use(BlockState s,Level w,BlockPos pos,Player user,InteractionHand hand,BlockHitResult hit){
        var held=user.getMainHandItem();
        if(hand!=InteractionHand.MAIN_HAND||!held.isEmpty()&&!held.is(Items.REDSTONE)&&!held.is(Items.PAPER))
            return InteractionResult.PASS;
        if(user instanceof ServerPlayer p){
            if(!Interior.inReach(p,pos)||!w.mayInteract(p,pos))return InteractionResult.FAIL;
            int value=read(p.serverLevel(),pos,s.getValue(FACING).getOpposite());
            boolean inspect=held.is(Items.PAPER);
            boolean reset=!inspect&&p.isShiftKeyDown();
            if(!inspect){
                if(!p.mayBuild())return InteractionResult.FAIL;
                if(!reset&&value==0){
                    p.displayClientMessage(Component.translatable("message.wayfarer.gauge.zero"),true);
                    return InteractionResult.CONSUME;
                }
                var next=s.setValue(MARK,reset?0:value).setValue(MINIMUM,!reset&&held.is(Items.REDSTONE));
                update(p.serverLevel(),pos,s,next,value);
                s=next;
            }
            String key=s.getValue(MARK)==0?"clear":s.getValue(MINIMUM)?"minimum":"exact";
            p.displayClientMessage(Component.translatable("message.wayfarer.gauge."+key,value,s.getValue(MARK)),true);
        }
        return InteractionResult.sidedSuccess(w.isClientSide);
    }
}
