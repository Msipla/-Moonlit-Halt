package dev.mispla.wayfarer;

import java.util.List;
import static dev.mispla.wayfarer.Power.Light;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.joml.Vector3d;
import org.valkyrienskies.core.api.ships.Ship;
import org.valkyrienskies.mod.common.VSGameUtilsKt;

/** The two optional units use the same mounting points as the original motor.
 * No block ticker, inventory or fuel conversion. */
final class Engine extends Block {
    final int kind;
    Engine(int kind){
        super(Properties.of().strength(2).sound(SoundType.COPPER).noOcclusion());
        this.kind=kind;
    }
    static boolean motor(BlockState s){return s.is(Wayfarer.MOTOR)||s.getBlock() instanceof Engine;}
    @Override public void appendHoverText(ItemStack stack,BlockGetter world,List<Component> lines,TooltipFlag flags){
        lines.add(Component.translatable(kind==Power.STEAM?"tooltip.wayfarer.steam":"tooltip.wayfarer.solar")
            .withStyle(net.minecraft.ChatFormatting.GOLD));
        lines.add(Component.translatable("tooltip.wayfarer.engine.mount").withStyle(net.minecraft.ChatFormatting.AQUA));
    }
    @Override public void setPlacedBy(Level w,BlockPos pos,BlockState s,LivingEntity who,ItemStack stack){
        if(who instanceof ServerPlayer p && VSGameUtilsKt.isBlockInShipyard(w,pos))connect(p,pos);
    }
    @Override public InteractionResult use(BlockState s,Level w,BlockPos pos,Player who,InteractionHand hand,BlockHitResult hit){
        if(!who.getItemInHand(hand).isEmpty()||!VSGameUtilsKt.isBlockInShipyard(w,pos))return InteractionResult.PASS;
        if(who instanceof ServerPlayer p)connect(p,pos);
        return InteractionResult.sidedSuccess(w.isClientSide);
    }
    private void connect(ServerPlayer p,BlockPos pos){
        var d=Drive.aboard(p);
        if(d==null){p.displayClientMessage(Component.literal("请登上基地，空手右击机组接入"),true);return;}
        var ship=VSGameUtilsKt.getLoadedShipManagingPos(p.serverLevel(),pos);
        if(ship==null||ship!=VSGameUtilsKt.getLoadedShipManagingPos(p.serverLevel(),d.getBlockPos()))return;
        d.connect(p,pos,ship);
    }
    // Sky data in VS storage chunks does not describe the actual weather.
    // Check the roof in ship space, then the sky at the moving panel in world space.
    static Light exposure(Level w,Ship ship,BlockPos pos){
        if(!w.dimensionType().hasSkyLight())return Light.NO_SKY;
        if(!w.isDay())return Light.DARK;
        var top=pos.mutable();
        for(int i=0;i<32;i++){
            top.move(0,1,0);
            if(w.isOutsideBuildHeight(top))break;
            var s=w.getBlockState(top);
            if(!s.getFluidState().isEmpty())return Light.WET;
            if(!s.isAir() && s.getLightBlock(w,top)>0)return Light.ROOF;
        }
        var pt=ship.getShipToWorld().transformPosition(new Vector3d(pos.getX()+.5,pos.getY()+1.01,pos.getZ()+.5));
        var sky=BlockPos.containing(pt.x,pt.y,pt.z);
        if(!w.hasChunkAt(sky))return Light.PENDING;
        if(!w.getFluidState(sky).isEmpty())return Light.WET;
        return w.canSeeSky(sky)?Light.SUNLIT:Light.SHADOW;
    }
}
