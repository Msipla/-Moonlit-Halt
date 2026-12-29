package dev.mispla.wayfarer;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import org.valkyrienskies.mod.common.VSGameUtilsKt;

/** Only the fixed carcase owns items. Moving doors never keep a copy or store a position. */
final class CabinStorage extends HorizontalDirectionalBlock implements EntityBlock {
    CabinStorage(){
        super(Properties.of().strength(2.5f).sound(SoundType.WOOD).pushReaction(PushReaction.BLOCK));
        registerDefaultState(defaultBlockState().setValue(FACING,Direction.SOUTH));
    }
    protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){b.add(FACING);}
    public BlockState getStateForPlacement(BlockPlaceContext c){
        return defaultBlockState().setValue(FACING,c.getHorizontalDirection().getOpposite());
    }
    public BlockEntity newBlockEntity(BlockPos pos,BlockState state){return new ParlorDesk.Locker(pos,state);}
    public void onRemove(BlockState state,Level w,BlockPos pos,BlockState next,boolean piston){
        if(!next.is(this)&&!w.isClientSide&&w.getBlockEntity(pos) instanceof ParlorDesk.Locker locker)
            Containers.dropContents(w,pos,locker.contents);
        super.onRemove(state,w,pos,next,piston);
    }
    public void appendHoverText(ItemStack stack,BlockGetter w,List<Component> lines,TooltipFlag flags){
        lines.add(Component.translatable("tooltip.wayfarer.fitted_locker").withStyle(ChatFormatting.AQUA));
    }
    public InteractionResult use(BlockState s,Level w,BlockPos pos,Player user,InteractionHand hand,BlockHitResult hit){
        if(hand!=InteractionHand.MAIN_HAND)return InteractionResult.PASS;
        if(user instanceof ServerPlayer p)access(p,pos);
        return InteractionResult.sidedSuccess(w.isClientSide);
    }
    private static ParlorDesk.Locker find(ServerPlayer p,BlockPos at){
        var w=p.serverLevel();
        if(w.getBlockState(at).is(Wayfarer.CABINET)&&w.getBlockEntity(at) instanceof ParlorDesk.Locker direct)return direct;
        var ship=VSGameUtilsKt.getLoadedShipManagingPos(w,at);
        if(ship==null||!w.getBlockState(at).is(Furnishing.HATCH.block()))return null;
        ParlorDesk.Locker best=null;
        double limit=12*12;
        for(int x=(at.getX()-12)>>4;x<=(at.getX()+12)>>4;x++)
            for(int z=(at.getZ()-12)>>4;z<=(at.getZ()+12)>>4;z++){
                var chunk=w.getChunkSource().getChunkNow(x,z);
                if(chunk==null)continue;
                for(var be:chunk.getBlockEntities().values()){
                    if(!(be instanceof ParlorDesk.Locker locker)||be.isRemoved()||!be.getBlockState().is(Wayfarer.CABINET))continue;
                    var pos=be.getBlockPos();
                    double d=pos.distSqr(at);
                    if(d>limit||d==limit&&best!=null&&pos.compareTo(best.getBlockPos())>=0)continue;
                    if(VSGameUtilsKt.getLoadedShipManagingPos(w,pos)!=ship||!w.mayInteract(p,pos))continue;
                    best=locker;
                    limit=d;
                }
            }
        return best;
    }
    static void access(ServerPlayer p,BlockPos pos){
        if(!Interior.inReach(p,pos)||!p.serverLevel().mayInteract(p,pos))return;
        var locker=find(p,pos);
        if(locker==null){
            p.displayClientMessage(Component.literal("装配后可连接同船 12 格内最近的嵌墙柜"),true);
            return;
        }
        var at=pos.immutable();
        p.openMenu(new SimpleMenuProvider((id,inv,user)->new View(id,inv,locker,at),Wayfarer.CABINET.getName()));
    }
    private static final class View extends ChestMenu {
        final ParlorDesk.Locker locker;
        final BlockPos at;
        View(int id,Inventory inv,ParlorDesk.Locker locker,BlockPos at){
            super(MenuType.GENERIC_9x3,id,inv,locker.contents,3);
            this.locker=locker;
            this.at=at;
        }
        @Override public boolean stillValid(Player user){
            if(!(user instanceof ServerPlayer p)||p.level()!=locker.getLevel()||locker.isRemoved()||
                !Interior.inReach(p,at))return false;
            var w=p.serverLevel();
            var root=locker.getBlockPos();
            if(!w.hasChunkAt(root)||w.getBlockEntity(root)!=locker||!w.mayInteract(p,root)||!w.mayInteract(p,at))return false;
            if(at.equals(root))return true;
            var ship=VSGameUtilsKt.getLoadedShipManagingPos(w,at);
            return ship!=null&&w.getBlockState(at).is(Furnishing.HATCH.block())&&
                VSGameUtilsKt.getLoadedShipManagingPos(w,root)==ship;
        }
    }
    static boolean busy(Level w,BlockPos pos){
        for(var p:w.players())if(p.containerMenu instanceof View view&&
            (view.at.equals(pos)||view.locker.getBlockPos().equals(pos)))return true;
        return false;
    }
}
