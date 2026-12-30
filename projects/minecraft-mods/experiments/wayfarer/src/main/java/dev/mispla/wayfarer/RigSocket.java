package dev.mispla.wayfarer;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;

class RigSocket extends Block {
    final RigPlan.Kind kind;
    RigSocket(RigPlan.Kind kind){
        super(Properties.of().strength(2.5f).sound(SoundType.COPPER).pushReaction(PushReaction.BLOCK).lightLevel(s->s.hasProperty(Interior.LIGHT)?
            Interior.emission(s.getValue(Interior.LIGHT)):5));
        this.kind=kind;
        registerDefaultState(defaultBlockState().setValue(Interior.FRONT,Direction.EAST));
    }
    static final net.minecraft.world.level.block.state.properties.IntegerProperty LINK=
        net.minecraft.world.level.block.state.properties.IntegerProperty.create("link",0,3);
    static RigPlan.Link link(BlockState s){
        return s.hasProperty(LINK)?RigPlan.Link.values()[s.getValue(LINK)]:RigPlan.Link.BOTH;
    }
    static final class Foil extends RigSocket {
        Foil(){super(RigPlan.Kind.FOIL);registerDefaultState(defaultBlockState().setValue(LINK,0));}
        protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){b.add(Interior.FRONT,LINK);}
    }
    static final class Crown extends RigSocket {
        Crown(){super(RigPlan.Kind.FAN);registerDefaultState(defaultBlockState().setValue(Interior.LIGHT,2));}
        protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){b.add(Interior.FRONT,Interior.LIGHT);}
    }
    protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){b.add(Interior.FRONT);}
    public BlockState getStateForPlacement(BlockPlaceContext c){
        var side=c.getClickedFace();
        if(!side.getAxis().isHorizontal())side=c.getHorizontalDirection().getOpposite();
        if(!kind.elevated()&&side.getAxis()!=Direction.Axis.X)
            side=c.getClickLocation().x-c.getClickedPos().getX()<.5?Direction.WEST:Direction.EAST;
        return defaultBlockState().setValue(Interior.FRONT,side);
    }
    public BlockState mirror(BlockState s,Mirror mirror){
        return s.setValue(Interior.FRONT,mirror.mirror(s.getValue(Interior.FRONT)));
    }
    static BlockState turn(BlockState s){
        var side=s.getValue(Interior.FRONT);
        return s.setValue(Interior.FRONT,((RigSocket)s.getBlock()).kind.elevated()?side.getClockWise():side.getOpposite());
    }
    public void appendHoverText(ItemStack stack,BlockGetter w,List<Component> lines,TooltipFlag flag){
        lines.add(Component.translatable(getDescriptionId()+".hint").withStyle(ChatFormatting.AQUA));
        lines.add(Component.translatable("tooltip.wayfarer.rig").withStyle(ChatFormatting.GOLD));
    }
    public InteractionResult use(BlockState s,Level w,BlockPos pos,Player p,InteractionHand hand,BlockHitResult hit){
        if(hand!=InteractionHand.MAIN_HAND||!p.getMainHandItem().isEmpty())return InteractionResult.PASS;
        if(p instanceof ServerPlayer sp){
            var face=s.getValue(Interior.FRONT);
            var d=Drive.aboard(sp);
            if(kind==RigPlan.Kind.FAN){
                LanternLine.dim(sp,pos,s,d);
                return InteractionResult.CONSUME;
            }
            String status=d==null?"用展开器检查自建基地":d.rig.mounts().stream()
                .anyMatch(m->m.root().equals(pos.subtract(d.getBlockPos()))&&m.matches(s))?"已接合":"请在舵台确认整备";
            sp.displayClientMessage(Component.literal(kind.title+" · 朝"+switch(face){
                case EAST->"右";case WEST->"左";case SOUTH->"后";default->"前";
            }+" · "+status+(s.hasProperty(LINK)?" · "+link(s).title+" · 蓝图右击图标换联动":" · 蓝图「机械」中换向")),true);
        }
        return InteractionResult.sidedSuccess(w.isClientSide);
    }
}
