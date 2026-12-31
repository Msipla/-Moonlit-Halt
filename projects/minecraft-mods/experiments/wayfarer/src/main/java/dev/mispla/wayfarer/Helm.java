package dev.mispla.wayfarer;

import net.fabricmc.fabric.api.networking.v1.*;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.*;
import org.valkyrienskies.mod.common.VSGameUtilsKt;

final class Helm extends Block implements EntityBlock {
    // No ticker or saved orders. All authoritative state belongs to the keel.
    static final class Station extends net.minecraft.world.level.block.entity.BlockEntity {
        final Telegraph.Contact contact=new Telegraph.Contact();
        Station(BlockPos pos,BlockState state){super(Wayfarer.HELM_TYPE,pos,state);}
    }
    public Station newBlockEntity(BlockPos p,BlockState state){return new Station(p,state);}
    // Before bridge.1 the same block had no entity. The renderer snapshots
    // the section's entities before a player necessarily looks at the console.
    // Include missing stations in the initial chunk packet, without changing any blocks.
    static void restore(net.minecraft.server.level.ServerLevel level,net.minecraft.world.level.chunk.LevelChunk chunk){
        int y=chunk.getMinBuildHeight();
        for(var section:chunk.getSections()){
            if(!section.hasOnlyAir() && section.maybeHas(s->s.is(Wayfarer.HELM))){
                int x=chunk.getPos().getMinBlockX(),z=chunk.getPos().getMinBlockZ();
                for(int i=0;i<4096;i++){
                    int dx=i&15,dz=i>>4&15,dy=i>>8;
                    if(section.getBlockState(dx,dy,dz).is(Wayfarer.HELM))
                        chunk.getBlockEntity(new net.minecraft.core.BlockPos(x+dx,y+dy,z+dz),
                            net.minecraft.world.level.chunk.LevelChunk.EntityCreationType.IMMEDIATE);
                }
            }
            y+=16;
        }
    }
    static final VoxelShape DESK=Shapes.or(box(0,0,1,16,8.5,15),
        box(1,8.5,2,15,15,7),box(.3,8.5,9,9,15.6,15.5),
        // Leave the sight line from a crouched player to the two trim keys clear.
        box(9,8.5,7.55,13.39,10,14.1),box(10.55,10,9,11.88,12.7,12.65),
        box(9.6,12.04,8.62,12.82,13.52,13.15),box(13.5,8.5,11.55,16,10.64,15),
        box(13.5,8.5,7.5,15.75,11.86,9.5),box(13.5,8.5,9.56,15.75,11.2,11.48));
    static Telegraph.Control pick(BlockHitResult hit){
        var at=hit.getLocation();
        var pos=hit.getBlockPos();
        return Telegraph.pick((at.x-pos.getX())*16,(at.y-pos.getY())*16,(at.z-pos.getZ())*16);
    }
    Helm() {super(Properties.of().strength(2).sound(SoundType.WOOD).lightLevel(s->7).noOcclusion());}
    public VoxelShape getShape(BlockState s,net.minecraft.world.level.BlockGetter w,BlockPos pos,CollisionContext c){
        return DESK;
    }
    @Override public void appendHoverText(ItemStack stack, net.minecraft.world.level.BlockGetter world,
                                           java.util.List<Component> lines, TooltipFlag flags) {
        lines.add(Component.translatable("tooltip.wayfarer.helm.build").withStyle(net.minecraft.ChatFormatting.AQUA));
        lines.add(Component.translatable("tooltip.wayfarer.helm.controls").withStyle(net.minecraft.ChatFormatting.GOLD));
        lines.add(Component.translatable("tooltip.wayfarer.helm.refit").withStyle(net.minecraft.ChatFormatting.AQUA));
        lines.add(Component.translatable("tooltip.wayfarer.helm.compass").withStyle(net.minecraft.ChatFormatting.GOLD));
        lines.add(Component.translatable("tooltip.wayfarer.helm.slip").withStyle(net.minecraft.ChatFormatting.GREEN));
        lines.add(Component.translatable("tooltip.wayfarer.helm.book").withStyle(net.minecraft.ChatFormatting.AQUA));
        lines.add(Component.translatable("tooltip.wayfarer.helm.replay").withStyle(net.minecraft.ChatFormatting.GRAY));
    }
    public InteractionResult use(BlockState s,Level w,BlockPos pos,Player p,InteractionHand hand,BlockHitResult hit) {
        if(hand==InteractionHand.MAIN_HAND && p.isShiftKeyDown() && p.getMainHandItem().isEmpty()
                && p.getOffhandItem().isEmpty() && hit.getBlockPos().equals(pos)){
            var part=pick(hit);
            if(w.isClientSide && part==Telegraph.Control.BRAKE)Cockpit.holdBrake();
            if(part!=null && p instanceof ServerPlayer sp){
                var ship=VSGameUtilsKt.getLoadedShipManagingPos(w,pos);
                var d=Drive.aboard(sp);
                if(ship!=null && d!=null && ship==VSGameUtilsKt.getLoadedShipManagingPos(w,d.getBlockPos())
                        && d.ownedBy(sp) && part.available(d.form()) && sp.isAlive() && w.getBlockEntity(pos) instanceof Station desk){
                    if(desk.contact.press(part,w.getGameTime()))d.input(sp,part.order);
                    return InteractionResult.CONSUME;
                }
            }
        }
        return open(w,pos,p,hand);
    }
    static InteractionResult open(Level w,BlockPos pos,Player p,InteractionHand hand) {
        if(hand!=InteractionHand.MAIN_HAND)return InteractionResult.PASS;
        if(p instanceof ServerPlayer sp) {
            var ship=VSGameUtilsKt.getLoadedShipManagingPos(w,pos);
            if(ship==null)Assembly.inspect(sp,pos.below());
            else {
                var drive=Drive.aboard(sp);
                if(drive!=null && ship==VSGameUtilsKt.getLoadedShipManagingPos(w,drive.getBlockPos())) {
                    ServerPlayNetworking.send(sp,Wayfarer.OPEN,PacketByteBufs.create());
                } else sp.displayClientMessage(Component.literal("请先登船"),true);
            }
        }
        return InteractionResult.sidedSuccess(w.isClientSide);
    }
}
